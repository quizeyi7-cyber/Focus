package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveSessionSnapshot
import com.example.data.StudyTask
import com.example.system.FocusMonitorService
import com.example.ui.components.FocusAtmosphereBackground
import com.example.ui.components.FocusProgressRing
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

@Composable
fun ActiveFocusScreen(
    session: ActiveSessionSnapshot,
    pomodoroPhase: PomodoroPhaseInfo?,
    tasks: List<StudyTask>,
    onToggleTaskComplete: (StudyTask) -> Unit,
    onOpenEmergencyUnlock: () -> Unit
) {
    // Strictly prevent exiting active focus lock with system Back gesture/button
    BackHandler(enabled = true) {
        // Locked — user must wait for completion or complete Peer Face + 6-Digit Emergency Unlock
    }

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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Lock Status Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Strict focus lock active",
                                tint = if (isBreak) EmeraldShield else CoralFocus,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBreak) "BREAK • LOCK ACTIVE" else "STRICT LOCK ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PearlInk,
                                letterSpacing = 0.9.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ElevatedIndigoCard.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SoftIndigoBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = RoyalViolet,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${session.blockedAppAttempts} blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = PearlInk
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
                    Spacer(modifier = Modifier.height(16.dp))

                    // Current Focus Task Title
                    Text(
                        text = session.activeTaskTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PearlInk,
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
                            color = if (isBreak) EmeraldShield else MutedLavenderInk
                        )
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    // Hero Glowing Countdown Ring
                    FocusProgressRing(
                        progress = ringProgress,
                        isBreak = isBreak,
                        size = 278.dp
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "TIME REMAINING",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedLavenderInk,
                                letterSpacing = 1.6.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = FocusMonitorService.formatDuration(session.remainingMs),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (session.remainingMs >= 3600_000L) 38.sp else 48.sp,
                                color = PearlInk,
                                modifier = Modifier.testTag("active_timer_text")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = MutedLavenderInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${session.blockedNotifications} alerts silenced",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavenderInk
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    // Study Checklist inside Active Focus (stay productive without leaving Focus!)
                    if (activeTaskList.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = ElevatedIndigoCard.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, SoftIndigoBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (task.isCompleted) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.RadioButtonUnchecked
                                            },
                                            contentDescription = "Toggle task completion",
                                            tint = if (task.isCompleted) EmeraldShield else RoyalViolet,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PearlInk,
                                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                // Sole Exit Mechanism: Peer Face Scan + 6-Digit Screen Code
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenEmergencyUnlock)
                        .testTag("emergency_stop_button"),
                    shape = RoundedCornerShape(20.dp),
                    color = CoralContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, CoralFocus.copy(alpha = 0.45f))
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CoralFocus.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FaceRetouchingNatural,
                                contentDescription = null,
                                tint = CoralFocus,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Emergency Stop Focus",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PearlInk
                            )
                            Text(
                                text = "Requires another person's face + 6-digit code",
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
