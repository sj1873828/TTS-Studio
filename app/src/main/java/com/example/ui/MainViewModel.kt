package com.example.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.OpenAiCompatibleClient
import com.example.audio.AudioExportHelper
import com.example.audio.AudioPlayerManager
import com.example.audio.AudioPlayerState
import com.example.audio.TtsEngineInfo
import com.example.audio.TtsManager
import com.example.audio.TtsPlaybackNotificationHelper
import com.example.audio.TtsPlaybackState
import com.example.audio.TtsState
import com.example.browser.ArticleExtractor
import com.example.browser.BrowserTab
import com.example.browser.ExtractedArticle
import com.example.data.local.AppDatabase
import com.example.data.local.ExportedAudioEntity
import com.example.data.local.PlaybackHistoryDao
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.SavedArticleDao
import com.example.data.local.SavedArticleEntity
import com.example.data.repository.AiModelConfig
import com.example.data.repository.AiModelEntry
import com.example.data.repository.AppSettingsRepository
import com.example.data.repository.TelegramConfig
import com.example.data.repository.TelegramUser
import com.example.data.repository.WebDavConfig
import com.example.service.AiSummarizerService
import com.example.service.ClipboardMonitorService
import com.example.service.FloatingBubbleService
import com.example.sync.TelegramSender
import com.example.sync.WebDavSyncManager
import com.example.sync.WebDavSyncState
import com.example.sync.WebDavTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

enum class AudioSortBy {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    SIZE_DESC
}

data class ExportDialogState(
    val isOpen: Boolean = false,
    val defaultTitle: String = "",
    val textToExport: String = "",
    val selectedFormat: String = "MP3", // "MP3", "WAV", "M4A", "OGG", "OPUS"
    val isExporting: Boolean = false,
    val errorMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val appSettings = AppSettingsRepository.getInstance(context)
    private val database = AppDatabase.getInstance(context)
    private val audioDao = database.exportedAudioDao()
    val savedArticleDao: SavedArticleDao = database.savedArticleDao()
    val playbackHistoryDao: PlaybackHistoryDao = database.playbackHistoryDao()
    val webHistoryDao: com.example.data.local.WebHistoryDao = database.webHistoryDao()

    val ttsManager = TtsManager.getInstance(context)
    val audioPlayerManager = AudioPlayerManager.getInstance(context)
    val webDavSyncManager = WebDavSyncManager.getInstance(context)

    // TTS & Player state
    val ttsState: StateFlow<TtsState> = ttsManager.state
    val audioExportState = ttsManager.exportState
    val playerState: StateFlow<AudioPlayerState> = audioPlayerManager.playerState
    val webDavConfig: StateFlow<WebDavConfig> = appSettings.webDavConfig
    val telegramConfig: StateFlow<TelegramConfig> = appSettings.telegramConfig
    val webDavSyncState: StateFlow<WebDavSyncState> = webDavSyncManager.syncState
    val isFloatingBubbleActive: StateFlow<Boolean> = appSettings.isFloatingBubbleActive
    val localAudioDirectory: StateFlow<String> = appSettings.localAudioDirectory
    val appTheme: StateFlow<AppTheme> = appSettings.appTheme

    // Sleep Timer (Temporizador de Apagado)
    val sleepTimerMinutes = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSeconds = MutableStateFlow<Int>(0)
    private var sleepTimerJob: Job? = null

    // Text Reader UI State
    val inputText = MutableStateFlow(
        "Bienvenido a TTS Studio. Esta aplicación lee textos en voz alta con cualquier motor TTS del sistema Android.\n\nPuedes activar el círculo flotante para leer el contenido de tu portapapeles en cualquier momento.\n\nTambién puedes exportar el audio generado a formatos MP3, WAV, M4A, OGG y OPUS para escucharlo sin conexión o enviarlo por Telegram y WebDAV."
    )

    // History (Grabaciones) Search and Filtering
    val searchQuery = MutableStateFlow("")
    val formatFilter = MutableStateFlow("ALL") // "ALL", "MP3", "WAV", "M4A", "OGG", "OPUS"
    val sortBy = MutableStateFlow(AudioSortBy.DATE_DESC)

    // Playback History (Historial de Reproducciones) State
    val historySearchQuery = MutableStateFlow("")
    val isSyncingHistorial = MutableStateFlow(false)

    val playbackHistory: StateFlow<List<PlaybackHistoryEntity>> = playbackHistoryDao
        .getAllHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredPlaybackHistory: StateFlow<List<PlaybackHistoryEntity>> = historySearchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) {
                playbackHistoryDao.getAllHistory()
            } else {
                playbackHistoryDao.searchHistory(query.trim())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Saved Articles / Listas State
    val articleSearchQuery = MutableStateFlow("")
    @OptIn(ExperimentalCoroutinesApi::class)
    val savedArticles: StateFlow<List<SavedArticleEntity>> = articleSearchQuery
        .flatMapLatest { query ->
            savedArticleDao.searchArticles(query.trim())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Playlist playback state for saved articles & history
    val isPlaylistPlaying = MutableStateFlow(false)
    val currentPlaylistArticleIndex = MutableStateFlow(0)
    val isHistoryPlaying = MutableStateFlow(false)
    val currentHistoryIndex = MutableStateFlow(0)

    // Browser (Navegador) State
    val defaultBrowserUrl: StateFlow<String> = appSettings.defaultBrowserUrl
    val browserUrl = MutableStateFlow(appSettings.defaultBrowserUrl.value)
    val browserTabs = MutableStateFlow<List<BrowserTab>>(emptyList())
    val activeBrowserTabIndex = MutableStateFlow(0)
    val isParagraphReadingActive = MutableStateFlow(false)
    val isReadabilityActive = MutableStateFlow(false)
    val browserParagraphs = MutableStateFlow<List<String>>(emptyList())
    val currentBrowserParagraphIndex = MutableStateFlow(0)
    val currentWebArticle = MutableStateFlow<ExtractedArticle?>(null)
    val isBrowserLoading = MutableStateFlow(false)

    // Syncing state for Listas with WebDAV
    val isSyncingListas = MutableStateFlow(false)

    // Browser History State
    val isSyncingBrowserHistory = MutableStateFlow(false)
    val showBrowserHistoryDialog = MutableStateFlow(false)
    val webHistory: StateFlow<List<com.example.data.local.WebHistoryEntity>> = webHistoryDao
        .getAllWebHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Default audio export format
    val defaultAudioFormat: StateFlow<String> = appSettings.defaultAudioFormat

    // Excluded TTS patterns and characters
    val excludedTtsPatterns: StateFlow<List<String>> = appSettings.excludedTtsPatterns

    // AI Models State
    val showAiModelsDialog = MutableStateFlow(false)
    val aiConfig: StateFlow<AiModelConfig> = appSettings.aiConfig
    val isFetchingAiModels = MutableStateFlow(false)
    val viewingArticleSummaryMap = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val viewingHistorySummaryMap = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val articlesFilterMode = MutableStateFlow("ALL") // "ALL" vs "AI_SUMMARY"
    val currentPlayingTitle = MutableStateFlow("TTS Studio")
    val currentPlayingArticleId = MutableStateFlow<Long?>(null)

    // Clipboard Monitor State
    val isClipboardMonitorActive: StateFlow<Boolean> = appSettings.isClipboardMonitorActive

    // Fullscreen Article Reader State
    val activeFullscreenArticle = MutableStateFlow<SavedArticleEntity?>(null)
    val isRedownloadingReadability = MutableStateFlow(false)

    init {
        instance = this

        // Observe TTS state for media playback notification
        viewModelScope.launch {
            ttsState.collect { state ->
                if (state.playbackState == TtsPlaybackState.PLAYING || state.playbackState == TtsPlaybackState.PAUSED) {
                    val isPlaying = state.playbackState == TtsPlaybackState.PLAYING
                    val currentParaText = state.paragraphs.getOrNull(state.currentParagraphIndex) ?: ""
                    TtsPlaybackNotificationHelper.updateNotification(
                        context = getApplication(),
                        title = currentPlayingTitle.value,
                        currentParagraphIndex = state.currentParagraphIndex,
                        totalParagraphs = state.paragraphs.size,
                        paragraphSnippet = currentParaText,
                        isPlaying = isPlaying,
                        hasNextArticle = isPlaylistPlaying.value
                    )
                } else if (state.playbackState == TtsPlaybackState.IDLE) {
                    TtsPlaybackNotificationHelper.dismissNotification(getApplication())
                }
            }
        }

        ttsManager.onPlaybackCompleted = {
            viewModelScope.launch(Dispatchers.Main) {
                if (isPlaylistPlaying.value) {
                    playNextArticleInPlaylist()
                } else if (isHistoryPlaying.value) {
                    playNextHistoryItem()
                }
            }
        }

        // Load browser tabs from persistent storage
        val (savedTabs, savedIndex) = appSettings.loadBrowserTabs()
        if (savedTabs.isNotEmpty()) {
            browserTabs.value = savedTabs
            val safeIdx = savedIndex.coerceIn(0, savedTabs.size - 1)
            activeBrowserTabIndex.value = safeIdx
            browserUrl.value = savedTabs[safeIdx].url
        } else {
            val defaultUrl = appSettings.defaultBrowserUrl.value.ifBlank { "https://search.brave.com/" }
            val initial = listOf(BrowserTab(url = defaultUrl, title = "Inicio"))
            browserTabs.value = initial
            activeBrowserTabIndex.value = 0
            browserUrl.value = defaultUrl
            appSettings.saveBrowserTabs(initial, 0)
        }

        // Check WebDAV for tabs, listas, historial and audios in background if configured
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                if (cfg.syncOnAppOpen) {
                    webDavSyncManager.syncAllModules(cfg, browserTabs.value, activeBrowserTabIndex.value)
                } else {
                    val remoteTabs = webDavSyncManager.downloadBrowserTabs(cfg)
                    if (remoteTabs != null && remoteTabs.first.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            browserTabs.value = remoteTabs.first
                            val idx = remoteTabs.second.coerceIn(0, remoteTabs.first.size - 1)
                            activeBrowserTabIndex.value = idx
                            browserUrl.value = remoteTabs.first[idx].url
                            appSettings.saveBrowserTabs(remoteTabs.first, idx)
                        }
                    }
                    webDavSyncManager.syncListas(cfg)
                    webDavSyncManager.syncHistorial(cfg)
                }
            }
        }
    }

    // Top Bar Dialogs & Modals
    val showEnginesDialog = MutableStateFlow(false)
    val showSettingsDialog = MutableStateFlow(false)

    // Share Target State (Incoming text or URL from external share)
    val incomingShareContent = MutableStateFlow<String?>(null)
    val showShareOptionsDialog = MutableStateFlow(false)
    val isExtractingShare = MutableStateFlow(false)

    // Selected items for batch deletion
    private val _selectedAudioIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedAudioIds: StateFlow<Set<Long>> = _selectedAudioIds.asStateFlow()

    // Export Dialog State
    private val _exportDialogState = MutableStateFlow(ExportDialogState())
    val exportDialogState: StateFlow<ExportDialogState> = _exportDialogState.asStateFlow()

    // Active bottom navigation tab (0: Lector, 1: Navegador, 2: Listas, 3: Grabaciones)
    val currentTab = MutableStateFlow(0)

    // Dark mode state: null = system, true = dark, false = light
    val isDarkMode = MutableStateFlow<Boolean?>(null)

    // Snackbar message
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val exportedAudios: StateFlow<List<ExportedAudioEntity>> = combine(
        searchQuery,
        formatFilter,
        sortBy
    ) { query, format, sort ->
        Triple(query, format, sort)
    }.flatMapLatest { (query, format, sort) ->
        audioDao.searchAndFilterAudios(
            query = query.trim(),
            format = format,
            sortBy = sort.name
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onInputTextChanged(newText: String) {
        inputText.value = newText
    }

    fun clearInputText() {
        inputText.value = ""
    }

    fun pasteFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (clipboard.hasPrimaryClip() && (clipboard.primaryClip?.itemCount ?: 0) > 0) {
            val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
            if (!text.isNullOrBlank()) {
                inputText.value = text
                showSnackbar("Texto pegado del portapapeles")
            } else {
                showSnackbar("El portapapeles está vacío")
            }
        } else {
            showSnackbar("El portapapeles está vacío")
        }
    }

    fun playCurrentText() {
        val text = inputText.value
        if (text.isBlank()) {
            showSnackbar("Ingresa o pega un texto para reproducir")
            return
        }
        isPlaylistPlaying.value = false
        isHistoryPlaying.value = false
        recordPlaybackHistory(text, "Lector")
        ttsManager.playText(text)
    }

    fun togglePlayPauseTts() {
        val state = ttsState.value
        when (state.playbackState) {
            TtsPlaybackState.PLAYING -> ttsManager.pause()
            TtsPlaybackState.PAUSED -> ttsManager.resume()
            else -> {
                if (isPlaylistPlaying.value) {
                    startPlaylistPlayback(currentPlaylistArticleIndex.value)
                } else if (isHistoryPlaying.value && playbackHistory.value.isNotEmpty()) {
                    val idx = currentHistoryIndex.value.coerceIn(0, playbackHistory.value.size - 1)
                    playHistoryItem(playbackHistory.value[idx], idx)
                } else if (state.fullText.isNotBlank()) {
                    ttsManager.resume()
                } else {
                    playCurrentText()
                }
            }
        }
    }

    fun nextSentence() {
        val moved = ttsManager.nextSentence()
        if (!moved) {
            playNextItem()
        }
    }

    fun previousSentence() {
        val moved = ttsManager.previousSentence()
        if (!moved) {
            playPreviousItem()
        }
    }

    fun playNextItem() {
        if (isPlaylistPlaying.value) {
            playNextArticleInPlaylist()
        } else if (isHistoryPlaying.value) {
            playNextHistoryItem()
        } else if (currentTab.value == 2 && savedArticles.value.isNotEmpty()) {
            startPlaylistPlayback(0)
        } else if (currentTab.value == 1 && playbackHistory.value.isNotEmpty()) {
            playNextHistoryItem()
        } else if (savedArticles.value.isNotEmpty()) {
            startPlaylistPlayback(0)
        } else if (playbackHistory.value.isNotEmpty()) {
            playNextHistoryItem()
        } else {
            ttsManager.nextParagraph()
        }
    }

    fun playPreviousItem() {
        if (isPlaylistPlaying.value) {
            playPreviousArticleInPlaylist()
        } else if (isHistoryPlaying.value) {
            playPreviousHistoryItem()
        } else if (currentTab.value == 2 && savedArticles.value.isNotEmpty()) {
            playPreviousArticleInPlaylist()
        } else if (currentTab.value == 1 && playbackHistory.value.isNotEmpty()) {
            playPreviousHistoryItem()
        } else if (savedArticles.value.isNotEmpty()) {
            playPreviousArticleInPlaylist()
        } else if (playbackHistory.value.isNotEmpty()) {
            playPreviousHistoryItem()
        } else {
            ttsManager.previousParagraph()
        }
    }

    fun stopAllPlayback() {
        isPlaylistPlaying.value = false
        isHistoryPlaying.value = false
        ttsManager.stop()
        audioPlayerManager.stop()
    }

    fun stopTts() {
        isPlaylistPlaying.value = false
        isHistoryPlaying.value = false
        ttsManager.stop()
    }

    fun nextParagraph() {
        ttsManager.nextParagraph()
    }

    fun previousParagraph() {
        ttsManager.previousParagraph()
    }

    fun jumpToParagraph(index: Int) {
        ttsManager.jumpToParagraph(index)
    }

    fun setSpeechRate(rate: Float) {
        ttsManager.setSpeechRate(rate)
        val currentPrefs = appSettings.ttsPreferences.value
        appSettings.saveTtsPreferences(currentPrefs.copy(speechRate = rate))
    }

    fun setPitch(pitch: Float) {
        ttsManager.setPitch(pitch)
        val currentPrefs = appSettings.ttsPreferences.value
        appSettings.saveTtsPreferences(currentPrefs.copy(pitch = pitch))
    }

    fun selectTtsEngine(enginePackage: String) {
        ttsManager.switchEngine(enginePackage)
        val currentPrefs = appSettings.ttsPreferences.value
        appSettings.saveTtsPreferences(currentPrefs.copy(selectedEngine = enginePackage))
        showSnackbar("Motor TTS seleccionado: $enginePackage")
    }

    fun selectLanguage(locale: Locale) {
        ttsManager.setLanguage(locale)
        val currentPrefs = appSettings.ttsPreferences.value
        appSettings.saveTtsPreferences(currentPrefs.copy(languageCode = locale.toLanguageTag()))
    }

    fun selectVoice(voiceName: String) {
        ttsManager.setVoice(voiceName)
        val currentPrefs = appSettings.ttsPreferences.value
        appSettings.saveTtsPreferences(currentPrefs.copy(selectedVoiceName = voiceName))
    }

    fun setBlockSizeLimits(minChars: Int, maxChars: Int) {
        ttsManager.setBlockSizeLimits(minChars, maxChars)
        val currentPrefs = appSettings.ttsPreferences.value
        appSettings.saveTtsPreferences(currentPrefs.copy(minBlockChars = minChars, maxBlockChars = maxChars))
        showSnackbar("Tamaño de bloques configurado: $minChars - $maxChars caracteres")
    }

    fun testVoiceSpeech(sampleText: String = "Hola, esta es una prueba de voz con el motor TTS configurado.") {
        ttsManager.playText(sampleText)
    }

    // Floating Bubble Controls
    fun toggleFloatingBubble(enable: Boolean, onNeedPermission: () -> Unit) {
        if (enable) {
            if (Settings.canDrawOverlays(context)) {
                FloatingBubbleService.start(context)
                appSettings.setFloatingBubbleActive(true)
                showSnackbar("Círculo flotante activado")
            } else {
                onNeedPermission()
            }
        } else {
            FloatingBubbleService.stop(context)
            appSettings.setFloatingBubbleActive(false)
            showSnackbar("Círculo flotante desactivado")
        }
    }

    fun getEffectiveAudioDirectory(): File {
        val customPath = localAudioDirectory.value.trim()
        if (customPath.isNotEmpty()) {
            val customDir = File(customPath)
            if (customDir.exists() || customDir.mkdirs()) {
                return customDir
            }
        }
        val defaultDir = File(context.filesDir, "audio_exports")
        if (!defaultDir.exists()) {
            defaultDir.mkdirs()
        }
        return defaultDir
    }

    fun setCustomAudioDirectory(path: String) {
        val cleanPath = path.trim()
        if (cleanPath.isNotEmpty()) {
            val dir = File(cleanPath)
            if (!dir.exists()) {
                dir.mkdirs()
            }
        }
        appSettings.setLocalAudioDirectory(cleanPath)
        showSnackbar(if (cleanPath.isEmpty()) "Directorio de grabaciones restaurado al predeterminado" else "Directorio de grabaciones actualizado")
    }

    // Export Dialog & Processing
    fun openExportDialog(text: String? = null, customTitle: String? = null) {
        val targetText = text ?: inputText.value
        if (targetText.isBlank()) {
            showSnackbar("No hay texto para exportar")
            return
        }
        // First line clean without weird symbols as requested
        val cleanTitle = if (!customTitle.isNullOrBlank()) {
            customTitle
                .replace(Regex("[^\\p{L}\\p{N}\\s_-]"), "")
                .trim()
                .replace(Regex("\\s+"), " ")
                .take(50)
                .ifBlank { "Grabacion_TTS" }
        } else {
            val firstLine = targetText.trim().lines().firstOrNull { it.isNotBlank() } ?: "Grabacion_TTS"
            firstLine
                .replace(Regex("[^\\p{L}\\p{N}\\s_-]"), "")
                .trim()
                .replace(Regex("\\s+"), " ")
                .take(50)
                .ifBlank { "Grabacion_TTS" }
        }

        val formatToUse = appSettings.defaultAudioFormat.value.ifBlank { appSettings.lastExportFormat.value }

        _exportDialogState.value = ExportDialogState(
            isOpen = true,
            defaultTitle = cleanTitle,
            textToExport = targetText,
            selectedFormat = formatToUse
        )
    }

    fun closeExportDialog() {
        _exportDialogState.value = ExportDialogState(isOpen = false)
    }

    fun setExportFormat(format: String) {
        appSettings.setLastExportFormat(format)
        _exportDialogState.value = _exportDialogState.value.copy(selectedFormat = format)
    }

    fun executeExport(title: String, format: String) {
        val text = _exportDialogState.value.textToExport
        if (text.isBlank()) return

        appSettings.setLastExportFormat(format)
        _exportDialogState.value = _exportDialogState.value.copy(isExporting = true, errorMessage = null)

        viewModelScope.launch {
            val targetDir = getEffectiveAudioDirectory()
            val result = ttsManager.exportToFile(text, title, format, targetDir)
            result.onSuccess { file ->
                val durationMs = AudioExportHelper.getAudioDurationMs(file)
                val newAudio = ExportedAudioEntity(
                    title = title.ifBlank { file.nameWithoutExtension },
                    originalText = text,
                    filePath = file.absolutePath,
                    fileName = file.name,
                    format = format.uppercase(),
                    durationMs = durationMs,
                    fileSizeBytes = file.length(),
                    createdAt = System.currentTimeMillis()
                )
                val id = audioDao.insertAudio(newAudio)
                val savedAudio = newAudio.copy(id = id)

                _exportDialogState.value = ExportDialogState(isOpen = false)
                showSnackbar("Archivo exportado exitosamente: ${file.name}")

                // Auto sync if configured
                val config = webDavConfig.value
                if (config.isEnabled && config.autoSyncOnExport) {
                    launch(Dispatchers.IO) {
                        webDavSyncManager.uploadAudioFile(savedAudio, config)
                    }
                }
            }.onFailure { error ->
                _exportDialogState.value = _exportDialogState.value.copy(
                    isExporting = false,
                    errorMessage = error.localizedMessage ?: "Error al exportar audio"
                )
            }
        }
    }

    // Audio Playback in History
    fun toggleAudioItemPlayback(audio: ExportedAudioEntity) {
        audioPlayerManager.togglePlayPause(audio)
    }

    fun stopAudioItemPlayback() {
        audioPlayerManager.stop()
    }

    fun seekAudioPlayer(positionMs: Long) {
        audioPlayerManager.seekTo(positionMs)
    }

    // Delete single audio
    fun deleteAudioItem(audio: ExportedAudioEntity) {
        viewModelScope.launch {
            if (playerState.value.currentAudioId == audio.id) {
                audioPlayerManager.stop()
            }
            try {
                val file = File(audio.filePath)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            audioDao.deleteAudio(audio)
            showSnackbar("Grabación eliminada")
        }
    }

    // Batch deletion
    fun toggleSelectAudio(id: Long) {
        val current = _selectedAudioIds.value.toMutableSet()
        if (current.contains(id)) {
            current.remove(id)
        } else {
            current.add(id)
        }
        _selectedAudioIds.value = current
    }

    fun selectAllAudios(audios: List<ExportedAudioEntity>) {
        _selectedAudioIds.value = audios.map { it.id }.toSet()
    }

    fun clearAudioSelection() {
        _selectedAudioIds.value = emptySet()
    }

    fun deleteSelectedAudios() {
        val ids = _selectedAudioIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            val all = exportedAudios.value.filter { ids.contains(it.id) }
            all.forEach { audio ->
                if (playerState.value.currentAudioId == audio.id) {
                    audioPlayerManager.stop()
                }
                try {
                    val file = File(audio.filePath)
                    if (file.exists()) file.delete()
                } catch (ignored: Exception) {}
            }
            audioDao.deleteMultiple(ids)
            _selectedAudioIds.value = emptySet()
            showSnackbar("${ids.size} grabaciones eliminadas")
        }
    }

    fun deleteAllAudios() {
        viewModelScope.launch(Dispatchers.IO) {
            audioPlayerManager.stop()
            val audios = exportedAudios.value
            for (audio in audios) {
                try {
                    val file = File(audio.filePath)
                    if (file.exists()) file.delete()
                } catch (_: Exception) {}
            }
            audioDao.deleteAllAudios()
            _selectedAudioIds.value = emptySet()
            showSnackbar("Todas las grabaciones han sido eliminadas")
        }
    }

    fun deleteAllArticles() {
        clearAllArticles()
    }

    fun togglePlayPauseAudio() {
        if (playerState.value.isPlaying) {
            audioPlayerManager.pause()
        } else if (playerState.value.isPaused) {
            audioPlayerManager.resume()
        }
    }

    fun stopAudio() {
        audioPlayerManager.stop()
    }

    fun shareAudioFile(audio: ExportedAudioEntity) {
        try {
            val file = File(audio.filePath)
            if (!file.exists()) {
                showSnackbar("El archivo no existe")
                return
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val mimeType = when (audio.format.uppercase()) {
                "MP3" -> "audio/mpeg"
                "WAV" -> "audio/wav"
                "OGG" -> "audio/ogg"
                "OPUS" -> "audio/opus"
                "M4A" -> "audio/mp4"
                else -> "audio/*"
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, audio.title)
                putExtra(Intent.EXTRA_TEXT, "Audio generado con TTS Studio: ${audio.title}")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(Intent.createChooser(shareIntent, "Compartir audio").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (e: Exception) {
            showSnackbar("Error al compartir: ${e.localizedMessage}")
        }
    }

    // Telegram Actions
    fun updateTelegramConfig(config: TelegramConfig) {
        appSettings.saveTelegramConfig(config)
        showSnackbar("Configuración de Telegram guardada")
    }

    fun testTelegramBot(token: String) {
        viewModelScope.launch {
            val result = TelegramSender.testBotToken(token)
            result.onSuccess { msg ->
                showSnackbar(msg)
            }.onFailure { err ->
                showSnackbar("Error Telegram: ${err.localizedMessage}")
            }
        }
    }

    fun sendAudioViaTelegram(audio: ExportedAudioEntity, user: TelegramUser) {
        val config = telegramConfig.value
        if (config.botToken.isBlank()) {
            showSnackbar("Configura el Token del Bot de Telegram en Ajustes")
            return
        }

        viewModelScope.launch {
            showSnackbar("Enviando '${audio.title}' a ${user.name} en Telegram...")
            val file = File(audio.filePath)
            val result = TelegramSender.sendAudio(
                botToken = config.botToken,
                chatId = user.chatId,
                audioFile = file,
                title = audio.title,
                caption = "Audio TTS: ${audio.title}"
            )
            result.onSuccess { msg ->
                showSnackbar(msg)
            }.onFailure { err ->
                showSnackbar("Fallo al enviar a Telegram: ${err.localizedMessage}")
            }
        }
    }

    // WebDAV Actions
    fun updateWebDavConfig(config: WebDavConfig) {
        appSettings.saveWebDavConfig(config)
        showSnackbar("Configuración WebDAV guardada")
    }

    fun testWebDavConnection() {
        viewModelScope.launch {
            val result = webDavSyncManager.testConnection(webDavConfig.value)
            showSnackbar(result.message)
        }
    }

    fun syncSingleAudioToWebDav(audio: ExportedAudioEntity) {
        viewModelScope.launch {
            showSnackbar("Subiendo ${audio.fileName} a WebDAV...")
            val success = webDavSyncManager.uploadAudioFile(audio, webDavConfig.value)
            if (success) {
                showSnackbar("${audio.fileName} subido con éxito")
            } else {
                showSnackbar("Error al subir ${audio.fileName}")
            }
        }
    }

    fun syncAllAudiosToWebDav(showToast: Boolean = false) {
        val config = webDavConfig.value
        if (config.serverUrl.isBlank()) {
            if (showToast) showSnackbar("Configura la URL de WebDAV primero")
            return
        }
        viewModelScope.launch {
            if (showToast) showSnackbar("Sincronizando audios con WebDAV (/audios)...")
            val result = webDavSyncManager.syncAudios(config)
            result.onSuccess { count ->
                if (showToast) showSnackbar("Sincronización de audios completada ($count elementos)")
            }.onFailure { err ->
                if (showToast) showSnackbar("Error al sincronizar audios: ${err.localizedMessage}")
            }
        }
    }

    suspend fun listRemoteWebDavDirectories(path: String = ""): Result<List<com.example.sync.WebDavItem>> {
        return webDavSyncManager.listRemoteDirectories(webDavConfig.value, path)
    }

    suspend fun createRemoteWebDavDirectory(parentPath: String = "", dirName: String): Result<Boolean> {
        return webDavSyncManager.createRemoteDirectory(webDavConfig.value, parentPath, dirName)
    }

    fun openAudioFolderInFileManager() {
        try {
            val dir = getEffectiveAudioDirectory()
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                dir
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "resource/folder")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(Intent.createChooser(intent, "Abrir carpeta de grabaciones").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (e: Exception) {
            showSnackbar("Carpeta de grabaciones: ${getEffectiveAudioDirectory().absolutePath}")
        }
    }

    // =========================================================================
    // SAVED ARTICLES (LISTAS) & PLAYLIST LOGIC
    // =========================================================================

    fun saveArticle(
        title: String,
        siteName: String,
        url: String,
        cleanText: String,
        imageUrl: String = ""
    ) {
        viewModelScope.launch {
            val entity = SavedArticleEntity(
                title = title.ifBlank { "Artículo guardado" },
                siteName = siteName.ifBlank { "Web" },
                url = url,
                cleanText = cleanText,
                imageUrl = imageUrl,
                dateAdded = System.currentTimeMillis()
            )
            savedArticleDao.insertArticle(entity)
            showSnackbar("Artículo guardado en Listas")
        }
    }

    fun saveArticleFromUrl(url: String, autoPlay: Boolean = false) {
        viewModelScope.launch {
            showSnackbar("Extrayendo contenido con Readability...")
            val result = ArticleExtractor.extractFromUrl(url)
            result.onSuccess { article ->
                val entity = SavedArticleEntity(
                    title = article.title,
                    siteName = article.siteName,
                    url = if (article.url.isNotBlank()) article.url else url,
                    cleanText = article.cleanText,
                    imageUrl = article.imageUrl,
                    dateAdded = System.currentTimeMillis()
                )
                savedArticleDao.insertArticle(entity)
                showSnackbar("Artículo '${article.title}' guardado")
                if (autoPlay) {
                    ttsManager.playText(article.cleanText)
                    if (isFloatingBubbleActive.value) {
                        FloatingBubbleService.start(context)
                    }
                }
            }.onFailure { err ->
                showSnackbar("Error al procesar el enlace: ${err.message ?: "Verifica la URL"}")
            }
        }
    }

    fun deleteArticle(id: Long) {
        viewModelScope.launch {
            savedArticleDao.deleteArticleById(id)
            showSnackbar("Artículo eliminado de la lista")
        }
    }

    fun clearAllArticles() {
        viewModelScope.launch {
            savedArticleDao.deleteAllArticles()
            showSnackbar("Lista de artículos vaciada")
        }
    }

    fun playSingleSavedArticle(article: SavedArticleEntity, useSummary: Boolean = false) {
        val shouldPlaySummary = useSummary || (viewingArticleSummaryMap.value[article.id] == true && !article.aiSummary.isNullOrBlank())
        val textToPlay = if (shouldPlaySummary && !article.aiSummary.isNullOrBlank()) {
            article.aiSummary
        } else {
            article.cleanText
        }
        val displayTitle = if (shouldPlaySummary) "${article.title} (Resumen IA)" else article.title
        currentPlayingTitle.value = displayTitle
        isPlaylistPlaying.value = false
        isHistoryPlaying.value = false
        ttsManager.playText(textToPlay)
        showSnackbar("Reproduciendo: $displayTitle")
    }

    fun startPlaylistPlayback(startIndex: Int = 0) {
        val list = savedArticles.value
        if (list.isEmpty()) {
            showSnackbar("No hay artículos en la lista para reproducir")
            return
        }
        val safeIndex = startIndex.coerceIn(0, list.size - 1)
        currentPlaylistArticleIndex.value = safeIndex
        isPlaylistPlaying.value = true
        isHistoryPlaying.value = false
        val article = list[safeIndex]
        val isAiFiltered = articlesFilterMode.value == "AI_SUMMARY"
        val textToPlay = if (isAiFiltered && !article.aiSummary.isNullOrBlank()) article.aiSummary else article.cleanText
        currentPlayingTitle.value = article.title
        ttsManager.playText(textToPlay)
        showSnackbar("Reproduciendo ${safeIndex + 1}/${list.size}: ${article.title}")
    }

    fun togglePlaylistPlayPause() {
        if (!isPlaylistPlaying.value) {
            startPlaylistPlayback(currentPlaylistArticleIndex.value)
        } else {
            val state = ttsState.value
            when (state.playbackState) {
                TtsPlaybackState.PLAYING -> ttsManager.pause()
                TtsPlaybackState.PAUSED -> ttsManager.resume()
                else -> startPlaylistPlayback(currentPlaylistArticleIndex.value)
            }
        }
    }

    fun playPreviousArticleInPlaylist() {
        val list = savedArticles.value
        if (list.isEmpty()) return
        val prevIndex = if (currentPlaylistArticleIndex.value > 0) currentPlaylistArticleIndex.value - 1 else list.size - 1
        startPlaylistPlayback(prevIndex)
    }

    fun playNextArticleInPlaylist() {
        val list = savedArticles.value
        if (list.isEmpty()) return
        val nextIndex = if (currentPlaylistArticleIndex.value < list.size - 1) currentPlaylistArticleIndex.value + 1 else 0
        startPlaylistPlayback(nextIndex)
    }

    fun stopPlaylist() {
        isPlaylistPlaying.value = false
        ttsManager.stop()
    }

    fun exportSingleArticle(article: SavedArticleEntity, useSummary: Boolean = false, format: String = appSettings.defaultAudioFormat.value) {
        val shouldExportSummary = useSummary || (viewingArticleSummaryMap.value[article.id] == true && !article.aiSummary.isNullOrBlank())
        val textToExport = if (shouldExportSummary && !article.aiSummary.isNullOrBlank()) {
            "${article.title} (Resumen IA)\n\n${article.aiSummary}"
        } else {
            "${article.title}\n\n${article.cleanText}"
        }
        val titleToExport = if (shouldExportSummary) "${article.title}_Resumen_IA" else article.title
        openExportDialog(
            text = textToExport,
            customTitle = titleToExport
        )
    }

    fun exportAllArticlesToAudio(format: String = appSettings.defaultAudioFormat.value) {
        val list = savedArticles.value
        if (list.isEmpty()) {
            showSnackbar("No hay artículos guardados para exportar")
            return
        }
        val combinedText = buildString {
            appendLine("Compilación de Artículos Guardados - TTS Studio")
            appendLine("Total de artículos: ${list.size}")
            appendLine()
            list.forEachIndexed { i, art ->
                appendLine("Artículo ${i + 1}: ${art.title}")
                appendLine("Fuente: ${art.siteName}")
                appendLine()
                appendLine(art.cleanText)
                appendLine()
                appendLine("----------------------------------------")
                appendLine()
            }
        }
        openExportDialog(
            text = combinedText,
            customTitle = "Lista_Completa_${list.size}_Articulos"
        )
    }

    // =========================================================================
    // BROWSER (NAVEGADOR) ACTIONS
    // =========================================================================

    fun onBrowserUrlChanged(newUrl: String) {
        browserUrl.value = newUrl
        updateCurrentTabUrlAndTitle(newUrl)
    }

    fun openNewTabInBackground(url: String? = null) {
        val targetUrl = url?.ifBlank { null } ?: defaultBrowserUrl.value.ifBlank { "https://search.brave.com/" }
        val newTab = BrowserTab(url = targetUrl, title = "Nueva Pestaña")
        val currentList = browserTabs.value.toMutableList()
        currentList.add(newTab)
        browserTabs.value = currentList
        appSettings.saveBrowserTabs(currentList, activeBrowserTabIndex.value)
        syncWebDavTabs()
        showSnackbar("Nueva pestaña abierta en segundo plano")
    }

    fun openNewTab(url: String? = null) {
        val targetUrl = url?.ifBlank { null } ?: defaultBrowserUrl.value.ifBlank { "https://search.brave.com/" }
        val newTab = BrowserTab(url = targetUrl, title = "Nueva Pestaña")
        val currentList = browserTabs.value.toMutableList()
        currentList.add(newTab)
        val newIndex = currentList.size - 1
        browserTabs.value = currentList
        activeBrowserTabIndex.value = newIndex
        browserUrl.value = targetUrl
        appSettings.saveBrowserTabs(currentList, newIndex)
        syncWebDavTabs()
    }

    fun selectBrowserTab(index: Int) {
        val list = browserTabs.value
        if (index in list.indices) {
            activeBrowserTabIndex.value = index
            browserUrl.value = list[index].url
            appSettings.saveBrowserTabs(list, index)
            syncWebDavTabs()
        }
    }

    fun closeBrowserTab(index: Int) {
        val currentList = browserTabs.value.toMutableList()
        if (index in currentList.indices) {
            currentList.removeAt(index)
            if (currentList.isEmpty()) {
                val fallbackUrl = defaultBrowserUrl.value.ifBlank { "https://search.brave.com/" }
                currentList.add(BrowserTab(url = fallbackUrl, title = "Inicio"))
            }
            val newActiveIndex = activeBrowserTabIndex.value.coerceIn(0, currentList.size - 1)
            browserTabs.value = currentList
            activeBrowserTabIndex.value = newActiveIndex
            browserUrl.value = currentList[newActiveIndex].url
            appSettings.saveBrowserTabs(currentList, newActiveIndex)
            syncWebDavTabs()
        }
    }

    fun closeAllTabs() {
        val fallbackUrl = defaultBrowserUrl.value.ifBlank { "https://search.brave.com/" }
        val initial = listOf(BrowserTab(url = fallbackUrl, title = "Inicio"))
        browserTabs.value = initial
        activeBrowserTabIndex.value = 0
        browserUrl.value = fallbackUrl
        appSettings.clearBrowserTabs()
        appSettings.saveBrowserTabs(initial, 0)
        syncWebDavTabs()
        showSnackbar("Pestañas cerradas")
    }

    fun switchToNextTab() {
        val list = browserTabs.value
        if (list.size > 1) {
            val nextIndex = (activeBrowserTabIndex.value + 1) % list.size
            selectBrowserTab(nextIndex)
        }
    }

    fun switchToPreviousTab() {
        val list = browserTabs.value
        if (list.size > 1) {
            val prevIndex = if (activeBrowserTabIndex.value - 1 < 0) list.size - 1 else activeBrowserTabIndex.value - 1
            selectBrowserTab(prevIndex)
        }
    }

    fun updateCurrentTabUrlAndTitle(url: String, title: String? = null) {
        val list = browserTabs.value.toMutableList()
        val index = activeBrowserTabIndex.value
        if (index in list.indices) {
            val current = list[index]
            val updatedTitle = if (!title.isNullOrBlank()) title.trim() else current.title
            list[index] = current.copy(url = url, title = updatedTitle)
            browserTabs.value = list
            appSettings.saveBrowserTabs(list, index)
            syncWebDavTabs()
        }
    }

    fun syncWebDavTabs(showToast: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isBlank()) {
                if (showToast) showSnackbar("WebDAV no configurado en Ajustes")
                return@launch
            }
            val result = webDavSyncManager.uploadBrowserTabs(cfg, browserTabs.value, activeBrowserTabIndex.value)
            result.onSuccess {
                if (showToast) {
                    showSnackbar("Pestañas sincronizadas con WebDAV (/navegador)")
                }
            }.onFailure { err ->
                if (showToast) {
                    showSnackbar("Error sincronizando pestañas: ${err.message ?: "Fallo de conexión"}")
                }
            }
        }
    }

    // =========================================================================
    // BROWSER HTTP AUTH & CACHE
    // =========================================================================
    private val httpAuthCache = mutableMapOf<String, Pair<String, String>>()

    fun saveCachedHttpAuth(host: String, user: String, pass: String) {
        httpAuthCache[host] = Pair(user, pass)
        try {
            val prefs = context.getSharedPreferences("http_auth_cache", Context.MODE_PRIVATE)
            prefs.edit().putString("${host}_u", user).putString("${host}_p", pass).apply()
        } catch (_: Exception) {}
    }

    fun getCachedHttpAuth(host: String): Pair<String, String>? {
        httpAuthCache[host]?.let { return it }
        return try {
            val prefs = context.getSharedPreferences("http_auth_cache", Context.MODE_PRIVATE)
            val u = prefs.getString("${host}_u", null)
            val p = prefs.getString("${host}_p", null)
            if (!u.isNullOrBlank() && p != null) {
                val pair = Pair(u, p)
                httpAuthCache[host] = pair
                pair
            } else null
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // BROWSER HISTORY (HISTORIAL DE NAVEGACIÓN)
    // =========================================================================
    fun recordWebVisit(url: String, title: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("chrome:")) return
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTitle = if (title.isNotBlank() && title != url) title.trim() else url
            val entity = com.example.data.local.WebHistoryEntity(
                url = url,
                title = cleanTitle,
                visitedAt = System.currentTimeMillis()
            )
            webHistoryDao.insertWebHistory(entity)

            // Sync to WebDAV /navegador/historial.json in background if WebDAV is enabled
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncBrowserHistory(cfg)
            }
        }
    }

    fun deleteWebHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            webHistoryDao.deleteById(id)
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncBrowserHistory(cfg)
            }
        }
    }

    fun clearWebHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            webHistoryDao.deleteAllWebHistory()
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncBrowserHistory(cfg)
            }
            showSnackbar("Historial de navegación vaciado")
        }
    }

    fun syncBrowserHistoryToWebDAV(showToast: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isBlank()) {
                if (showToast) showSnackbar("WebDAV no configurado en Ajustes")
                return@launch
            }
            isSyncingBrowserHistory.value = true
            val result = webDavSyncManager.syncBrowserHistory(cfg)
            isSyncingBrowserHistory.value = false
            result.onSuccess {
                if (showToast) {
                    showSnackbar("Historial guardado en WebDAV (/navegador/historial.json)")
                }
            }.onFailure { err ->
                if (showToast) {
                    showSnackbar("Error sincronizando historial WebDAV: ${err.message ?: "Fallo de conexión"}")
                }
            }
        }
    }

    fun deleteWebHistoryItem(item: com.example.data.local.WebHistoryEntity) {
        deleteWebHistoryItem(item.id)
    }

    fun clearAllWebHistory() {
        clearWebHistory()
    }

    fun syncBrowserHistoryToWebDav(showToast: Boolean = false) {
        syncBrowserHistoryToWebDAV(showToast)
    }

    fun syncWebDavHistorial(showToast: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isBlank()) {
                if (showToast) showSnackbar("WebDAV no configurado en Ajustes")
                return@launch
            }
            isSyncingHistorial.value = true
            val result = webDavSyncManager.syncHistorial(cfg)
            isSyncingHistorial.value = false
            result.onSuccess { count ->
                if (showToast) {
                    showSnackbar("Historial sincronizado con WebDAV ($count elementos)")
                }
            }.onFailure { err ->
                if (showToast) {
                    showSnackbar("Error sincronizando Historial: ${err.message ?: "Fallo de conexión"}")
                }
            }
        }
    }

    fun checkAndSyncWebDavHistorialOnOpen() {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                isSyncingHistorial.value = true
                webDavSyncManager.syncHistorial(cfg)
                isSyncingHistorial.value = false
            }
        }
    }

    fun playHistoryItem(item: PlaybackHistoryEntity, index: Int = -1, useSummary: Boolean = false) {
        val list = playbackHistory.value
        val actualIndex = if (index >= 0) index else list.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
        currentHistoryIndex.value = actualIndex
        isHistoryPlaying.value = true
        isPlaylistPlaying.value = false
        val shouldPlaySummary = useSummary || (viewingHistorySummaryMap.value[item.id] == true && !item.aiSummary.isNullOrBlank())
        val textToPlay = if (shouldPlaySummary && !item.aiSummary.isNullOrBlank()) {
            item.aiSummary
        } else {
            item.text
        }
        val displayTitle = if (shouldPlaySummary) "${item.title} (Resumen IA)" else item.title
        currentPlayingTitle.value = displayTitle
        inputText.value = textToPlay
        ttsManager.playText(textToPlay)
        showSnackbar("Reproduciendo historial: $displayTitle")
    }

    fun playNextHistoryItem() {
        val list = playbackHistory.value
        if (list.isEmpty()) return
        val nextIndex = (currentHistoryIndex.value + 1) % list.size
        playHistoryItem(list[nextIndex], nextIndex)
    }

    fun playPreviousHistoryItem() {
        val list = playbackHistory.value
        if (list.isEmpty()) return
        val prevIndex = if (currentHistoryIndex.value - 1 < 0) list.size - 1 else currentHistoryIndex.value - 1
        playHistoryItem(list[prevIndex], prevIndex)
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            playbackHistoryDao.deleteById(id)
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncHistorial(cfg)
            }
            showSnackbar("Elemento eliminado del historial")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            playbackHistoryDao.clearAllHistory()
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncHistorial(cfg)
            }
            showSnackbar("Historial borrado completamente")
        }
    }

    fun recordPlaybackHistory(text: String, source: String = "Lector") {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val firstLine = clean.lines().firstOrNull { it.isNotBlank() } ?: "Reproducción"
            val sanitized = firstLine.replace(Regex("[^\\p{L}\\p{N}\\s,.-]"), "").trim().replace(Regex("\\s+"), " ")
            val words = sanitized.split(" ").filter { it.isNotEmpty() }
            val title = if (words.size > 8) {
                words.take(8).joinToString(" ") + "..."
            } else if (sanitized.length > 50) {
                sanitized.take(47) + "..."
            } else {
                sanitized.ifBlank { "Reproducción de texto" }
            }

            val entity = PlaybackHistoryEntity(
                title = title,
                text = clean,
                source = source,
                timestamp = System.currentTimeMillis(),
                characterCount = clean.length
            )
            playbackHistoryDao.insertHistory(entity)

            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncHistorial(cfg)
            }
        }
    }

    fun setDefaultAudioFormat(format: String) {
        appSettings.setDefaultAudioFormat(format)
        showSnackbar("Formato de audio predeterminado: ${format.uppercase()}")
    }

    fun syncWebDavListas(showToast: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isBlank()) {
                if (showToast) showSnackbar("WebDAV no configurado en Ajustes")
                return@launch
            }
            isSyncingListas.value = true
            val result = webDavSyncManager.syncListas(cfg)
            isSyncingListas.value = false
            result.onSuccess { count ->
                if (showToast) {
                    showSnackbar("Sincronización WebDAV completada ($count artículos)")
                }
            }.onFailure { err ->
                if (showToast) {
                    showSnackbar("Error sincronizando WebDAV: ${err.message ?: "Fallo de conexión"}")
                }
            }
        }
    }

    fun checkAndSyncWebDavListasOnOpen() {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                isSyncingListas.value = true
                webDavSyncManager.syncListas(cfg)
                isSyncingListas.value = false
            }
        }
    }

    fun pasteBrowserUrlFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (clipboard.hasPrimaryClip() && (clipboard.primaryClip?.itemCount ?: 0) > 0) {
            val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            if (!text.isNullOrBlank()) {
                val formatted = if (text.startsWith("http://", true) || text.startsWith("https://", true)) text else "https://$text"
                browserUrl.value = formatted
                updateCurrentTabUrlAndTitle(formatted)
                showSnackbar("URL pegada del portapapeles")
            } else {
                showSnackbar("El portapapeles no contiene una URL válida")
            }
        } else {
            showSnackbar("El portapapeles está vacío")
        }
    }

    fun setDefaultBrowserUrl(url: String) {
        val clean = if (url.isNotBlank()) url.trim() else "https://search.brave.com/"
        appSettings.setDefaultBrowserUrl(clean)
        showSnackbar("Página de inicio configurada: $clean")
    }

    fun loadBrowserUrl(url: String) {
        val defaultUrl = defaultBrowserUrl.value.ifBlank { "https://search.brave.com/" }
        val formatted = when {
            url.isBlank() -> defaultUrl
            url.startsWith("http://", true) || url.startsWith("https://", true) -> url.trim()
            url.contains(".") -> "https://${url.trim()}"
            else -> "https://search.brave.com/search?q=${Uri.encode(url.trim())}"
        }
        browserUrl.value = formatted
        updateCurrentTabUrlAndTitle(formatted)
    }

    fun onParagraphSelectedFromWeb(index: Int, paragraphText: String) {
        viewModelScope.launch(Dispatchers.Main) {
            currentBrowserParagraphIndex.value = index
        }
    }

    fun playSingleParagraph(paragraph: String) {
        val clean = paragraph.trim()
        if (clean.isNotBlank()) {
            // As per user specification: Paragraph reading does NOT add to history
            ttsManager.playSingleParagraphOnly(clean)
        }
    }

    fun onParagraphDoubleClickedFromWeb(index: Int, paragraphText: String) {
        viewModelScope.launch(Dispatchers.Main) {
            isParagraphReadingActive.value = true
            currentBrowserParagraphIndex.value = index
            val clean = paragraphText.trim()
            if (clean.isNotBlank()) {
                // Paragraph reading is an exception: do NOT add to history
                ttsManager.playSingleParagraphOnly(clean)
            }
        }
    }

    fun onParagraphClickedFromWeb(index: Int, paragraphText: String) {
        onParagraphDoubleClickedFromWeb(index, paragraphText)
    }

    fun toggleParagraphReading() {
        isParagraphReadingActive.value = !isParagraphReadingActive.value
        val status = if (isParagraphReadingActive.value) "activada" else "desactivada"
        showSnackbar("Lectura por párrafos $status")
    }

    fun toggleReadabilityMode() {
        isReadabilityActive.value = !isReadabilityActive.value
        if (isReadabilityActive.value) {
            fetchArticleForReadability()
        }
    }

    fun fetchArticleForReadability() {
        viewModelScope.launch {
            isBrowserLoading.value = true
            val url = browserUrl.value
            val res = ArticleExtractor.extractFromUrl(url)
            res.onSuccess { article ->
                currentWebArticle.value = article
                browserParagraphs.value = article.paragraphs
                isBrowserLoading.value = false
            }.onFailure {
                isBrowserLoading.value = false
                showSnackbar("No se pudo extraer el modo lectura")
            }
        }
    }

    fun readFullWebPage() {
        viewModelScope.launch {
            isBrowserLoading.value = true
            showSnackbar("Extrayendo y preparando lectura de la página completa...")
            val url = browserUrl.value
            val res = ArticleExtractor.extractFromUrl(url)
            isBrowserLoading.value = false
            res.onSuccess { article ->
                currentWebArticle.value = article
                browserParagraphs.value = article.paragraphs
                recordPlaybackHistory(article.cleanText, "Navegador (${article.siteName})")
                ttsManager.playText(article.cleanText)
                showSnackbar("Leyendo: ${article.title}")
            }.onFailure { err ->
                showSnackbar("Error al procesar la página: ${err.message ?: "Error desconocido"}")
            }
        }
    }

    fun saveCurrentWebArticle() {
        viewModelScope.launch {
            val cached = currentWebArticle.value
            if (cached != null && cached.url == browserUrl.value) {
                saveArticle(
                    title = cached.title,
                    siteName = cached.siteName,
                    url = cached.url,
                    cleanText = cached.cleanText,
                    imageUrl = cached.imageUrl
                )
            } else {
                saveArticleFromUrl(browserUrl.value, autoPlay = false)
            }
        }
    }

    fun loadArticleImageIfMissing(article: SavedArticleEntity) {
        if (article.imageUrl.isBlank() && article.url.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                val foundImg = ArticleExtractor.extractOgImageFromUrl(article.url)
                if (!foundImg.isNullOrBlank()) {
                    savedArticleDao.updateArticle(article.copy(imageUrl = foundImg))
                }
            }
        }
    }

    fun playBrowserNextParagraph() {
        val paras = browserParagraphs.value
        if (paras.isEmpty()) {
            ttsManager.nextParagraph()
            return
        }
        val nextIdx = (currentBrowserParagraphIndex.value + 1).coerceAtMost(paras.size - 1)
        currentBrowserParagraphIndex.value = nextIdx
        ttsManager.playSingleParagraphOnly(paras[nextIdx])
    }

    fun playBrowserPreviousParagraph() {
        val paras = browserParagraphs.value
        if (paras.isEmpty()) {
            ttsManager.previousParagraph()
            return
        }
        val prevIdx = (currentBrowserParagraphIndex.value - 1).coerceAtLeast(0)
        currentBrowserParagraphIndex.value = prevIdx
        ttsManager.playSingleParagraphOnly(paras[prevIdx])
    }

    // =========================================================================
    // EXTERNAL SHARE INTENT HANDLING
    // =========================================================================

    fun playStartingFromParagraph(paragraphIndex: Int) {
        val text = inputText.value
        if (text.isNotBlank()) {
            isPlaylistPlaying.value = false
            isHistoryPlaying.value = false
            ttsManager.playText(text, startIndex = paragraphIndex)
            if (isFloatingBubbleActive.value) {
                FloatingBubbleService.start(context)
            }
        }
    }

    fun addExcludedPattern(pattern: String) {
        appSettings.addExcludedPattern(pattern)
    }

    fun removeExcludedPattern(pattern: String) {
        appSettings.removeExcludedPattern(pattern)
    }

    fun updateExcludedPattern(index: Int, pattern: String) {
        appSettings.updateExcludedPattern(index, pattern)
    }

    fun shareConfiguration() {
        try {
            val json = appSettings.exportConfigurationJson()
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Configuración TTS Studio (JSON)")
                putExtra(Intent.EXTRA_TEXT, json)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(Intent.createChooser(shareIntent, "Exportar configuración").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
            showSnackbar("Configuración lista para compartir o guardar")
        } catch (e: Exception) {
            showSnackbar("Error al exportar configuración: ${e.localizedMessage}")
        }
    }

    fun importConfiguration(jsonStr: String): Boolean {
        val success = appSettings.importConfigurationJson(jsonStr)
        if (success) {
            showSnackbar("Configuración importada exitosamente")
        } else {
            showSnackbar("Error: formato de configuración inválido")
        }
        return success
    }

    /**
     * Directly saves incoming shared content or URL to Listas without any popup dialog
     * and without auto-playing, placing the newly added item at the top of the list.
     */
    fun handleIncomingShareDirectly(content: String, onDone: (() -> Unit)? = null) {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return

        val urlRegex = Regex("""https?://[^\s]+""")
        val foundUrl = urlRegex.find(trimmed)?.value
        val isUrl = trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) ||
                (trimmed.contains("www.") && !trimmed.contains(" ")) ||
                (trimmed.contains("http://") || trimmed.contains("https://")) ||
                foundUrl != null

        viewModelScope.launch(Dispatchers.IO) {
            val extractedUrl = foundUrl ?: if (isUrl) {
                if (trimmed.startsWith("http")) trimmed else "https://$trimmed"
            } else null

            if (extractedUrl != null) {
                val result = ArticleExtractor.extractFromUrl(extractedUrl)
                result.onSuccess { article ->
                    val finalUrl = if (article.url.isNotBlank()) article.url else extractedUrl
                    val entity = SavedArticleEntity(
                        title = article.title.ifBlank { "Artículo Web" },
                        siteName = article.siteName.ifBlank { "Web" },
                        url = finalUrl,
                        cleanText = article.cleanText,
                        imageUrl = article.imageUrl,
                        dateAdded = System.currentTimeMillis()
                    )
                    savedArticleDao.insertArticle(entity)
                }.onFailure {
                    val host = try { Uri.parse(extractedUrl).host ?: "Web" } catch (_: Exception) { "Web" }
                    val entity = SavedArticleEntity(
                        title = "Enlace: $host",
                        siteName = host,
                        url = extractedUrl,
                        cleanText = trimmed,
                        dateAdded = System.currentTimeMillis()
                    )
                    savedArticleDao.insertArticle(entity)
                }
            } else {
                val firstLine = trimmed.lines().firstOrNull { it.isNotBlank() } ?: "Texto compartido"
                val entity = SavedArticleEntity(
                    title = firstLine.take(60),
                    siteName = "Texto Compartido",
                    url = "",
                    cleanText = trimmed,
                    dateAdded = System.currentTimeMillis()
                )
                savedArticleDao.insertArticle(entity)
            }

            // Sync with WebDAV /Listas in background if configured
            val cfg = appSettings.loadWebDavConfig()
            if (cfg.serverUrl.isNotBlank() && cfg.isEnabled) {
                webDavSyncManager.syncListas(cfg)
            }

            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(context, "URL agregada a la lista", android.widget.Toast.LENGTH_SHORT).show()
                onDone?.invoke()
            }
        }
    }

    fun handleIncomingShare(content: String) {
        handleIncomingShareDirectly(content)
    }

    fun handleShareReadAloud() {
        val content = incomingShareContent.value ?: return
        showShareOptionsDialog.value = false
        val isUrl = content.startsWith("http://", true) || content.startsWith("https://", true) ||
                (content.contains("www.") && !content.contains(" "))

        if (isUrl) {
            val url = if (content.startsWith("http://", true) || content.startsWith("https://", true)) content else "https://$content"
            viewModelScope.launch {
                isExtractingShare.value = true
                showSnackbar("Extrayendo contenido limpio con Readability...")
                val res = ArticleExtractor.extractFromUrl(url)
                isExtractingShare.value = false
                res.onSuccess { article ->
                    inputText.value = article.cleanText
                    currentTab.value = 0 // Switch to Lector
                    recordPlaybackHistory(article.cleanText, "Compartido (${article.siteName})")
                    ttsManager.playText(article.cleanText)
                    if (isFloatingBubbleActive.value) {
                        FloatingBubbleService.start(context)
                    }
                }.onFailure {
                    showSnackbar("Error al procesar el enlace. Leyendo texto compartido.")
                    inputText.value = content
                    recordPlaybackHistory(content, "Compartido")
                    ttsManager.playText(content)
                }
            }
        } else {
            inputText.value = content
            currentTab.value = 0 // Lector
            recordPlaybackHistory(content, "Compartido")
            ttsManager.playText(content)
            if (isFloatingBubbleActive.value) {
                FloatingBubbleService.start(context)
            }
        }
    }

    fun handleShareSaveToList() {
        val content = incomingShareContent.value ?: return
        handleIncomingShareDirectly(content)
    }

    fun dismissShareOptions() {
        showShareOptionsDialog.value = false
        incomingShareContent.value = null
    }

    fun setAppTheme(theme: AppTheme) {
        appSettings.setAppTheme(theme)
        showSnackbar("Tema cambiado a: ${theme.displayName}")
    }

    fun startSleepTimer(context: Context, minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        sleepTimerMinutes.value = minutes
        val totalSecs = minutes * 60
        sleepTimerRemainingSeconds.value = totalSecs
        showSnackbar("Temporizador activado: $minutes minutos")

        sleepTimerJob = viewModelScope.launch(Dispatchers.Default) {
            while (sleepTimerRemainingSeconds.value > 0) {
                delay(1000L)
                sleepTimerRemainingSeconds.value -= 1
            }
            withContext(Dispatchers.Main) {
                ttsManager.stop()
                audioPlayerManager.stop()
                FloatingBubbleService.stop(context)
                showSnackbar("Temporizador finalizado. Cerrando la aplicación...")
                delay(500L)
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerMinutes.value = null
        sleepTimerRemainingSeconds.value = 0
        showSnackbar("Temporizador cancelado")
    }

    fun toggleDarkMode() {
        isDarkMode.value = when (isDarkMode.value) {
            null -> true
            true -> false
            false -> null
        }
    }

    fun toggleFloatingBubble(context: Context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            showSnackbar("Se requiere permiso de superposición para el Círculo Flotante")
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                showSnackbar("Abre Ajustes para permitir 'Mostrar sobre otras aplicaciones'")
            }
            return
        }

        val newActive = !isFloatingBubbleActive.value
        if (newActive) {
            FloatingBubbleService.start(context)
            appSettings.setFloatingBubbleActive(true)
            showSnackbar("Círculo Flotante TTS activado")
        } else {
            FloatingBubbleService.stop(context)
            appSettings.setFloatingBubbleActive(false)
            showSnackbar("Círculo Flotante TTS desactivado")
        }
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // AI Helper Methods
    fun saveAiConfig(config: AiModelConfig) {
        appSettings.saveAiConfig(config)
        showSnackbar("Configuración de IA guardada")
    }

    fun fetchAiModels(onResult: (List<String>?, String?) -> Unit) {
        val cfg = aiConfig.value
        if (cfg.baseUrl.isBlank()) {
            onResult(null, "Por favor introduce la URL del proveedor")
            return
        }
        isFetchingAiModels.value = true
        viewModelScope.launch {
            val res = OpenAiCompatibleClient.fetchModels(cfg.baseUrl, cfg.apiKey)
            isFetchingAiModels.value = false
            res.onSuccess { models ->
                appSettings.saveAiConfig(cfg.copy(availableModels = models))
                onResult(models, null)
            }.onFailure { err ->
                onResult(null, err.localizedMessage ?: "Error al consultar modelos")
            }
        }
    }

    fun addAiPrompt(prompt: String) {
        appSettings.addAiPrompt(prompt)
        showSnackbar("Prompt añadido")
    }

    fun removeAiPrompt(index: Int) {
        appSettings.removeAiPrompt(index)
        showSnackbar("Prompt eliminado")
    }

    fun setFirstAiPrompt(index: Int) {
        appSettings.setFirstAiPrompt(index)
        showSnackbar("Prompt establecido como principal (primer prompt)")
    }

    fun updateAiPrompt(index: Int, newText: String) {
        appSettings.updateAiPrompt(index, newText)
        showSnackbar("Prompt actualizado")
    }

    fun summarizeArticleWithAi(articleId: Long) {
        AiSummarizerService.startSummarizeArticle(getApplication(), articleId)
        showSnackbar("Iniciando resumen IA en segundo plano...")
    }

    fun summarizeHistoryWithAi(historyId: Long) {
        AiSummarizerService.startSummarizeHistory(getApplication(), historyId)
        showSnackbar("Iniciando resumen IA en segundo plano...")
    }

    fun summarizeAllArticlesWithAi() {
        val toSummarize = savedArticles.value.filter { it.aiSummary.isNullOrBlank() }
        if (toSummarize.isEmpty()) {
            showSnackbar("Todos los artículos ya cuentan con resumen IA")
            return
        }
        AiSummarizerService.startSummarizeAllArticles(getApplication())
        showSnackbar("Resumiendo ${toSummarize.size} artículos en segundo plano...")
    }

    fun deleteArticleAiSummary(articleId: Long) {
        viewModelScope.launch {
            savedArticleDao.clearAiSummary(articleId)
            val map = viewingArticleSummaryMap.value.toMutableMap()
            map.remove(articleId)
            viewingArticleSummaryMap.value = map
            showSnackbar("Resumen IA eliminado")
        }
    }

    fun deleteHistoryAiSummary(historyId: Long) {
        viewModelScope.launch {
            playbackHistoryDao.clearAiSummary(historyId)
            val map = viewingHistorySummaryMap.value.toMutableMap()
            map.remove(historyId)
            viewingHistorySummaryMap.value = map
            showSnackbar("Resumen IA eliminado")
        }
    }

    fun toggleArticleAiView(articleId: Long, showSummary: Boolean) {
        val map = viewingArticleSummaryMap.value.toMutableMap()
        map[articleId] = showSummary
        viewingArticleSummaryMap.value = map
    }

    fun toggleHistoryAiView(historyId: Long, showSummary: Boolean) {
        val map = viewingHistorySummaryMap.value.toMutableMap()
        map[historyId] = showSummary
        viewingHistorySummaryMap.value = map
    }

    // --- Clipboard Monitor Controls ---
    fun toggleClipboardMonitor(context: Context) {
        val currentlyActive = isClipboardMonitorActive.value
        if (currentlyActive) {
            ClipboardMonitorService.stop(context)
            appSettings.setClipboardMonitorActive(false)
            showSnackbar("Monitor de portapapeles desactivado")
        } else {
            ClipboardMonitorService.start(context)
            appSettings.setClipboardMonitorActive(true)
            showSnackbar("Monitor de portapapeles activado. Notificación lista en la barra.")
        }
    }

    // --- Fullscreen Article Reader & Paragraph Controls ---
    fun openFullscreenArticle(article: SavedArticleEntity) {
        activeFullscreenArticle.value = article
    }

    fun closeFullscreenArticle() {
        activeFullscreenArticle.value = null
    }

    fun redownloadArticleWithReadability(article: SavedArticleEntity) {
        if (article.url.isBlank()) {
            showSnackbar("El artículo no tiene una URL para volver a descargar.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            isRedownloadingReadability.value = true
            showSnackbar("Descargando contenido completo con Readability...")
            val result = ArticleExtractor.extractFromUrl(article.url)
            result.fold(
                onSuccess = { extracted ->
                    val updated = article.copy(
                        title = if (extracted.title.isNotBlank()) extracted.title else article.title,
                        siteName = if (extracted.siteName.isNotBlank()) extracted.siteName else article.siteName,
                        cleanText = if (extracted.cleanText.isNotBlank()) extracted.cleanText else article.cleanText,
                        imageUrl = if (extracted.imageUrl.isNotBlank()) extracted.imageUrl else article.imageUrl
                    )
                    savedArticleDao.updateArticle(updated)
                    activeFullscreenArticle.value = updated
                    showSnackbar("Artículo actualizado con Readability.")
                },
                onFailure = { err ->
                    showSnackbar("Error al descargar con Readability: ${err.message}")
                }
            )
            isRedownloadingReadability.value = false
        }
    }

    fun playArticleFromParagraph(article: SavedArticleEntity, paragraphIndex: Int, useSummary: Boolean = false) {
        val shouldPlaySummary = useSummary || (viewingArticleSummaryMap.value[article.id] == true && !article.aiSummary.isNullOrBlank())
        val textToPlay = if (shouldPlaySummary && !article.aiSummary.isNullOrBlank()) {
            article.aiSummary!!
        } else {
            article.cleanText
        }
        val displayTitle = if (shouldPlaySummary) "${article.title} (Resumen IA)" else article.title
        currentPlayingTitle.value = displayTitle
        currentPlayingArticleId.value = article.id
        isPlaylistPlaying.value = false
        isHistoryPlaying.value = false
        ttsManager.playText(textToPlay, startIndex = paragraphIndex)
        showSnackbar("Reproduciendo párrafo ${paragraphIndex + 1} de: $displayTitle")
    }

    // --- AI Multi-Model Management ---
    fun setActiveAiModel(id: String) {
        appSettings.setActiveAiModel(id)
        showSnackbar("Modelo de IA activo seleccionado")
    }

    fun moveAiModelUp(index: Int) {
        appSettings.moveAiModelUp(index)
    }

    fun moveAiModelDown(index: Int) {
        appSettings.moveAiModelDown(index)
    }

    fun saveOrUpdateAiModel(model: AiModelEntry, makeActive: Boolean = false) {
        appSettings.saveOrUpdateAiModel(model, makeActive)
        showSnackbar("Configuración de modelo guardada")
    }

    fun deleteAiModel(id: String) {
        appSettings.deleteAiModel(id)
        showSnackbar("Modelo eliminado")
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayerManager.stop()
        if (instance == this) {
            instance = null
        }
    }

    companion object {
        @Volatile
        var instance: MainViewModel? = null
    }
}
