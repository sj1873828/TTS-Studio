package com.example.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.AppSettingsRepository

class ClipboardMonitorService : Service() {

    companion object {
        private const val TAG = "ClipboardMonitor"
        private const val CHANNEL_ID = "clipboard_monitor_service_channel"
        private const val NOTIFICATION_ID = 4040

        fun start(context: Context) {
            val intent = Intent(context, ClipboardMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ClipboardMonitorService::class.java)
            context.stopService(intent)
        }
    }

    private var clipboardManager: ClipboardManager? = null
    private var lastKnownText: String = ""

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        try {
            val cm = clipboardManager ?: return@OnPrimaryClipChangedListener
            if (cm.hasPrimaryClip()) {
                val clip = cm.primaryClip
                if (clip != null && clip.itemCount > 0) {
                    val text = clip.getItemAt(0)?.coerceToText(this)?.toString()
                    if (!text.isNullOrBlank() && text != lastKnownText) {
                        lastKnownText = text
                        Log.d(TAG, "New clipboard text detected, saving as article...")
                        ClipboardArticleSaver.saveClipboardTextAsArticle(applicationContext, text)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error in primary clip listener: ${e.message}")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ForegroundServiceType")
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "ClipboardMonitorService started")
        AppSettingsRepository.getInstance(applicationContext).setClipboardMonitorActive(true)

        try {
            clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering clipboard listener", e)
        }

        createNotificationChannel()
        val notification = buildForegroundNotification()

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0

        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Monitor de Portapapeles",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notificación persistente para detectar texto copiado y agregarlo como artículo"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): android.app.Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_TAB_INDEX", 1) // Listas
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID + 1,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action: Capturar portapapeles ahora
        val captureIntent = Intent(this, TransparentClipboardActivity::class.java).apply {
            action = TransparentClipboardActivity.ACTION_SAVE_TO_ARTICLES
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val capturePendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID + 2,
            captureIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action: Detener
        val stopIntent = Intent(this, ClipboardActionReceiver::class.java).apply {
            action = ClipboardActionReceiver.ACTION_STOP_MONITOR
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            this,
            NOTIFICATION_ID + 3,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paste_clipboard)
            .setContentTitle("Monitor de Portapapeles Activo")
            .setContentText("Copia cualquier texto para agregarlo automáticamente a Listas")
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .addAction(R.drawable.ic_paste_clipboard, "Guardar Portapapeles", capturePendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "ClipboardMonitorService stopped")
        AppSettingsRepository.getInstance(applicationContext).setClipboardMonitorActive(false)
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering clipboard listener", e)
        }
    }
}
