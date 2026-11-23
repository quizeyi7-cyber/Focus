package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.SixDigitKeypad
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder
import com.example.viewmodel.FocusUiState
import com.example.viewmodel.UnlockStage

/**
 * Strict 2-Step Emergency Stop Modal:
 * Step 1: Scan ANOTHER person's face (Owner face is strictly rejected!).
 * Step 2: Enter the freshly generated 6-digit verification number displayed on screen.
 */
@Composable
fun EmergencyUnlockOverlay(
    uiState: FocusUiState,
    ownerSignature: FloatArray?,
    onClose: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onOwnerFaceRejected: () -> Unit,
    onDifferentPersonVerified: () -> Unit,
    onDigitEntered: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    BackHandler(enabled = true) { onClose() }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    FocusAtmosphereBackground(isLockedMode = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Emergency Unlock",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PearlInk
                        )
                        Text(
                            text = if (uiState.unlockStage == UnlockStage.PEER_FACE_SCAN) {
                                "Step 1 of 2 • Scan Another Person's Face"
                            } else {
                                "Step 2 of 2 • Enter 6-Digit Screen Code"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.unlockStage == UnlockStage.PEER_FACE_SCAN) {
                                CoralFocus
                            } else {
                                EmeraldShield
                            }
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(ElevatedIndigoCard)
                            .testTag("close_emergency_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Return to focus lock",
                            tint = PearlInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedContent(
                    targetState = uiState.unlockStage,
                    label = "unlock_stage",
                    modifier = Modifier.weight(1f)
                ) { stage ->
                    if (stage == UnlockStage.PEER_FACE_SCAN) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = CoralContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, CoralFocus.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Block,
                                        contentDescription = null,
                                        tint = CoralFocus,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Owner face is BLOCKED from stopping Focus. Ask a friend, parent, or study partner to look into the camera.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PearlInk
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            if (uiState.permissions.cameraGranted) {
                                FaceScannerView(
                                    mode = FaceScanMode.VERIFY_DIFFERENT_PERSON,
                                    ownerSignature = ownerSignature,
                                    onDifferentPersonVerified = onDifferentPersonVerified,
                                    onOwnerFaceRejected = onOwnerFaceRejected
                                )
                            } else {
                                FocusGradientButton(
                                    text = "Grant Camera Permission",
                                    onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (uiState.unlockErrorMessage != null) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = CoralFocus.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, CoralFocus),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = uiState.unlockErrorMessage,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PearlInk,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        // Stage 2: Display random 6-digit number + Keypad Entry
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = EmeraldContainer.copy(alpha = 0.75f),
                                    border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldShield,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Different person verified — enter the 6-digit code below",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PearlInk
                                        )
                                    }
                                }

                                // Showing 6-digit verification number
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = ElevatedIndigoCard,
                                    border = BorderStroke(1.5.dp, RoyalViolet.copy(alpha = 0.65f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Key,
                                                contentDescription = null,
                                                tint = GoldArrow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "VERIFICATION CODE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedLavenderInk,
                                                letterSpacing = 1.6.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        val spacedCode = uiState.generatedSixDigitCode
                                            .chunked(3)
                                            .joinToString("  ") { part -> part.toCharArray().joinToString(" ") }
                                        Text(
                                            text = spacedCode,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 32.sp,
                                            color = GoldArrow,
                                            letterSpacing = 2.sp,
                                            modifier = Modifier.testTag("showing_six_digit_code")
                                        )
                                    }
                                }

                                // Entered 6-Digit Slots
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                ) {
                                    repeat(6) { index ->
                                        val char = uiState.enteredSixDigits.getOrNull(index)
                                        val filled = char != null
                                        Surface(
                                            modifier = Modifier.size(width = 48.dp, height = 56.dp),
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (filled) RoyalViolet.copy(alpha = 0.22f) else ElevatedIndigoCard,
                                            border = BorderStroke(
                                                1.5.dp,
                                                if (filled) RoyalViolet else SoftIndigoBorder
                                            )
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = char?.toString() ?: "",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 22.sp,
                                                    color = PearlInk
                                                )
                                            }
                                        }
                                    }
                                }

                                if (uiState.unlockErrorMessage != null) {
                                    Text(
                                        text = uiState.unlockErrorMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CoralFocus,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            SixDigitKeypad(
                                onDigit = onDigitEntered,
                                onBackspace = onBackspace,
                                onClear = onClear
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LockOpen,
                                    contentDescription = null,
                                    tint = MutedLavenderInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Focus unlocks automatically once all 6 digits match",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavenderInk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
