package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.face.OwnerFaceProfile
import com.example.ui.components.FaceScanMode
import com.example.ui.components.FaceScannerView
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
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
 * Strict 2-Step Anti-Spoof Emergency Stop Modal:
 * Step 1: Scan ANOTHER live person's face (active blink + 3D turn liveness; Owner face & photos blocked!).
 * Step 2: Enter the freshly generated 6-digit verification number displayed on screen.
 */
@Composable
fun EmergencyUnlockOverlay(
    uiState: FocusUiState,
    ownerProfile: OwnerFaceProfile?,
    onClose: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onOwnerFaceRejected: () -> Unit,
    onDifferentPersonVerified: () -> Unit,
    onDigitEntered: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    BackHandler(enabled = true) { onClose() }

    val fontScale = LocalDensity.current.fontScale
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
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Emergency Unlock",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PearlInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.unlockStage == UnlockStage.PEER_FACE_SCAN) {
                                "Step 1 of 2 • Live Anti-Spoof Peer Scan"
                            } else {
                                "Step 2 of 2 • Enter 6-Digit Screen Code"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.unlockStage == UnlockStage.PEER_FACE_SCAN) {
                                CoralFocus
                            } else {
                                EmeraldShield
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ElevatedIndigoCard)
                            .testTag("close_emergency_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Return to focus lock",
                            tint = PearlInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Direct stage branching guarantees CameraX immediately unbinds the instant Step 1 succeeds
                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.unlockStage == UnlockStage.PEER_FACE_SCAN) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = CoralContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, CoralFocus.copy(alpha = 0.48f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = CoralFocus,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Owner face and photos are BLOCKED. Ask another live person to blink & turn their head slightly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PearlInk
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            if (uiState.permissions.cameraGranted) {
                                FaceScannerView(
                                    mode = FaceScanMode.VERIFY_DIFFERENT_PERSON,
                                    ownerProfile = ownerProfile,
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
                                    color = CoralFocus.copy(alpha = 0.22f),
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
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    } else {
                        // Stage 2: Display random 6-digit number + Zoom-Safe Responsive Keypad Entry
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
                                    color = EmeraldContainer.copy(alpha = 0.78f),
                                    border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.52f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldShield,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Live peer verified — enter the 6-digit code below",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PearlInk
                                        )
                                    }
                                }

                                // Showing 6-digit verification number
                                GlassObsidianCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 24.dp,
                                    accentBorderColor = RoyalViolet
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp, horizontal = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Key,
                                                contentDescription = null,
                                                tint = GoldArrow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "VERIFICATION CODE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedLavenderInk,
                                                letterSpacing = 1.5.sp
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
                                            fontSize = if (fontScale >= 1.35f) 24.sp else 30.sp,
                                            color = GoldArrow,
                                            letterSpacing = 1.5.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.testTag("showing_six_digit_code")
                                        )
                                    }
                                }

                                // Zoom-Safe Responsive 6-Digit Entry Slots (never overflows narrow screens!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 360.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    repeat(6) { index ->
                                        val char = uiState.enteredSixDigits.getOrNull(index)
                                        val filled = char != null
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 52.dp),
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (filled) RoyalViolet.copy(alpha = 0.24f) else ElevatedIndigoCard,
                                            border = BorderStroke(
                                                1.5.dp,
                                                if (filled) RoyalViolet else SoftIndigoBorder
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = char?.toString() ?: "",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = if (fontScale >= 1.35f) 18.sp else 22.sp,
                                                    color = PearlInk,
                                                    maxLines = 1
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

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = MutedLavenderInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Focus unlocks automatically once all 6 digits match",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavenderInk,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}
