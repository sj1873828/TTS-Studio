package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.AudioExportHelper
import com.example.audio.TtsManager
import com.example.data.local.AppDatabase
import com.example.data.local.ExportedAudioEntity
import com.example.data.local.SavedArticleEntity
import com.example.data.repository.AppSettingsRepository
import com.example.sync.WebDavSyncManager
import com.example.ui.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object ClipboardArticleSaver {
    private const val CHANNEL_ARTICLES = "clipboard_articles_saved"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastSavedText: String = ""
    private var lastSaveTime: Long = 0L

    fun saveClipboardTextAsArticle(
        context: Context,
        rawText: String,
        onSuccess: ((SavedArticleEntity) -> Unit)? = null
    ) {
        val clean = rawText.trim()
        if (clean.isBlank()) return

        val now = System.currentTimeMillis()
        if (clean == lastSavedText && (now - lastSaveTime) < 3000L) {
            // Avoid duplicate triggers within 3 seconds
            return
        }
        lastSavedText = clean
        lastSaveTime = now

        scope.launch {
            try {
                val firstLine = clean.lines().firstOrNull { it.isNotBlank() }?.trim() ?: "Texto Copiado"
                val title = if (firstLine.length > 80) firstLine.take(80) + "..." else firstLine

                val newArticle = SavedArticleEntity(
                    title = title,
                    siteName = "Portapapeles",
                    url = "",
                    cleanText = clean,
                    imageUrl = "",
                    dateAdded = System.currentTimeMillis()
                )

                val database = AppDatabase.getInstance(context)
                val articleId = database.savedArticleDao().insertArticle(newArticle)
                val savedArticle = newArticle.copy(id = articleId)

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Guardado en Listas: \"$title\"", Toast.LENGTH_SHORT).show()
                    onSuccess?.invoke(savedArticle)
                }

                showSavedArticleNotification(context, savedArticle)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun showSavedArticleNotification(context: Context, article: SavedArticleEntity) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ARTICLES,
                "Artículos Guardados del Portapapeles",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones interactivas de artículos copiados al portapapeles"
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Tap notification -> Open App on Saved Articles tab
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_TAB_INDEX", 1) // 1 = Listas de lectura
            putExtra("HIGHLIGHT_ARTICLE_ID", article.id)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            article.id.toInt() + 100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 1. Play TTS Action
        val playIntent = Intent(context, ClipboardActionReceiver::class.java).apply {
            action = ClipboardActionReceiver.ACTION_CLIPBOARD_PLAY
            putExtra(ClipboardActionReceiver.EXTRA_ARTICLE_ID, article.id)
        }
        val playPendingIntent = PendingIntent.getBroadcast(
            context,
            article.id.toInt() + 200,
            playIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 2. AI Summarize Action
        val aiIntent = Intent(context, ClipboardActionReceiver::class.java).apply {
            action = ClipboardActionReceiver.ACTION_CLIPBOARD_SUMMARIZE
            putExtra(ClipboardActionReceiver.EXTRA_ARTICLE_ID, article.id)
        }
        val aiPendingIntent = PendingIntent.getBroadcast(
            context,
            article.id.toInt() + 300,
            aiIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 3. Export to Audio Action
        val exportIntent = Intent(context, ClipboardActionReceiver::class.java).apply {
            action = ClipboardActionReceiver.ACTION_CLIPBOARD_EXPORT
            putExtra(ClipboardActionReceiver.EXTRA_ARTICLE_ID, article.id)
        }
        val exportPendingIntent = PendingIntent.getBroadcast(
            context,
            article.id.toInt() + 400,
            exportIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snippet = article.cleanText.take(160).replace("\n", " ")

        val notification = NotificationCompat.Builder(context, CHANNEL_ARTICLES)
            .setSmallIcon(R.drawable.ic_paste_clipboard)
            .setContentTitle("📋 ${article.title}")
            .setContentText(snippet)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${article.title}\n\n$snippet"))
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(android.R.drawable.ic_media_play, "Reproducir", playPendingIntent)
            .addAction(android.R.drawable.ic_menu_help, "Resumen IA", aiPendingIntent)
            .addAction(R.drawable.ic_record_audio, "A Audio", exportPendingIntent)
            .build()

        notificationManager.notify((article.id % 10000).toInt() + 3000, notification)
    }

    fun playArticle(context: Context, articleId: Long) {
        scope.launch {
            val db = AppDatabase.getInstance(context)
            val article = db.savedArticleDao().getArticleById(articleId) ?: return@launch
            val vm = MainViewModel.instance
            withContext(Dispatchers.Main) {
                if (vm != null) {
                    vm.playSingleSavedArticle(article)
                } else {
                    val tts = TtsManager.getInstance(context)
                    tts.playText(article.cleanText)
                    Toast.makeText(context, "Reproduciendo: ${article.title}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun summarizeArticle(context: Context, articleId: Long) {
        val vm = MainViewModel.instance
        if (vm != null) {
            vm.summarizeArticleWithAi(articleId)
        } else {
            AiSummarizerService.startSummarizeArticle(context, articleId)
        }
    }

    fun exportArticle(context: Context, articleId: Long) {
        scope.launch {
            val db = AppDatabase.getInstance(context)
            val article = db.savedArticleDao().getArticleById(articleId) ?: return@launch
            val appSettings = AppSettingsRepository.getInstance(context)
            val format = appSettings.lastExportFormat.value.ifBlank { "MP3" }

            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Exportando \"${article.title}\" a $format...", Toast.LENGTH_SHORT).show()
            }

            val customPath = appSettings.localAudioDirectory.value.trim()
            val targetDir = if (customPath.isNotEmpty()) {
                val dir = File(customPath)
                if (dir.exists() || dir.mkdirs()) dir else File(context.filesDir, "audio_exports")
            } else {
                File(context.filesDir, "audio_exports")
            }
            if (!targetDir.exists()) targetDir.mkdirs()

            val cleanTitle = article.title
                .replace(Regex("[^\\p{L}\\p{N}\\s_-]"), "")
                .trim()
                .replace(Regex("\\s+"), " ")
                .take(50)
                .ifBlank { "Articulo_${article.id}" }

            val ttsManager = TtsManager.getInstance(context)
            val result = ttsManager.exportToFile(
                text = article.cleanText,
                title = cleanTitle,
                format = format,
                targetDirectory = targetDir
            )

            result.onSuccess { file ->
                val durationMs = AudioExportHelper.getAudioDurationMs(file)
                val newAudio = ExportedAudioEntity(
                    title = article.title,
                    originalText = article.cleanText,
                    filePath = file.absolutePath,
                    fileName = file.name,
                    format = format.uppercase(),
                    durationMs = durationMs,
                    fileSizeBytes = file.length(),
                    createdAt = System.currentTimeMillis()
                )
                val audioId = db.exportedAudioDao().insertAudio(newAudio)
                val savedAudio = newAudio.copy(id = audioId)

                // Sync if enabled
                val webDav = appSettings.webDavConfig.value
                if (webDav.isEnabled && webDav.autoSyncOnExport) {
                    WebDavSyncManager.getInstance(context).uploadAudioFile(savedAudio, webDav)
                }

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Audio exportado: ${file.name}", Toast.LENGTH_LONG).show()
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Error al exportar audio: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
