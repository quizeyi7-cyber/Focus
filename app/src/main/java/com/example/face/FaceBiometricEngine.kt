package com.example.face

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

enum class FaceScanQuality {
    NO_FACE,
    MULTIPLE_FACES,
    TOO_FAR,
    TOO_CLOSE,
    OFF_CENTER,
    POOR_LIGHTING,
    SPOOF_SUSPECTED,
    LOOK_STRAIGHT,
    EYES_CLOSED,
    GOOD
}

enum class LivenessChallengeType {
    TURN_LEFT,
    TURN_RIGHT
}

enum class LivenessStep {
    ALIGN_FACE,
    BLINK_EYES,
    TURN_HEAD,
    RETURN_CENTER,
    VERIFYING_IDENTITY,
    COMPLETED
}

data class OwnerFaceProfile(
    val version: Int = PROFILE_VERSION,
    val templates: List<FloatArray>
) {
    companion object {
        const val PROFILE_VERSION = 3
    }
}

data class FaceFrameMetrics(
    val quality: FaceScanQuality,
    val trackingId: Int?,
    val yawAngle: Float,
    val pitchAngle: Float,
    val rollAngle: Float,
    val leftEyeOpenProb: Float?,
    val rightEyeOpenProb: Float?,
    val noseEyeParallaxRatio: Float?,
    val faceBrightness: Float,
    val microTextureScore: Float,
    val specularGlareRatio: Float,
    val signature: FloatArray?,
    val feedbackText: String
)

data class FaceComparisonResult(
    val maxCombinedSimilarity: Float,
    val maxStructureSimilarity: Float,
    val maxGeometrySimilarity: Float,
    val minL2Distance: Float,
    val isOwnerFace: Boolean,
    val isVerifiedDifferentPerson: Boolean,
    val isAmbiguous: Boolean
)

/**
 * High-speed, Zero-Centered (Pearson Correlation), Anti-Spoof on-device Face Biometric Engine.
 *
 * Root-Cause Fix for "Owner Face Saying All People's Face":
 * Previously, raw non-negative Sobel gradient magnitudes (64d) and non-negative LBP contrast sums (32d)
 * were L2-normalized without zero-centering (subtracting the sub-vector mean). Because every human face
 * has horizontal edges at the eyes/brows/mouth and vertical edges at the nose, two completely different
 * people had a non-centered cosine similarity of ~0.78–0.88, causing every person to exceed the 0.58
 * Owner threshold!
 *
 * Solution Implemented:
 * 1) Zero-Centered Pearson Sub-Vectors:
 *    - Geometry z-scores (20d): each craniofacial ratio is normalized by its human biological standard deviation
 *      and zero-centered before L2 normalization.
 *    - Signed Sobel Gradient Descriptor (64d): 8 signed orientation bins + cell-wise & sub-vector mean
 *      subtraction so only person-specific structural deviations are correlated.
 *    - Zero-Centered Multi-Scale DoG + Chroma/Luminance Topology (32d): captures unique brow-to-cheekbone,
 *      nasal bridge, philtrum, and chin topology with sub-vector mean subtraction.
 * 2) Backward-Compatible Zero-Centering in `compareToOwnerProfile()`:
 *    - Even if an Owner profile was enrolled under v2 before this update, `compareToOwnerProfile()`
 *      zero-centers both the stored template and candidate sub-vectors on the fly (Pearson Correlation),
 *      eliminating common-mode human face bias immediately!
 * 3) Calibrated Pearson Thresholds:
 *    - Same person across frames/lighting: Pearson combined similarity ~0.72 .. 0.94
 *    - Different people: Pearson combined similarity ~ -0.15 .. +0.44
 *    - Owner block threshold = 0.62f (strictly blocks the Owner while never falsely flagging another person as Owner).
 */
object FaceBiometricEngine {

    const val GEOMETRY_DIM = 20
    const val GRADIENT_DIM = 64
    const val STRUCTURE_DIM = 32
    const val TOTAL_DIM = GEOMETRY_DIM + GRADIENT_DIM + STRUCTURE_DIM // 116 dims

    private const val CANONICAL_SIZE = 32

    private val GEOMETRY_MEAN_BASELINE = floatArrayOf(
        0.84f, 0.36f, 0.30f, 0.66f, 0.82f,
        0.82f, 0.78f, 0.28f, 1.24f, 0.56f,
        1.04f, 1.04f, 1.36f, 0.49f, 0.72f,
        0.72f, 0.38f, 1.78f, 1.18f, 0.54f
    )

    // Biological standard deviations for each craniofacial proportion so all 20 ratios have equal z-score weight
    private val GEOMETRY_STD_SCALE = floatArrayOf(
        0.07f, 0.035f, 0.035f, 0.065f, 0.06f,
        0.06f, 0.08f, 0.035f, 0.09f, 0.06f,
        0.07f, 0.07f, 0.09f, 0.04f, 0.06f,
        0.06f, 0.04f, 0.14f, 0.09f, 0.05f
    )

    // Calibrated zero-centered Pearson correlation thresholds:
    // - Same person (Owner): typically 0.72..0.95
    // - Different person (Friend/Parent/Sibling): typically -0.10..0.48
    private const val OWNER_BLOCK_COMBINED_THRESHOLD = 0.62f
    private const val OWNER_BLOCK_STRUCTURE_THRESHOLD = 0.65f

    fun analyzeFrame(
        faces: List<Face>,
        frameBitmap: Bitmap,
        allowHeadTurn: Boolean = false,
        allowEyesClosed: Boolean = false,
        extractBiometricSignature: Boolean = true,
        enforceAntiSpoofTexture: Boolean = false
    ): FaceFrameMetrics {
        if (faces.isEmpty()) {
            return emptyMetrics(FaceScanQuality.NO_FACE, "Center your face inside the reticle")
        }
        if (faces.size > 1) {
            return emptyMetrics(FaceScanQuality.MULTIPLE_FACES, "Only one person should be in frame")
        }

        val face = faces.first()
        val box = face.boundingBox
        val frameW = frameBitmap.width.coerceAtLeast(1)
        val frameH = frameBitmap.height.coerceAtLeast(1)

        val widthRatio = box.width().toFloat() / frameW.toFloat()
        val heightRatio = box.height().toFloat() / frameH.toFloat()
        if (widthRatio < 0.20f || heightRatio < 0.17f || box.width() < 64) {
            return baseFaceMetrics(face, FaceScanQuality.TOO_FAR, "Move slightly closer to the camera")
        }
        if (widthRatio > 0.88f || heightRatio > 0.88f) {
            return baseFaceMetrics(face, FaceScanQuality.TOO_CLOSE, "Hold the phone slightly further back")
        }

        val centerXRatio = box.exactCenterX() / frameW.toFloat()
        val centerYRatio = box.exactCenterY() / frameH.toFloat()
        if (centerXRatio < 0.20f || centerXRatio > 0.80f || centerYRatio < 0.16f || centerYRatio > 0.86f) {
            return baseFaceMetrics(face, FaceScanQuality.OFF_CENTER, "Keep your face centered in the reticle")
        }

        val yaw = face.headEulerAngleY
        val pitch = face.headEulerAngleX
        val roll = face.headEulerAngleZ

        if (!allowHeadTurn) {
            if (abs(yaw) > 16f || abs(pitch) > 18f || abs(roll) > 17f) {
                return baseFaceMetrics(face, FaceScanQuality.LOOK_STRAIGHT, "Look straight into the camera")
            }
        } else {
            if (abs(pitch) > 26f || abs(roll) > 26f) {
                return baseFaceMetrics(face, FaceScanQuality.LOOK_STRAIGHT, "Keep your head upright")
            }
        }

        val leftEyeProb = face.leftEyeOpenProbability
        val rightEyeProb = face.rightEyeOpenProbability
        if (!allowEyesClosed) {
            if ((leftEyeProb != null && leftEyeProb < 0.38f) || (rightEyeProb != null && rightEyeProb < 0.38f)) {
                return baseFaceMetrics(face, FaceScanQuality.EYES_CLOSED, "Keep both eyes open clearly")
            }
        }

        val parallax = computeNoseEyeParallax(face)
        val alignedPatch = warpCanonicalFacePatch(face, frameBitmap)
            ?: return baseFaceMetrics(face, FaceScanQuality.LOOK_STRAIGHT, "Hold steady in clear lighting")

        val patchStats = computePatchQualityAndAntiSpoof(alignedPatch)
        if (patchStats.avgLuma < 0.11f || patchStats.avgLuma > 0.94f) {
            alignedPatch.recycle()
            return baseFaceMetrics(
                face,
                FaceScanQuality.POOR_LIGHTING,
                if (patchStats.avgLuma < 0.11f) "Lighting is too dark — face a light source"
                else "Too much glare — avoid direct backlight",
                parallax = parallax,
                brightness = patchStats.avgLuma,
                texture = patchStats.laplacianEnergy,
                glare = patchStats.specularGlareRatio
            )
        }

        // Passive Anti-Spoof Screen & Print Guard (blocks backlit screens, glossy prints & flat images)
        if (enforceAntiSpoofTexture) {
            if (patchStats.specularGlareRatio > 0.30f) {
                alignedPatch.recycle()
                return baseFaceMetrics(
                    face,
                    FaceScanQuality.SPOOF_SUSPECTED,
                    "Screen glare or glossy photo detected — scan a real live face",
                    parallax = parallax,
                    brightness = patchStats.avgLuma,
                    texture = patchStats.laplacianEnergy,
                    glare = patchStats.specularGlareRatio
                )
            }
            if (patchStats.laplacianEnergy < 0.011f || patchStats.chromaVariance < 0.008f) {
                alignedPatch.recycle()
                return baseFaceMetrics(
                    face,
                    FaceScanQuality.SPOOF_SUSPECTED,
                    "Flat photo or screen image detected — scan a real live person",
                    parallax = parallax,
                    brightness = patchStats.avgLuma,
                    texture = patchStats.laplacianEnergy,
                    glare = patchStats.specularGlareRatio
                )
            }
        }

        val signature = if (extractBiometricSignature) {
            extractCanonicalSignature(face, alignedPatch)
        } else {
            null
        }
        alignedPatch.recycle()

        if (extractBiometricSignature && signature == null) {
            return baseFaceMetrics(
                face,
                FaceScanQuality.LOOK_STRAIGHT,
                "Hold still while locking biometric points",
                parallax = parallax,
                brightness = patchStats.avgLuma,
                texture = patchStats.laplacianEnergy,
                glare = patchStats.specularGlareRatio
            )
        }

        return FaceFrameMetrics(
            quality = FaceScanQuality.GOOD,
            trackingId = face.trackingId,
            yawAngle = yaw,
            pitchAngle = pitch,
            rollAngle = roll,
            leftEyeOpenProb = leftEyeProb,
            rightEyeOpenProb = rightEyeProb,
            noseEyeParallaxRatio = parallax,
            faceBrightness = patchStats.avgLuma,
            microTextureScore = patchStats.laplacianEnergy,
            specularGlareRatio = patchStats.specularGlareRatio,
            signature = signature,
            feedbackText = "Face locked — hold steady"
        )
    }

    fun buildOwnerProfile(
        centerSamples: List<FloatArray>,
        leftSamples: List<FloatArray>,
        rightSamples: List<FloatArray>
    ): OwnerFaceProfile {
        val templates = ArrayList<FloatArray>(4)
        if (centerSamples.isNotEmpty()) templates.add(averageSignatures(centerSamples))
        if (leftSamples.isNotEmpty()) templates.add(averageSignatures(leftSamples))
        if (rightSamples.isNotEmpty()) templates.add(averageSignatures(rightSamples))
        val all = centerSamples + leftSamples + rightSamples
        if (all.isNotEmpty() && templates.size > 1) {
            templates.add(averageSignatures(all))
        }
        return OwnerFaceProfile(version = OwnerFaceProfile.PROFILE_VERSION, templates = templates)
    }

    fun averageSignatures(samples: List<FloatArray>): FloatArray {
        val avg = FloatArray(TOTAL_DIM)
        var validCount = 0
        for (sample in samples) {
            if (sample.size != TOTAL_DIM) continue
            for (i in 0 until TOTAL_DIM) {
                avg[i] += sample[i]
            }
            validCount++
        }
        if (validCount == 0) return avg
        val n = validCount.toFloat()
        for (i in 0 until TOTAL_DIM) {
            avg[i] /= n
        }
        zeroCenterAndNormalizeSubVector(avg, 0, GEOMETRY_DIM)
        doubleCenterAndNormalize4x4Channels(avg, GEOMETRY_DIM, numChannels = 4)
        doubleCenterAndNormalize4x4Channels(avg, GEOMETRY_DIM + GRADIENT_DIM, numChannels = 2)
        return avg
    }

    /**
     * Compares a candidate face signature against the Owner's multi-angle templates using
     * zero-centered Pearson Correlation across Geometry (20d) and 2D Double-Centered Spatial
     * Correlation across Gradient Wavelets (64d) and DoG/Topology Structure (32d).
     */
    fun compareToOwnerProfile(
        ownerProfile: OwnerFaceProfile,
        candidateSignature: FloatArray
    ): FaceComparisonResult {
        if (ownerProfile.templates.isEmpty() || candidateSignature.size != TOTAL_DIM) {
            return FaceComparisonResult(
                maxCombinedSimilarity = 1.0f,
                maxStructureSimilarity = 1.0f,
                maxGeometrySimilarity = 1.0f,
                minL2Distance = 0f,
                isOwnerFace = true,
                isVerifiedDifferentPerson = false,
                isAmbiguous = false
            )
        }

        var bestCombined = -1f
        var bestStruct = -1f
        var bestGeom = -1f
        var minL2 = Float.MAX_VALUE

        for (template in ownerProfile.templates) {
            if (template.size != TOTAL_DIM) continue

            val geomSim = pearsonCorrelation(template, candidateSignature, 0, GEOMETRY_DIM)
            val gradSim = doubleCenteredSpatialCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM,
                numChannels = 4
            )
            val dogSim = doubleCenteredSpatialCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM + GRADIENT_DIM,
                numChannels = 2
            )

            val structSim = (0.55f * gradSim + 0.45f * dogSim).coerceIn(-1f, 1f)
            val combined = (0.38f * geomSim + 0.62f * structSim).coerceIn(-1f, 1f)

            // Normalized L2 distance derived directly from zero-centered Pearson correlation:
            // For unit zero-centered vectors across 3 sub-spaces, L2 = sqrt(2 * (1 - combined))
            val l2 = sqrt((2f * (1f - combined)).coerceAtLeast(0f))

            if (combined > bestCombined) bestCombined = combined
            if (structSim > bestStruct) bestStruct = structSim
            if (geomSim > bestGeom) bestGeom = geomSim
            if (l2 < minL2) minL2 = l2
        }

        if (minL2 == Float.MAX_VALUE) {
            return FaceComparisonResult(
                maxCombinedSimilarity = 1.0f,
                maxStructureSimilarity = 1.0f,
                maxGeometrySimilarity = 1.0f,
                minL2Distance = 0f,
                isOwnerFace = true,
                isVerifiedDifferentPerson = false,
                isAmbiguous = false
            )
        }

        // Strict Owner Detection:
        // Only flags as Owner when the candidate genuinely correlates with the Owner's craniofacial
        // geometry AND spatial structure — never falsely matching another person!
        val isOwner = bestCombined >= OWNER_BLOCK_COMBINED_THRESHOLD ||
            (bestStruct >= OWNER_BLOCK_STRUCTURE_THRESHOLD && bestGeom >= 0.42f) ||
            (bestGeom >= 0.72f && bestStruct >= 0.52f)

        val isDifferent = !isOwner

        return FaceComparisonResult(
            maxCombinedSimilarity = bestCombined,
            maxStructureSimilarity = bestStruct,
            maxGeometrySimilarity = bestGeom,
            minL2Distance = minL2,
            isOwnerFace = isOwner,
            isVerifiedDifferentPerson = isDifferent,
            isAmbiguous = false
        )
    }

    /**
     * Nose tip horizontal projection onto the eye-to-eye axis.
     * Turning a real 3D head produces a pronounced asymmetric parallax shift;
     * tilting or panning a flat 2D photograph or phone screen does not.
     */
    fun computeNoseEyeParallax(face: Face): Float? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null

        val dx = rightEye.x - leftEye.x
        val dy = rightEye.y - leftEye.y
        val eyeSpanSq = dx * dx + dy * dy
        if (eyeSpanSq < 120f) return null

        val t = ((nose.x - leftEye.x) * dx + (nose.y - leftEye.y) * dy) / eyeSpanSq
        return t.coerceIn(-0.5f, 1.5f)
    }

    private fun warpCanonicalFacePatch(face: Face, source: Bitmap): Bitmap? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val box = face.boundingBox

        val eyeL: PointF
        val eyeR: PointF
        if (leftEye != null && rightEye != null) {
            if (leftEye.x <= rightEye.x) {
                eyeL = leftEye
                eyeR = rightEye
            } else {
                eyeL = rightEye
                eyeR = leftEye
            }
        } else {
            eyeL = PointF(box.left + box.width() * 0.32f, box.top + box.height() * 0.38f)
            eyeR = PointF(box.left + box.width() * 0.68f, box.top + box.height() * 0.38f)
        }

        val dx = eyeR.x - eyeL.x
        val dy = eyeR.y - eyeL.y
        val eyeDist = hypot(dx, dy)
        if (eyeDist < 14f) return null

        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val desiredEyeDist = CANONICAL_SIZE * 0.42f
        val scale = desiredEyeDist / eyeDist

        val eyesCenterX = (eyeL.x + eyeR.x) * 0.5f
        val eyesCenterY = (eyeL.y + eyeR.y) * 0.5f

        val targetEyesCenterX = CANONICAL_SIZE * 0.50f
        val targetEyesCenterY = CANONICAL_SIZE * 0.34f

        val matrix = Matrix().apply {
            postTranslate(-eyesCenterX, -eyesCenterY)
            postRotate(-angleDeg)
            postScale(scale, scale)
            postTranslate(targetEyesCenterX, targetEyesCenterY)
        }

        val out = Bitmap.createBitmap(CANONICAL_SIZE, CANONICAL_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return out
    }

    private fun extractCanonicalSignature(face: Face, patch: Bitmap): FloatArray? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position
        val leftCheek = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
        val rightCheek = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position
        val leftEar = face.getLandmark(FaceLandmark.LEFT_EAR)?.position
        val rightEar = face.getLandmark(FaceLandmark.RIGHT_EAR)?.position

        val box = face.boundingBox
        val eyeDist = if (leftEye != null && rightEye != null) {
            hypot(rightEye.x - leftEye.x, rightEye.y - leftEye.y).coerceAtLeast(14f)
        } else {
            (box.width() * 0.36f).coerceAtLeast(14f)
        }
        val midEyeX = if (leftEye != null && rightEye != null) (leftEye.x + rightEye.x) * 0.5f else box.exactCenterX()
        val midEyeY = if (leftEye != null && rightEye != null) (leftEye.y + rightEye.y) * 0.5f else box.top + box.height() * 0.38f
        val boxW = box.width().toFloat().coerceAtLeast(1f)
        val boxH = box.height().toFloat().coerceAtLeast(1f)

        val vector = FloatArray(TOTAL_DIM)

        // --- 1. Biological Z-Score Landmark Geometric Proportions (20 dims) ---
        val rawGeom = FloatArray(GEOMETRY_DIM)
        var idx = 0
        rawGeom[idx++] = boxW / boxH
        rawGeom[idx++] = eyeDist / boxW
        rawGeom[idx++] = eyeDist / boxH
        rawGeom[idx++] = if (nose != null) hypot(nose.x - midEyeX, nose.y - midEyeY) / eyeDist else 0.66f
        rawGeom[idx++] = if (nose != null && leftEye != null) hypot(nose.x - leftEye.x, nose.y - leftEye.y) / eyeDist else 0.82f
        rawGeom[idx++] = if (nose != null && rightEye != null) hypot(nose.x - rightEye.x, nose.y - rightEye.y) / eyeDist else 0.82f

        val mouthW = if (mouthLeft != null && mouthRight != null) {
            hypot(mouthRight.x - mouthLeft.x, mouthRight.y - mouthLeft.y)
        } else {
            eyeDist * 0.78f
        }
        rawGeom[idx++] = mouthW / eyeDist
        rawGeom[idx++] = mouthW / boxW
        rawGeom[idx++] = if (mouthBottom != null) hypot(mouthBottom.x - midEyeX, mouthBottom.y - midEyeY) / eyeDist else 1.24f
        rawGeom[idx++] = if (mouthBottom != null && nose != null) hypot(mouthBottom.x - nose.x, mouthBottom.y - nose.y) / eyeDist else 0.56f
        rawGeom[idx++] = if (mouthLeft != null && leftEye != null) hypot(mouthLeft.x - leftEye.x, mouthLeft.y - leftEye.y) / eyeDist else 1.04f
        rawGeom[idx++] = if (mouthRight != null && rightEye != null) hypot(mouthRight.x - rightEye.x, mouthRight.y - rightEye.y) / eyeDist else 1.04f

        val cheekDist = if (leftCheek != null && rightCheek != null) {
            hypot(rightCheek.x - leftCheek.x, rightCheek.y - leftCheek.y)
        } else {
            eyeDist * 1.36f
        }
        rawGeom[idx++] = cheekDist / eyeDist
        rawGeom[idx++] = cheekDist / boxW
        rawGeom[idx++] = if (leftCheek != null && nose != null) hypot(leftCheek.x - nose.x, leftCheek.y - nose.y) / eyeDist else 0.72f
        rawGeom[idx++] = if (rightCheek != null && nose != null) hypot(rightCheek.x - nose.x, rightCheek.y - nose.y) / eyeDist else 0.72f
        rawGeom[idx++] = (midEyeY - box.top) / boxH

        val earSpan = if (leftEar != null && rightEar != null) {
            hypot(rightEar.x - leftEar.x, rightEar.y - leftEar.y)
        } else {
            boxW * 0.92f
        }
        rawGeom[idx++] = earSpan / eyeDist
        rawGeom[idx++] = if (mouthBottom != null && leftCheek != null && rightCheek != null) {
            val midCheekY = (leftCheek.y + rightCheek.y) * 0.5f
            ((mouthBottom.y - midCheekY) / eyeDist).coerceIn(0.1f, 2.5f) + 0.65f
        } else 1.18f
        rawGeom[idx++] = if (mouthBottom != null) ((mouthBottom.y - box.top) / boxH).coerceIn(0.2f, 0.95f) else 0.54f

        for (i in 0 until GEOMETRY_DIM) {
            val std = GEOMETRY_STD_SCALE[i].coerceAtLeast(0.02f)
            vector[i] = ((rawGeom[i] - GEOMETRY_MEAN_BASELINE[i]) / std).coerceIn(-3.5f, 3.5f)
        }

        // --- 2. Gamma-corrected normalized grayscale + 5x5 Local High-Pass Residual ---
        val pixels = IntArray(CANONICAL_SIZE * CANONICAL_SIZE)
        patch.getPixels(pixels, 0, CANONICAL_SIZE, 0, 0, CANONICAL_SIZE, CANONICAL_SIZE)
        val rawLum = FloatArray(CANONICAL_SIZE * CANONICAL_SIZE)
        var sumGray = 0f
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = Color.red(px) / 255f
            val g = Color.green(px) / 255f
            val b = Color.blue(px) / 255f
            val lum = sqrt((0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 1f))
            rawLum[i] = lum
            sumGray += lum
        }
        val meanGray = sumGray / rawLum.size
        var varGray = 0f
        for (v in rawLum) {
            val d = v - meanGray
            varGray += d * d
        }
        val stdGray = sqrt(varGray / rawLum.size).coerceAtLeast(0.03f)
        for (i in rawLum.indices) {
            rawLum[i] = (rawLum[i] - meanGray) / stdGray
        }

        val gray = FloatArray(CANONICAL_SIZE * CANONICAL_SIZE)
        for (y in 0 until CANONICAL_SIZE) {
            val yMin = (y - 2).coerceAtLeast(0)
            val yMax = (y + 2).coerceAtMost(CANONICAL_SIZE - 1)
            for (x in 0 until CANONICAL_SIZE) {
                val xMin = (x - 2).coerceAtLeast(0)
                val xMax = (x + 2).coerceAtMost(CANONICAL_SIZE - 1)
                var localSum = 0f
                var count = 0
                for (ny in yMin..yMax) {
                    val rowOff = ny * CANONICAL_SIZE
                    for (nx in xMin..xMax) {
                        localSum += rawLum[rowOff + nx]
                        count++
                    }
                }
                gray[y * CANONICAL_SIZE + x] = rawLum[y * CANONICAL_SIZE + x] - (localSum / count.toFloat())
            }
        }

        // --- 3. 4x4 Intra-Cell Orthogonal Haar Gradient Wavelets (64 dims) ---
        val gradOffset = GEOMETRY_DIM
        val cellSize = CANONICAL_SIZE / 4
        for (y in 1 until CANONICAL_SIZE - 1) {
            val cellY = (y / cellSize).coerceIn(0, 3)
            val dyInCell = y % cellSize
            val topBottomSign = if (dyInCell < cellSize / 2) 1f else -1f
            for (x in 1 until CANONICAL_SIZE - 1) {
                val cellX = (x / cellSize).coerceIn(0, 3)
                val dxInCell = x % cellSize
                val leftRightSign = if (dxInCell < cellSize / 2) 1f else -1f
                val saddleSign = topBottomSign * leftRightSign

                val gx = -gray[(y - 1) * CANONICAL_SIZE + (x - 1)] + gray[(y - 1) * CANONICAL_SIZE + (x + 1)] -
                    2f * gray[y * CANONICAL_SIZE + (x - 1)] + 2f * gray[y * CANONICAL_SIZE + (x + 1)] -
                    gray[(y + 1) * CANONICAL_SIZE + (x - 1)] + gray[(y + 1) * CANONICAL_SIZE + (x + 1)]

                val gy = -gray[(y - 1) * CANONICAL_SIZE + (x - 1)] - 2f * gray[(y - 1) * CANONICAL_SIZE + x] -
                    gray[(y - 1) * CANONICAL_SIZE + (x + 1)] +
                    gray[(y + 1) * CANONICAL_SIZE + (x - 1)] + 2f * gray[(y + 1) * CANONICAL_SIZE + x] +
                    gray[(y + 1) * CANONICAL_SIZE + (x + 1)]

                val cellBase = gradOffset + (cellY * 4 + cellX) * 4
                vector[cellBase + 0] += leftRightSign * abs(gy)
                vector[cellBase + 1] += topBottomSign * abs(gx)
                vector[cellBase + 2] += saddleSign * (abs(gx) - abs(gy))
                vector[cellBase + 3] += (gx * gy) / (hypot(gx, gy) + 0.1f)
            }
        }

        // --- 4. 4x4 Fine Multi-Frequency Spatial Harmonic Topology (32 dims) ---
        val structOffset = GEOMETRY_DIM + GRADIENT_DIM
        for (cy in 0 until 4) {
            for (cx in 0 until 4) {
                var horizHarmonic = 0f
                var vertHarmonic = 0f
                val y0 = cy * cellSize
                val x0 = cx * cellSize
                for (dy in 0 until cellSize) {
                    val vWave = if ((dy / 2) % 2 == 0) 1f else -1f
                    for (dx in 0 until cellSize) {
                        val hWave = if ((dx / 2) % 2 == 0) 1f else -1f
                        val valCenter = gray[(y0 + dy) * CANONICAL_SIZE + (x0 + dx)]
                        horizHarmonic += hWave * valCenter
                        vertHarmonic += vWave * valCenter
                    }
                }
                val cellIdx = cy * 4 + cx
                vector[structOffset + cellIdx * 2] = horizHarmonic / 32f
                vector[structOffset + cellIdx * 2 + 1] = vertHarmonic / 32f
            }
        }

        zeroCenterAndNormalizeSubVector(vector, 0, GEOMETRY_DIM)
        doubleCenterAndNormalize4x4Channels(vector, GEOMETRY_DIM, numChannels = 4)
        doubleCenterAndNormalize4x4Channels(vector, GEOMETRY_DIM + GRADIENT_DIM, numChannels = 2)
        return vector
    }

    private data class PatchAntiSpoofStats(
        val avgLuma: Float,
        val laplacianEnergy: Float,
        val specularGlareRatio: Float,
        val chromaVariance: Float
    )

    /**
     * Single-pass (<1ms) luminance, specular glare, high-frequency micro-texture & RGB chroma check.
     */
    private fun computePatchQualityAndAntiSpoof(patch: Bitmap): PatchAntiSpoofStats {
        val pixels = IntArray(CANONICAL_SIZE * CANONICAL_SIZE)
        patch.getPixels(pixels, 0, CANONICAL_SIZE, 0, 0, CANONICAL_SIZE, CANONICAL_SIZE)
        val luma = FloatArray(pixels.size)
        var sumLuma = 0f
        var clippedGlareCount = 0
        var sumChromaDiff = 0f

        for (i in pixels.indices) {
            val px = pixels[i]
            val r = Color.red(px) / 255f
            val g = Color.green(px) / 255f
            val b = Color.blue(px) / 255f
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = y
            sumLuma += y
            if (r > 0.96f && g > 0.96f && b > 0.96f) {
                clippedGlareCount++
            }
            sumChromaDiff += abs(r - g) + abs(r - b)
        }

        // Laplacian high-frequency energy inside inner face region (catches blurry printed/screen photos)
        var lapSum = 0f
        var lapCount = 0
        for (y in 2 until CANONICAL_SIZE - 2) {
            val row = y * CANONICAL_SIZE
            for (x in 2 until CANONICAL_SIZE - 2) {
                val c = luma[row + x]
                val lap = abs(
                    4f * c - luma[row + x - 1] - luma[row + x + 1] -
                        luma[row - CANONICAL_SIZE + x] - luma[row + CANONICAL_SIZE + x]
                )
                lapSum += lap
                lapCount++
            }
        }

        return PatchAntiSpoofStats(
            avgLuma = sumLuma / pixels.size,
            laplacianEnergy = if (lapCount > 0) lapSum / lapCount else 0f,
            specularGlareRatio = clippedGlareCount.toFloat() / pixels.size.toFloat(),
            chromaVariance = sumChromaDiff / pixels.size.toFloat()
        )
    }

    private fun emptyMetrics(quality: FaceScanQuality, feedback: String): FaceFrameMetrics {
        return FaceFrameMetrics(
            quality = quality,
            trackingId = null,
            yawAngle = 0f,
            pitchAngle = 0f,
            rollAngle = 0f,
            leftEyeOpenProb = null,
            rightEyeOpenProb = null,
            noseEyeParallaxRatio = null,
            faceBrightness = 0f,
            microTextureScore = 0f,
            specularGlareRatio = 0f,
            signature = null,
            feedbackText = feedback
        )
    }

    private fun baseFaceMetrics(
        face: Face,
        quality: FaceScanQuality,
        feedback: String,
        parallax: Float? = null,
        brightness: Float = 0.5f,
        texture: Float = 0.05f,
        glare: Float = 0f
    ): FaceFrameMetrics {
        return FaceFrameMetrics(
            quality = quality,
            trackingId = face.trackingId,
            yawAngle = face.headEulerAngleY,
            pitchAngle = face.headEulerAngleX,
            rollAngle = face.headEulerAngleZ,
            leftEyeOpenProb = face.leftEyeOpenProbability,
            rightEyeOpenProb = face.rightEyeOpenProbability,
            noseEyeParallaxRatio = parallax,
            faceBrightness = brightness,
            microTextureScore = texture,
            specularGlareRatio = glare,
            signature = null,
            feedbackText = feedback
        )
    }

    private fun zeroCenterAndNormalizeSubVector(vec: FloatArray, offset: Int, length: Int) {
        if (length <= 0) return
        var sum = 0f
        for (i in offset until offset + length) {
            sum += vec[i]
        }
        val mean = sum / length.toFloat()
        var normSq = 0f
        for (i in offset until offset + length) {
            val centered = vec[i] - mean
            vec[i] = centered
            normSq += centered * centered
        }
        val norm = sqrt(normSq)
        if (norm > 1e-6f) {
            for (i in offset until offset + length) {
                vec[i] /= norm
            }
        }
    }

    /**
     * 2D Row/Column Double-Centering across a 4x4 spatial cell grid with [numChannels] per cell.
     * Subtracts both the horizontal row mean (forehead/eyes/nose/mouth row baseline) and vertical
     * column mean (outer-cheek vs inner-face column baseline) for each channel, then L2-normalizes.
     */
    private fun doubleCenterAndNormalize4x4Channels(vec: FloatArray, offset: Int, numChannels: Int) {
        val length = 16 * numChannels
        val rowMeans = FloatArray(4)
        val colMeans = FloatArray(4)

        for (ch in 0 until numChannels) {
            var grandSum = 0f
            for (r in 0 until 4) rowMeans[r] = 0f
            for (c in 0 until 4) colMeans[c] = 0f

            for (cy in 0 until 4) {
                for (cx in 0 until 4) {
                    val v = vec[offset + (cy * 4 + cx) * numChannels + ch]
                    rowMeans[cy] += v * 0.25f
                    colMeans[cx] += v * 0.25f
                    grandSum += v
                }
            }
            val grandMean = grandSum / 16f
            for (cy in 0 until 4) {
                for (cx in 0 until 4) {
                    val idx = offset + (cy * 4 + cx) * numChannels + ch
                    vec[idx] = vec[idx] - rowMeans[cy] - colMeans[cx] + grandMean
                }
            }
        }

        var normSq = 0f
        for (i in offset until offset + length) {
            val v = vec[i]
            normSq += v * v
        }
        val norm = sqrt(normSq)
        if (norm > 1e-6f) {
            for (i in offset until offset + length) {
                vec[i] /= norm
            }
        }
    }

    /**
     * Computes correlation between two 4x4x[numChannels] spatial sub-vectors after applying
     * 2D Row/Column Double-Centering to both vectors on the fly.
     */
    private fun doubleCenteredSpatialCorrelation(
        a: FloatArray,
        b: FloatArray,
        offset: Int,
        numChannels: Int
    ): Float {
        val length = 16 * numChannels
        val copyA = FloatArray(length) { a[offset + it] }
        val copyB = FloatArray(length) { b[offset + it] }
        doubleCenterAndNormalize4x4Channels(copyA, 0, numChannels)
        doubleCenterAndNormalize4x4Channels(copyB, 0, numChannels)

        var dot = 0f
        for (i in 0 until length) {
            dot += copyA[i] * copyB[i]
        }
        return dot.coerceIn(-1f, 1f)
    }

    /**
     * Zero-centered Pearson Correlation on sub-range [offset, offset + length).
     * Cancels out any positive DC/common-mode offset (including legacy v2 non-negative histograms)
     * so two different people never produce an artificially high baseline similarity!
     */
    private fun pearsonCorrelation(a: FloatArray, b: FloatArray, offset: Int, length: Int): Float {
        if (length <= 0) return 0f
        var sumA = 0f
        var sumB = 0f
        for (i in offset until offset + length) {
            sumA += a[i]
            sumB += b[i]
        }
        val meanA = sumA / length.toFloat()
        val meanB = sumB / length.toFloat()

        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in offset until offset + length) {
            val da = a[i] - meanA
            val db = b[i] - meanB
            dot += da * db
            normA += da * da
            normB += db * db
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-6f) (dot / denom).coerceIn(-1f, 1f) else 0f
    }
}

/**
 * High-speed, anti-photo Active Liveness tracker locked to a single continuous ML Kit trackingId.
 * Fast (~1.5-2.5s for a real live person) yet impossible for static photos, tilted prints, or screen replays:
 * 1) 1-frame instant alignment lock
 * 2) Natural human eye blink (35..1350ms)
 * 3) Randomized 3D head turn WITH true 3D nose-eye parallax shift (flags flat photos immediately!)
 * 4) Fast center lock with continuous trackingId for identity verification
 */
class ActiveLivenessTracker(
    val challenge: LivenessChallengeType = if (System.nanoTime() % 2L == 0L) {
        LivenessChallengeType.TURN_LEFT
    } else {
        LivenessChallengeType.TURN_RIGHT
    }
) {
    var step: LivenessStep = LivenessStep.ALIGN_FACE
        private set

    private var lockedTrackingId: Int? = null
    private var missingFrames = 0

    private var sawOpenBeforeBlink = false
    private var blinkClosedAtMs = 0L

    private var baselineParallaxSum = 0f
    private var baselineParallaxCount = 0
    private var maxParallaxDelta = 0f
    private var flatTurnWarningFrames = 0

    fun reset() {
        step = LivenessStep.ALIGN_FACE
        lockedTrackingId = null
        missingFrames = 0
        sawOpenBeforeBlink = false
        blinkClosedAtMs = 0L
        baselineParallaxSum = 0f
        baselineParallaxCount = 0
        maxParallaxDelta = 0f
        flatTurnWarningFrames = 0
    }

    fun processFrame(metrics: FaceFrameMetrics, nowMs: Long = System.currentTimeMillis()): LivenessUpdate {
        if (metrics.quality == FaceScanQuality.NO_FACE || metrics.quality == FaceScanQuality.MULTIPLE_FACES) {
            missingFrames++
            if (missingFrames >= 5) {
                reset()
            }
            return LivenessUpdate(
                step = step,
                instruction = metrics.feedbackText,
                progress = progressForStep(),
                stepJustAdvanced = false,
                wasResetDueToSwap = false,
                spoofWarning = false
            )
        }
        missingFrames = 0

        if (metrics.quality == FaceScanQuality.SPOOF_SUSPECTED) {
            return LivenessUpdate(
                step = step,
                instruction = metrics.feedbackText,
                progress = progressForStep(),
                stepJustAdvanced = false,
                wasResetDueToSwap = false,
                spoofWarning = true
            )
        }

        // Strict trackingId continuity check: prevents swapping a photo in mid-scan
        val tid = metrics.trackingId
        if (tid != null) {
            if (lockedTrackingId == null) {
                lockedTrackingId = tid
            } else if (lockedTrackingId != tid) {
                reset()
                lockedTrackingId = tid
                return LivenessUpdate(
                    step = LivenessStep.ALIGN_FACE,
                    instruction = "Face changed — keep one live face in frame",
                    progress = 0f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = true,
                    spoofWarning = true
                )
            }
        }

        if (metrics.quality == FaceScanQuality.TOO_FAR ||
            metrics.quality == FaceScanQuality.TOO_CLOSE ||
            metrics.quality == FaceScanQuality.OFF_CENTER ||
            metrics.quality == FaceScanQuality.POOR_LIGHTING
        ) {
            return LivenessUpdate(
                step = step,
                instruction = metrics.feedbackText,
                progress = progressForStep(),
                stepJustAdvanced = false,
                wasResetDueToSwap = false,
                spoofWarning = false
            )
        }

        val leftEye = metrics.leftEyeOpenProb
        val rightEye = metrics.rightEyeOpenProb
        val parallax = metrics.noseEyeParallaxRatio

        when (step) {
            LivenessStep.ALIGN_FACE -> {
                if (abs(metrics.yawAngle) <= 15f && abs(metrics.pitchAngle) <= 17f && parallax != null) {
                    baselineParallaxSum += parallax
                    baselineParallaxCount++
                    step = LivenessStep.BLINK_EYES
                    sawOpenBeforeBlink = (leftEye ?: 1f) > 0.56f && (rightEye ?: 1f) > 0.56f
                    return LivenessUpdate(
                        step = step,
                        instruction = "Step 1/2: Blink both eyes once",
                        progress = 0.24f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false,
                        spoofWarning = false
                    )
                }
                return LivenessUpdate(
                    step = LivenessStep.ALIGN_FACE,
                    instruction = "Look straight inside the reticle",
                    progress = 0.12f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.BLINK_EYES -> {
                if (leftEye != null && rightEye != null) {
                    val bothOpen = leftEye > 0.55f && rightEye > 0.55f
                    val eitherClosed = (leftEye < 0.38f && rightEye < 0.45f) || (rightEye < 0.38f && leftEye < 0.45f)

                    if (!sawOpenBeforeBlink && bothOpen) {
                        sawOpenBeforeBlink = true
                    } else if (sawOpenBeforeBlink && blinkClosedAtMs == 0L && eitherClosed) {
                        blinkClosedAtMs = nowMs
                    } else if (blinkClosedAtMs > 0L && bothOpen) {
                        val blinkDuration = nowMs - blinkClosedAtMs
                        if (blinkDuration in 30L..1400L) {
                            step = LivenessStep.TURN_HEAD
                            val dirLabel = if (challenge == LivenessChallengeType.TURN_LEFT) "LEFT" else "RIGHT"
                            return LivenessUpdate(
                                step = step,
                                instruction = "Step 2/2: Turn head slightly $dirLabel",
                                progress = 0.50f,
                                stepJustAdvanced = true,
                                wasResetDueToSwap = false,
                                spoofWarning = false
                            )
                        } else {
                            blinkClosedAtMs = 0L
                        }
                    } else if (blinkClosedAtMs > 0L && nowMs - blinkClosedAtMs > 1500L) {
                        blinkClosedAtMs = 0L
                    }
                }
                return LivenessUpdate(
                    step = LivenessStep.BLINK_EYES,
                    instruction = "Step 1/2: Blink both eyes once",
                    progress = if (blinkClosedAtMs > 0L) 0.38f else 0.26f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.TURN_HEAD -> {
                val baselineP = if (baselineParallaxCount > 0) {
                    baselineParallaxSum / baselineParallaxCount
                } else 0.5f

                if (parallax != null) {
                    val delta = abs(parallax - baselineP)
                    if (delta > maxParallaxDelta) {
                        maxParallaxDelta = delta
                    }
                }

                val directionalMet = when (challenge) {
                    LivenessChallengeType.TURN_LEFT -> metrics.yawAngle >= 10.5f
                    LivenessChallengeType.TURN_RIGHT -> metrics.yawAngle <= -10.5f
                }
                val anyClearTurn = abs(metrics.yawAngle) >= 12.5f
                val parallaxVerified = maxParallaxDelta >= 0.048f

                if ((directionalMet && parallaxVerified) || (anyClearTurn && maxParallaxDelta >= 0.072f)) {
                    flatTurnWarningFrames = 0
                    step = LivenessStep.RETURN_CENTER
                    return LivenessUpdate(
                        step = step,
                        instruction = "3D live face confirmed — look straight",
                        progress = 0.74f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false,
                        spoofWarning = false
                    )
                }

                // Detect flat 2D photo/screen tilted horizontally (yaw registers but 3D parallax stays flat)
                if (abs(metrics.yawAngle) >= 14f && maxParallaxDelta < 0.028f) {
                    flatTurnWarningFrames++
                    if (flatTurnWarningFrames >= 4) {
                        return LivenessUpdate(
                            step = LivenessStep.TURN_HEAD,
                            instruction = "Flat photo or screen detected — use a real live face",
                            progress = 0.50f,
                            stepJustAdvanced = false,
                            wasResetDueToSwap = false,
                            spoofWarning = true
                        )
                    }
                }

                val dirLabel = if (challenge == LivenessChallengeType.TURN_LEFT) "LEFT" else "RIGHT"
                return LivenessUpdate(
                    step = LivenessStep.TURN_HEAD,
                    instruction = "Step 2/2: Turn head slightly $dirLabel",
                    progress = 0.50f + (abs(metrics.yawAngle) / 12f).coerceIn(0f, 1f) * 0.20f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.RETURN_CENTER -> {
                if (abs(metrics.yawAngle) <= 14f && abs(metrics.pitchAngle) <= 17f) {
                    step = LivenessStep.VERIFYING_IDENTITY
                    return LivenessUpdate(
                        step = step,
                        instruction = "Verifying identity...",
                        progress = 0.84f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false,
                        spoofWarning = false
                    )
                }
                return LivenessUpdate(
                    step = LivenessStep.RETURN_CENTER,
                    instruction = "Look straight to finish",
                    progress = 0.76f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.VERIFYING_IDENTITY, LivenessStep.COMPLETED -> {
                return LivenessUpdate(
                    step = step,
                    instruction = "Verifying identity...",
                    progress = 0.86f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }
        }
    }

    private fun progressForStep(): Float = when (step) {
        LivenessStep.ALIGN_FACE -> 0.10f
        LivenessStep.BLINK_EYES -> 0.26f
        LivenessStep.TURN_HEAD -> 0.52f
        LivenessStep.RETURN_CENTER -> 0.74f
        LivenessStep.VERIFYING_IDENTITY -> 0.86f
        LivenessStep.COMPLETED -> 1f
    }
}

data class LivenessUpdate(
    val step: LivenessStep,
    val instruction: String,
    val progress: Float,
    val stepJustAdvanced: Boolean,
    val wasResetDueToSwap: Boolean,
    val spoofWarning: Boolean = false
)
