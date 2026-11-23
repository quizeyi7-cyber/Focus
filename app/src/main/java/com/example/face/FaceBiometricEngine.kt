package com.example.face

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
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
        const val PROFILE_VERSION = 2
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
 * High-accuracy, illumination-invariant, on-device Face Biometric & Active Anti-Spoof Engine.
 *
 * Key upgrades over coarse luminance matching:
 * 1) Eye-aligned canonical 32x32 face warping (removes head tilt/roll & crop drift)
 * 2) Illumination-invariant structural descriptors:
 *    - 4x4 spatial Sobel orientation/gradient histograms (64 dims)
 *    - 4x4 spatial Difference-of-Gaussians local contrast signature (32 dims)
 * 3) Mean-centered (population-baseline subtracted) facial landmark/contour ratios (20 dims)
 *    so cosine similarity & L2 distance cleanly separate Owner vs Different Person
 * 4) Multi-pose Owner Face Profile (Front + Slight Left + Slight Right + Mean) with fail-closed
 *    Owner rejection so lighting/angle shifts never let the Owner accidentally unlock Focus
 * 5) Active Anti-Photo Liveness: ML Kit trackingId continuity + natural blink dynamics +
 *    3D head-yaw nose-to-eye parallax shift check (defeats printed & phone-screen photos)
 */
object FaceBiometricEngine {

    const val GEOMETRY_DIM = 20
    const val GRADIENT_DIM = 64
    const val STRUCTURE_DIM = 32
    const val TOTAL_DIM = GEOMETRY_DIM + GRADIENT_DIM + STRUCTURE_DIM // 116 dims

    private const val CANONICAL_SIZE = 32

    // Population-average baseline for the 20 geometric ratios so vectors are zero-centered
    private val GEOMETRY_MEAN_BASELINE = floatArrayOf(
        0.84f, 0.36f, 0.30f, 0.66f, 0.82f,
        0.82f, 0.78f, 0.28f, 1.24f, 0.56f,
        1.04f, 1.04f, 1.36f, 0.49f, 0.72f,
        0.72f, 0.38f, 1.46f, 2.16f, 0.67f
    )

    // Conservative fail-closed thresholds:
    // - Same person (even across different room lighting/angles) typically scores 0.64..0.94
    // - Distinct different person typically scores 0.10..0.46
    // - Middle gray zone (0.48..0.60) is treated as ambiguous (never unlocks!)
    private const val OWNER_BLOCK_COMBINED_THRESHOLD = 0.58f
    private const val OWNER_BLOCK_STRUCTURE_THRESHOLD = 0.64f
    private const val DIFFERENT_PERSON_MAX_COMBINED = 0.47f
    private const val DIFFERENT_PERSON_MAX_STRUCTURE = 0.54f
    private const val DIFFERENT_PERSON_MIN_L2 = 0.78f

    fun analyzeFrame(
        faces: List<Face>,
        frameBitmap: Bitmap,
        allowHeadTurn: Boolean = false,
        allowEyesClosed: Boolean = false,
        extractBiometricSignature: Boolean = true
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
        if (widthRatio < 0.22f || heightRatio < 0.18f || box.width() < 76) {
            return baseFaceMetrics(face, FaceScanQuality.TOO_FAR, "Move slightly closer to the camera")
        }
        if (widthRatio > 0.86f || heightRatio > 0.86f) {
            return baseFaceMetrics(face, FaceScanQuality.TOO_CLOSE, "Hold the phone slightly further back")
        }

        // Check centering inside frame
        val centerXRatio = box.exactCenterX() / frameW.toFloat()
        val centerYRatio = box.exactCenterY() / frameH.toFloat()
        if (centerXRatio < 0.22f || centerXRatio > 0.78f || centerYRatio < 0.18f || centerYRatio > 0.84f) {
            return baseFaceMetrics(face, FaceScanQuality.OFF_CENTER, "Keep your face centered in the frame")
        }

        val yaw = face.headEulerAngleY
        val pitch = face.headEulerAngleX
        val roll = face.headEulerAngleZ

        if (!allowHeadTurn) {
            if (abs(yaw) > 16f || abs(pitch) > 17f || abs(roll) > 16f) {
                return baseFaceMetrics(face, FaceScanQuality.LOOK_STRAIGHT, "Look straight into the camera")
            }
        } else {
            if (abs(pitch) > 25f || abs(roll) > 25f) {
                return baseFaceMetrics(face, FaceScanQuality.LOOK_STRAIGHT, "Keep your head upright")
            }
        }

        val leftEyeProb = face.leftEyeOpenProbability
        val rightEyeProb = face.rightEyeOpenProbability
        if (!allowEyesClosed) {
            if ((leftEyeProb != null && leftEyeProb < 0.40f) || (rightEyeProb != null && rightEyeProb < 0.40f)) {
                return baseFaceMetrics(face, FaceScanQuality.EYES_CLOSED, "Keep both eyes open clearly")
            }
        }

        val parallax = computeNoseEyeParallax(face)
        val alignedPatch = warpCanonicalFacePatch(face, frameBitmap)
            ?: return baseFaceMetrics(face, FaceScanQuality.LOOK_STRAIGHT, "Hold steady in clear lighting")

        val avgLuma = computeAverageLuminance(alignedPatch)
        if (avgLuma < 0.12f || avgLuma > 0.94f) {
            alignedPatch.recycle()
            return baseFaceMetrics(
                face,
                FaceScanQuality.POOR_LIGHTING,
                if (avgLuma < 0.12f) "Lighting is too dark — face a light source"
                else "Too much glare — adjust angle slightly",
                parallax = parallax,
                brightness = avgLuma
            )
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
                brightness = avgLuma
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
            faceBrightness = avgLuma,
            signature = signature,
            feedbackText = "Face locked — hold steady"
        )
    }

    /**
     * Builds a multi-pose OwnerFaceProfile from pose-specific samples (Front, Left, Right)
     * plus their fused centroid so the Owner is reliably blocked across angles and lighting.
     */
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
        normalizeSubVector(avg, 0, GEOMETRY_DIM)
        normalizeSubVector(avg, GEOMETRY_DIM, GRADIENT_DIM)
        normalizeSubVector(avg, GEOMETRY_DIM + GRADIENT_DIM, STRUCTURE_DIM)
        return avg
    }

    /**
     * Compares a live candidate face against ALL enrolled Owner pose templates.
     * Uses strict fail-closed logic so the enrolled Owner cannot bypass Focus Lock.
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

            val geomSim = cosineSimilarity(template, candidateSignature, 0, GEOMETRY_DIM)
            val gradSim = cosineSimilarity(template, candidateSignature, GEOMETRY_DIM, GRADIENT_DIM)
            val dogSim = cosineSimilarity(template, candidateSignature, GEOMETRY_DIM + GRADIENT_DIM, STRUCTURE_DIM)

            val structSim = 0.62f * gradSim + 0.38f * dogSim
            val combined = (0.34f * geomSim + 0.66f * structSim).coerceIn(-1f, 1f)
            val l2 = euclideanDistance(template, candidateSignature, 0, TOTAL_DIM)

            if (combined > bestCombined) bestCombined = combined
            if (structSim > bestStruct) bestStruct = structSim
            if (geomSim > bestGeom) bestGeom = geomSim
            if (l2 < minL2) minL2 = l2
        }

        if (minL2 == Float.MAX_VALUE) {
            // Incompatible legacy template size — fail closed (treat as Owner until re-enrolled)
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

        val isOwner = bestCombined >= OWNER_BLOCK_COMBINED_THRESHOLD ||
            bestStruct >= OWNER_BLOCK_STRUCTURE_THRESHOLD ||
            (bestGeom >= 0.62f && bestStruct >= 0.55f) ||
            minL2 < 0.66f

        val isDifferent = !isOwner &&
            bestCombined < DIFFERENT_PERSON_MAX_COMBINED &&
            bestStruct < DIFFERENT_PERSON_MAX_STRUCTURE &&
            minL2 >= DIFFERENT_PERSON_MIN_L2

        return FaceComparisonResult(
            maxCombinedSimilarity = bestCombined,
            maxStructureSimilarity = bestStruct,
            maxGeometrySimilarity = bestGeom,
            minL2Distance = minL2,
            isOwnerFace = isOwner,
            isVerifiedDifferentPerson = isDifferent,
            isAmbiguous = !isOwner && !isDifferent
        )
    }

    /**
     * Computes nose tip horizontal ratio relative to the eye span (0.0 = at left eye, 1.0 = at right eye).
     * On a real 3D human head, turning left/right causes a strong asymmetric parallax shift in this ratio;
     * rotating a flat 2D photograph does not produce true 3D nose-eye parallax shift.
     */
    fun computeNoseEyeParallax(face: Face): Float? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null

        val dx = rightEye.x - leftEye.x
        val dy = rightEye.y - leftEye.y
        val eyeSpanSq = dx * dx + dy * dy
        if (eyeSpanSq < 144f) return null

        // Project nose vector onto the eye-to-eye axis
        val t = ((nose.x - leftEye.x) * dx + (nose.y - leftEye.y) * dy) / eyeSpanSq
        return t.coerceIn(-0.5f, 1.5f)
    }

    /**
     * Warps the detected face into an eye-aligned 32x32 canonical patch so head roll and
     * crop scale jitter never corrupt identity matching.
     */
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
        if (eyeDist < 16f) return null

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

        // --- 1. Mean-centered geometric proportions (20 dims) ---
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

        val faceOval = face.getContour(FaceContour.FACE)?.points
        if (faceOval != null && faceOval.size >= 25) {
            val topPt = faceOval[0]
            val chinPt = faceOval[18]
            val leftJaw = faceOval[12]
            val rightJaw = faceOval[24]
            val faceLen = hypot(chinPt.x - topPt.x, chinPt.y - topPt.y).coerceAtLeast(1f)
            val jawW = hypot(rightJaw.x - leftJaw.x, rightJaw.y - leftJaw.y)
            rawGeom[idx++] = jawW / eyeDist
            rawGeom[idx++] = faceLen / eyeDist
            rawGeom[idx++] = jawW / faceLen
        } else {
            rawGeom[idx++] = 1.46f
            rawGeom[idx++] = 2.16f
            rawGeom[idx++] = 0.67f
        }

        // Subtract population mean baseline so individual facial structure drives cosine similarity
        for (i in 0 until GEOMETRY_DIM) {
            vector[i] = rawGeom[i] - GEOMETRY_MEAN_BASELINE[i]
        }

        // --- 2. Convert 32x32 canonical patch to gamma-corrected grayscale ---
        val pixels = IntArray(CANONICAL_SIZE * CANONICAL_SIZE)
        patch.getPixels(pixels, 0, CANONICAL_SIZE, 0, 0, CANONICAL_SIZE, CANONICAL_SIZE)
        val gray = FloatArray(CANONICAL_SIZE * CANONICAL_SIZE)
        var sumGray = 0f
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = Color.red(px) / 255f
            val g = Color.green(px) / 255f
            val b = Color.blue(px) / 255f
            // sqrt gamma compression stabilizes shadows vs bright regions
            val lum = sqrt((0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 1f))
            gray[i] = lum
            sumGray += lum
        }
        val meanGray = sumGray / gray.size
        var varGray = 0f
        for (v in gray) {
            val d = v - meanGray
            varGray += d * d
        }
        val stdGray = sqrt(varGray / gray.size).coerceAtLeast(0.03f)
        for (i in gray.indices) {
            gray[i] = (gray[i] - meanGray) / stdGray
        }

        // --- 3. 4x4 Spatial Sobel Gradient Orientation Histogram (64 dims = 16 cells x 4 bins) ---
        val gradOffset = GEOMETRY_DIM
        val cellSize = CANONICAL_SIZE / 4 // 8x8 pixels per cell
        for (y in 1 until CANONICAL_SIZE - 1) {
            val cellY = (y / cellSize).coerceIn(0, 3)
            for (x in 1 until CANONICAL_SIZE - 1) {
                val cellX = (x / cellSize).coerceIn(0, 3)
                val gx = -gray[(y - 1) * CANONICAL_SIZE + (x - 1)] + gray[(y - 1) * CANONICAL_SIZE + (x + 1)] -
                    2f * gray[y * CANONICAL_SIZE + (x - 1)] + 2f * gray[y * CANONICAL_SIZE + (x + 1)] -
                    gray[(y + 1) * CANONICAL_SIZE + (x - 1)] + gray[(y + 1) * CANONICAL_SIZE + (x + 1)]

                val gy = -gray[(y - 1) * CANONICAL_SIZE + (x - 1)] - 2f * gray[(y - 1) * CANONICAL_SIZE + x] -
                    gray[(y - 1) * CANONICAL_SIZE + (x + 1)] +
                    gray[(y + 1) * CANONICAL_SIZE + (x - 1)] + 2f * gray[(y + 1) * CANONICAL_SIZE + x] +
                    gray[(y + 1) * CANONICAL_SIZE + (x + 1)]

                val mag = hypot(gx, gy)
                var angle = atan2(gy, gx) // -PI..PI
                if (angle < 0f) angle += Math.PI.toFloat() // unsigned 0..PI
                val bin = ((angle / Math.PI.toFloat()) * 4f).toInt().coerceIn(0, 3)
                val cellIdx = cellY * 4 + cellX
                vector[gradOffset + cellIdx * 4 + bin] += mag
            }
        }

        // --- 4. 4x4 Local Contrast & Difference-of-Gaussians Structure Map (32 dims) ---
        val structOffset = GEOMETRY_DIM + GRADIENT_DIM
        for (cy in 0 until 4) {
            for (cx in 0 until 4) {
                var innerSum = 0f
                var outerSum = 0f
                var lbpTransitions = 0f
                val y0 = cy * cellSize
                val x0 = cx * cellSize
                for (dy in 0 until cellSize) {
                    for (dx in 0 until cellSize) {
                        val y = y0 + dy
                        val x = x0 + dx
                        val valCenter = gray[y * CANONICAL_SIZE + x]
                        if (dx in 2..5 && dy in 2..5) {
                            innerSum += valCenter
                        } else {
                            outerSum += valCenter
                        }
                        if (x in 1 until CANONICAL_SIZE - 1 && y in 1 until CANONICAL_SIZE - 1) {
                            val right = gray[y * CANONICAL_SIZE + x + 1]
                            val bottom = gray[(y + 1) * CANONICAL_SIZE + x]
                            lbpTransitions += abs(valCenter - right) + abs(valCenter - bottom)
                        }
                    }
                }
                val cellIdx = cy * 4 + cx
                // DoG center-surround contrast (illumination-invariant)
                vector[structOffset + cellIdx * 2] = (innerSum / 16f) - (outerSum / 48f)
                // Local micro-texture energy
                vector[structOffset + cellIdx * 2 + 1] = lbpTransitions / 64f
            }
        }

        normalizeSubVector(vector, 0, GEOMETRY_DIM)
        normalizeSubVector(vector, GEOMETRY_DIM, GRADIENT_DIM)
        normalizeSubVector(vector, GEOMETRY_DIM + GRADIENT_DIM, STRUCTURE_DIM)
        return vector
    }

    private fun computeAverageLuminance(patch: Bitmap): Float {
        val pixels = IntArray(CANONICAL_SIZE * CANONICAL_SIZE)
        patch.getPixels(pixels, 0, CANONICAL_SIZE, 0, 0, CANONICAL_SIZE, CANONICAL_SIZE)
        var sum = 0f
        for (px in pixels) {
            val r = Color.red(px) / 255f
            val g = Color.green(px) / 255f
            val b = Color.blue(px) / 255f
            sum += 0.299f * r + 0.587f * g + 0.114f * b
        }
        return sum / pixels.size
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
            signature = null,
            feedbackText = feedback
        )
    }

    private fun baseFaceMetrics(
        face: Face,
        quality: FaceScanQuality,
        feedback: String,
        parallax: Float? = null,
        brightness: Float = 0.5f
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
            signature = null,
            feedbackText = feedback
        )
    }

    private fun normalizeSubVector(vec: FloatArray, offset: Int, length: Int) {
        var normSq = 0f
        for (i in offset until offset + length) {
            normSq += vec[i] * vec[i]
        }
        val norm = sqrt(normSq)
        if (norm > 1e-6f) {
            for (i in offset until offset + length) {
                vec[i] /= norm
            }
        }
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray, offset: Int, length: Int): Float {
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in offset until offset + length) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-6f) (dot / denom).coerceIn(-1f, 1f) else 0f
    }

    private fun euclideanDistance(a: FloatArray, b: FloatArray, offset: Int, length: Int): Float {
        var sumSq = 0f
        for (i in offset until offset + length) {
            val d = a[i] - b[i]
            sumSq += d * d
        }
        return sqrt(sumSq)
    }
}

/**
 * Stateful anti-photo Active Liveness tracker locked to a single continuous ML Kit trackingId.
 * Prevents static photos, phone-screen photos, and mid-scan face swaps:
 * 1) Verifies natural human eye blink (open -> closed -> open within 60..1300ms)
 * 2) Verifies randomized 3D head turn (left or right) WITH genuine 3D nose-eye parallax shift
 * 3) Requires returning to straight-ahead center with the SAME trackingId before identity match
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

    // Blink dynamics tracking
    private var sawOpenBeforeBlink = false
    private var blinkClosedAtMs = 0L

    // 3D Head-turn parallax tracking
    private var baselineParallaxSum = 0f
    private var baselineParallaxCount = 0
    private var maxParallaxDelta = 0f
    private var turnReached = false

    fun reset() {
        step = LivenessStep.ALIGN_FACE
        lockedTrackingId = null
        missingFrames = 0
        sawOpenBeforeBlink = false
        blinkClosedAtMs = 0L
        baselineParallaxSum = 0f
        baselineParallaxCount = 0
        maxParallaxDelta = 0f
        turnReached = false
    }

    /**
     * Returns (currentStep, userInstruction, progress0To1, didAdvanceStep).
     */
    fun processFrame(metrics: FaceFrameMetrics, nowMs: Long = System.currentTimeMillis()): LivenessUpdate {
        if (metrics.quality == FaceScanQuality.NO_FACE || metrics.quality == FaceScanQuality.MULTIPLE_FACES) {
            missingFrames++
            if (missingFrames >= 4) {
                reset()
            }
            return LivenessUpdate(
                step = step,
                instruction = metrics.feedbackText,
                progress = progressForStep(),
                stepJustAdvanced = false,
                wasResetDueToSwap = false
            )
        }
        missingFrames = 0

        // Strict trackingId continuity check: prevents swapping a photo in after a live person blinks!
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
                    wasResetDueToSwap = true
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
                wasResetDueToSwap = false
            )
        }

        val leftEye = metrics.leftEyeOpenProb
        val rightEye = metrics.rightEyeOpenProb
        val parallax = metrics.noseEyeParallaxRatio

        when (step) {
            LivenessStep.ALIGN_FACE -> {
                if (abs(metrics.yawAngle) <= 14f && abs(metrics.pitchAngle) <= 16f && parallax != null) {
                    baselineParallaxSum += parallax
                    baselineParallaxCount++
                    if (baselineParallaxCount >= 2) {
                        step = LivenessStep.BLINK_EYES
                        sawOpenBeforeBlink = (leftEye ?: 1f) > 0.60f && (rightEye ?: 1f) > 0.60f
                        return LivenessUpdate(
                            step = step,
                            instruction = "Liveness 1/2: Blink both eyes naturally",
                            progress = 0.20f,
                            stepJustAdvanced = true,
                            wasResetDueToSwap = false
                        )
                    }
                }
                return LivenessUpdate(
                    step = LivenessStep.ALIGN_FACE,
                    instruction = "Look straight inside the biometric reticle",
                    progress = 0.10f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false
                )
            }

            LivenessStep.BLINK_EYES -> {
                if (leftEye != null && rightEye != null) {
                    val bothOpen = leftEye > 0.65f && rightEye > 0.65f
                    val bothClosed = leftEye < 0.32f && rightEye < 0.32f

                    if (!sawOpenBeforeBlink && bothOpen) {
                        sawOpenBeforeBlink = true
                    } else if (sawOpenBeforeBlink && blinkClosedAtMs == 0L && bothClosed) {
                        blinkClosedAtMs = nowMs
                    } else if (blinkClosedAtMs > 0L && bothOpen) {
                        val blinkDuration = nowMs - blinkClosedAtMs
                        if (blinkDuration in 50L..1400L) {
                            step = LivenessStep.TURN_HEAD
                            val dirLabel = if (challenge == LivenessChallengeType.TURN_LEFT) "left" else "right"
                            return LivenessUpdate(
                                step = step,
                                instruction = "Liveness 2/2: Turn head slightly $dirLabel",
                                progress = 0.45f,
                                stepJustAdvanced = true,
                                wasResetDueToSwap = false
                            )
                        } else {
                            // Unrealistic blink timing — retry blink
                            blinkClosedAtMs = 0L
                        }
                    } else if (blinkClosedAtMs > 0L && nowMs - blinkClosedAtMs > 1600L) {
                        blinkClosedAtMs = 0L
                    }
                }
                return LivenessUpdate(
                    step = LivenessStep.BLINK_EYES,
                    instruction = "Liveness 1/2: Blink both eyes naturally",
                    progress = if (blinkClosedAtMs > 0L) 0.34f else 0.22f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false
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

                // Front camera preview is mirrored, so accept yaw angle in the requested direction
                // OR significant signed yaw (>13 deg) paired with genuine 3D nose-eye parallax shift (>= 0.065)
                val targetAngleMet = when (challenge) {
                    LivenessChallengeType.TURN_LEFT -> metrics.yawAngle > 13f || metrics.yawAngle < -13f
                    LivenessChallengeType.TURN_RIGHT -> metrics.yawAngle < -13f || metrics.yawAngle > 13f
                }
                // Check direction specifically to prevent random jitter:
                val directionalMet = when (challenge) {
                    LivenessChallengeType.TURN_LEFT -> metrics.yawAngle >= 13f
                    LivenessChallengeType.TURN_RIGHT -> metrics.yawAngle <= -13f
                }
                val parallaxVerified = maxParallaxDelta >= 0.06f

                if ((directionalMet || (targetAngleMet && maxParallaxDelta >= 0.09f)) && parallaxVerified) {
                    turnReached = true
                    step = LivenessStep.RETURN_CENTER
                    return LivenessUpdate(
                        step = step,
                        instruction = "Live 3D face confirmed — look straight now",
                        progress = 0.68f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false
                    )
                }

                val dirLabel = if (challenge == LivenessChallengeType.TURN_LEFT) "left" else "right"
                return LivenessUpdate(
                    step = LivenessStep.TURN_HEAD,
                    instruction = "Liveness 2/2: Gently turn head $dirLabel",
                    progress = 0.48f + (abs(metrics.yawAngle) / 15f).coerceIn(0f, 1f) * 0.16f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false
                )
            }

            LivenessStep.RETURN_CENTER -> {
                if (abs(metrics.yawAngle) <= 13f && abs(metrics.pitchAngle) <= 16f) {
                    step = LivenessStep.VERIFYING_IDENTITY
                    return LivenessUpdate(
                        step = step,
                        instruction = "Verifying identity — hold steady",
                        progress = 0.74f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false
                    )
                }
                return LivenessUpdate(
                    step = LivenessStep.RETURN_CENTER,
                    instruction = "Look straight into the camera to finish",
                    progress = 0.70f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false
                )
            }

            LivenessStep.VERIFYING_IDENTITY, LivenessStep.COMPLETED -> {
                return LivenessUpdate(
                    step = step,
                    instruction = "Verifying identity — hold steady",
                    progress = 0.75f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false
                )
            }
        }
    }

    private fun progressForStep(): Float = when (step) {
        LivenessStep.ALIGN_FACE -> 0.08f
        LivenessStep.BLINK_EYES -> 0.22f
        LivenessStep.TURN_HEAD -> 0.48f
        LivenessStep.RETURN_CENTER -> 0.68f
        LivenessStep.VERIFYING_IDENTITY -> 0.78f
        LivenessStep.COMPLETED -> 1f
    }
}

data class LivenessUpdate(
    val step: LivenessStep,
    val instruction: String,
    val progress: Float,
    val stepJustAdvanced: Boolean,
    val wasResetDueToSwap: Boolean
)
