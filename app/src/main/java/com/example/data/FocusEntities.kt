package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_tasks")
data class StudyTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subject: String = "General",
    val estimatedPomodoros: Int = 2,
    val completedPomodoros: Int = 0,
    val isCompleted: Boolean = false,
    val priority: Int = 1, // 0 = Low, 1 = Medium, 2 = High
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_session_logs")
data class FocusSessionLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskTitle: String,
    val plannedDurationMinutes: Int,
    val actualDurationMinutes: Int,
    val completedNaturally: Boolean,
    val blockedAppAttempts: Int,
    val blockedNotifications: Int,
    val startedAt: Long,
    val endedAt: Long
)

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isBlocked: Boolean = true,
    val isWhitelistedForStudy: Boolean = false
)
