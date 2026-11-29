package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity

object TtsPlaybackNotificationHelper {
    private const val CHANNEL_ID = "tts_playback_channel"
    private const val NOTIFICATION_ID = 5050

    const val ACTION_PREV_PARAGRAPH = "com.example.action.TTS_PREV_PARAGRAPH"
    const val ACTION_TOGGLE_PLAY = "com.example.action.TTS_TOGGLE_PLAY"
    const val ACTION_NEXT_PARAGRAPH = "com.example.action.TTS_NEXT_PARAGRAPH"
    const val ACTION_NEXT_ARTICLE = "com.example.action.TTS_NEXT_ARTICLE"
    const val ACTION_STOP = "com.example.action.TTS_STOP"

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Reproductor de Lectura TTS",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controles de lectura de artículos y párrafos en segundo plano"
                setShowBadge(false)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun updateNotification(
        context: Context,
        title: String,
        currentParagraphIndex: Int,
        totalParagraphs: Int,
        paragraphSnippet: String,
        isPlaying: Boolean,
        hasNextArticle: Boolean = true
    ) {
        createChannel(context)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Actions PendingIntents
        val prevPending = PendingIntent.getBroadcast(
            context,
            1,
            Intent(ACTION_PREV_PARAGRAPH).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val togglePending = PendingIntent.getBroadcast(
            context,
            2,
            Intent(ACTION_TOGGLE_PLAY).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextPending = PendingIntent.getBroadcast(
            context,
            3,
            Intent(ACTION_NEXT_PARAGRAPH).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextArticlePending = PendingIntent.getBroadcast(
            context,
            4,
            Intent(ACTION_NEXT_ARTICLE).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getBroadcast(
            context,
            5,
            Intent(ACTION_STOP).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayTitle = title.ifBlank { "TTS Studio • Reproducción" }
        val paraInfo = if (totalParagraphs > 0) {
            "Párrafo ${(currentParagraphIndex + 1).coerceAtLeast(1)} de $totalParagraphs"
        } else {
            "Leyendo en voz alta"
        }

        val contentSnippet = if (paragraphSnippet.isNotBlank()) {
            "$paraInfo: ${paragraphSnippet.take(80)}..."
        } else paraInfo

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (isPlaying) "Pausar" else "Reanudar"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(displayTitle)
            .setContentText(contentSnippet)
            .setSubText(paraInfo)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(isPlaying)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // 1. Retroceder párrafo
            .addAction(android.R.drawable.ic_media_previous, "Atrás", prevPending)
            // 2. Play / Pause
            .addAction(playPauseIcon, playPauseTitle, togglePending)
            // 3. Adelantar párrafo
            .addAction(android.R.drawable.ic_media_next, "Adelantar", nextPending)
            // 4. Siguiente artículo
            .addAction(android.R.drawable.ic_media_ff, "Sig. Art.", nextArticlePending)
            // 5. Detener
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", stopPending)

        manager.notify(NOTIFICATION_ID, builder.build())
    }

    fun dismissNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.cancel(NOTIFICATION_ID)
    }
}
