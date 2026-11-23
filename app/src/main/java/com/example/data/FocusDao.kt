package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyTaskDao {
    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, priority DESC, createdAt DESC")
    fun observeAllTasks(): Flow<List<StudyTask>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: StudyTask): Long

    @Update
    suspend fun updateTask(task: StudyTask)

    @Query("UPDATE study_tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setTaskCompleted(id: Long, completed: Boolean)

    @Query("UPDATE study_tasks SET completedPomodoros = completedPomodoros + 1 WHERE id = :id")
    suspend fun incrementTaskPomodoro(id: Long)

    @Query("DELETE FROM study_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("DELETE FROM study_tasks WHERE isCompleted = 1")
    suspend fun deleteCompletedTasks()
}

@Dao
interface FocusSessionLogDao {
    @Query("SELECT * FROM focus_session_logs ORDER BY startedAt DESC LIMIT 50")
    fun observeRecentSessions(): Flow<List<FocusSessionLog>>

    @Query("SELECT COALESCE(SUM(actualDurationMinutes), 0) FROM focus_session_logs WHERE startedAt >= :sinceMillis")
    fun observeMinutesSince(sinceMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM focus_session_logs WHERE startedAt >= :sinceMillis AND completedNaturally = 1")
    fun observeCompletedCountSince(sinceMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionLog(log: FocusSessionLog)
}

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps")
    fun observeBlockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT packageName FROM blocked_apps WHERE isBlocked = 1")
    suspend fun getBlockedPackageNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApp(app: BlockedAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<BlockedAppEntity>)

    @Query("UPDATE blocked_apps SET isBlocked = :blocked WHERE packageName = :packageName")
    suspend fun setAppBlocked(packageName: String, blocked: Boolean)

    @Query("UPDATE blocked_apps SET isWhitelistedForStudy = :whitelisted WHERE packageName = :packageName")
    suspend fun setAppWhitelisted(packageName: String, whitelisted: Boolean)
}
