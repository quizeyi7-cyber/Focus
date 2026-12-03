package com.example.data

import kotlinx.coroutines.flow.Flow

interface StudyTaskDao {
    fun observeAllTasks(): Flow<List<StudyTask>>
    suspend fun insertTask(task: StudyTask): Long
    suspend fun updateTask(task: StudyTask)
    suspend fun setTaskCompleted(id: Long, completed: Boolean)
    suspend fun incrementTaskPomodoro(id: Long)
    suspend fun deleteTask(id: Long)
    suspend fun deleteCompletedTasks()
}

interface FocusSessionLogDao {
    fun observeRecentSessions(): Flow<List<FocusSessionLog>>
    fun observeMinutesSince(sinceMillis: Long): Flow<Int>
    fun observeCompletedCountSince(sinceMillis: Long): Flow<Int>
    suspend fun insertSessionLog(log: FocusSessionLog)
}

interface BlockedAppDao {
    fun observeBlockedApps(): Flow<List<BlockedAppEntity>>
    suspend fun getBlockedPackageNames(): List<String>
    suspend fun getWhitelistedPackageNames(): Set<String>
    suspend fun clearAllWhitelisted()
    suspend fun upsertApp(app: BlockedAppEntity)
    suspend fun upsertAll(apps: List<BlockedAppEntity>)
    suspend fun setAppBlocked(packageName: String, blocked: Boolean)
    suspend fun setAppWhitelisted(packageName: String, whitelisted: Boolean)
}
