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
        subject: String,
        estimatedPomodoros: Int,
        priority: Int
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

    suspend fun logSession(log: FocusSessionLog) {
        sessionLogDao.insertSessionLog(log)
    }

    suspend fun setAppBlocked(app: InstalledAppInfo, blocked: Boolean) {
        blockedAppDao.upsertApp(
            BlockedAppEntity(
                packageName = app.packageName,
                appName = app.label,
                isBlocked = blocked,
                isWhitelistedForStudy = if (blocked) false else app.isWhitelistedForStudy
            )
        )
        val current = lockStore.getBlockedPackages().toMutableSet()
        if (blocked) current.add(app.packageName) else current.remove(app.packageName)
        lockStore.setBlockedPackages(current)
    }

    suspend fun setAppWhitelisted(app: InstalledAppInfo, whitelisted: Boolean) {
        blockedAppDao.upsertApp(
            BlockedAppEntity(
                packageName = app.packageName,
                appName = app.label,
                isBlocked = if (whitelisted) false else app.isBlocked,
                isWhitelistedForStudy = whitelisted
            )
        )
        val currentWhite = lockStore.getWhitelistedPackages().toMutableSet()
        if (whitelisted) currentWhite.add(app.packageName) else currentWhite.remove(app.packageName)
        lockStore.setWhitelistedPackages(currentWhite)
    }

    suspend fun blockCategory(apps: List<InstalledAppInfo>, category: String, blocked: Boolean) {
        val matching = apps.filter { it.category == category }
        val current = lockStore.getBlockedPackages().toMutableSet()
        val entities = matching.map { app ->
            if (blocked) current.add(app.packageName) else current.remove(app.packageName)
            BlockedAppEntity(
                packageName = app.packageName,
                appName = app.label,
                isBlocked = blocked,
                isWhitelistedForStudy = if (blocked) false else app.isWhitelistedForStudy
            )
        }
        blockedAppDao.upsertAll(entities)
        lockStore.setBlockedPackages(current)
    }

    suspend fun syncDefaultDistractionsIfEmpty(apps: List<InstalledAppInfo>) {
        if (lockStore.getBlockedPackages().isNotEmpty()) return
        val defaults = apps.filter { appsProvider.isCommonDistraction(it.packageName, it.label) }
        if (defaults.isEmpty()) return
        val pkgSet = defaults.map { it.packageName }.toSet()
        lockStore.setBlockedPackages(pkgSet)
        blockedAppDao.upsertAll(
            defaults.map {
                BlockedAppEntity(
                    packageName = it.packageName,
                    appName = it.label,
                    isBlocked = true,
                    isWhitelistedForStudy = false
                )
            }
        )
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
