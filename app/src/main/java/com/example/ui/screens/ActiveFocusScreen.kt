package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveSessionSnapshot
import com.example.data.AppIconCache
import com.example.data.InstalledAppInfo
import com.example.data.StudyTask
import com.example.system.FocusMonitorService
import com.example.system.PermissionHelper
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusProgressRing
import com.example.ui.components.GlassObsidianCard
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder
import com.example.viewmodel.PomodoroPhaseInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveFocusScreen(
    session: ActiveSessionSnapshot,
    pomodoroPhase: PomodoroPhaseInfo?,
    tasks: List<StudyTask>,
    allowedApps: List<InstalledAppInfo>,
    isDefaultHomeLauncher: Boolean,
    onToggleTaskComplete: (StudyTask) -> Unit,
    onOpenEmergencyUnlock: () -> Unit
) {
    // Strictly prevent exiting active focus lock with system Back gesture/button
    BackHandler(enabled = true) {
        // Locked — user must wait for completion or complete Peer Live Face + 6-Digit Emergency Unlock
    }

    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    val isBreak = pomodoroPhase?.isBreak == true
    val ringProgress = if (session.totalDurationMs > 0L) {
        (session.remainingMs.toFloat() / session.totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val activeTaskList = tasks.filter { !it.isCompleted }.take(3)

    FocusAtmosphereBackground(isLockedMode = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                val ringDiameter = minOf(maxWidth * 0.70f, maxHeight * 0.36f).coerceIn(196.dp, 276.dp)
                val isHoursFormat = session.remainingMs >= 3600_000L
                val timerSp = when {
                    fontScale >= 1.45f -> if (isHoursFormat) 24.sp else 30.sp
                    ringDiameter < 230.dp -> if (isHoursFormat) 28.sp else 36.sp
                    else -> if (isHoursFormat) 36.sp else 46.sp
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Lock Status & Blocked Counter Pills
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isBreak) EmeraldContainer else CoralContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isBreak) EmeraldShield.copy(alpha = 0.5f) else CoralFocus.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isDefaultHomeLauncher) Icons.Rounded.Home else Icons.Rounded.Lock,
                                    contentDescription = "Strict focus lock active",
                                    tint = if (isBreak) EmeraldShield else CoralFocus,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isBreak -> "BREAK • LOCKED"
                                        isDefaultHomeLauncher -> "HOME LOCK ACTIVE"
                                        else -> "STRICT LOCK ACTIVE"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PearlInk,
                                    letterSpacing = 0.8.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ElevatedIndigoCard.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, SoftIndigoBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = RoyalViolet,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${session.blockedAppAttempts} blocked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PearlInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = session.activeTaskTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = PearlInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (session.pomodoroEnabled && pomodoroPhase != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isBreak) {
                                    "Cycle ${pomodoroPhase.cycleNumber} • Short Rest (${FocusMonitorService.formatDuration(pomodoroPhase.phaseRemainingMs)})"
                                } else {
                                    "Pomodoro Cycle ${pomodoroPhase.cycleNumber} • Deep Work (${FocusMonitorService.formatDuration(pomodoroPhase.phaseRemainingMs)})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBreak) EmeraldShield else MutedLavenderInk,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Viewport-Aware Glowing Countdown Ring
                        FocusProgressRing(
                            progress = ringProgress,
                            isBreak = isBreak,
                            size = ringDiameter
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "REMAINING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavenderInk,
                                    letterSpacing = 1.4.sp,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = FocusMonitorService.formatDuration(session.remainingMs),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = timerSp,
                                    color = PearlInk,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("active_timer_text")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneInTalk,
                                        contentDescription = null,
                                        tint = EmeraldShield,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Calls allowed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldShield,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Allowed Apps & Call-Safe Quick Launch Dock (disallowed apps remain completely locked out)
                        GlassObsidianCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            containerColor = ElevatedIndigoCard
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (allowedApps.isEmpty()) {
                                        "ALLOWED TOOLS • ALL OTHER APPS LOCKED"
                                    } else {
                                        "ALLOWED APPS (${allowedApps.size}) • DISALLOWED LOCKED"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavenderInk,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "phone_quick_chip") {
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { PermissionHelper.launchDialer(context) }
                                                .testTag("active_phone_shortcut"),
                                            shape = RoundedCornerShape(14.dp),
                                            color = EmeraldContainer.copy(alpha = 0.75f),
                                            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.50f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PhoneInTalk,
                                                    contentDescription = "Open Phone",
                                                    tint = EmeraldShield,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Phone",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = PearlInk
                                                )
                                            }
                                        }
                                    }

                                    items(allowedApps, key = { it.packageName }) { app ->
                                        AllowedAppQuickChip(
                                            app = app,
                                            onClick = { PermissionHelper.launchAppPackage(context, app.packageName) }
                                        )
                                    }
                                }
                            }
                        }

                        // Inline Study Checklist
                        if (activeTaskList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            GlassObsidianCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 22.dp,
                                containerColor = ElevatedIndigoCard
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "STUDY CHECKLIST",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedLavenderInk,
                                        letterSpacing = 1.2.sp
                                    )
                                    activeTaskList.forEach { task ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onToggleTaskComplete(task) }
                                                .padding(vertical = 7.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (task.isCompleted) {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.RadioButtonUnchecked
                                                },
                                                contentDescription = "Toggle task completion",
                                                tint = if (task.isCompleted) EmeraldShield else RoyalViolet,
                                                modifier = Modifier.size(21.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = PearlInk,
                                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Sole Exit Mechanism: Live Peer Anti-Spoof Face Scan + 6-Digit Screen Code
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenEmergencyUnlock)
                            .testTag("emergency_stop_button"),
                        shape = RoundedCornerShape(20.dp),
                        color = CoralContainer.copy(alpha = 0.60f),
                        border = BorderStroke(1.dp, CoralFocus.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(CoralFocus.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FaceRetouchingNatural,
                                    contentDescription = null,
                                    tint = CoralFocus,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Emergency Stop Focus",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PearlInk
                                )
                                Text(
                                    text = "Requires another live person's face + 6-digit code",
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

@Composable
private fun AllowedAppQuickChip(
    app: InstalledAppInfo,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val iconBitmap: ImageBitmap? by produceState(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ElevatedIndigoCard,
        border = BorderStroke(1.dp, SoftIndigoBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = "${app.label} icon",
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = RoyalViolet,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = PearlInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp)
            )
        }
    }
}
