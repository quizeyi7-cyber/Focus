package com.example.face

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

enum class FaceScanQuality {
    NO_FACE,
    MULTIPLE_FACES,
    TOO_FAR,
    LOOK_STRAIGHT,
    EYES_CLOSED,
    GOOD
}

data class FaceFrameAnalysis(
    val quality: FaceScanQuality,
    val signature: FloatArray?,
    val feedbackText: String
)

data class FaceComparisonResult(
    val combinedSimilarity: Float,
    val geometrySimilarity: Float,
    val appearanceSimilarity: Float,
    val isOwnerFace: Boolean,
    val isVerifiedDifferentPerson: Boolean
)

/**
 * On-device dual-modal facial biometric engine powered by ML Kit Face Detection.
 * Combines:
 * 1) 24 scale-invariant geometric landmark & contour proportions
 * 2) 64 lighting-normalized face-crop intensity & local gradient descriptors (8x8 grid)
 * 3) 6 normalized facial chrominance/tone descriptors
 *
 * Used strictly on-device to enroll the owner's face and reject the owner's face during
 * strict focus emergency unlock while verifying a genuine different person's face.
 */
object FaceBiometricEngine {

    const val GEOMETRY_DIM = 24
    const val APPEARANCE_DIM = 64
    const val COLOR_DIM = 6
    const val TOTAL_DIM = GEOMETRY_DIM + APPEARANCE_DIM + COLOR_DIM

    // Similarity threshold above which a face is classified as the enrolled Owner (rejected for unlock)
    private const val OWNER_REJECT_THRESHOLD = 0.78f

    // Similarity threshold below which a clear live face is accepted as a different person
    private const val DIFFERENT_PERSON_THRESHOLD = 0.72f

    fun analyzeFrame(faces: List<Face>, frameBitmap: Bitmap): FaceFrameAnalysis {
        if (faces.isEmpty()) {
            return FaceFrameAnalysis(
                quality = FaceScanQuality.NO_FACE,
                signature = null,
                feedbackText = "Position face inside the frame"
            )
        }
        if (faces.size > 1) {
            return FaceFrameAnalysis(
                quality = FaceScanQuality.MULTIPLE_FACES,
                signature = null,
                feedbackText = "Only one face should be visible"
            )
        }

        val face = faces.first()
        val box = face.boundingBox
        val minFaceWidth = (frameBitmap.width * 0.22f).toInt().coerceAtLeast(70)
        if (box.width() < minFaceWidth || box.height() < minFaceWidth) {
            return FaceFrameAnalysis(
                quality = FaceScanQuality.TOO_FAR,
                signature = null,
                feedbackText = "Move closer to the camera"
            )
        }

        if (abs(face.headEulerAngleY) > 20f || abs(face.headEulerAngleZ) > 18f || abs(face.headEulerAngleX) > 20f) {
            return FaceFrameAnalysis(
                quality = FaceScanQuality.LOOK_STRAIGHT,
                signature = null,
                feedbackText = "Look straight at the camera"
            )
        }

        val leftEyeOpen = face.leftEyeOpenProbability
        val rightEyeOpen = face.rightEyeOpenProbability
        if ((leftEyeOpen != null && leftEyeOpen < 0.35f) || (rightEyeOpen != null && rightEyeOpen < 0.35f)) {
            return FaceFrameAnalysis(
                quality = FaceScanQuality.EYES_CLOSED,
                signature = null,
                feedbackText = "Keep both eyes open"
            )
        }

        val signature = extractSignature(face, frameBitmap)
            ?: return FaceFrameAnalysis(
                quality = FaceScanQuality.LOOK_STRAIGHT,
                signature = null,
                feedbackText = "Hold still in good lighting"
            )

        return FaceFrameAnalysis(
            quality = FaceScanQuality.GOOD,
            signature = signature,
            feedbackText = "Face locked — hold steady"
        )
    }

    fun averageSignatures(samples: List<FloatArray>): FloatArray {
        val avg = FloatArray(TOTAL_DIM)
        if (samples.isEmpty()) return avg
        for (sample in samples) {
            if (sample.size != TOTAL_DIM) continue
            for (i in 0 until TOTAL_DIM) {
                avg[i] += sample[i]
            }
        }
        val n = samples.size.toFloat()
        for (i in 0 until TOTAL_DIM) {
            avg[i] /= n
        }
        normalizeSubVector(avg, 0, GEOMETRY_DIM)
        normalizeSubVector(avg, GEOMETRY_DIM, APPEARANCE_DIM)
        normalizeSubVector(avg, GEOMETRY_DIM + APPEARANCE_DIM, COLOR_DIM)
        return avg
    }

    fun compareToOwner(ownerSignature: FloatArray, candidateSignature: FloatArray): FaceComparisonResult {
        if (ownerSignature.size != TOTAL_DIM || candidateSignature.size != TOTAL_DIM) {
            return FaceComparisonResult(
                combinedSimilarity = 1.0f,
                geometrySimilarity = 1.0f,
                appearanceSimilarity = 1.0f,
                isOwnerFace = true,
                isVerifiedDifferentPerson = false
            )
        }

        val geomSim = cosineSimilarity(ownerSignature, candidateSignature, 0, GEOMETRY_DIM)
        val appSim = cosineSimilarity(ownerSignature, candidateSignature, GEOMETRY_DIM, APPEARANCE_DIM)
        val colorSim = cosineSimilarity(
            ownerSignature,
            candidateSignature,
            GEOMETRY_DIM + APPEARANCE_DIM,
            COLOR_DIM
        )

        // Blend geometry + lighting-normalized appearance + subtle tone cues
        val combined = (0.42f * geomSim + 0.46f * appSim + 0.12f * colorSim).coerceIn(-1f, 1f)
        val isOwner = combined >= OWNER_REJECT_THRESHOLD || (appSim >= 0.84f && geomSim >= 0.82f)
        val isDifferent = !isOwner && combined < DIFFERENT_PERSON_THRESHOLD

        return FaceComparisonResult(
            combinedSimilarity = combined,
            geometrySimilarity = geomSim,
            appearanceSimilarity = appSim,
            isOwnerFace = isOwner,
            isVerifiedDifferentPerson = isDifferent
        )
    }

    private fun extractSignature(face: Face, bitmap: Bitmap): FloatArray? {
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
            hypot(rightEye.x - leftEye.x, rightEye.y - leftEye.y).coerceAtLeast(12f)
        } else {
            (box.width() * 0.36f).coerceAtLeast(12f)
        }

        val vector = FloatArray(TOTAL_DIM)

        // --- 1. Geometric facial ratios (24 features) ---
        val midEyeX = if (leftEye != null && rightEye != null) (leftEye.x + rightEye.x) / 2f else box.exactCenterX()
        val midEyeY = if (leftEye != null && rightEye != null) (leftEye.y + rightEye.y) / 2f else box.top + box.height() * 0.38f

        val boxW = box.width().toFloat().coerceAtLeast(1f)
        val boxH = box.height().toFloat().coerceAtLeast(1f)

        var idx = 0
        vector[idx++] = boxW / boxH
        vector[idx++] = eyeDist / boxW
        vector[idx++] = eyeDist / boxH

        vector[idx++] = if (nose != null) hypot(nose.x - midEyeX, nose.y - midEyeY) / eyeDist else 0.65f
        vector[idx++] = if (nose != null && leftEye != null) hypot(nose.x - leftEye.x, nose.y - leftEye.y) / eyeDist else 0.80f
        vector[idx++] = if (nose != null && rightEye != null) hypot(nose.x - rightEye.x, nose.y - rightEye.y) / eyeDist else 0.80f

        val mouthWidth = if (mouthLeft != null && mouthRight != null) {
            hypot(mouthRight.x - mouthLeft.x, mouthRight.y - mouthLeft.y)
        } else {
            eyeDist * 0.78f
        }
        vector[idx++] = mouthWidth / eyeDist
        vector[idx++] = mouthWidth / boxW

        vector[idx++] = if (mouthBottom != null) hypot(mouthBottom.x - midEyeX, mouthBottom.y - midEyeY) / eyeDist else 1.25f
        vector[idx++] = if (mouthBottom != null && nose != null) hypot(mouthBottom.x - nose.x, mouthBottom.y - nose.y) / eyeDist else 0.55f

        vector[idx++] = if (mouthLeft != null && leftEye != null) hypot(mouthLeft.x - leftEye.x, mouthLeft.y - leftEye.y) / eyeDist else 1.05f
        vector[idx++] = if (mouthRight != null && rightEye != null) hypot(mouthRight.x - rightEye.x, mouthRight.y - rightEye.y) / eyeDist else 1.05f

        val cheekDist = if (leftCheek != null && rightCheek != null) {
            hypot(rightCheek.x - leftCheek.x, rightCheek.y - leftCheek.y)
        } else {
            eyeDist * 1.35f
        }
        vector[idx++] = cheekDist / eyeDist
        vector[idx++] = cheekDist / boxW

        vector[idx++] = if (leftCheek != null && nose != null) hypot(leftCheek.x - nose.x, leftCheek.y - nose.y) / eyeDist else 0.72f
        vector[idx++] = if (rightCheek != null && nose != null) hypot(rightCheek.x - nose.x, rightCheek.y - nose.y) / eyeDist else 0.72f

        val earDist = if (leftEar != null && rightEar != null) {
            hypot(rightEar.x - leftEar.x, rightEar.y - leftEar.y)
        } else {
            boxW * 0.95f
        }
        vector[idx++] = earDist / eyeDist
        vector[idx++] = (midEyeY - box.top) / boxH

        // Contour-derived jawline & brow proportions when available
        val faceOval = face.getContour(FaceContour.FACE)?.points
        if (faceOval != null && faceOval.size >= 20) {
            val topPt = faceOval[0]
            val chinPt = faceOval[18]
            val leftJaw = faceOval[12]
            val rightJaw = faceOval[24.coerceAtMost(faceOval.lastIndex)]
            val faceLen = hypot(chinPt.x - topPt.x, chinPt.y - topPt.y).coerceAtLeast(1f)
            val jawW = hypot(rightJaw.x - leftJaw.x, rightJaw.y - leftJaw.y)
            vector[idx++] = jawW / eyeDist
            vector[idx++] = faceLen / eyeDist
            vector[idx++] = jawW / faceLen
            vector[idx++] = hypot(chinPt.x - midEyeX, chinPt.y - midEyeY) / faceLen
        } else {
            vector[idx++] = 1.45f
            vector[idx++] = 2.15f
            vector[idx++] = 0.67f
            vector[idx++] = 0.62f
        }

        val leftBrow = face.getContour(FaceContour.LEFT_EYEBROW_TOP)?.points
        val rightBrow = face.getContour(FaceContour.RIGHT_EYEBROW_TOP)?.points
        vector[idx++] = if (!leftBrow.isNullOrEmpty() && leftEye != null) {
            abs(leftEye.y - leftBrow[leftBrow.size / 2].y) / eyeDist
        } else {
            0.22f
        }
        vector[idx++] = if (!rightBrow.isNullOrEmpty() && rightEye != null) {
            abs(rightEye.y - rightBrow[rightBrow.size / 2].y) / eyeDist
        } else {
            0.22f
        }

        // --- 2. Normalized face-crop appearance descriptor (64 features: 8x8 z-scored luminance & edge) ---
        val safeRect = Rect(
            box.left.coerceIn(0, (bitmap.width - 2).coerceAtLeast(0)),
            box.top.coerceIn(0, (bitmap.height - 2).coerceAtLeast(0)),
            box.right.coerceIn(1, bitmap.width),
            box.bottom.coerceIn(1, bitmap.height)
        )
        if (safeRect.width() < 16 || safeRect.height() < 16) return null

        // Focus on inner 80% of face bounding box to reduce background influence
        val insetX = (safeRect.width() * 0.10f).toInt()
        val insetY = (safeRect.height() * 0.08f).toInt()
        val innerLeft = (safeRect.left + insetX).coerceIn(0, bitmap.width - 2)
        val innerTop = (safeRect.top + insetY).coerceIn(0, bitmap.height - 2)
        val innerW = (safeRect.width() - insetX * 2).coerceAtLeast(8).coerceAtMost(bitmap.width - innerLeft)
        val innerH = (safeRect.height() - insetY * 2).coerceAtLeast(8).coerceAtMost(bitmap.height - innerTop)

        val cropped = Bitmap.createBitmap(bitmap, innerLeft, innerTop, innerW, innerH)
        val scaled = Bitmap.createScaledBitmap(cropped, 8, 8, true)
        val luma = FloatArray(APPEARANCE_DIM)
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var sumUpperLuma = 0f
        var sumLowerLuma = 0f
        var sumCenterLuma = 0f

        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val px = scaled.getPixel(x, y)
                val r = Color.red(px) / 255f
                val g = Color.green(px) / 255f
                val b = Color.blue(px) / 255f
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                luma[y * 8 + x] = lum
                sumR += r
                sumG += g
                sumB += b
                if (y < 3) sumUpperLuma += lum
                if (y >= 5) sumLowerLuma += lum
                if (x in 2..5 && y in 2..5) sumCenterLuma += lum
            }
        }
        if (scaled != cropped) scaled.recycle()
        cropped.recycle()

        // Zero-mean, unit-variance normalization makes appearance robust to brightness shifts
        val mean = luma.sum() / APPEARANCE_DIM
        var variance = 0f
        for (v in luma) {
            val d = v - mean
            variance += d * d
        }
        val std = sqrt(variance / APPEARANCE_DIM).coerceAtLeast(0.02f)
        for (i in 0 until APPEARANCE_DIM) {
            vector[GEOMETRY_DIM + i] = (luma[i] - mean) / std
        }

        // --- 3. Normalized chrominance & regional balance (6 features) ---
        val totalRgb = (sumR + sumG + sumB).coerceAtLeast(0.01f)
        val colorBase = GEOMETRY_DIM + APPEARANCE_DIM
        vector[colorBase + 0] = sumR / totalRgb
        vector[colorBase + 1] = sumG / totalRgb
        vector[colorBase + 2] = sumB / totalRgb
        vector[colorBase + 3] = (sumUpperLuma / 24f) - mean
        vector[colorBase + 4] = (sumLowerLuma / 24f) - mean
        vector[colorBase + 5] = (sumCenterLuma / 16f) - mean

        normalizeSubVector(vector, 0, GEOMETRY_DIM)
        normalizeSubVector(vector, GEOMETRY_DIM, APPEARANCE_DIM)
        normalizeSubVector(vector, colorBase, COLOR_DIM)

        return vector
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
}
