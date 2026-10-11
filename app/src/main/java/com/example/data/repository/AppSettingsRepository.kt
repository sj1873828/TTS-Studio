package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.browser.BrowserTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class WebDavConfig(
    val serverUrl: String = "http://192.168.1.100:8080/webdav",
    val username: String = "",
    val password: String = "",
    val remoteDirectory: String = "/TTS_Audios",
    val autoSyncOnExport: Boolean = false,
    val syncOnAppOpen: Boolean = true,
    val isEnabled: Boolean = false
)

data class TelegramUser(
    val name: String,
    val chatId: String
)

data class TelegramConfig(
    val botToken: String = "",
    val rawUsersCsv: String = "angel,584622"
) {
    val users: List<TelegramUser>
        get() {
            if (rawUsersCsv.isBlank()) return emptyList()
            return rawUsersCsv.lines()
                .flatMap { line -> line.split(";") }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { item ->
                    val parts = item.split(",")
                    if (parts.size >= 2) {
                        val name = parts[0].trim()
                        val chatId = parts[1].trim()
                        if (name.isNotEmpty() && chatId.isNotEmpty()) {
                            TelegramUser(name, chatId)
                        } else null
                    } else null
                }
        }
}

data class TtsPreferences(
    val selectedEngine: String = "",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val languageCode: String = "es-ES",
    val selectedVoiceName: String = "",
    val minBlockChars: Int = 1000,
    val maxBlockChars: Int = 2000
)

class AppSettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("tts_studio_prefs", Context.MODE_PRIVATE)

    private val _webDavConfig = MutableStateFlow(loadWebDavConfig())
    val webDavConfig: StateFlow<WebDavConfig> = _webDavConfig.asStateFlow()

    private val _telegramConfig = MutableStateFlow(loadTelegramConfig())
    val telegramConfig: StateFlow<TelegramConfig> = _telegramConfig.asStateFlow()

    private val _ttsPreferences = MutableStateFlow(loadTtsPreferences())
    val ttsPreferences: StateFlow<TtsPreferences> = _ttsPreferences.asStateFlow()

    private val _excludedTtsPatterns = MutableStateFlow(loadExcludedTtsPatterns())
    val excludedTtsPatterns: StateFlow<List<String>> = _excludedTtsPatterns.asStateFlow()

    private val _isFloatingBubbleActive = MutableStateFlow(
        prefs.getBoolean("floating_bubble_active", false)
    )
    val isFloatingBubbleActive: StateFlow<Boolean> = _isFloatingBubbleActive.asStateFlow()

    private val _localAudioDirectory = MutableStateFlow(
        prefs.getString("local_audio_dir", "") ?: ""
    )
    val localAudioDirectory: StateFlow<String> = _localAudioDirectory.asStateFlow()

    private val _defaultAudioFormat = MutableStateFlow(
        prefs.getString("default_audio_format", "MP3") ?: "MP3"
    )
    val defaultAudioFormat: StateFlow<String> = _defaultAudioFormat.asStateFlow()

    private val _lastExportFormat = MutableStateFlow(
        prefs.getString("last_export_format", "MP3") ?: "MP3"
    )
    val lastExportFormat: StateFlow<String> = _lastExportFormat.asStateFlow()

    private val _defaultBrowserUrl = MutableStateFlow(
        prefs.getString("default_browser_url", "https://search.brave.com/") ?: "https://search.brave.com/"
    )
    val defaultBrowserUrl: StateFlow<String> = _defaultBrowserUrl.asStateFlow()

    private val _appTheme = MutableStateFlow(
        com.example.ui.theme.AppTheme.fromId(prefs.getString("app_theme", com.example.ui.theme.AppTheme.CURRENT.id) ?: com.example.ui.theme.AppTheme.CURRENT.id)
    )
    val appTheme: StateFlow<com.example.ui.theme.AppTheme> = _appTheme.asStateFlow()

    fun setAppTheme(theme: com.example.ui.theme.AppTheme) {
        prefs.edit().putString("app_theme", theme.id).apply()
        _appTheme.value = theme
    }

    fun setDefaultBrowserUrl(url: String) {
        val safeUrl = if (url.isNotBlank()) url.trim() else "https://search.brave.com/"
        prefs.edit().putString("default_browser_url", safeUrl).apply()
        _defaultBrowserUrl.value = safeUrl
    }

    fun setDefaultAudioFormat(format: String) {
        val safe = if (format.isNotBlank()) format.uppercase() else "MP3"
        prefs.edit().putString("default_audio_format", safe).apply()
        _defaultAudioFormat.value = safe
        // Also update lastExportFormat so existing flows pick it up immediately
        prefs.edit().putString("last_export_format", safe).apply()
        _lastExportFormat.value = safe
    }

    fun setLastExportFormat(format: String) {
        val safe = if (format.isNotBlank()) format.uppercase() else "MP3"
        prefs.edit().putString("last_export_format", safe).apply()
        _lastExportFormat.value = safe
    }

    fun saveBrowserTabs(tabs: List<BrowserTab>, activeIndex: Int) {
        try {
            val jsonArray = JSONArray()
            for (tab in tabs) {
                val obj = JSONObject()
                obj.put("id", tab.id)
                obj.put("url", tab.url)
                obj.put("title", tab.title)
                jsonArray.put(obj)
            }
            prefs.edit()
                .putString("saved_browser_tabs_json", jsonArray.toString())
                .putInt("saved_browser_active_tab_index", activeIndex)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadBrowserTabs(): Pair<List<BrowserTab>, Int> {
        val jsonStr = prefs.getString("saved_browser_tabs_json", null)
        val activeIndex = prefs.getInt("saved_browser_active_tab_index", 0)
        if (jsonStr.isNullOrBlank()) {
            return Pair(emptyList(), 0)
        }
        return try {
            val list = mutableListOf<BrowserTab>()
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.optString("id", java.util.UUID.randomUUID().toString())
                val url = obj.optString("url", "")
                val title = obj.optString("title", "Nueva Pestaña")
                if (url.isNotBlank()) {
                    list.add(BrowserTab(id = id, url = url, title = title))
                }
            }
            Pair(list, activeIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
        } catch (e: Exception) {
            Pair(emptyList(), 0)
        }
    }

    fun clearBrowserTabs() {
        prefs.edit()
            .remove("saved_browser_tabs_json")
            .remove("saved_browser_active_tab_index")
            .apply()
    }

    fun setLocalAudioDirectory(path: String) {
        prefs.edit().putString("local_audio_dir", path).apply()
        _localAudioDirectory.value = path
    }

    fun loadWebDavConfig(): WebDavConfig {
        return WebDavConfig(
            serverUrl = prefs.getString("webdav_url", "http://192.168.1.100:8080/webdav") ?: "http://192.168.1.100:8080/webdav",
            username = prefs.getString("webdav_user", "") ?: "",
            password = prefs.getString("webdav_pass", "") ?: "",
            remoteDirectory = prefs.getString("webdav_dir", "/TTS_Audios") ?: "/TTS_Audios",
            autoSyncOnExport = prefs.getBoolean("webdav_autosync", false),
            syncOnAppOpen = prefs.getBoolean("webdav_sync_on_open", true),
            isEnabled = prefs.getBoolean("webdav_enabled", false)
        )
    }

    fun saveWebDavConfig(config: WebDavConfig) {
        prefs.edit()
            .putString("webdav_url", config.serverUrl)
            .putString("webdav_user", config.username)
            .putString("webdav_pass", config.password)
            .putString("webdav_dir", config.remoteDirectory)
            .putBoolean("webdav_autosync", config.autoSyncOnExport)
            .putBoolean("webdav_sync_on_open", config.syncOnAppOpen)
            .putBoolean("webdav_enabled", config.isEnabled)
            .apply()
        _webDavConfig.value = config
    }

    fun loadTelegramConfig(): TelegramConfig {
        return TelegramConfig(
            botToken = prefs.getString("tg_bot_token", "") ?: "",
            rawUsersCsv = prefs.getString("tg_users_csv", "angel,584622") ?: "angel,584622"
        )
    }

    fun saveTelegramConfig(config: TelegramConfig) {
        prefs.edit()
            .putString("tg_bot_token", config.botToken.trim())
            .putString("tg_users_csv", config.rawUsersCsv.trim())
            .apply()
        _telegramConfig.value = config
    }

    fun loadTtsPreferences(): TtsPreferences {
        return TtsPreferences(
            selectedEngine = prefs.getString("tts_engine", "") ?: "",
            speechRate = prefs.getFloat("tts_rate", 1.0f),
            pitch = prefs.getFloat("tts_pitch", 1.0f),
            languageCode = prefs.getString("tts_lang", "es-ES") ?: "es-ES",
            selectedVoiceName = prefs.getString("tts_voice", "") ?: "",
            minBlockChars = prefs.getInt("tts_min_block", 1000),
            maxBlockChars = prefs.getInt("tts_max_block", 2000)
        )
    }

    fun saveTtsPreferences(prefsData: TtsPreferences) {
        prefs.edit()
            .putString("tts_engine", prefsData.selectedEngine)
            .putFloat("tts_rate", prefsData.speechRate)
            .putFloat("tts_pitch", prefsData.pitch)
            .putString("tts_lang", prefsData.languageCode)
            .putString("tts_voice", prefsData.selectedVoiceName)
            .putInt("tts_min_block", prefsData.minBlockChars)
            .putInt("tts_max_block", prefsData.maxBlockChars)
            .apply()
        _ttsPreferences.value = prefsData
    }

    fun setFloatingBubbleActive(active: Boolean) {
        prefs.edit().putBoolean("floating_bubble_active", active).apply()
        _isFloatingBubbleActive.value = active
    }

    fun loadExcludedTtsPatterns(): List<String> {
        val raw = prefs.getString("excluded_tts_patterns_json", null)
        if (raw.isNullOrBlank()) {
            return listOf("**")
        }
        return try {
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.optString(i, "")
                if (item.isNotEmpty()) {
                    list.add(item)
                }
            }
            if (list.isEmpty()) listOf("**") else list
        } catch (_: Exception) {
            listOf("**")
        }
    }

    fun saveExcludedTtsPatterns(patterns: List<String>) {
        val jsonArray = JSONArray()
        for (pat in patterns) {
            if (pat.isNotBlank()) {
                jsonArray.put(pat)
            }
        }
        prefs.edit().putString("excluded_tts_patterns_json", jsonArray.toString()).apply()
        _excludedTtsPatterns.value = patterns
    }

    fun addExcludedPattern(pattern: String) {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return
        val current = _excludedTtsPatterns.value.toMutableList()
        if (!current.contains(trimmed)) {
            current.add(trimmed)
            saveExcludedTtsPatterns(current)
        }
    }

    fun removeExcludedPattern(pattern: String) {
        val current = _excludedTtsPatterns.value.toMutableList()
        current.remove(pattern)
        saveExcludedTtsPatterns(current)
    }

    fun updateExcludedPattern(index: Int, newPattern: String) {
        val current = _excludedTtsPatterns.value.toMutableList()
        if (index in current.indices) {
            current[index] = newPattern
            saveExcludedTtsPatterns(current)
        }
    }

    fun exportConfigurationJson(): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("timestamp", System.currentTimeMillis())

        // Excluded patterns
        val excludedArr = JSONArray()
        for (pat in _excludedTtsPatterns.value) {
            excludedArr.put(pat)
        }
        root.put("excluded_patterns", excludedArr)

        // TTS Preferences
        val ttsPref = _ttsPreferences.value
        val ttsObj = JSONObject()
        ttsObj.put("engine", ttsPref.selectedEngine)
        ttsObj.put("rate", ttsPref.speechRate.toDouble())
        ttsObj.put("pitch", ttsPref.pitch.toDouble())
        ttsObj.put("language", ttsPref.languageCode)
        ttsObj.put("voice", ttsPref.selectedVoiceName)
        ttsObj.put("min_block", ttsPref.minBlockChars)
        ttsObj.put("max_block", ttsPref.maxBlockChars)
        root.put("tts_preferences", ttsObj)

        // WebDAV
        val webDav = _webDavConfig.value
        val webDavObj = JSONObject()
        webDavObj.put("server_url", webDav.serverUrl)
        webDavObj.put("username", webDav.username)
        webDavObj.put("password", webDav.password)
        webDavObj.put("remote_dir", webDav.remoteDirectory)
        webDavObj.put("auto_sync", webDav.autoSyncOnExport)
        webDavObj.put("sync_on_open", webDav.syncOnAppOpen)
        webDavObj.put("is_enabled", webDav.isEnabled)
        root.put("webdav_config", webDavObj)

        // Telegram
        val tg = _telegramConfig.value
        val tgObj = JSONObject()
        tgObj.put("bot_token", tg.botToken)
        tgObj.put("users_csv", tg.rawUsersCsv)
        root.put("telegram_config", tgObj)

        // General
        root.put("default_audio_format", _defaultAudioFormat.value)
        root.put("default_browser_url", _defaultBrowserUrl.value)
        root.put("app_theme", _appTheme.value.id)

        return root.toString(2)
    }

    fun importConfigurationJson(jsonStr: String): Boolean {
        return try {
            val root = JSONObject(jsonStr)

            if (root.has("excluded_patterns")) {
                val arr = root.getJSONArray("excluded_patterns")
                val patterns = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    patterns.add(arr.getString(i))
                }
                saveExcludedTtsPatterns(patterns)
            }

            if (root.has("tts_preferences")) {
                val ttsObj = root.getJSONObject("tts_preferences")
                val pref = TtsPreferences(
                    selectedEngine = ttsObj.optString("engine", ""),
                    speechRate = ttsObj.optDouble("rate", 1.0).toFloat(),
                    pitch = ttsObj.optDouble("pitch", 1.0).toFloat(),
                    languageCode = ttsObj.optString("language", "es-ES"),
                    selectedVoiceName = ttsObj.optString("voice", ""),
                    minBlockChars = ttsObj.optInt("min_block", 1000),
                    maxBlockChars = ttsObj.optInt("max_block", 2000)
                )
                saveTtsPreferences(pref)
            }

            if (root.has("webdav_config")) {
                val w = root.getJSONObject("webdav_config")
                val webDav = WebDavConfig(
                    serverUrl = w.optString("server_url", "http://192.168.1.100:8080/webdav"),
                    username = w.optString("username", ""),
                    password = w.optString("password", ""),
                    remoteDirectory = w.optString("remote_dir", "/TTS_Audios"),
                    autoSyncOnExport = w.optBoolean("auto_sync", false),
                    syncOnAppOpen = w.optBoolean("sync_on_open", true),
                    isEnabled = w.optBoolean("is_enabled", false)
                )
                saveWebDavConfig(webDav)
            }

            if (root.has("telegram_config")) {
                val tgObj = root.getJSONObject("telegram_config")
                val tg = TelegramConfig(
                    botToken = tgObj.optString("bot_token", ""),
                    rawUsersCsv = tgObj.optString("users_csv", "angel,584622")
                )
                saveTelegramConfig(tg)
            }

            if (root.has("default_audio_format")) {
                setDefaultAudioFormat(root.getString("default_audio_format"))
            }

            if (root.has("default_browser_url")) {
                setDefaultBrowserUrl(root.getString("default_browser_url"))
            }

            if (root.has("app_theme")) {
                setAppTheme(com.example.ui.theme.AppTheme.fromId(root.getString("app_theme")))
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppSettingsRepository? = null

        fun getInstance(context: Context): AppSettingsRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = AppSettingsRepository(context)
                INSTANCE = instance
                instance
            }
        }
    }
}
