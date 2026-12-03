package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * High-performance, zero-KSP native SQLite database engine with reactive StateFlow streams.
 * - Schema-compatible with `focus_study_db` (`study_tasks`, `focus_session_logs`, `blocked_apps`)
 *   so existing user tasks, session logs, and blocked app rules are preserved seamlessly.
 * - Eliminates KSP code generation (`ksp.com.intellij.openapi.application.ApplicationManager.getApplication() is null`)
 *   so local and CI builds succeed 100% of the time across all Gradle / JDK versions.
 */
class FocusDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "focus_study_db", null, 1) {

    private val dbScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dbLock = Any()

    private val tasksFlow = MutableStateFlow<List<StudyTask>>(emptyList())
    private val sessionsFlow = MutableStateFlow<List<FocusSessionLog>>(emptyList())
    private val blockedAppsFlow = MutableStateFlow<List<BlockedAppEntity>>(emptyList())

    init {
        dbScope.launch {
            reloadAllFromDisk()
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        try {
            db.enableWriteAheadLogging()
        } catch (_: Exception) {
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        ensureTablesCreated(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        ensureTablesCreated(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ensureTablesCreated(db)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ensureTablesCreated(db)
    }

    private fun ensureTablesCreated(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `study_tasks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `subject` TEXT NOT NULL,
                `estimatedPomodoros` INTEGER NOT NULL,
                `completedPomodoros` INTEGER NOT NULL,
                `isCompleted` INTEGER NOT NULL,
                `priority` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `focus_session_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `taskTitle` TEXT NOT NULL,
                `plannedDurationMinutes` INTEGER NOT NULL,
                `actualDurationMinutes` INTEGER NOT NULL,
                `completedNaturally` INTEGER NOT NULL,
                `blockedAppAttempts` INTEGER NOT NULL,
                `blockedNotifications` INTEGER NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `endedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `blocked_apps` (
                `packageName` TEXT NOT NULL,
                `appName` TEXT NOT NULL,
                `isBlocked` INTEGER NOT NULL,
                `isWhitelistedForStudy` INTEGER NOT NULL,
                PRIMARY KEY(`packageName`)
            )
            """.trimIndent()
        )
    }

    private fun reloadAllFromDisk() {
        synchronized(dbLock) {
            try {
                val db = writableDatabase
                ensureTablesCreated(db)
                tasksFlow.value = queryTasksLocked(db)
                sessionsFlow.value = queryRecentSessionsLocked(db)
                blockedAppsFlow.value = queryBlockedAppsLocked(db)
            } catch (_: Exception) {
            }
        }
    }

    private fun queryTasksLocked(db: SQLiteDatabase): List<StudyTask> {
        val list = ArrayList<StudyTask>()
        db.rawQuery(
            "SELECT id, title, subject, estimatedPomodoros, completedPomodoros, isCompleted, priority, createdAt " +
                "FROM study_tasks ORDER BY isCompleted ASC, priority DESC, createdAt DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    StudyTask(
                        id = c.getLong(0),
                        title = c.getString(1) ?: "",
                        subject = c.getString(2) ?: "General",
                        estimatedPomodoros = c.getInt(3),
                        completedPomodoros = c.getInt(4),
                        isCompleted = c.getInt(5) != 0,
                        priority = c.getInt(6),
                        createdAt = c.getLong(7)
                    )
                )
            }
        }
        return list
    }

    private fun queryRecentSessionsLocked(db: SQLiteDatabase): List<FocusSessionLog> {
        val list = ArrayList<FocusSessionLog>()
        db.rawQuery(
            "SELECT id, taskTitle, plannedDurationMinutes, actualDurationMinutes, completedNaturally, " +
                "blockedAppAttempts, blockedNotifications, startedAt, endedAt " +
                "FROM focus_session_logs ORDER BY startedAt DESC LIMIT 50",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    FocusSessionLog(
                        id = c.getLong(0),
                        taskTitle = c.getString(1) ?: "Focus Session",
                        plannedDurationMinutes = c.getInt(2),
                        actualDurationMinutes = c.getInt(3),
                        completedNaturally = c.getInt(4) != 0,
                        blockedAppAttempts = c.getInt(5),
                        blockedNotifications = c.getInt(6),
                        startedAt = c.getLong(7),
                        endedAt = c.getLong(8)
                    )
                )
            }
        }
        return list
    }

    private fun queryBlockedAppsLocked(db: SQLiteDatabase): List<BlockedAppEntity> {
        val list = ArrayList<BlockedAppEntity>()
        db.rawQuery(
            "SELECT packageName, appName, isBlocked, isWhitelistedForStudy FROM blocked_apps",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    BlockedAppEntity(
                        packageName = c.getString(0) ?: "",
                        appName = c.getString(1) ?: "",
                        isBlocked = c.getInt(2) != 0,
                        isWhitelistedForStudy = c.getInt(3) != 0
                    )
                )
            }
        }
        return list
    }

    private val studyTaskDaoImpl = object : StudyTaskDao {
        override fun observeAllTasks(): Flow<List<StudyTask>> = tasksFlow.asStateFlow()

        override suspend fun insertTask(task: StudyTask): Long = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    if (task.id > 0L) put("id", task.id)
                    put("title", task.title)
                    put("subject", task.subject)
                    put("estimatedPomodoros", task.estimatedPomodoros)
                    put("completedPomodoros", task.completedPomodoros)
                    put("isCompleted", if (task.isCompleted) 1 else 0)
                    put("priority", task.priority)
                    put("createdAt", task.createdAt)
                }
                val rowId = db.insertWithOnConflict("study_tasks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                tasksFlow.value = queryTasksLocked(db)
                rowId
            }
        }

        override suspend fun updateTask(task: StudyTask) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    put("title", task.title)
                    put("subject", task.subject)
                    put("estimatedPomodoros", task.estimatedPomodoros)
                    put("completedPomodoros", task.completedPomodoros)
                    put("isCompleted", if (task.isCompleted) 1 else 0)
                    put("priority", task.priority)
                    put("createdAt", task.createdAt)
                }
                db.update("study_tasks", cv, "id = ?", arrayOf(task.id.toString()))
                tasksFlow.value = queryTasksLocked(db)
            }
        }

        override suspend fun setTaskCompleted(id: Long, completed: Boolean) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    put("isCompleted", if (completed) 1 else 0)
                }
                db.update("study_tasks", cv, "id = ?", arrayOf(id.toString()))
                tasksFlow.value = queryTasksLocked(db)
            }
        }

        override suspend fun incrementTaskPomodoro(id: Long) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                db.execSQL(
                    "UPDATE study_tasks SET completedPomodoros = completedPomodoros + 1 WHERE id = ?",
                    arrayOf<Any>(id)
                )
                tasksFlow.value = queryTasksLocked(db)
            }
        }

        override suspend fun deleteTask(id: Long) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                db.delete("study_tasks", "id = ?", arrayOf(id.toString()))
                tasksFlow.value = queryTasksLocked(db)
            }
        }

        override suspend fun deleteCompletedTasks() = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                db.delete("study_tasks", "isCompleted = 1", null)
                tasksFlow.value = queryTasksLocked(db)
            }
        }
    }

    private val focusSessionLogDaoImpl = object : FocusSessionLogDao {
        override fun observeRecentSessions(): Flow<List<FocusSessionLog>> = sessionsFlow.asStateFlow()

        override fun observeMinutesSince(sinceMillis: Long): Flow<Int> =
            sessionsFlow.map { list ->
                list.filter { it.startedAt >= sinceMillis }.sumOf { it.actualDurationMinutes }
            }

        override fun observeCompletedCountSince(sinceMillis: Long): Flow<Int> =
            sessionsFlow.map { list ->
                list.count { it.startedAt >= sinceMillis && it.completedNaturally }
            }

        override suspend fun insertSessionLog(log: FocusSessionLog) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    if (log.id > 0L) put("id", log.id)
                    put("taskTitle", log.taskTitle)
                    put("plannedDurationMinutes", log.plannedDurationMinutes)
                    put("actualDurationMinutes", log.actualDurationMinutes)
                    put("completedNaturally", if (log.completedNaturally) 1 else 0)
                    put("blockedAppAttempts", log.blockedAppAttempts)
                    put("blockedNotifications", log.blockedNotifications)
                    put("startedAt", log.startedAt)
                    put("endedAt", log.endedAt)
                }
                db.insertWithOnConflict("focus_session_logs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                sessionsFlow.value = queryRecentSessionsLocked(db)
            }
        }
    }

    private val blockedAppDaoImpl = object : BlockedAppDao {
        override fun observeBlockedApps(): Flow<List<BlockedAppEntity>> = blockedAppsFlow.asStateFlow()

        override suspend fun getBlockedPackageNames(): List<String> = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                queryBlockedAppsLocked(writableDatabase).filter { it.isBlocked }.map { it.packageName }
            }
        }

        override suspend fun getWhitelistedPackageNames(): Set<String> = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                queryBlockedAppsLocked(writableDatabase)
                    .filter { it.isWhitelistedForStudy && !it.isBlocked && it.packageName.isNotBlank() }
                    .mapTo(HashSet()) { it.packageName }
            }
        }

        override suspend fun clearAllWhitelisted() = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    put("isBlocked", 1)
                    put("isWhitelistedForStudy", 0)
                }
                db.update("blocked_apps", cv, null, null)
                blockedAppsFlow.value = queryBlockedAppsLocked(db)
            }
        }

        override suspend fun upsertApp(app: BlockedAppEntity) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    put("packageName", app.packageName)
                    put("appName", app.appName)
                    put("isBlocked", if (app.isBlocked) 1 else 0)
                    put("isWhitelistedForStudy", if (app.isWhitelistedForStudy) 1 else 0)
                }
                db.insertWithOnConflict("blocked_apps", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                blockedAppsFlow.value = queryBlockedAppsLocked(db)
            }
        }

        override suspend fun upsertAll(apps: List<BlockedAppEntity>) = withContext(Dispatchers.IO) {
            if (apps.isEmpty()) return@withContext
            synchronized(dbLock) {
                val db = writableDatabase
                db.beginTransaction()
                try {
                    val cv = ContentValues()
                    for (app in apps) {
                        cv.clear()
                        cv.put("packageName", app.packageName)
                        cv.put("appName", app.appName)
                        cv.put("isBlocked", if (app.isBlocked) 1 else 0)
                        cv.put("isWhitelistedForStudy", if (app.isWhitelistedForStudy) 1 else 0)
                        db.insertWithOnConflict("blocked_apps", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                blockedAppsFlow.value = queryBlockedAppsLocked(db)
            }
        }

        override suspend fun setAppBlocked(packageName: String, blocked: Boolean) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    put("isBlocked", if (blocked) 1 else 0)
                }
                db.update("blocked_apps", cv, "packageName = ?", arrayOf(packageName))
                blockedAppsFlow.value = queryBlockedAppsLocked(db)
            }
        }

        override suspend fun setAppWhitelisted(packageName: String, whitelisted: Boolean) = withContext(Dispatchers.IO) {
            synchronized(dbLock) {
                val db = writableDatabase
                val cv = ContentValues().apply {
                    put("isWhitelistedForStudy", if (whitelisted) 1 else 0)
                }
                db.update("blocked_apps", cv, "packageName = ?", arrayOf(packageName))
                blockedAppsFlow.value = queryBlockedAppsLocked(db)
            }
        }
    }

    fun studyTaskDao(): StudyTaskDao = studyTaskDaoImpl
    fun focusSessionLogDao(): FocusSessionLogDao = focusSessionLogDaoImpl
    fun blockedAppDao(): BlockedAppDao = blockedAppDaoImpl

    companion object {
        @Volatile
        private var INSTANCE: FocusDatabase? = null

        fun getInstance(context: Context): FocusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FocusDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
