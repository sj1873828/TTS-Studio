package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history ORDER BY timestamp DESC")
    suspend fun getAllHistoryDirect(): List<PlaybackHistoryEntity>

    @Query("SELECT * FROM playback_history WHERE id = :id LIMIT 1")
    suspend fun getHistoryById(id: Long): PlaybackHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(item: PlaybackHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PlaybackHistoryEntity>)

    @Update
    suspend fun updateHistory(item: PlaybackHistoryEntity)

    @Delete
    suspend fun deleteHistory(item: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM playback_history")
    suspend fun clearAllHistory()

    @Query("SELECT * FROM playback_history WHERE text LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    fun searchHistory(query: String): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT COUNT(*) FROM playback_history")
    fun getHistoryCount(): Flow<Int>

    @Query("UPDATE playback_history SET aiSummary = :summary WHERE id = :id")
    suspend fun updateAiSummary(id: Long, summary: String?)

    @Query("UPDATE playback_history SET aiSummary = NULL WHERE id = :id")
    suspend fun clearAiSummary(id: Long)
}
