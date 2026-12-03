package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.Calendar

class FocusRepository(private val context: Context) {

    private val database by lazy { FocusDatabase.getInstance(context) }
    private val taskDao by lazy { database.studyTaskDao() }
    private val sessionLogDao by lazy { database.focusSessionLogDao() }
    private val blockedAppDao by lazy { database.blockedAppDao() }

    val lockStore = FocusLockStore(context)
    val appsProvider = InstalledAppsProvider(context)

    val allTasks: Flow<List<StudyTask>> = flow {
        emitAll(taskDao.observeAllTasks())
    }.flowOn(Dispatchers.IO)

    val recentSessions: Flow<List<FocusSessionLog>> = flow {
        emitAll(sessionLogDao.observeRecentSessions())
    }.flowOn(Dispatchers.IO)

    val blockedAppsEntities: Flow<List<BlockedAppEntity>> = flow {
        emitAll(blockedAppDao.observeBlockedApps())
    }.flowOn(Dispatchers.IO)

    fun observeTodayFocusMinutes(): Flow<Int> = flow {
        emitAll(sessionLogDao.observeMinutesSince(startOfTodayMillis()))
    }.flowOn(Dispatchers.IO)

    fun observeTodayCompletedSessions(): Flow<Int> = flow {
        emitAll(sessionLogDao.observeCompletedCountSince(startOfTodayMillis()))
    }.flowOn(Dispatchers.IO)

    suspend fun addTask(
        title: String,
        subject: String = "General",
        estimatedPomodoros: Int = 1,
        priority: Int = 1
    ) = withContext(Dispatchers.IO) {
        taskDao.insertTask(
            StudyTask(
                title = title.trim(),
                subject = subject,
                estimatedPomodoros = estimatedPomodoros.coerceIn(1, 12),
                priority = priority.coerceIn(0, 2)
            )
        )
    }

    suspend fun updateTask(task: StudyTask) = withContext(Dispatchers.IO) {
        taskDao.updateTask(task)
    }

    suspend fun toggleTaskComplete(task: StudyTask) = withContext(Dispatchers.IO) {
        taskDao.setTaskCompleted(task.id, !task.isCompleted)
    }

    suspend fun incrementTaskPomodoro(taskId: Long) = withContext(Dispatchers.IO) {
        if (taskId > 0L) {
            taskDao.incrementTaskPomodoro(taskId)
        }
    }

    suspend fun deleteTask(taskId: Long) = withContext(Dispatchers.IO) {
        taskDao.deleteTask(taskId)
    }

    suspend fun deleteCompletedTasks() = withContext(Dispatchers.IO) {
        taskDao.deleteCompletedTasks()
    }

    suspend fun logSession(log: FocusSessionLog) = withContext(Dispatchers.IO) {
        sessionLogDao.insertSessionLog(log)
    }

    /**
     * Single source of truth for Allow / Block state:
     * allowed = true  -> app manually enabled for use during Focus
     * allowed = false -> app blocked during Focus (default for all apps)
     */
    suspend fun setAppAllowed(app: InstalledAppInfo, allowed: Boolean) = withContext(Dispatchers.IO) {
        val effectiveAllowed = if (app.isExternalBrowser) false else allowed
        val currentAllowed = lockStore.getAllowedPackages().toMutableSet()
        if (effectiveAllowed) {
            currentAllowed.add(app.packageName)
        } else {
            currentAllowed.remove(app.packageName)
        }
        lockStore.setAllowedPackages(currentAllowed)
        blockedAppDao.upsertApp(
            BlockedAppEntity(
                packageName = app.packageName,
                appName = app.label,
                isBlocked = !effectiveAllowed,
                isWhitelistedForStudy = effectiveAllowed
            )
        )
    }

    suspend fun setCategoryAllowed(apps: List<InstalledAppInfo>, category: String, allowed: Boolean) =
        withContext(Dispatchers.IO) {
            val matching = apps.filter { it.category == category }
            if (matching.isEmpty()) return@withContext
            val currentAllowed = lockStore.getAllowedPackages().toMutableSet()
            val entities = matching.map { app ->
                val effectiveAllowed = if (app.isExternalBrowser) false else allowed
                if (effectiveAllowed) currentAllowed.add(app.packageName) else currentAllowed.remove(app.packageName)
                BlockedAppEntity(
                    packageName = app.packageName,
                    appName = app.label,
                    isBlocked = !effectiveAllowed,
                    isWhitelistedForStudy = effectiveAllowed
                )
            }
            lockStore.setAllowedPackages(currentAllowed)
            blockedAppDao.upsertAll(entities)
        }

    /**
     * Synchronizes and cross-heals the user's allowed study apps across Device-Protected SharedPreferences,
     * Credential-Protected SharedPreferences, and the SQLite `blocked_apps` table so a device restart or
     * OEM storage cleaner never wipes out the user's allowed apps.
     */
    suspend fun syncAndGetAllowedPackages(): Set<String> = withContext(Dispatchers.IO) {
        val fromStore = lockStore.getAllowedPackages()
        val fromDb = try {
            blockedAppDao.getWhitelistedPackageNames()
        } catch (_: Exception) {
            emptySet()
        }
        val merged = HashSet<String>(fromStore.size + fromDb.size)
        for (pkg in fromStore) {
            if (pkg.isNotBlank() && !com.example.system.StudyBrowserFilter.isExternalBrowserPackage(pkg)) {
                merged.add(pkg)
            }
        }
        for (pkg in fromDb) {
            if (pkg.isNotBlank() && !com.example.system.StudyBrowserFilter.isExternalBrowserPackage(pkg)) {
                merged.add(pkg)
            }
        }
        if (merged != fromStore && merged.isNotEmpty()) {
            lockStore.setAllowedPackages(merged)
        }
        merged
    }

    suspend fun blockAllApps(apps: List<InstalledAppInfo>) = withContext(Dispatchers.IO) {
        lockStore.setAllowedPackages(emptySet())
        try {
            blockedAppDao.clearAllWhitelisted()
        } catch (_: Exception) {
        }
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
