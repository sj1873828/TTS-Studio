package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WebHistoryDao {
    @Query("SELECT * FROM web_history ORDER BY visitedAt DESC")
    fun getAllWebHistory(): Flow<List<WebHistoryEntity>>

    @Query("SELECT * FROM web_history ORDER BY visitedAt DESC LIMIT :limit")
    suspend fun getRecentWebHistory(limit: Int): List<WebHistoryEntity>

    @Query("SELECT * FROM web_history WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): WebHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWebHistory(item: WebHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WebHistoryEntity>)

    @Update
    suspend fun updateWebHistory(item: WebHistoryEntity)

    @Delete
    suspend fun deleteWebHistory(item: WebHistoryEntity)

    @Query("DELETE FROM web_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM web_history WHERE id IN (:ids)")
    suspend fun deleteMultiple(ids: List<Long>)

    @Query("DELETE FROM web_history")
    suspend fun deleteAllWebHistory()
}
