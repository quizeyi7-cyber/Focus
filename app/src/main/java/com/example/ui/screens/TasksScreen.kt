package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudyTask
import com.example.ui.components.FocusGradientButton
import com.example.ui.components.GlassObsidianCard
import com.example.ui.components.iosSpringClick
import com.example.ui.theme.LocalFocusPalette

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
    val palette = LocalFocusPalette.current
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

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactScreen = maxWidth < 360.dp
        val isLargeScreen = maxWidth >= 600.dp
        val horizontalPad = when {
            isCompactScreen -> 12.dp
            isLargeScreen -> 24.dp
            else -> 18.dp
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLargeScreen) 720.dp else 620.dp)
                .padding(horizontal = horizontalPad, vertical = 12.dp)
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
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tasks.isEmpty()) {
                            "Add a goal and start focusing"
                        } else {
                            "${activeTasks.size} to do • ${completedTasks.size} done"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }

                if (tasks.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.emeraldContainer.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, palette.emerald.copy(alpha = 0.34f))
                    ) {
                        Text(
                            text = "${completedTasks.size}/${tasks.size} done",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.emerald,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (tasks.isNotEmpty()) {
                val animatedCompletion by animateFloatAsState(
                    targetValue = completionFraction,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "taskCompletionSpring"
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { animatedCompletion },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = palette.emerald,
                    trackColor = palette.elevated
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1-Tap Quick-Add Card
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
                            placeholder = {
                                Text(
                                    text = "Add a study task...",
                                    color = palette.inkSubtle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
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
                                        tint = if (showQuickOptions) palette.accent else palette.inkSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.border,
                                focusedContainerColor = palette.surface.copy(alpha = 0.85f),
                                unfocusedContainerColor = palette.elevated.copy(alpha = 0.72f),
                                focusedTextColor = palette.inkPrimary,
                                unfocusedTextColor = palette.inkPrimary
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
                                .iosSpringClick(enabled = canAdd) { submitQuickTask() }
                                .testTag("add_task_fab"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (canAdd) palette.accent else palette.elevated,
                            border = BorderStroke(
                                1.dp,
                                if (canAdd) palette.accent else palette.border
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add study task",
                                    tint = if (canAdd) Color.White else palette.inkSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Expandable optional details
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
                                        color = if (selected) palette.accent else palette.elevated,
                                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                                    ) {
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else palette.inkSecondary,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "Low", 1 to "Med", 2 to "High").forEach { (level, label) ->
                                        val selected = quickPriority == level
                                        val tint = when (level) {
                                            2 -> palette.coral
                                            1 -> palette.gold
                                            else -> palette.emerald
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .iosSpringClick { quickPriority = level },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) tint.copy(alpha = 0.22f) else palette.elevated,
                                            border = BorderStroke(1.dp, if (selected) tint else palette.border)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) palette.inkPrimary else palette.inkSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .iosSpringClick { quickPomodoros = (quickPomodoros - 1).coerceAtLeast(1) },
                                        color = palette.elevated,
                                        border = BorderStroke(1.dp, palette.border)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("-", color = palette.inkPrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text(
                                        text = "${quickPomodoros}x",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .iosSpringClick { quickPomodoros = (quickPomodoros + 1).coerceAtMost(8) },
                                        color = palette.accent.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("+", color = palette.inkPrimary, fontWeight = FontWeight.Bold)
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
                    .background(palette.elevated)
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
                            tint = palette.coral,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clear Completed",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.coral,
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
                                .background(palette.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FactCheck,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (showCompleted) "No completed tasks yet" else "What will you study today?",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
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
                            color = palette.inkSecondary,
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
                                            .iosSpringClick {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onAddTask(templateTitle, templateSubject, 1, 1)
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = templateTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.inkPrimary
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
    val palette = LocalFocusPalette.current
    val fontScale = LocalDensity.current.fontScale
    val animatedBg by animateColorAsState(
        targetValue = if (selected) palette.accent else Color.Transparent,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "taskSegmentBgSpring"
    )
    val animatedTextColor by animateColorAsState(
        targetValue = if (selected) Color.White else palette.inkSecondary,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "taskSegmentTextSpring"
    )
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(animatedBg)
            .iosSpringClick(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = (13f / fontScale.coerceAtLeast(1f)).coerceIn(10.5f, 13.5f).sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = animatedTextColor,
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
    val palette = LocalFocusPalette.current
    val priorityColor = when (task.priority) {
        2 -> palette.coral
        1 -> palette.gold
        else -> palette.emerald
    }

    GlassObsidianCard(
        cornerRadius = 20.dp,
        accentBorderColor = if (isSelectedForFocus && !task.isCompleted) palette.accent else null,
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
                        tint = if (task.isCompleted) palette.emerald else palette.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (task.isCompleted) palette.inkSecondary else palette.inkPrimary,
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
                                color = palette.inkSecondary
                            )
                        }
                        Text(
                            text = "• ${task.completedPomodoros}/${task.estimatedPomodoros} sessions",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val taskPomoFraction = if (task.isCompleted) {
                        1f
                    } else {
                        (task.completedPomodoros.toFloat() / task.estimatedPomodoros.coerceAtLeast(1).toFloat())
                            .coerceIn(0.06f, 1f)
                    }
                    LinearProgressIndicator(
                        progress = { taskPomoFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = if (task.isCompleted) palette.emerald else palette.accent,
                        trackColor = palette.elevated
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!task.isCompleted) {
                    val focusBtnShape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(focusBtnShape)
                            .background(palette.accent.copy(alpha = if (palette.isLight) 0.14f else 0.22f))
                            .border(1.dp, palette.accent.copy(alpha = 0.38f), focusBtnShape)
                            .iosSpringClick(onClick = onFocus)
                            .testTag("focus_task_${task.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (palette.isLight) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSelectedForFocus) "Active Task" else "Focus",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (palette.isLight) palette.accent else palette.inkPrimary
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
                            tint = palette.inkSecondary,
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
                            tint = palette.inkSecondary,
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
    val palette = LocalFocusPalette.current
    var title by remember { mutableStateOf(task.title) }
    var subject by remember { mutableStateOf(task.subject) }
    var estimatedPomodoros by remember { mutableIntStateOf(task.estimatedPomodoros) }
    var priority by remember { mutableIntStateOf(task.priority) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.inkPrimary,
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
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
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
                            color = if (selected) palette.accent else palette.elevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else palette.inkSecondary,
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
                    Text("Sessions", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .iosSpringClick { estimatedPomodoros = (estimatedPomodoros - 1).coerceAtLeast(1) },
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("-", color = palette.inkPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("$estimatedPomodoros", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .iosSpringClick { estimatedPomodoros = (estimatedPomodoros + 1).coerceAtMost(10) },
                            color = palette.accent.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.40f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("+", color = palette.inkPrimary, fontWeight = FontWeight.Bold)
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
                            color = if (selected) palette.accent.copy(alpha = 0.22f) else palette.elevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.inkPrimary else palette.inkSecondary,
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
                Text("Cancel", color = palette.inkSecondary)
            }
        }
    )
}
