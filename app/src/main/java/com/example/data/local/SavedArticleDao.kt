package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedArticleDao {
    @Query("SELECT * FROM saved_articles ORDER BY dateAdded DESC")
    fun getAllArticles(): Flow<List<SavedArticleEntity>>

    @Query("SELECT * FROM saved_articles ORDER BY dateAdded DESC")
    suspend fun getAllArticlesDirect(): List<SavedArticleEntity>

    @Query("SELECT * FROM saved_articles WHERE title LIKE '%' || :query || '%' OR siteName LIKE '%' || :query || '%' OR cleanText LIKE '%' || :query || '%' ORDER BY dateAdded DESC")
    fun searchArticles(query: String): Flow<List<SavedArticleEntity>>

    @Query("SELECT * FROM saved_articles WHERE id = :id")
    suspend fun getArticleById(id: Long): SavedArticleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticle(article: SavedArticleEntity): Long

    @Update
    suspend fun updateArticle(article: SavedArticleEntity)

    @Delete
    suspend fun deleteArticle(article: SavedArticleEntity)

    @Query("DELETE FROM saved_articles WHERE id = :id")
    suspend fun deleteArticleById(id: Long)

    @Query("DELETE FROM saved_articles")
    suspend fun deleteAllArticles()

    @Query("UPDATE saved_articles SET aiSummary = :summary, aiSummaryTimestamp = :timestamp WHERE id = :id")
    suspend fun updateAiSummary(id: Long, summary: String?, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE saved_articles SET aiSummary = NULL, aiSummaryTimestamp = 0 WHERE id = :id")
    suspend fun clearAiSummary(id: Long)
}
