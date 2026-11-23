package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.MutedLavenderInk
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SoftIndigoBorder

private val STUDY_SUBJECTS = listOf("General", "Math", "Science", "Reading", "Coding", "Exam")
private val QUICK_TEMPLATES = listOf(
    "Revise Chapter Notes" to "Reading",
    "Solve Practice Problems" to "Math",
    "Mock Exam Revision" to "Exam"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    tasks: List<StudyTask>,
    selectedTaskId: Long?,
    onAddTask: (title: String, subject: String, estimatedPomodoros: Int, priority: Int) -> Unit,
    onUpdateTask: (StudyTask) -> Unit,
    onToggleComplete: (StudyTask) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onClearCompleted: () -> Unit,
    onFocusTask: (StudyTask) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var showCompleted by remember { mutableStateOf(false) }

    // 1-Tap Quick-Add inline state (zero modal friction!)
    var quickTitle by remember { mutableStateOf("") }
    var showQuickOptions by remember { mutableStateOf(false) }
    var quickSubject by remember { mutableStateOf("General") }
    var quickPomodoros by remember { mutableIntStateOf(1) }
    var quickPriority by remember { mutableIntStateOf(1) }

    var editingTask by remember { mutableStateOf<StudyTask?>(null) }

    val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }
    val visibleTasks = if (showCompleted) completedTasks else activeTasks
    val completionFraction = if (tasks.isEmpty()) 0f else completedTasks.size.toFloat() / tasks.size.toFloat()

    fun submitQuickTask() {
        val trimmed = quickTitle.trim()
        if (trimmed.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onAddTask(trimmed, quickSubject, quickPomodoros, quickPriority)
        quickTitle = ""
        showQuickOptions = false
        showCompleted = false
    }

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
            // Clean Header + Progress Pill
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
                        text = if (tasks.isEmpty()) {
                            "Add a goal in 1 tap and start Focus"
                        } else {
                            "${activeTasks.size} to do • ${completedTasks.size} completed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavenderInk
                    )
                }

                if (tasks.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EmeraldContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${completedTasks.size}/${tasks.size} done",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldShield,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (tasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { completionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = EmeraldShield,
                    trackColor = ElevatedIndigoCard
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1-Tap Quick-Add Card (Instant task entry without opening a dialog)
            GlassObsidianCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickTitle,
                            onValueChange = { quickTitle = it },
                            placeholder = { Text("Add a study task...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitQuickTask() }),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showQuickOptions = !showQuickOptions },
                                    modifier = Modifier.testTag("task_quick_options_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Task options",
                                        tint = if (showQuickOptions) RoyalViolet else MutedLavenderInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RoyalViolet,
                                unfocusedBorderColor = SoftIndigoBorder,
                                focusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.72f),
                                unfocusedContainerColor = ElevatedIndigoCard.copy(alpha = 0.55f),
                                focusedTextColor = PearlInk,
                                unfocusedTextColor = PearlInk
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_task_input")
                        )

                        val canAdd = quickTitle.isNotBlank()
                        Surface(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = canAdd) { submitQuickTask() }
                                .testTag("add_task_fab"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (canAdd) RoyalViolet else ElevatedIndigoCard,
                            border = BorderStroke(
                                1.dp,
                                if (canAdd) RoyalViolet else SoftIndigoBorder
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add study task",
                                    tint = if (canAdd) Color.White else MutedLavenderInk,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Expandable optional details (Subject, Pomodoros, Priority) — stays hidden until needed
                    AnimatedVisibility(visible = showQuickOptions) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(STUDY_SUBJECTS) { item ->
                                    val selected = item == quickSubject
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { quickSubject = item },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) RoyalViolet else ElevatedIndigoCard,
                                        border = BorderStroke(1.dp, if (selected) RoyalViolet else SoftIndigoBorder)
                                    ) {
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else MutedLavenderInk,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Priority compact chips
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "Low", 1 to "Med", 2 to "High").forEach { (level, label) ->
                                        val selected = quickPriority == level
                                        val tint = when (level) {
                                            2 -> CoralFocus
                                            1 -> GoldArrow
                                            else -> EmeraldShield
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { quickPriority = level },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) tint.copy(alpha = 0.24f) else ElevatedIndigoCard,
                                            border = BorderStroke(1.dp, if (selected) tint else SoftIndigoBorder)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) PearlInk else MutedLavenderInk,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                // Pomodoros compact stepper
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .clickable { quickPomodoros = (quickPomodoros - 1).coerceAtLeast(1) },
                                        color = ElevatedIndigoCard
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("-", color = PearlInk, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text(
                                        text = "${quickPomodoros}x",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = PearlInk
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .clickable { quickPomodoros = (quickPomodoros + 1).coerceAtMost(8) },
                                        color = RoyalViolet.copy(alpha = 0.28f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("+", color = PearlInk, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active / Done Filter Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ElevatedIndigoCard)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterSegmentButton(
                    label = "To Do (${activeTasks.size})",
                    selected = !showCompleted,
                    onClick = { showCompleted = false },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tasks_filter_active")
                )
                FilterSegmentButton(
                    label = "Completed (${completedTasks.size})",
                    selected = showCompleted,
                    onClick = { showCompleted = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tasks_filter_done")
                )
            }

            if (showCompleted && completedTasks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.testTag("clear_completed_tasks_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = CoralFocus,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clear Completed",
                            style = MaterialTheme.typography.labelMedium,
                            color = CoralFocus,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (visibleTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(RoyalViolet.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FactCheck,
                                contentDescription = null,
                                tint = RoyalViolet,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (showCompleted) "No completed tasks yet" else "What will you study today?",
                            style = MaterialTheme.typography.titleMedium,
                            color = PearlInk,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (showCompleted) {
                                "Check off tasks as you finish them to track progress."
                            } else {
                                "Type a task above or tap a quick starter below:"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedLavenderInk,
                            textAlign = TextAlign.Center
                        )

                        if (!showCompleted) {
                            Spacer(modifier = Modifier.height(14.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QUICK_TEMPLATES.forEach { (templateTitle, templateSubject) ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onAddTask(templateTitle, templateSubject, 1, 1)
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = ElevatedIndigoCard,
                                        border = BorderStroke(1.dp, SoftIndigoBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = RoyalViolet,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = templateTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PearlInk
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    items(visibleTasks, key = { it.id }) { task ->
                        SimpleStudyTaskCard(
                            task = task,
                            isSelectedForFocus = task.id == selectedTaskId,
                            onToggleComplete = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleComplete(task)
                            },
                            onEdit = { editingTask = task },
                            onDelete = { onDeleteTask(task.id) },
                            onFocus = { onFocusTask(task) }
                        )
                    }
                }
            }
        }
    }

    editingTask?.let { taskToEdit ->
        EditStudyTaskDialog(
            task = taskToEdit,
            onDismiss = { editingTask = null },
            onSave = { updated ->
                onUpdateTask(updated)
                editingTask = null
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
            .padding(vertical = 10.dp, horizontal = 8.dp),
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
private fun SimpleStudyTaskCard(
    task: StudyTask,
    isSelectedForFocus: Boolean,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFocus: () -> Unit
) {
    val priorityColor = when (task.priority) {
        2 -> CoralFocus
        1 -> GoldArrow
        else -> EmeraldShield
    }

    GlassObsidianCard(
        cornerRadius = 20.dp,
        accentBorderColor = if (isSelectedForFocus && !task.isCompleted) RoyalViolet else null,
        containerColor = ElevatedIndigoCard,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleComplete)
            .testTag("task_item_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleComplete,
                    modifier = Modifier.size(44.dp)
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
                    Spacer(modifier = Modifier.height(5.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(priorityColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = task.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedLavenderInk
                            )
                        }
                        Text(
                            text = "• ${task.completedPomodoros}/${task.estimatedPomodoros} sessions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedLavenderInk
                        )
                    }
                }
            }

            // Clear bottom action bar: Focus pill + Edit + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!task.isCompleted) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onFocus)
                            .testTag("focus_task_${task.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = RoyalViolet.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = PearlInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSelectedForFocus) "Selected for Focus" else "Focus",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PearlInk
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit task",
                            tint = MutedLavenderInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete task",
                            tint = MutedLavenderInk,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditStudyTaskDialog(
    task: StudyTask,
    onDismiss: () -> Unit,
    onSave: (StudyTask) -> Unit
) {
    var title by remember { mutableStateOf(task.title) }
    var subject by remember { mutableStateOf(task.subject) }
    var estimatedPomodoros by remember { mutableIntStateOf(task.estimatedPomodoros) }
    var priority by remember { mutableIntStateOf(task.priority) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepIndigoSurface,
        titleContentColor = PearlInk,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Edit Task", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RoyalViolet,
                        unfocusedBorderColor = SoftIndigoBorder,
                        focusedTextColor = PearlInk,
                        unfocusedTextColor = PearlInk
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sessions", style = MaterialTheme.typography.labelMedium, color = MutedLavenderInk)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { estimatedPomodoros = (estimatedPomodoros - 1).coerceAtLeast(1) },
                            color = ElevatedIndigoCard
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("-", color = PearlInk, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("$estimatedPomodoros", style = MaterialTheme.typography.titleMedium, color = PearlInk)
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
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
                            border = BorderStroke(1.dp, if (selected) RoyalViolet else SoftIndigoBorder)
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) PearlInk else MutedLavenderInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            FocusGradientButton(
                text = "Save",
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        task.copy(
                            title = title.trim(),
                            subject = subject,
                            estimatedPomodoros = estimatedPomodoros,
                            priority = priority
                        )
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedLavenderInk)
            }
        }
    )
}
