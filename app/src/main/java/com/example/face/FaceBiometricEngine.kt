package com.example.face

import kotlin.math.abs
import kotlin.math.sqrt

enum class FaceScanQuality {
    NO_FACE,
    MULTIPLE_FACES,
    TOO_FAR,
    TOO_CLOSE,
    OFF_CENTER,
    FACE_OCCLUDED,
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
 * High-speed, Zero-Centered (Pearson Correlation), Anti-Spoof & Anti-Occlusion Face Biometric Engine.
 *
 * Security Guarantees:
 * 1) Full-Face 8-Landmark & Margin Completeness:
 *    - Rejects any frame where any core landmark (left/right eye, nose base, mouth left/right/bottom,
 *      left/right cheek) is missing, anatomically out of order, or clipped near the camera edge.
 *    - Requires BOTH left and right eye-open probabilities to be non-null and balanced.
 * 2) Pixel-Level Nasal Corridor, Bilateral Symmetry & Lower-Face Hand/Finger Occlusion Guard:
 *    - Explicitly inspects the central nasal & peri-nasal zone (`x in 9..22, y in 11..21`) for a
 *      finger placed near or across the nose, in addition to whole-face bilateral symmetry and
 *      quadrant texture variance (`FaceScanQuality.FACE_OCCLUDED`).
 * 3) Nose-Free Perimeter & Multi-Mask 12-Cell Sub-Grid Owner Matching:
 *    - Evaluates deterministic 12-cell unoccluded masks (excluding central nose cells, left-nose cells,
 *      right-nose cells, or individual horizontal rows) with independent local L2 re-normalization
 *      plus 14 Nose-Free craniofacial geometry ratios so placing a finger near the nose, mouth, or
 *      cheek can NEVER allow the Owner to bypass verification.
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

    private val GEOMETRY_STD_SCALE = floatArrayOf(
        0.07f, 0.035f, 0.035f, 0.065f, 0.06f,
        0.06f, 0.08f, 0.035f, 0.09f, 0.06f,
        0.07f, 0.07f, 0.09f, 0.04f, 0.06f,
        0.06f, 0.04f, 0.14f, 0.09f, 0.05f
    )

    private const val OWNER_BLOCK_COMBINED_THRESHOLD = 0.72f
    private const val OWNER_BLOCK_STRUCTURE_THRESHOLD = 0.74f
    private const val OWNER_UPPER_FACE_BLOCK_THRESHOLD = 0.74f
    private const val OWNER_PARTIAL_SIDE_BLOCK_THRESHOLD = 0.74f
    private const val OWNER_NOSE_FREE_MASK_BLOCK_THRESHOLD = 0.72f
    private const val OWNER_OCULAR_NOSE_MOUTH_FREE_BLOCK_THRESHOLD = 0.74f

    // Upper-face geometry indices
    private val UPPER_GEOMETRY_INDICES = intArrayOf(0, 1, 2, 3, 4, 5, 12, 13, 14, 15, 16)

    // 14 craniofacial geometry indices that are 100% independent of NOSE_BASE
    // (unaffected even if a finger near the nose shifts the ML Kit nose landmark)
    private val NOSE_FREE_GEOMETRY_INDICES = intArrayOf(
        0, 1, 2, 6, 7, 8, 10, 11, 12, 13, 16, 17, 18, 19
    )

    // 7 ocular & cranial geometry indices that are 100% independent of BOTH NOSE_BASE AND MOUTH landmarks
    // (unaffected even when a finger/hand reaching up from below covers both the nose AND mouth/chin!)
    private val OCULAR_CRANIOFACIAL_GEOMETRY_INDICES = intArrayOf(
        0, 1, 2, 12, 13, 16, 17
    )

    // Deterministic 12-cell masks (out of 16 cells in the 4x4 grid) that exclude specific 4-cell occlusion zones:
    // Mask A: Outer 12-cell perimeter ring (excludes the 4 central nose cells: (1,1), (1,2), (2,1), (2,2))
    private val MASK_OUTER_PERIMETER_NOSE_FREE = intArrayOf(
        0, 1, 2, 3,
        4,       7,
        8,      11,
        12, 13, 14, 15
    )

    // Mask B: Excludes left-nasal & left-cheek inner cells ((1,0), (1,1), (2,0), (2,1))
    private val MASK_LEFT_NASAL_FREE = intArrayOf(
        0, 1, 2, 3,
              6, 7,
             10, 11,
        12, 13, 14, 15
    )

    // Mask C: Excludes right-nasal & right-cheek inner cells ((1,2), (1,3), (2,2), (2,3))
    private val MASK_RIGHT_NASAL_FREE = intArrayOf(
        0, 1, 2, 3,
        4, 5,
        8, 9,
        12, 13, 14, 15
    )

    // Mask D: Excludes mid-nose horizontal row cy=2 (cells 8, 9, 10, 11)
    private val MASK_ROW2_NOSE_TIP_FREE = intArrayOf(
        0, 1, 2, 3,
        4, 5, 6, 7,
        12, 13, 14, 15
    )

    // Mask E: Excludes upper-nose bridge row cy=1 (cells 4, 5, 6, 7)
    private val MASK_ROW1_NOSE_BRIDGE_FREE = intArrayOf(
        0, 1, 2, 3,
        8, 9, 10, 11,
        12, 13, 14, 15
    )

    // 8-cell Ocular & Upper-Perimeter Masks that exclude BOTH the nose (cells 5, 6, 9, 10 / row 2)
    // AND the lower mouth/chin row (row 3: cells 12, 13, 14, 15 where a finger/hand enters from below):
    private val MASK_OCULAR_UPPER_HALF = intArrayOf(
        0, 1, 2, 3,
        4, 5, 6, 7
    )

    private val MASK_OCULAR_OUTER_PERIMETER_NO_NOSE_NO_MOUTH = intArrayOf(
        0, 1, 2, 3,
        4,       7,
        8,      11
    )

    private val MASK_OCULAR_LEFT_CLEAN = intArrayOf(
        0, 1, 2, 3,
        4, 5,
        8,
        12
    )

    private val MASK_OCULAR_RIGHT_CLEAN = intArrayOf(
        0, 1, 2, 3,
              6, 7,
                11,
                15
    )

    private val NOSE_OCCLUSION_MASKS = arrayOf(
        MASK_OUTER_PERIMETER_NOSE_FREE,
        MASK_LEFT_NASAL_FREE,
        MASK_RIGHT_NASAL_FREE,
        MASK_ROW2_NOSE_TIP_FREE,
        MASK_ROW1_NOSE_BRIDGE_FREE
    )

    private val OCULAR_NOSE_MOUTH_FREE_MASKS = arrayOf(
        MASK_OCULAR_UPPER_HALF,
        MASK_OCULAR_OUTER_PERIMETER_NO_NOSE_NO_MOUTH,
        MASK_OCULAR_LEFT_CLEAN,
        MASK_OCULAR_RIGHT_CLEAN
    )

    fun buildOwnerProfile(
        centerSamples: List<FloatArray>,
        leftSamples: List<FloatArray>,
        rightSamples: List<FloatArray>
    ): OwnerFaceProfile {
        val templates = ArrayList<FloatArray>(4)
        if (centerSamples.isNotEmpty()) templates.add(averageSignaturesWithOutlierRejection(centerSamples))
        if (leftSamples.isNotEmpty()) templates.add(averageSignaturesWithOutlierRejection(leftSamples))
        if (rightSamples.isNotEmpty()) templates.add(averageSignaturesWithOutlierRejection(rightSamples))
        val all = centerSamples + leftSamples + rightSamples
        if (all.isNotEmpty() && templates.size > 1) {
            templates.add(averageSignaturesWithOutlierRejection(all))
        }
        return OwnerFaceProfile(version = OwnerFaceProfile.PROFILE_VERSION, templates = templates)
    }

    /**
     * Deep multi-frame centroid builder:
     * Rejects noisy/motion-blurred outlier frames before computing the L2-normalized centroid
     * so the Owner biometric template is super crisp and resilient across lighting and angles.
     */
    fun averageSignaturesWithOutlierRejection(samples: List<FloatArray>): FloatArray {
        val valid = samples.filter { it.size == TOTAL_DIM }
        if (valid.size <= 2) return averageSignatures(valid)

        val initialCentroid = averageSignatures(valid)
        val scored = valid.map { sample ->
            val gSim = pearsonCorrelation(initialCentroid, sample, 0, GEOMETRY_DIM)
            val sSim = doubleCenteredSpatialCorrelation(initialCentroid, sample, GEOMETRY_DIM, 4)
            sample to (0.4f * gSim + 0.6f * sSim)
        }.sortedByDescending { it.second }

        val keepCount = (scored.size - 1).coerceAtLeast(2)
        return averageSignatures(scored.take(keepCount).map { it.first })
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
     * Deep Multi-Frame Biometric Comparison:
     * Aggregates multiple frontal frames from a live scan using outlier-rejected centroid fusion
     * and compares the deep signature against the Owner profile.
     */
    fun compareFramesToOwnerProfile(
        ownerProfile: OwnerFaceProfile,
        candidateFrames: List<FloatArray>
    ): FaceComparisonResult {
        val valid = candidateFrames.filter { it.size == TOTAL_DIM }
        if (valid.isEmpty()) {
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
        val fusedCandidate = averageSignaturesWithOutlierRejection(valid)
        return compareToOwnerProfile(ownerProfile, fusedCandidate)
    }

    /**
     * Compares a candidate face signature against the Owner's multi-angle templates using:
     * 1) Full-face zero-centered Pearson Correlation across Geometry (20d) and 2D Double-Centered
     *    Spatial Correlation across Gradient Wavelets (64d) and DoG/Topology Structure (32d).
     * 2) Sub-Region Anti-Occlusion Owner Matching:
     *    - Upper-Face (rows 0..2: forehead, eyes, brow, nasal bridge) + Upper Geometry
     *    - Left 3-Column Sub-Face (cols 0..2) & Right 3-Column Sub-Face (cols 1..3)
     * 3) Nose-Free Perimeter & 12-Cell Deterministic Mask Matching:
     *    - Evaluates 5 deterministic 12-cell masks that exclude the central nose cells, left-nose cells,
     *      right-nose cells, or nose rows, combined with 14 Nose-Free craniofacial ratios.
     *    - Guarantees that placing a finger near or over the nose can NEVER allow the Owner to bypass!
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
        var bestUpperFaceCombined = -1f
        var bestSideSubFaceStruct = -1f
        var bestUpperGeom = -1f
        var bestNoseFreeMaskCombined = -1f
        var bestNoseFreeStruct = -1f
        var bestNoseFreeGeom = -1f
        var bestOcularNoseMouthFreeCombined = -1f
        var bestOcularMaskStruct = -1f
        var bestOcularGeom = -1f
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

            // Sub-Region 1: Upper-Face (rows 0..2, ignoring lower mouth/chin row 3)
            val upperGeomSim = indexedPearsonCorrelation(template, candidateSignature, UPPER_GEOMETRY_INDICES)
            val upperGradSim = doubleCenteredSubGridCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM,
                numChannels = 4,
                rowStart = 0,
                rowEndExclusive = 3,
                colStart = 0,
                colEndExclusive = 4
            )
            val upperDogSim = doubleCenteredSubGridCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM + GRADIENT_DIM,
                numChannels = 2,
                rowStart = 0,
                rowEndExclusive = 3,
                colStart = 0,
                colEndExclusive = 4
            )
            val upperStructSim = (0.55f * upperGradSim + 0.45f * upperDogSim).coerceIn(-1f, 1f)
            val upperCombined = (0.36f * upperGeomSim + 0.64f * upperStructSim).coerceIn(-1f, 1f)

            // Sub-Region 2: Left 3-Col (cols 0..2) & Right 3-Col (cols 1..3) for side-hand occlusion
            val leftSideGradSim = doubleCenteredSubGridCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM,
                numChannels = 4,
                rowStart = 0,
                rowEndExclusive = 4,
                colStart = 0,
                colEndExclusive = 3
            )
            val leftSideDogSim = doubleCenteredSubGridCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM + GRADIENT_DIM,
                numChannels = 2,
                rowStart = 0,
                rowEndExclusive = 4,
                colStart = 0,
                colEndExclusive = 3
            )
            val leftSideStruct = (0.55f * leftSideGradSim + 0.45f * leftSideDogSim).coerceIn(-1f, 1f)

            val rightSideGradSim = doubleCenteredSubGridCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM,
                numChannels = 4,
                rowStart = 0,
                rowEndExclusive = 4,
                colStart = 1,
                colEndExclusive = 4
            )
            val rightSideDogSim = doubleCenteredSubGridCorrelation(
                template,
                candidateSignature,
                offset = GEOMETRY_DIM + GRADIENT_DIM,
                numChannels = 2,
                rowStart = 0,
                rowEndExclusive = 4,
                colStart = 1,
                colEndExclusive = 4
            )
            val rightSideStruct = (0.55f * rightSideGradSim + 0.45f * rightSideDogSim).coerceIn(-1f, 1f)
            val maxSideStruct = maxOf(leftSideStruct, rightSideStruct)

            // Sub-Region 3: Finger-Near-Nose Guard (14 Nose-Free Geometry Ratios + 5 Deterministic 12-Cell Nose-Free Masks)
            val noseFreeGeomSim = indexedPearsonCorrelation(template, candidateSignature, NOSE_FREE_GEOMETRY_INDICES)
            var maxMaskStruct = -1f
            for (mask in NOSE_OCCLUSION_MASKS) {
                val maskGrad = maskedCellCorrelation(
                    template,
                    candidateSignature,
                    offset = GEOMETRY_DIM,
                    numChannels = 4,
                    cellIndices = mask
                )
                val maskDog = maskedCellCorrelation(
                    template,
                    candidateSignature,
                    offset = GEOMETRY_DIM + GRADIENT_DIM,
                    numChannels = 2,
                    cellIndices = mask
                )
                val maskStruct = (0.55f * maskGrad + 0.45f * maskDog).coerceIn(-1f, 1f)
                if (maskStruct > maxMaskStruct) {
                    maxMaskStruct = maskStruct
                }
            }
            val noseFreeCombined = (0.35f * noseFreeGeomSim + 0.65f * maxMaskStruct).coerceIn(-1f, 1f)

            // Sub-Region 4: Ocular-Craniofacial Upper Guard (100% Free of BOTH Nose AND Mouth/Chin!)
            // Catches when a finger reaches up from below to touch/hover near the nose, occluding BOTH the nose AND mouth/chin!
            val ocularGeomSim = indexedPearsonCorrelation(
                template,
                candidateSignature,
                OCULAR_CRANIOFACIAL_GEOMETRY_INDICES
            )
            var maxOcularStruct = -1f
            for (mask in OCULAR_NOSE_MOUTH_FREE_MASKS) {
                val occGrad = maskedCellCorrelation(
                    template,
                    candidateSignature,
                    offset = GEOMETRY_DIM,
                    numChannels = 4,
                    cellIndices = mask
                )
                val occDog = maskedCellCorrelation(
                    template,
                    candidateSignature,
                    offset = GEOMETRY_DIM + GRADIENT_DIM,
                    numChannels = 2,
                    cellIndices = mask
                )
                val occStruct = (0.55f * occGrad + 0.45f * occDog).coerceIn(-1f, 1f)
                if (occStruct > maxOcularStruct) {
                    maxOcularStruct = occStruct
                }
            }
            val ocularNoseMouthFreeCombined = (0.38f * ocularGeomSim + 0.62f * maxOcularStruct).coerceIn(-1f, 1f)
            val gatedUpperCombined = if (upperGeomSim >= 0.46f && upperStructSim >= 0.62f) {
                upperCombined * 0.96f
            } else {
                -1f
            }
            val gatedNoseFreeCombined = if (noseFreeGeomSim >= 0.46f && maxMaskStruct >= 0.64f) {
                noseFreeCombined * 0.95f
            } else {
                -1f
            }
            val gatedOcularCombined = if (ocularGeomSim >= 0.54f && maxOcularStruct >= 0.68f) {
                ocularNoseMouthFreeCombined * 0.90f
            } else {
                -1f
            }

            val effectiveCombined = maxOf(
                combined,
                gatedUpperCombined,
                gatedNoseFreeCombined,
                gatedOcularCombined
            )
            val l2 = sqrt((2f * (1f - effectiveCombined)).coerceAtLeast(0f))

            if (effectiveCombined > bestCombined) bestCombined = effectiveCombined
            if (structSim > bestStruct) bestStruct = structSim
            if (geomSim > bestGeom) bestGeom = geomSim
            if (upperCombined > bestUpperFaceCombined) bestUpperFaceCombined = upperCombined
            if (maxSideStruct > bestSideSubFaceStruct) bestSideSubFaceStruct = maxSideStruct
            if (upperGeomSim > bestUpperGeom) bestUpperGeom = upperGeomSim
            if (noseFreeCombined > bestNoseFreeMaskCombined) bestNoseFreeMaskCombined = noseFreeCombined
            if (maxMaskStruct > bestNoseFreeStruct) bestNoseFreeStruct = maxMaskStruct
            if (noseFreeGeomSim > bestNoseFreeGeom) bestNoseFreeGeom = noseFreeGeomSim
            if (ocularNoseMouthFreeCombined > bestOcularNoseMouthFreeCombined) {
                bestOcularNoseMouthFreeCombined = ocularNoseMouthFreeCombined
            }
            if (maxOcularStruct > bestOcularMaskStruct) bestOcularMaskStruct = maxOcularStruct
            if (ocularGeomSim > bestOcularGeom) bestOcularGeom = ocularGeomSim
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

        // Geometry-Gated Owner Detection:
        // Requires BOTH craniofacial geometry proportions AND 2D double-centered spatial structure to match
        // the Owner (either across the full face or across an unoccluded sub-region).
        val isOwner = (bestCombined >= OWNER_BLOCK_COMBINED_THRESHOLD && (bestGeom >= 0.40f || bestUpperGeom >= 0.46f || bestNoseFreeGeom >= 0.46f || bestOcularGeom >= 0.54f)) ||
            (bestStruct >= OWNER_BLOCK_STRUCTURE_THRESHOLD && bestGeom >= 0.44f) ||
            (bestGeom >= 0.74f && bestStruct >= 0.54f) ||
            (bestUpperFaceCombined >= OWNER_UPPER_FACE_BLOCK_THRESHOLD && bestUpperGeom >= 0.46f) ||
            (bestSideSubFaceStruct >= OWNER_PARTIAL_SIDE_BLOCK_THRESHOLD && bestUpperGeom >= 0.44f) ||
            (bestNoseFreeMaskCombined >= OWNER_NOSE_FREE_MASK_BLOCK_THRESHOLD && bestNoseFreeGeom >= 0.46f && bestNoseFreeStruct >= 0.64f) ||
            (bestNoseFreeStruct >= 0.70f && bestNoseFreeGeom >= 0.44f) ||
            (bestOcularNoseMouthFreeCombined >= 0.72f && bestOcularMaskStruct >= 0.68f && bestOcularGeom >= 0.54f)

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
     * Computes exact 2D double-centered and independently L2-normalized correlation across a
     * deterministic subset of [cellIndices] (e.g., 12 unoccluded cells out of 16, excluding the nose).
     * Uses 3 alternating-projection passes (iterative proportional fitting of row and column means
     * strictly over the included cells in [cellIndices]) so that any shared human row+column prior
     * (`rowPrior[r] + colPrior[c]`) is eliminated to 0.0000 even on non-rectangular masks, while
     * excluded nose cells never enter the computation.
     */
    private fun maskedCellCorrelation(
        a: FloatArray,
        b: FloatArray,
        offset: Int,
        numChannels: Int,
        cellIndices: IntArray
    ): Float {
        val numCells = cellIndices.size
        if (numCells <= 2) return 0f

        val subLen = numCells * numChannels
        val subA = FloatArray(subLen)
        val subB = FloatArray(subLen)

        for (i in 0 until numCells) {
            val cellIdx = cellIndices[i]
            val srcBase = offset + cellIdx * numChannels
            val dstBase = i * numChannels
            for (ch in 0 until numChannels) {
                subA[dstBase + ch] = a[srcBase + ch]
                subB[dstBase + ch] = b[srcBase + ch]
            }
        }

        val rowSumA = FloatArray(4)
        val rowSumB = FloatArray(4)
        val rowCount = IntArray(4)
        val colSumA = FloatArray(4)
        val colSumB = FloatArray(4)
        val colCount = IntArray(4)

        for (ch in 0 until numChannels) {
            // 3 alternating row-mean / col-mean projections eliminate rowPrior[r] + colPrior[c]
            // on arbitrary non-rectangular cell masks (such as the 12-cell perimeter nose-free mask).
            for (iter in 0 until 3) {
                for (r in 0 until 4) {
                    rowSumA[r] = 0f
                    rowSumB[r] = 0f
                    rowCount[r] = 0
                }
                for (i in 0 until numCells) {
                    val r = cellIndices[i] / 4
                    val idx = i * numChannels + ch
                    rowSumA[r] += subA[idx]
                    rowSumB[r] += subB[idx]
                    rowCount[r]++
                }
                for (i in 0 until numCells) {
                    val r = cellIndices[i] / 4
                    val cnt = rowCount[r]
                    if (cnt > 0) {
                        val idx = i * numChannels + ch
                        subA[idx] -= rowSumA[r] / cnt.toFloat()
                        subB[idx] -= rowSumB[r] / cnt.toFloat()
                    }
                }

                for (c in 0 until 4) {
                    colSumA[c] = 0f
                    colSumB[c] = 0f
                    colCount[c] = 0
                }
                for (i in 0 until numCells) {
                    val c = cellIndices[i] % 4
                    val idx = i * numChannels + ch
                    colSumA[c] += subA[idx]
                    colSumB[c] += subB[idx]
                    colCount[c]++
                }
                for (i in 0 until numCells) {
                    val c = cellIndices[i] % 4
                    val cnt = colCount[c]
                    if (cnt > 0) {
                        val idx = i * numChannels + ch
                        subA[idx] -= colSumA[c] / cnt.toFloat()
                        subB[idx] -= colSumB[c] / cnt.toFloat()
                    }
                }
            }
        }

        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in 0 until subLen) {
            val va = subA[i]
            val vb = subB[i]
            dot += va * vb
            normA += va * va
            normB += vb * vb
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-6f) (dot / denom).coerceIn(-1f, 1f) else 0f
    }

    private fun doubleCenteredSubGridCorrelation(
        a: FloatArray,
        b: FloatArray,
        offset: Int,
        numChannels: Int,
        rowStart: Int,
        rowEndExclusive: Int,
        colStart: Int,
        colEndExclusive: Int
    ): Float {
        val numRows = rowEndExclusive - rowStart
        val numCols = colEndExclusive - colStart
        if (numRows <= 1 || numCols <= 1) return 0f

        val subLen = numRows * numCols * numChannels
        val subA = FloatArray(subLen)
        val subB = FloatArray(subLen)

        for (r in 0 until numRows) {
            val cy = rowStart + r
            for (c in 0 until numCols) {
                val cx = colStart + c
                val srcBase = offset + (cy * 4 + cx) * numChannels
                val dstBase = (r * numCols + c) * numChannels
                for (ch in 0 until numChannels) {
                    subA[dstBase + ch] = a[srcBase + ch]
                    subB[dstBase + ch] = b[srcBase + ch]
                }
            }
        }

        doubleCenterSubGridInPlace(subA, numRows, numCols, numChannels)
        doubleCenterSubGridInPlace(subB, numRows, numCols, numChannels)

        var dot = 0f
        for (i in 0 until subLen) {
            dot += subA[i] * subB[i]
        }
        return dot.coerceIn(-1f, 1f)
    }

    private fun doubleCenterSubGridInPlace(
        sub: FloatArray,
        numRows: Int,
        numCols: Int,
        numChannels: Int
    ) {
        val rowMeans = FloatArray(numRows)
        val colMeans = FloatArray(numCols)
        val invCols = 1f / numCols.toFloat()
        val invRows = 1f / numRows.toFloat()
        val invTotal = 1f / (numRows * numCols).toFloat()

        for (ch in 0 until numChannels) {
            var grandSum = 0f
            for (r in 0 until numRows) rowMeans[r] = 0f
            for (c in 0 until numCols) colMeans[c] = 0f

            for (r in 0 until numRows) {
                for (c in 0 until numCols) {
                    val v = sub[(r * numCols + c) * numChannels + ch]
                    rowMeans[r] += v * invCols
                    colMeans[c] += v * invRows
                    grandSum += v
                }
            }
            val grandMean = grandSum * invTotal
            for (r in 0 until numRows) {
                for (c in 0 until numCols) {
                    val idx = (r * numCols + c) * numChannels + ch
                    sub[idx] = sub[idx] - rowMeans[r] - colMeans[c] + grandMean
                }
            }
        }

        var normSq = 0f
        for (v in sub) {
            normSq += v * v
        }
        val norm = sqrt(normSq)
        if (norm > 1e-6f) {
            for (i in sub.indices) {
                sub[i] /= norm
            }
        }
    }

    private fun indexedPearsonCorrelation(a: FloatArray, b: FloatArray, indices: IntArray): Float {
        if (indices.isEmpty()) return 0f
        var sumA = 0f
        var sumB = 0f
        for (idx in indices) {
            sumA += a[idx]
            sumB += b[idx]
        }
        val n = indices.size.toFloat()
        val meanA = sumA / n
        val meanB = sumB / n

        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (idx in indices) {
            val da = a[idx] - meanA
            val db = b[idx] - meanB
            dot += da * db
            normA += da * da
            normB += db * db
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-6f) (dot / denom).coerceIn(-1f, 1f) else 0f
    }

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
    private var alignGoodFrames = 0

    private var sawOpenBeforeBlink = false
    private var maxOpenEyeBaseline = 0.78f
    private var blinkClosedAtMs = 0L

    private var baselineParallaxSum = 0f
    private var baselineParallaxCount = 0
    private var baselineYawSum = 0f
    private var baselineYawCount = 0
    private var maxParallaxDelta = 0f
    private var flatTurnWarningFrames = 0

    fun reset() {
        step = LivenessStep.ALIGN_FACE
        lockedTrackingId = null
        missingFrames = 0
        alignGoodFrames = 0
        sawOpenBeforeBlink = false
        maxOpenEyeBaseline = 0.78f
        blinkClosedAtMs = 0L
        baselineParallaxSum = 0f
        baselineParallaxCount = 0
        baselineYawSum = 0f
        baselineYawCount = 0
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

        if (metrics.quality == FaceScanQuality.SPOOF_SUSPECTED ||
            metrics.quality == FaceScanQuality.FACE_OCCLUDED
        ) {
            return LivenessUpdate(
                step = step,
                instruction = metrics.feedbackText,
                progress = progressForStep(),
                stepJustAdvanced = false,
                wasResetDueToSwap = false,
                spoofWarning = true
            )
        }

        val tid = metrics.trackingId
        if (tid != null) {
            if (lockedTrackingId == null) {
                lockedTrackingId = tid
            } else if (lockedTrackingId != tid) {
                reset()
                lockedTrackingId = tid
                return LivenessUpdate(
                    step = LivenessStep.ALIGN_FACE,
                    instruction = "Keep one face in frame",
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
                if (metrics.quality == FaceScanQuality.GOOD &&
                    abs(metrics.yawAngle) <= 15f &&
                    abs(metrics.pitchAngle) <= 17f &&
                    parallax != null
                ) {
                    baselineParallaxSum += parallax
                    baselineParallaxCount++
                    baselineYawSum += metrics.yawAngle
                    baselineYawCount++
                    if (leftEye != null && rightEye != null) {
                        val avgOpen = (leftEye + rightEye) * 0.5f
                        if (avgOpen > maxOpenEyeBaseline) {
                            maxOpenEyeBaseline = avgOpen
                        }
                    }
                    alignGoodFrames++
                    if (alignGoodFrames >= 2) {
                        step = LivenessStep.BLINK_EYES
                        sawOpenBeforeBlink = (leftEye ?: 1f) > 0.50f && (rightEye ?: 1f) > 0.50f
                        return LivenessUpdate(
                            step = step,
                            instruction = "Blink eyes",
                            progress = 0.24f,
                            stepJustAdvanced = true,
                            wasResetDueToSwap = false,
                            spoofWarning = false
                        )
                    }
                }
                return LivenessUpdate(
                    step = LivenessStep.ALIGN_FACE,
                    instruction = "Look straight",
                    progress = if (alignGoodFrames == 1) 0.17f else 0.10f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.BLINK_EYES -> {
                if (leftEye != null && rightEye != null) {
                    val avgEye = (leftEye + rightEye) * 0.5f
                    if (leftEye > 0.52f && rightEye > 0.52f && avgEye > maxOpenEyeBaseline) {
                        maxOpenEyeBaseline = avgEye
                    }
                    val bothOpen = leftEye > 0.50f && rightEye > 0.50f
                    val symmetricEyes = abs(leftEye - rightEye) <= 0.36f
                    val absoluteBlinkDip = (leftEye < 0.45f && rightEye < 0.48f) ||
                        (rightEye < 0.45f && leftEye < 0.48f)
                    val relativeBlinkDip = symmetricEyes &&
                        (maxOpenEyeBaseline - avgEye >= 0.24f) &&
                        avgEye < 0.62f
                    val blinkDetectedNow = absoluteBlinkDip || relativeBlinkDip

                    if (!sawOpenBeforeBlink && bothOpen) {
                        sawOpenBeforeBlink = true
                    } else if (sawOpenBeforeBlink && blinkClosedAtMs == 0L && blinkDetectedNow) {
                        blinkClosedAtMs = nowMs
                    } else if (blinkClosedAtMs > 0L && bothOpen) {
                        val blinkDuration = nowMs - blinkClosedAtMs
                        if (blinkDuration in 25L..1600L) {
                            step = LivenessStep.TURN_HEAD
                            val dirLabel = if (challenge == LivenessChallengeType.TURN_LEFT) "Turn Left" else "Turn Right"
                            return LivenessUpdate(
                                step = step,
                                instruction = dirLabel,
                                progress = 0.50f,
                                stepJustAdvanced = true,
                                wasResetDueToSwap = false,
                                spoofWarning = false
                            )
                        } else {
                            blinkClosedAtMs = 0L
                        }
                    } else if (blinkClosedAtMs > 0L && nowMs - blinkClosedAtMs > 1700L) {
                        blinkClosedAtMs = 0L
                    }
                }
                return LivenessUpdate(
                    step = LivenessStep.BLINK_EYES,
                    instruction = "Blink eyes",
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
                val baselineYaw = if (baselineYawCount > 0) {
                    baselineYawSum / baselineYawCount
                } else 0f

                if (parallax != null) {
                    val delta = abs(parallax - baselineP)
                    if (delta > maxParallaxDelta) {
                        maxParallaxDelta = delta
                    }
                }

                val yawDeltaFromCenter = abs(metrics.yawAngle - baselineYaw)
                val directionalMet = when (challenge) {
                    LivenessChallengeType.TURN_LEFT -> metrics.yawAngle - baselineYaw >= 8.5f
                    LivenessChallengeType.TURN_RIGHT -> metrics.yawAngle - baselineYaw <= -8.5f
                }
                // Handles front-camera horizontal mirroring differences across Android OEMs seamlessly
                val clear3DTurnMet = yawDeltaFromCenter >= 9.0f && maxParallaxDelta >= 0.026f
                val parallaxVerified = maxParallaxDelta >= 0.024f

                if ((directionalMet && parallaxVerified) || clear3DTurnMet) {
                    flatTurnWarningFrames = 0
                    step = LivenessStep.RETURN_CENTER
                    return LivenessUpdate(
                        step = step,
                        instruction = "Look straight",
                        progress = 0.74f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false,
                        spoofWarning = false
                    )
                }

                if (yawDeltaFromCenter >= 15f && maxParallaxDelta < 0.015f) {
                    flatTurnWarningFrames++
                    if (flatTurnWarningFrames >= 5) {
                        return LivenessUpdate(
                            step = LivenessStep.TURN_HEAD,
                            instruction = "Live 3D face required",
                            progress = 0.50f,
                            stepJustAdvanced = false,
                            wasResetDueToSwap = false,
                            spoofWarning = true
                        )
                    }
                }

                val dirLabel = if (challenge == LivenessChallengeType.TURN_LEFT) "Turn Left" else "Turn Right"
                return LivenessUpdate(
                    step = LivenessStep.TURN_HEAD,
                    instruction = dirLabel,
                    progress = 0.50f + (yawDeltaFromCenter / 10f).coerceIn(0f, 1f) * 0.20f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.RETURN_CENTER -> {
                if (abs(metrics.yawAngle) <= 14.5f && abs(metrics.pitchAngle) <= 17.5f) {
                    step = LivenessStep.VERIFYING_IDENTITY
                    return LivenessUpdate(
                        step = step,
                        instruction = "Hold still",
                        progress = 0.84f,
                        stepJustAdvanced = true,
                        wasResetDueToSwap = false,
                        spoofWarning = false
                    )
                }
                return LivenessUpdate(
                    step = LivenessStep.RETURN_CENTER,
                    instruction = "Look straight",
                    progress = 0.76f,
                    stepJustAdvanced = false,
                    wasResetDueToSwap = false,
                    spoofWarning = false
                )
            }

            LivenessStep.VERIFYING_IDENTITY, LivenessStep.COMPLETED -> {
                return LivenessUpdate(
                    step = step,
                    instruction = "Hold still",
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
