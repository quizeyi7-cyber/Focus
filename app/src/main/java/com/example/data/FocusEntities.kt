package com.example.data

data class StudyTask(
    val id: Long = 0,
    val title: String,
    val subject: String = "General",
    val estimatedPomodoros: Int = 2,
    val completedPomodoros: Int = 0,
    val isCompleted: Boolean = false,
    val priority: Int = 1, // 0 = Low, 1 = Medium, 2 = High
    val createdAt: Long = System.currentTimeMillis()
)

data class FocusSessionLog(
    val id: Long = 0,
    val taskTitle: String,
    val plannedDurationMinutes: Int,
    val actualDurationMinutes: Int,
    val completedNaturally: Boolean,
    val blockedAppAttempts: Int,
    val blockedNotifications: Int,
    val startedAt: Long,
    val endedAt: Long
)

data class BlockedAppEntity(
    val packageName: String,
    val appName: String,
    val isBlocked: Boolean = true,
    val isWhitelistedForStudy: Boolean = false
)
