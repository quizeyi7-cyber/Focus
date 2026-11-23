package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class FocusRepository(context: Context) {

    private val database = FocusDatabase.getInstance(context)
    private val taskDao = database.studyTaskDao()
    private val sessionLogDao = database.focusSessionLogDao()
    private val blockedAppDao = database.blockedAppDao()
    val lockStore = FocusLockStore(context)
    val appsProvider = InstalledAppsProvider(context)

    val allTasks: Flow<List<StudyTask>> = taskDao.observeAllTasks()
    val recentSessions: Flow<List<FocusSessionLog>> = sessionLogDao.observeRecentSessions()
    val blockedAppsEntities: Flow<List<BlockedAppEntity>> = blockedAppDao.observeBlockedApps()

    fun observeTodayFocusMinutes(): Flow<Int> = sessionLogDao.observeMinutesSince(startOfTodayMillis())

    fun observeTodayCompletedSessions(): Flow<Int> =
        sessionLogDao.observeCompletedCountSince(startOfTodayMillis())

    suspend fun addTask(
        title: String,
        subject: String = "General",
        estimatedPomodoros: Int = 1,
        priority: Int = 1
    ) {
        taskDao.insertTask(
            StudyTask(
                title = title.trim(),
                subject = subject,
                estimatedPomodoros = estimatedPomodoros.coerceIn(1, 12),
                priority = priority.coerceIn(0, 2)
            )
        )
    }

    suspend fun updateTask(task: StudyTask) {
        taskDao.updateTask(task)
    }

    suspend fun toggleTaskComplete(task: StudyTask) {
        taskDao.setTaskCompleted(task.id, !task.isCompleted)
    }

    suspend fun incrementTaskPomodoro(taskId: Long) {
        if (taskId > 0L) {
            taskDao.incrementTaskPomodoro(taskId)
        }
    }

    suspend fun deleteTask(taskId: Long) {
        taskDao.deleteTask(taskId)
    }

    suspend fun deleteCompletedTasks() {
        taskDao.deleteCompletedTasks()
    }

    suspend fun logSession(log: FocusSessionLog) {
        sessionLogDao.insertSessionLog(log)
    }

    /**
     * Single source of truth for Allow / Block state:
     * allowed = true  -> app manually enabled for use during Focus
     * allowed = false -> app blocked during Focus (default for all apps)
     */
    suspend fun setAppAllowed(app: InstalledAppInfo, allowed: Boolean) {
        val currentAllowed = lockStore.getAllowedPackages().toMutableSet()
        if (allowed) {
            currentAllowed.add(app.packageName)
        } else {
            currentAllowed.remove(app.packageName)
        }
        lockStore.setAllowedPackages(currentAllowed)
        blockedAppDao.upsertApp(
            BlockedAppEntity(
                packageName = app.packageName,
                appName = app.label,
                isBlocked = !allowed,
                isWhitelistedForStudy = allowed
            )
        )
    }

    suspend fun setCategoryAllowed(apps: List<InstalledAppInfo>, category: String, allowed: Boolean) {
        val matching = apps.filter { it.category == category }
        if (matching.isEmpty()) return
        val currentAllowed = lockStore.getAllowedPackages().toMutableSet()
        val entities = matching.map { app ->
            if (allowed) currentAllowed.add(app.packageName) else currentAllowed.remove(app.packageName)
            BlockedAppEntity(
                packageName = app.packageName,
                appName = app.label,
                isBlocked = !allowed,
                isWhitelistedForStudy = allowed
            )
        }
        lockStore.setAllowedPackages(currentAllowed)
        blockedAppDao.upsertAll(entities)
    }

    suspend fun blockAllApps(apps: List<InstalledAppInfo>) {
        lockStore.setAllowedPackages(emptySet())
        if (apps.isNotEmpty()) {
            blockedAppDao.upsertAll(
                apps.map { app ->
                    BlockedAppEntity(
                        packageName = app.packageName,
                        appName = app.label,
                        isBlocked = true,
                        isWhitelistedForStudy = false
                    )
                }
            )
        }
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
