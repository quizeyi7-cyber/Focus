package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudyTask
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElevatedIndigoCard
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder

private val STUDY_SUBJECTS = listOf("General", "Math", "Science", "Reading", "Coding", "Exam")

@Composable
fun TasksScreen(
    tasks: List<StudyTask>,
    selectedTaskId: Long?,
    onAddTask: (title: String, subject: String, estimatedPomodoros: Int, priority: Int) -> Unit,
    onToggleComplete: (StudyTask) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onFocusTask: (StudyTask) -> Unit
) {
    var showCompleted by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }
    val visibleTasks = if (showCompleted) completedTasks else activeTasks

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Study Tasks",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PearlInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${activeTasks.size} remaining • ${completedTasks.size} completed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavenderInk
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = RoyalViolet,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("add_task_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add study task"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Filter Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ElevatedIndigoCard)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterSegmentButton(
                    label = "Active (${activeTasks.size})",
                    selected = !showCompleted,
                    onClick = { showCompleted = false },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tasks_filter_active")
                )
                FilterSegmentButton(
                    label = "Done (${completedTasks.size})",
                    selected = showCompleted,
                    onClick = { showCompleted = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tasks_filter_done")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (visibleTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(RoyalViolet.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FactCheck,
                                contentDescription = null,
                                tint = RoyalViolet,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (showCompleted) "No completed tasks yet" else "Plan your study goals",
                            style = MaterialTheme.typography.titleMedium,
                            color = PearlInk,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (showCompleted) {
                                "Finish a study task to see your progress here."
                            } else {
                                "Tap + to add chapters, problem sets, or exam revisions and lock in with Focus."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedLavenderInk,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(visibleTasks, key = { it.id }) { task ->
                        StudyTaskCard(
                            task = task,
                            isSelectedForFocus = task.id == selectedTaskId,
                            onToggleComplete = { onToggleComplete(task) },
                            onDelete = { onDeleteTask(task.id) },
                            onFocus = { onFocusTask(task) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddStudyTaskDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, subject, poms, priority ->
                onAddTask(title, subject, poms, priority)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun FilterSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) RoyalViolet else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MutedLavenderInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyTaskCard(
    task: StudyTask,
    isSelectedForFocus: Boolean,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit,
    onFocus: () -> Unit
) {
    val priorityColor = when (task.priority) {
        2 -> CoralFocus
        1 -> GoldArrow
        else -> EmeraldShield
    }

    GlassObsidianCard(
        cornerRadius = 22.dp,
        accentBorderColor = if (isSelectedForFocus && !task.isCompleted) RoyalViolet else null,
        containerColor = ElevatedIndigoCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (task.isCompleted) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = "Mark task complete",
                    tint = if (task.isCompleted) EmeraldShield else RoyalViolet,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (task.isCompleted) MutedLavenderInk else PearlInk,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(priorityColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = RoyalViolet.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = task.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = PearlInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "${task.completedPomodoros}/${task.estimatedPomodoros} pomodoros",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedLavenderInk
                    )
                }
            }

            if (!task.isCompleted) {
                IconButton(
                    onClick = onFocus,
                    modifier = Modifier
                        .size(48.dp)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(RoyalViolet.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Focus on this task",
                        tint = PearlInk,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete task",
                    tint = MutedLavenderInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AddStudyTaskDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, estimatedPomodoros: Int, priority: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("General") }
    var estimatedPomodoros by remember { mutableIntStateOf(2) }
    var priority by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepIndigoSurface,
        titleContentColor = PearlInk,
        shape = RoundedCornerShape(26.dp),
        title = { Text("New Study Task", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What will you study?") },
                    placeholder = { Text("e.g. Calculus Chapter 4 practice") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RoyalViolet,
                        unfocusedBorderColor = SoftIndigoBorder,
                        focusedTextColor = PearlInk,
                        unfocusedTextColor = PearlInk,
                        focusedLabelColor = RoyalViolet,
                        unfocusedLabelColor = MutedLavenderInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_task_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Subject",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedLavenderInk
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(STUDY_SUBJECTS) { item ->
                            val selected = item == subject
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { subject = item },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) RoyalViolet else ElevatedIndigoCard
                            ) {
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else MutedLavenderInk,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pomodoros",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedLavenderInk,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { estimatedPomodoros = (estimatedPomodoros - 1).coerceAtLeast(1) },
                            color = ElevatedIndigoCard
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("-", color = PearlInk, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "$estimatedPomodoros",
                            style = MaterialTheme.typography.titleMedium,
                            color = PearlInk
                        )
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { estimatedPomodoros = (estimatedPomodoros + 1).coerceAtMost(10) },
                            color = RoyalViolet.copy(alpha = 0.28f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("+", color = PearlInk, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Low", 1 to "Medium", 2 to "High").forEach { (level, name) ->
                        val selected = priority == level
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { priority = level },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) RoyalViolet.copy(alpha = 0.28f) else ElevatedIndigoCard,
                            border = BorderStroke(
                                1.dp,
                                if (selected) RoyalViolet else SoftIndigoBorder
                            )
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) PearlInk else MutedLavenderInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.padding(vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            FocusGradientButton(
                text = "Add Task",
                enabled = title.isNotBlank(),
                onClick = { onSave(title, subject, estimatedPomodoros, priority) },
                modifier = Modifier.testTag("save_task_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedLavenderInk)
            }
        }
    )
}
