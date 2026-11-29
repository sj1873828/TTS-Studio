package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.ai.OpenAiCompatibleClient
import com.example.data.local.AppDatabase
import com.example.data.repository.AppSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AiSummarizerService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private var currentTaskJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    companion object {
        private const val TAG = "AiSummarizerService"
        const val CHANNEL_ID = "ai_summarizer_channel"
        const val NOTIFICATION_ID = 4040

        const val ACTION_SUMMARIZE_ARTICLE = "com.example.action.SUMMARIZE_ARTICLE"
        const val ACTION_SUMMARIZE_HISTORY = "com.example.action.SUMMARIZE_HISTORY"
        const val ACTION_SUMMARIZE_ALL_ARTICLES = "com.example.action.SUMMARIZE_ALL_ARTICLES"
        const val ACTION_CANCEL = "com.example.action.CANCEL_AI_SUMMARY"

        const val EXTRA_ARTICLE_ID = "extra_article_id"
        const val EXTRA_HISTORY_ID = "extra_history_id"

        fun startSummarizeArticle(context: Context, articleId: Long) {
            val intent = Intent(context, AiSummarizerService::class.java).apply {
                action = ACTION_SUMMARIZE_ARTICLE
                putExtra(EXTRA_ARTICLE_ID, articleId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startSummarizeHistory(context: Context, historyId: Long) {
            val intent = Intent(context, AiSummarizerService::class.java).apply {
                action = ACTION_SUMMARIZE_HISTORY
                putExtra(EXTRA_HISTORY_ID, historyId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startSummarizeAllArticles(context: Context) {
            val intent = Intent(context, AiSummarizerService::class.java).apply {
                action = ACTION_SUMMARIZE_ALL_ARTICLES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancel(context: Context) {
            val intent = Intent(context, AiSummarizerService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_CANCEL) {
            currentTaskJob?.cancel()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildProgressNotification("Iniciando resumen IA...", 0, 1))

        currentTaskJob?.cancel()
        currentTaskJob = serviceScope.launch {
            when (action) {
                ACTION_SUMMARIZE_ARTICLE -> {
                    val articleId = intent.getLongExtra(EXTRA_ARTICLE_ID, -1L)
                    if (articleId != -1L) {
                        processSingleArticle(articleId)
                    }
                }
                ACTION_SUMMARIZE_HISTORY -> {
                    val historyId = intent.getLongExtra(EXTRA_HISTORY_ID, -1L)
                    if (historyId != -1L) {
                        processSingleHistory(historyId)
                    }
                }
                ACTION_SUMMARIZE_ALL_ARTICLES -> {
                    processAllArticles()
                }
            }
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private suspend fun processSingleArticle(articleId: Long) {
        val db = AppDatabase.getInstance(applicationContext)
        val article = db.savedArticleDao().getArticleById(articleId) ?: return
        val appSettings = AppSettingsRepository.getInstance(applicationContext)
        val aiConfig = appSettings.aiConfig.value

        updateNotification("Resumiendo con IA: ${article.title.take(30)}...", 0, 1)

        val result = OpenAiCompatibleClient.generateSummary(
            baseUrl = aiConfig.baseUrl,
            apiKey = aiConfig.apiKey,
            model = aiConfig.selectedModel,
            prompt = aiConfig.activePrompt,
            textToProcess = "${article.title}\n\n${article.cleanText}"
        )

        result.onSuccess { summary ->
            db.savedArticleDao().updateAiSummary(article.id, summary)
            showCompletionNotification("Resumen completado: ${article.title}")
        }.onFailure { err ->
            Log.e(TAG, "Error summarizing article ${article.id}", err)
            showErrorNotification("Error en resumen IA: ${err.localizedMessage ?: "Fallo de conexión"}")
        }
    }

    private suspend fun processSingleHistory(historyId: Long) {
        val db = AppDatabase.getInstance(applicationContext)
        val item = db.playbackHistoryDao().getHistoryById(historyId) ?: return
        val appSettings = AppSettingsRepository.getInstance(applicationContext)
        val aiConfig = appSettings.aiConfig.value

        updateNotification("Resumiendo con IA: ${item.title.take(30)}...", 0, 1)

        val result = OpenAiCompatibleClient.generateSummary(
            baseUrl = aiConfig.baseUrl,
            apiKey = aiConfig.apiKey,
            model = aiConfig.selectedModel,
            prompt = aiConfig.activePrompt,
            textToProcess = "${item.title}\n\n${item.text}"
        )

        result.onSuccess { summary ->
            db.playbackHistoryDao().updateAiSummary(item.id, summary)
            showCompletionNotification("Resumen completado: ${item.title}")
        }.onFailure { err ->
            Log.e(TAG, "Error summarizing history ${item.id}", err)
            showErrorNotification("Error en resumen IA: ${err.localizedMessage ?: "Fallo de conexión"}")
        }
    }

    private suspend fun processAllArticles() {
        val db = AppDatabase.getInstance(applicationContext)
        val allArticles = db.savedArticleDao().getAllArticlesDirect()
        val toSummarize = allArticles.filter { it.aiSummary.isNullOrBlank() }

        if (toSummarize.isEmpty()) {
            showCompletionNotification("Todos los artículos ya cuentan con resumen IA.")
            return
        }

        val appSettings = AppSettingsRepository.getInstance(applicationContext)
        val aiConfig = appSettings.aiConfig.value
        val total = toSummarize.size
        var completed = 0

        for ((index, article) in toSummarize.withIndex()) {
            updateNotification(
                "Resumiendo (${index + 1}/$total): ${article.title.take(30)}...",
                index,
                total
            )

            val result = OpenAiCompatibleClient.generateSummary(
                baseUrl = aiConfig.baseUrl,
                apiKey = aiConfig.apiKey,
                model = aiConfig.selectedModel,
                prompt = aiConfig.activePrompt,
                textToProcess = "${article.title}\n\n${article.cleanText}"
            )

            result.onSuccess { summary ->
                db.savedArticleDao().updateAiSummary(article.id, summary)
                completed++
            }.onFailure { err ->
                Log.e(TAG, "Error summarizing article ${article.id}", err)
            }
        }

        showCompletionNotification("Resumen completado para $completed de $total artículos")
    }

    private fun buildProgressNotification(text: String, current: Int, total: Int): Notification {
        val cancelIntent = Intent(this, AiSummarizerService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(this, MainActivity::class.java)
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TTS Studio • Resúmenes con IA")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .setProgress(total, current, false)
            .setContentIntent(openAppPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancelar", cancelPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(text: String, current: Int, total: Int) {
        val notification = buildProgressNotification(text, current, total)
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun showCompletionNotification(message: String) {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Resumen con IA finalizado")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID + 1, notification)
    }

    private fun showErrorNotification(message: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Aviso Resumen IA")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID + 2, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Resúmenes IA en Segundo Plano",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progreso de resúmenes generados con modelos de IA"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "tts_studio:AiSummarizerWakeLock"
            )?.apply {
                acquire(15 * 60 * 1000L) // Max 15 minutes timeout
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error acquiring wake lock", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing wake lock", e)
        }
    }
}
