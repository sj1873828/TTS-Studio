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

data class AiModelEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    val providerName: String = "OpenAI",
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val selectedModel: String = "gpt-4o-mini",
    val availableModels: List<String> = listOf("gpt-4o-mini", "gpt-4o", "gpt-3.5-turbo")
)

val DEFAULT_AI_MODELS = listOf(
    AiModelEntry(
        id = "default_openai",
        name = "OpenAI",
        providerName = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        apiKey = "",
        selectedModel = "gpt-4o-mini",
        availableModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-3.5-turbo", "o1-mini")
    ),
    AiModelEntry(
        id = "default_groq",
        name = "Groq",
        providerName = "Groq",
        baseUrl = "https://api.groq.com/openai/v1",
        apiKey = "",
        selectedModel = "llama-3.3-70b-versatile",
        availableModels = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "mixtral-8x7b-32768")
    ),
    AiModelEntry(
        id = "default_deepseek",
        name = "DeepSeek",
        providerName = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        apiKey = "",
        selectedModel = "deepseek-chat",
        availableModels = listOf("deepseek-chat", "deepseek-reasoner")
    ),
    AiModelEntry(
        id = "default_openrouter",
        name = "OpenRouter",
        providerName = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        apiKey = "",
        selectedModel = "openai/gpt-4o-mini",
        availableModels = listOf("openai/gpt-4o-mini", "anthropic/claude-3.5-haiku", "google/gemini-flash-1.5")
    ),
    AiModelEntry(
        id = "default_ollama",
        name = "Ollama Local",
        providerName = "Ollama",
        baseUrl = "http://10.0.2.2:11434/v1",
        apiKey = "",
        selectedModel = "llama3.2:latest",
        availableModels = listOf("llama3.2:latest", "mistral:latest", "qwen2.5:latest")
    )
)

data class AiModelConfig(
    val models: List<AiModelEntry> = DEFAULT_AI_MODELS,
    val activeModelId: String = "default_openai",
    val providerName: String = "OpenAI",
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val selectedModel: String = "gpt-4o-mini",
    val availableModels: List<String> = listOf("gpt-4o-mini", "gpt-4o", "gpt-3.5-turbo"),
    val prompts: List<String> = listOf(
        "Resume el siguiente texto en español de forma clara, concisa y bien estructurada, destacando las ideas principales y conclusiones clave:"
    ),
    val activePromptIndex: Int = 0
) {
    val activeModelEntry: AiModelEntry
        get() = models.find { it.id == activeModelId } ?: models.firstOrNull() ?: AiModelEntry()

    val currentProviderName: String
        get() = activeModelEntry.providerName.ifBlank { providerName }

    val currentBaseUrl: String
        get() = activeModelEntry.baseUrl.ifBlank { baseUrl }

    val currentApiKey: String
        get() = activeModelEntry.apiKey.ifBlank { apiKey }

    val currentSelectedModel: String
        get() = activeModelEntry.selectedModel.ifBlank { selectedModel }

    val activePrompt: String
        get() = prompts.getOrNull(activePromptIndex) ?: prompts.firstOrNull() ?: "Resume el siguiente texto:"
}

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

    private val _isClipboardMonitorActive = MutableStateFlow(
        prefs.getBoolean("clipboard_monitor_active", false)
    )
    val isClipboardMonitorActive: StateFlow<Boolean> = _isClipboardMonitorActive.asStateFlow()

    fun setClipboardMonitorActive(active: Boolean) {
        prefs.edit().putBoolean("clipboard_monitor_active", active).apply()
        _isClipboardMonitorActive.value = active
    }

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

    private val _aiConfig = MutableStateFlow(loadAiConfig())
    val aiConfig: StateFlow<AiModelConfig> = _aiConfig.asStateFlow()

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

    fun saveAiConfig(config: AiModelConfig) {
        val json = JSONObject().apply {
            put("active_model_id", config.activeModelId)
            val modelsArr = JSONArray()
            config.models.forEach { m ->
                val mObj = JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("provider_name", m.providerName)
                    put("base_url", m.baseUrl)
                    put("api_key", m.apiKey)
                    put("selected_model", m.selectedModel)
                    val avArr = JSONArray()
                    m.availableModels.forEach { avArr.put(it) }
                    put("available_models", avArr)
                }
                modelsArr.put(mObj)
            }
            put("models", modelsArr)

            // Backwards compatibility fields
            val active = config.activeModelEntry
            put("provider_name", active.providerName)
            put("base_url", active.baseUrl)
            put("api_key", active.apiKey)
            put("selected_model", active.selectedModel)
            val avArr = JSONArray()
            active.availableModels.forEach { avArr.put(it) }
            put("available_models", avArr)

            val promptsArr = JSONArray()
            config.prompts.forEach { promptsArr.put(it) }
            put("prompts", promptsArr)
            put("active_prompt_index", config.activePromptIndex)
        }
        prefs.edit().putString("ai_model_config_json", json.toString()).apply()
        _aiConfig.value = config
    }

    fun loadAiConfig(): AiModelConfig {
        val raw = prefs.getString("ai_model_config_json", null) ?: return AiModelConfig()
        return try {
            val obj = JSONObject(raw)
            val models = mutableListOf<AiModelEntry>()
            val modelsArr = obj.optJSONArray("models")
            if (modelsArr != null && modelsArr.length() > 0) {
                for (i in 0 until modelsArr.length()) {
                    val mObj = modelsArr.optJSONObject(i) ?: continue
                    val avModels = mutableListOf<String>()
                    val avArr = mObj.optJSONArray("available_models")
                    if (avArr != null) {
                        for (j in 0 until avArr.length()) avModels.add(avArr.getString(j))
                    }
                    models.add(
                        AiModelEntry(
                            id = mObj.optString("id", java.util.UUID.randomUUID().toString()),
                            name = mObj.optString("name", ""),
                            providerName = mObj.optString("provider_name", "OpenAI"),
                            baseUrl = mObj.optString("base_url", "https://api.openai.com/v1"),
                            apiKey = mObj.optString("api_key", ""),
                            selectedModel = mObj.optString("selected_model", "gpt-4o-mini"),
                            availableModels = if (avModels.isNotEmpty()) avModels else listOf("gpt-4o-mini", "gpt-4o")
                        )
                    )
                }
            }

            if (models.isEmpty()) {
                val legacyApiKey = obj.optString("api_key", "")
                val legacyBaseUrl = obj.optString("base_url", "https://api.openai.com/v1")
                val legacyModel = obj.optString("selected_model", "gpt-4o-mini")
                models.addAll(
                    DEFAULT_AI_MODELS.map { defaultModel ->
                        if (defaultModel.id == "default_openai" && legacyApiKey.isNotBlank()) {
                            defaultModel.copy(apiKey = legacyApiKey, baseUrl = legacyBaseUrl, selectedModel = legacyModel)
                        } else defaultModel
                    }
                )
            }

            val activeModelId = obj.optString("active_model_id", models.firstOrNull()?.id ?: "default_openai")

            val prompts = mutableListOf<String>()
            val promptsArr = obj.optJSONArray("prompts")
            if (promptsArr != null) {
                for (i in 0 until promptsArr.length()) prompts.add(promptsArr.getString(i))
            }
            if (prompts.isEmpty()) {
                prompts.add("Resume el siguiente texto en español de forma clara, concisa y bien estructurada, destacando las ideas principales y conclusiones clave:")
            }

            val activeModel = models.find { it.id == activeModelId } ?: models.firstOrNull() ?: AiModelEntry()

            AiModelConfig(
                models = models,
                activeModelId = activeModelId,
                providerName = activeModel.providerName,
                baseUrl = activeModel.baseUrl,
                apiKey = activeModel.apiKey,
                selectedModel = activeModel.selectedModel,
                availableModels = activeModel.availableModels,
                prompts = prompts,
                activePromptIndex = obj.optInt("active_prompt_index", 0)
            )
        } catch (e: Exception) {
            AiModelConfig()
        }
    }

    fun setActiveAiModel(modelId: String) {
        val current = _aiConfig.value
        val target = current.models.find { it.id == modelId } ?: return
        val updated = current.copy(
            activeModelId = modelId,
            providerName = target.providerName,
            baseUrl = target.baseUrl,
            apiKey = target.apiKey,
            selectedModel = target.selectedModel,
            availableModels = target.availableModels
        )
        saveAiConfig(updated)
    }

    fun moveAiModelUp(index: Int) {
        val current = _aiConfig.value
        if (index <= 0 || index >= current.models.size) return
        val list = current.models.toMutableList()
        val item = list.removeAt(index)
        list.add(index - 1, item)
        saveAiConfig(current.copy(models = list))
    }

    fun moveAiModelDown(index: Int) {
        val current = _aiConfig.value
        if (index < 0 || index >= current.models.size - 1) return
        val list = current.models.toMutableList()
        val item = list.removeAt(index)
        list.add(index + 1, item)
        saveAiConfig(current.copy(models = list))
    }

    fun saveOrUpdateAiModel(model: AiModelEntry, makeActive: Boolean = false) {
        val current = _aiConfig.value
        val list = current.models.toMutableList()
        val existingIndex = list.indexOfFirst { it.id == model.id }
        if (existingIndex >= 0) {
            list[existingIndex] = model
        } else {
            list.add(model)
        }
        val newActiveId = if (makeActive || current.activeModelId == model.id) model.id else current.activeModelId
        val activeTarget = list.find { it.id == newActiveId } ?: model
        saveAiConfig(
            current.copy(
                models = list,
                activeModelId = newActiveId,
                providerName = activeTarget.providerName,
                baseUrl = activeTarget.baseUrl,
                apiKey = activeTarget.apiKey,
                selectedModel = activeTarget.selectedModel,
                availableModels = activeTarget.availableModels
            )
        )
    }

    fun deleteAiModel(modelId: String) {
        val current = _aiConfig.value
        if (current.models.size <= 1) return // Keep at least one
        val list = current.models.filter { it.id != modelId }
        val newActiveId = if (current.activeModelId == modelId) list.first().id else current.activeModelId
        val activeTarget = list.find { it.id == newActiveId } ?: list.first()
        saveAiConfig(
            current.copy(
                models = list,
                activeModelId = newActiveId,
                providerName = activeTarget.providerName,
                baseUrl = activeTarget.baseUrl,
                apiKey = activeTarget.apiKey,
                selectedModel = activeTarget.selectedModel,
                availableModels = activeTarget.availableModels
            )
        )
    }

    fun addAiPrompt(prompt: String) {
        if (prompt.isBlank()) return
        val current = _aiConfig.value
        val updated = current.copy(prompts = current.prompts + prompt.trim())
        saveAiConfig(updated)
    }

    fun removeAiPrompt(index: Int) {
        val current = _aiConfig.value
        if (index !in current.prompts.indices) return
        val updatedList = current.prompts.toMutableList().apply { removeAt(index) }
        val newPrompts = if (updatedList.isEmpty()) {
            listOf("Resume el siguiente texto en español de forma clara, concisa y bien estructurada, destacando las ideas principales y conclusiones clave:")
        } else updatedList
        val newIndex = current.activePromptIndex.coerceIn(0, (newPrompts.size - 1).coerceAtLeast(0))
        saveAiConfig(current.copy(prompts = newPrompts, activePromptIndex = newIndex))
    }

    fun setFirstAiPrompt(index: Int) {
        val current = _aiConfig.value
        if (index !in current.prompts.indices || index == 0) return
        val mutable = current.prompts.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(0, item)
        saveAiConfig(current.copy(prompts = mutable, activePromptIndex = 0))
    }

    fun updateAiPrompt(index: Int, newText: String) {
        if (newText.isBlank()) return
        val current = _aiConfig.value
        if (index !in current.prompts.indices) return
        val mutable = current.prompts.toMutableList()
        mutable[index] = newText.trim()
        saveAiConfig(current.copy(prompts = mutable))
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

        // AI Configuration
        val ai = _aiConfig.value
        val aiObj = JSONObject()
        aiObj.put("active_model_id", ai.activeModelId)
        val allModelsArr = JSONArray()
        ai.models.forEach { m ->
            val mObj = JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("provider_name", m.providerName)
                put("base_url", m.baseUrl)
                put("api_key", m.apiKey)
                put("selected_model", m.selectedModel)
                val mAvArr = JSONArray()
                m.availableModels.forEach { mAvArr.put(it) }
                put("available_models", mAvArr)
            }
            allModelsArr.put(mObj)
        }
        aiObj.put("models", allModelsArr)
        aiObj.put("provider_name", ai.providerName)
        aiObj.put("base_url", ai.baseUrl)
        aiObj.put("api_key", ai.apiKey)
        aiObj.put("selected_model", ai.selectedModel)
        val aiModelsArr = JSONArray()
        ai.availableModels.forEach { aiModelsArr.put(it) }
        aiObj.put("available_models", aiModelsArr)
        val aiPromptsArr = JSONArray()
        ai.prompts.forEach { aiPromptsArr.put(it) }
        aiObj.put("prompts", aiPromptsArr)
        aiObj.put("active_prompt_index", ai.activePromptIndex)
        root.put("ai_config", aiObj)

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

            if (root.has("ai_config")) {
                val aiObj = root.getJSONObject("ai_config")
                val configuredModels = mutableListOf<AiModelEntry>()
                val modelsArr = aiObj.optJSONArray("models")
                if (modelsArr != null) {
                    for (i in 0 until modelsArr.length()) {
                        val mObj = modelsArr.optJSONObject(i) ?: continue
                        val avList = mutableListOf<String>()
                        val avArr = mObj.optJSONArray("available_models")
                        if (avArr != null) {
                            for (j in 0 until avArr.length()) avList.add(avArr.getString(j))
                        }
                        configuredModels.add(
                            AiModelEntry(
                                id = mObj.optString("id", java.util.UUID.randomUUID().toString()),
                                name = mObj.optString("name", ""),
                                providerName = mObj.optString("provider_name", "OpenAI"),
                                baseUrl = mObj.optString("base_url", "https://api.openai.com/v1"),
                                apiKey = mObj.optString("api_key", ""),
                                selectedModel = mObj.optString("selected_model", "gpt-4o-mini"),
                                availableModels = if (avList.isNotEmpty()) avList else listOf("gpt-4o-mini", "gpt-4o")
                            )
                        )
                    }
                }
                if (configuredModels.isEmpty()) {
                    configuredModels.addAll(DEFAULT_AI_MODELS)
                }
                val activeModelId = aiObj.optString("active_model_id", configuredModels.first().id)
                val activeModel = configuredModels.find { it.id == activeModelId } ?: configuredModels.first()

                val prompts = mutableListOf<String>()
                val promptsArr = aiObj.optJSONArray("prompts")
                if (promptsArr != null) {
                    for (i in 0 until promptsArr.length()) prompts.add(promptsArr.getString(i))
                }
                val aiConfig = AiModelConfig(
                    models = configuredModels,
                    activeModelId = activeModelId,
                    providerName = activeModel.providerName,
                    baseUrl = activeModel.baseUrl,
                    apiKey = activeModel.apiKey,
                    selectedModel = activeModel.selectedModel,
                    availableModels = activeModel.availableModels,
                    prompts = if (prompts.isNotEmpty()) prompts else listOf("Resume el siguiente texto en español de forma clara, concisa y bien estructurada, destacando las ideas principales y conclusiones clave:"),
                    activePromptIndex = aiObj.optInt("active_prompt_index", 0)
                )
                saveAiConfig(aiConfig)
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
