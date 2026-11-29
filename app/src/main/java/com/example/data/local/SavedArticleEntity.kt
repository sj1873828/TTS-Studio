package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_articles")
data class SavedArticleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val siteName: String,
    val url: String,
    val cleanText: String,
    val imageUrl: String = "",
    val dateAdded: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val aiSummary: String? = null,
    val aiSummaryTimestamp: Long = 0L
)
