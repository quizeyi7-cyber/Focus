package com.example

import com.example.face.FaceBiometricEngine
import com.example.face.OwnerFaceProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class ExampleUnitTest {

    /**
     * Generates a realistic 116-dim biometric signature for a person with [personSeed],
     * optionally polluted by a large shared human anatomical row/column baseline (simulating legacy v2).
     */
    private fun buildPersonSignature(personSeed: Long, includeLegacyAnatomicalBaseline: Boolean = false): FloatArray {
        val rng = Random(personSeed)
        val vec = FloatArray(FaceBiometricEngine.TOTAL_DIM)
        for (i in vec.indices) {
            vec[i] = rng.nextGaussian().toFloat()
        }

        if (includeLegacyAnatomicalBaseline) {
            // Simulates the strong shared human face layout in legacy v2 (eyes on row 1, mouth on row 3,
            // inner face at col 1..2, positive DC offset across all cells)
            val rowPrior = floatArrayOf(0.4f, 1.8f, 0.9f, 1.4f)
            val colPrior = floatArrayOf(-0.6f, 1.1f, 1.1f, -0.6f)

            val gradOffset = FaceBiometricEngine.GEOMETRY_DIM
            for (cy in 0 until 4) {
                for (cx in 0 until 4) {
                    for (ch in 0 until 4) {
                        val idx = gradOffset + (cy * 4 + cx) * 4 + ch
                        vec[idx] = 2.5f + rowPrior[cy] + colPrior[cx] + 0.25f * vec[idx]
                    }
                }
            }
            val structOffset = FaceBiometricEngine.GEOMETRY_DIM + FaceBiometricEngine.GRADIENT_DIM
            for (cy in 0 until 4) {
                for (cx in 0 until 4) {
                    for (ch in 0 until 2) {
                        val idx = structOffset + (cy * 4 + cx) * 2 + ch
                        vec[idx] = 2.0f + rowPrior[cy] + colPrior[cx] + 0.25f * vec[idx]
                    }
                }
            }
        }
        return vec
    }

    @Test
    fun ownerFace_isBlocked_whileOtherPeople_areVerifiedAsDifferentPerson() {
        val ownerCenter = buildPersonSignature(personSeed = 1001L)
        val noiseRng = Random(9999L)
        val ownerLeft = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.92f + 0.08f * noiseRng.nextGaussian().toFloat()
        }
        val ownerRight = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.91f + 0.09f * noiseRng.nextGaussian().toFloat()
        }

        val profile = FaceBiometricEngine.buildOwnerProfile(
            centerSamples = listOf(ownerCenter),
            leftSamples = listOf(ownerLeft),
            rightSamples = listOf(ownerRight)
        )

        // 1. Owner scanning again with natural expression/lighting variation -> MUST be blocked as Owner
        val ownerLiveProbe = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.88f + 0.12f * noiseRng.nextGaussian().toFloat()
        }
        val ownerResult = FaceBiometricEngine.compareToOwnerProfile(profile, ownerLiveProbe)
        assertTrue(
            "Owner face must be detected and blocked (sim=${ownerResult.maxCombinedSimilarity})",
            ownerResult.isOwnerFace
        )
        assertFalse(
            "Owner face must never be verified as different person",
            ownerResult.isVerifiedDifferentPerson
        )

        // 2. Twenty distinct other people scanning -> NONE of them may be falsely flagged as Owner
        for (peerId in 2001L..2020L) {
            val peerProbe = buildPersonSignature(personSeed = peerId)
            val peerResult = FaceBiometricEngine.compareToOwnerProfile(profile, peerProbe)
            assertFalse(
                "Different person (id=$peerId) must NOT be falsely flagged as Owner (sim=${peerResult.maxCombinedSimilarity})",
                peerResult.isOwnerFace
            )
            assertTrue(
                "Different person (id=$peerId) must be verified as a different person",
                peerResult.isVerifiedDifferentPerson
            )
        }
    }

    @Test
    fun legacyAnatomicalBaselineV2Profile_stillDistinguishesOtherPeople() {
        val legacyOwner1 = buildPersonSignature(personSeed = 501L, includeLegacyAnatomicalBaseline = true)
        val noiseRng = Random(777L)
        val legacyOwner2 = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            legacyOwner1[i] + 0.03f * noiseRng.nextGaussian().toFloat()
        }
        val legacyProfile = OwnerFaceProfile(
            version = 2,
            templates = listOf(legacyOwner1, legacyOwner2)
        )

        // Owner with legacy baseline is still blocked
        val ownerProbe = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            legacyOwner1[i] + 0.04f * noiseRng.nextGaussian().toFloat()
        }
        val ownerCheck = FaceBiometricEngine.compareToOwnerProfile(legacyProfile, ownerProbe)
        assertTrue("Legacy Owner must still be blocked", ownerCheck.isOwnerFace)

        // Other people with the exact same strong anatomical row/col human face baseline are NOT flagged as Owner
        for (peerId in 601L..610L) {
            val differentPersonLegacy = buildPersonSignature(
                personSeed = peerId,
                includeLegacyAnatomicalBaseline = true
            )
            val result = FaceBiometricEngine.compareToOwnerProfile(legacyProfile, differentPersonLegacy)
            assertFalse(
                "2D Double-Centering must prevent legacy v2 profile from saying person $peerId is Owner (sim=${result.maxCombinedSimilarity})",
                result.isOwnerFace
            )
            assertTrue(result.isVerifiedDifferentPerson)
        }
    }

    @Test
    fun ownerWithHandCoveringMouthOrHalfFace_isStillDetectedAndBlocked() {
        val ownerCenter = buildPersonSignature(personSeed = 3001L)
        val noiseRng = Random(4444L)
        val ownerLeft = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.93f + 0.07f * noiseRng.nextGaussian().toFloat()
        }
        val ownerRight = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.92f + 0.08f * noiseRng.nextGaussian().toFloat()
        }

        val profile = FaceBiometricEngine.buildOwnerProfile(
            centerSamples = listOf(ownerCenter),
            leftSamples = listOf(ownerLeft),
            rightSamples = listOf(ownerRight)
        )

        // Case A: Owner covers mouth/chin with hand (corrupting lower-face mouth/chin geometry indices 6..11, 18, 19
        // and bottom row cy=3 of both 4x4 gradient and structure grids)
        val handOnMouthProbe = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.90f + 0.10f * noiseRng.nextGaussian().toFloat()
        }
        val occludedGeoIndices = intArrayOf(6, 7, 8, 9, 10, 11, 18, 19)
        for (idx in occludedGeoIndices) {
            handOnMouthProbe[idx] = -2.8f + noiseRng.nextGaussian().toFloat()
        }
        val gradOffset = FaceBiometricEngine.GEOMETRY_DIM
        val structOffset = FaceBiometricEngine.GEOMETRY_DIM + FaceBiometricEngine.GRADIENT_DIM
        for (cx in 0 until 4) {
            for (ch in 0 until 4) {
                handOnMouthProbe[gradOffset + (3 * 4 + cx) * 4 + ch] = -3.2f + noiseRng.nextGaussian().toFloat()
            }
            for (ch in 0 until 2) {
                handOnMouthProbe[structOffset + (3 * 4 + cx) * 2 + ch] = -3.0f + noiseRng.nextGaussian().toFloat()
            }
        }

        val handOnMouthResult = FaceBiometricEngine.compareToOwnerProfile(profile, handOnMouthProbe)
        assertTrue(
            "Owner covering mouth/chin with hand must STILL be detected as Owner via upper-face sub-grid matching (sim=${handOnMouthResult.maxCombinedSimilarity})",
            handOnMouthResult.isOwnerFace
        )
        assertFalse(
            "Owner covering mouth/chin with hand must NEVER bypass as different person",
            handOnMouthResult.isVerifiedDifferentPerson
        )

        // Case B: Owner covers one side of face (col cx=3 corrupted by hand)
        val handOnCheekProbe = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.90f + 0.10f * noiseRng.nextGaussian().toFloat()
        }
        for (cy in 0 until 4) {
            for (ch in 0 until 4) {
                handOnCheekProbe[gradOffset + (cy * 4 + 3) * 4 + ch] = 3.5f + noiseRng.nextGaussian().toFloat()
            }
            for (ch in 0 until 2) {
                handOnCheekProbe[structOffset + (cy * 4 + 3) * 2 + ch] = -3.5f + noiseRng.nextGaussian().toFloat()
            }
        }

        val handOnCheekResult = FaceBiometricEngine.compareToOwnerProfile(profile, handOnCheekProbe)
        assertTrue(
            "Owner covering cheek/side of face with hand must STILL be detected as Owner via 3-column sub-grid matching (sim=${handOnCheekResult.maxCombinedSimilarity})",
            handOnCheekResult.isOwnerFace
        )
        assertFalse(
            "Owner covering cheek/side of face must NEVER bypass as different person",
            handOnCheekResult.isVerifiedDifferentPerson
        )
    }

    @Test
    fun ownerWithFingerNearNose_isStillDetectedAndBlocked() {
        val ownerCenter = buildPersonSignature(personSeed = 7001L)
        val noiseRng = Random(8888L)
        val ownerLeft = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.92f + 0.08f * noiseRng.nextGaussian().toFloat()
        }
        val ownerRight = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.91f + 0.09f * noiseRng.nextGaussian().toFloat()
        }

        val profile = FaceBiometricEngine.buildOwnerProfile(
            centerSamples = listOf(ownerCenter),
            leftSamples = listOf(ownerLeft),
            rightSamples = listOf(ownerRight)
        )

        // Simulate Owner placing a finger near/over their nose:
        // Corrupt all nose-related geometry indices (3, 4, 5, 9, 14, 15) and all 4 central nose cells
        // (cy in 1..2, cx in 1..2 -> cells 5, 6, 9, 10) in both gradient and structure descriptors.
        val fingerNearNoseProbe = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.89f + 0.11f * noiseRng.nextGaussian().toFloat()
        }
        val noseGeometryIndices = intArrayOf(3, 4, 5, 9, 14, 15)
        for (idx in noseGeometryIndices) {
            fingerNearNoseProbe[idx] = 4.2f + noiseRng.nextGaussian().toFloat()
        }
        val gradOffset = FaceBiometricEngine.GEOMETRY_DIM
        val structOffset = FaceBiometricEngine.GEOMETRY_DIM + FaceBiometricEngine.GRADIENT_DIM
        for (cy in 1..2) {
            for (cx in 1..2) {
                for (ch in 0 until 4) {
                    fingerNearNoseProbe[gradOffset + (cy * 4 + cx) * 4 + ch] =
                        -4.0f + noiseRng.nextGaussian().toFloat()
                }
                for (ch in 0 until 2) {
                    fingerNearNoseProbe[structOffset + (cy * 4 + cx) * 2 + ch] =
                        4.0f + noiseRng.nextGaussian().toFloat()
                }
            }
        }

        val noseFingerResult = FaceBiometricEngine.compareToOwnerProfile(profile, fingerNearNoseProbe)
        assertTrue(
            "Owner placing finger near/over nose must STILL be detected and blocked as Owner (sim=${noseFingerResult.maxCombinedSimilarity})",
            noseFingerResult.isOwnerFace
        )
        assertFalse(
            "Owner placing finger near/over nose must NEVER bypass as different person",
            noseFingerResult.isVerifiedDifferentPerson
        )

        // Ensure real different people are still verified as different people
        for (peerId in 7101L..7110L) {
            val peerProbe = buildPersonSignature(personSeed = peerId)
            val peerResult = FaceBiometricEngine.compareToOwnerProfile(profile, peerProbe)
            assertFalse(
                "Different person $peerId must not be flagged as Owner (sim=${peerResult.maxCombinedSimilarity})",
                peerResult.isOwnerFace
            )
            assertTrue(peerResult.isVerifiedDifferentPerson)
        }
    }

    @Test
    fun ownerWithFingerFromBelowCoveringBothNoseAndMouth_isStillBlocked() {
        val ownerCenter = buildPersonSignature(personSeed = 8001L)
        val noiseRng = Random(8899L)
        val ownerLeft = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.92f + 0.08f * noiseRng.nextGaussian().toFloat()
        }
        val ownerRight = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.91f + 0.09f * noiseRng.nextGaussian().toFloat()
        }

        val profile = FaceBiometricEngine.buildOwnerProfile(
            centerSamples = listOf(ownerCenter),
            leftSamples = listOf(ownerLeft),
            rightSamples = listOf(ownerRight)
        )

        // Simulate Owner reaching a finger up from below to touch/hover near their nose:
        // Corrupts BOTH nose geometry (3, 4, 5, 9, 14, 15) AND mouth/chin geometry (6, 7, 8, 10, 11, 18, 19),
        // AND corrupts BOTH the central nose cells (5, 6, 9, 10) AND the entire lower mouth/chin row (12, 13, 14, 15)!
        val rawProbe = FloatArray(FaceBiometricEngine.TOTAL_DIM) { i ->
            ownerCenter[i] * 0.90f + 0.10f * noiseRng.nextGaussian().toFloat()
        }
        val noseAndMouthGeoIndices = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 14, 15, 18, 19)
        for (idx in noseAndMouthGeoIndices) {
            rawProbe[idx] = -3.8f + noiseRng.nextGaussian().toFloat()
        }
        val occludedCells = intArrayOf(5, 6, 9, 10, 12, 13, 14, 15)
        val gradOffset = FaceBiometricEngine.GEOMETRY_DIM
        val structOffset = FaceBiometricEngine.GEOMETRY_DIM + FaceBiometricEngine.GRADIENT_DIM
        for (cell in occludedCells) {
            for (ch in 0 until 4) {
                rawProbe[gradOffset + cell * 4 + ch] = 4.5f + noiseRng.nextGaussian().toFloat()
            }
            for (ch in 0 until 2) {
                rawProbe[structOffset + cell * 2 + ch] = -4.2f + noiseRng.nextGaussian().toFloat()
            }
        }
        // Pass through averageSignatures to apply full 4x4 double-centering and L2 normalization
        val normalizedProbe = FaceBiometricEngine.averageSignatures(listOf(rawProbe))

        val result = FaceBiometricEngine.compareToOwnerProfile(profile, normalizedProbe)
        assertTrue(
            "Owner reaching finger from below covering both nose and mouth must STILL be blocked via Ocular-Craniofacial Guard (sim=${result.maxCombinedSimilarity})",
            result.isOwnerFace
        )
        assertFalse(result.isVerifiedDifferentPerson)
    }

    @Test
    fun livingFocusTreeStages_progressSmoothlyFromSeedToFullyGrown() {
        val seed = com.example.ui.components.treeStageForElapsedFraction(0.05f)
        val sprout = com.example.ui.components.treeStageForElapsedFraction(0.22f)
        val sapling = com.example.ui.components.treeStageForElapsedFraction(0.48f)
        val youngTree = com.example.ui.components.treeStageForElapsedFraction(0.72f)
        val fullyGrown = com.example.ui.components.treeStageForElapsedFraction(0.95f)

        assertTrue(seed == com.example.ui.components.TreeGrowthStage.SEED)
        assertTrue(sprout == com.example.ui.components.TreeGrowthStage.SPROUT)
        assertTrue(sapling == com.example.ui.components.TreeGrowthStage.SAPLING)
        assertTrue(youngTree == com.example.ui.components.TreeGrowthStage.YOUNG_TREE)
        assertTrue(fullyGrown == com.example.ui.components.TreeGrowthStage.FULLY_GROWN)
    }

    @Test
    fun oemFloatingBarsAndPopUpWindowHosts_areAlwaysDetectedAndBlocked() {
        val floatingPackages = listOf(
            "com.miui.freeform",
            "com.miui.securityadd",
            "com.miui.touchassistant",
            "com.samsung.android.app.cocktailbarservice",
            "com.samsung.android.app.appsedge",
            "com.samsung.android.multiwindow",
            "com.coloros.smartsidebar",
            "com.oplus.smartsidebar",
            "com.oplus.floatassistant",
            "com.vivo.smartmultiwindow",
            "com.vivo.floatingball",
            "com.huawei.android.FloatTasks",
            "com.transsion.smartpanel"
        )
        for (pkg in floatingPackages) {
            assertTrue(
                "OEM floating bar / pop-up window package $pkg must be detected",
                com.example.data.FocusLockStore.isFloatingBarOrMultiWindowPackage(pkg)
            )
            assertFalse(
                "Floating bar package $pkg must never be treated as an allowed system package",
                com.example.data.FocusLockStore.isAlwaysAllowedSystemPackage(pkg)
            )
        }

        // Class-name detection for custom OEM pop-up / floating window surfaces
        assertTrue(
            com.example.data.FocusLockStore.isFloatingBarOrMultiWindowPackage(
                "com.android.systemui",
                "com.android.wm.shell.freeform.FreeformTaskListener"
            )
        )
        assertTrue(
            com.example.data.FocusLockStore.isFloatingBarOrMultiWindowPackage(
                "com.oem.sidebar",
                "com.oem.sidebar.SmartSidebarPanelWindow"
            )
        )

        // Normal dialers & keyboards must remain call/keyboard safe
        assertFalse(
            com.example.data.FocusLockStore.isFloatingBarOrMultiWindowPackage("com.google.android.dialer")
        )
        assertFalse(
            com.example.data.FocusLockStore.isFloatingBarOrMultiWindowPackage("com.google.android.inputmethod.latin")
        )
    }
}
