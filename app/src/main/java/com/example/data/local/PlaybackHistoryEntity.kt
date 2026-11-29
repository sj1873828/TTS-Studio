package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val text: String,
    val source: String = "Lector",
    val timestamp: Long = System.currentTimeMillis(),
    val characterCount: Int = text.length,
    val isFavorite: Boolean = false,
    val aiSummary: String? = null
)
