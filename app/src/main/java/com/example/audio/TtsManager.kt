package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.repository.AppSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

data class TtsEngineInfo(
    val name: String,
    val label: String,
    val icon: String? = null,
    val isCurrent: Boolean = false
)

data class TtsVoiceInfo(
    val name: String,
    val locale: Locale,
    val quality: Int = 300,
    val isNetworkRequired: Boolean = false,
    val displayLabel: String = ""
)

enum class TtsPlaybackState {
    IDLE,
    PLAYING,
    PAUSED,
    SYNTHESIZING
}

data class TtsState(
    val playbackState: TtsPlaybackState = TtsPlaybackState.IDLE,
    val paragraphs: List<String> = emptyList(),
    val currentParagraphIndex: Int = -1,
    val sentences: List<String> = emptyList(),
    val currentSentenceIndex: Int = -1,
    val currentSentenceText: String = "",
    val currentWordStart: Int = -1,
    val currentWordEnd: Int = -1,
    val fullText: String = "",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val currentEngine: String = "",
    val availableEngines: List<TtsEngineInfo> = emptyList(),
    val availableLanguages: List<Locale> = emptyList(),
    val selectedLanguage: Locale = Locale.getDefault(),
    val availableVoices: List<TtsVoiceInfo> = emptyList(),
    val selectedVoiceName: String = "",
    val minBlockChars: Int = 1000,
    val maxBlockChars: Int = 2000,
    val isInitialized: Boolean = false,
    val errorMessage: String? = null
)

data class AudioExportState(
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val currentChunk: Int = 0,
    val totalChunks: Int = 0,
    val title: String = "",
    val statusMessage: String = ""
)

class TtsManager private constructor(private val context: Context) {
    private val tag = "TtsManager"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val appSettings = AppSettingsRepository.getInstance(context)

    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    private val _exportState = MutableStateFlow(AudioExportState())
    val exportState: StateFlow<AudioExportState> = _exportState.asStateFlow()

    private var queuedSentences: List<String> = emptyList()
    private var sentenceToParagraphMap: List<Int> = emptyList()
    private var currentSentenceIndex = 0
    private var pausedSentenceIndex = 0
    private var isSingleParagraphMode = false
    var onPlaybackCompleted: (() -> Unit)? = null

    init {
        val savedPrefs = appSettings.ttsPreferences.value
        _state.value = _state.value.copy(
            speechRate = savedPrefs.speechRate,
            pitch = savedPrefs.pitch,
            selectedVoiceName = savedPrefs.selectedVoiceName,
            minBlockChars = savedPrefs.minBlockChars,
            maxBlockChars = savedPrefs.maxBlockChars,
            selectedLanguage = parseLocale(savedPrefs.languageCode)
        )
        initTtsEngine(savedPrefs.selectedEngine.ifBlank { null })
    }

    private fun parseLocale(code: String): Locale {
        return try {
            val tag = code.replace('_', '-')
            Locale.forLanguageTag(tag).takeIf { it.language.isNotBlank() } ?: Locale.getDefault()
        } catch (e: Exception) {
            Locale.getDefault()
        }
    }

    fun initTtsEngine(enginePackage: String?) {
        scope.launch {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (e: Exception) {
                Log.w(tag, "Error shutting down previous TTS", e)
            }

            val listener = TextToSpeech.OnInitListener { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val availableEngines = loadAvailableEngines(enginePackage)
                    val targetLocale = _state.value.selectedLanguage
                    try {
                        tts?.language = targetLocale
                    } catch (ignored: Exception) {}

                    tts?.setSpeechRate(_state.value.speechRate)
                    tts?.setPitch(_state.value.pitch)

                    val langs = loadAvailableLanguages()
                    val voices = loadAvailableVoices()

                    // Apply saved voice if available
                    val savedVoiceName = _state.value.selectedVoiceName
                    if (savedVoiceName.isNotBlank()) {
                        applyVoiceByName(savedVoiceName)
                    }

                    setupUtteranceListener()

                    _state.value = _state.value.copy(
                        isInitialized = true,
                        currentEngine = enginePackage ?: tts?.defaultEngine ?: "",
                        availableEngines = availableEngines,
                        availableLanguages = langs,
                        availableVoices = voices,
                        errorMessage = null
                    )
                    Log.d(tag, "TTS Initialized successfully with engine: ${enginePackage ?: "default"}")
                } else {
                    _state.value = _state.value.copy(
                        isInitialized = false,
                        errorMessage = "Error al inicializar el motor TTS ($status)"
                    )
                }
            }

            tts = if (!enginePackage.isNullOrBlank()) {
                TextToSpeech(context, listener, enginePackage)
            } else {
                TextToSpeech(context, listener)
            }
        }
    }

    private fun loadAvailableEngines(currentSelectedEngine: String?): List<TtsEngineInfo> {
        val list = mutableListOf<TtsEngineInfo>()
        try {
            val engines = tts?.engines ?: emptyList()
            for (engine in engines) {
                list.add(
                    TtsEngineInfo(
                        name = engine.name,
                        label = engine.label ?: engine.name,
                        isCurrent = if (currentSelectedEngine != null) engine.name == currentSelectedEngine else (engine.name == tts?.defaultEngine)
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(tag, "Error fetching TTS engines", e)
        }
        return list
    }

    private fun loadAvailableLanguages(): List<Locale> {
        val set = mutableSetOf<Locale>()
        // Standard presets always supported
        set.add(Locale("es", "ES")) // Español España
        set.add(Locale("es", "MX")) // Español México
        set.add(Locale("ca", "ES")) // Catalán
        set.add(Locale.ENGLISH)
        set.add(Locale.US)
        set.add(Locale.UK)
        set.add(Locale.FRENCH)
        set.add(Locale.GERMAN)
        set.add(Locale.ITALIAN)
        set.add(Locale("pt", "PT"))
        set.add(Locale("pt", "BR"))

        try {
            tts?.availableLanguages?.forEach { loc ->
                if (loc.language.isNotBlank()) set.add(loc)
            }
        } catch (e: Exception) {
            Log.w(tag, "Could not fetch available languages", e)
        }
        return set.toList().sortedBy { it.displayName }
    }

    private fun loadAvailableVoices(): List<TtsVoiceInfo> {
        val list = mutableListOf<TtsVoiceInfo>()
        try {
            val voices = tts?.voices ?: emptySet()
            for (v in voices) {
                val label = buildString {
                    append(v.name.substringAfterLast('#').substringAfterLast('/'))
                    if (v.locale.displayName.isNotBlank()) {
                        append(" (").append(v.locale.displayLanguage)
                        if (v.locale.country.isNotBlank()) append("-").append(v.locale.country)
                        append(")")
                    }
                    if (v.isNetworkConnectionRequired) {
                        append(" [Online]")
                    }
                }
                list.add(
                    TtsVoiceInfo(
                        name = v.name,
                        locale = v.locale,
                        quality = v.quality,
                        isNetworkRequired = v.isNetworkConnectionRequired,
                        displayLabel = label
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(tag, "Error loading voices", e)
        }
        return list.sortedWith(compareBy({ it.locale.language }, { it.name }))
    }

    private fun applyVoiceByName(voiceName: String): Boolean {
        try {
            val voices = tts?.voices ?: emptySet()
            val match = voices.firstOrNull { it.name == voiceName }
            if (match != null) {
                tts?.voice = match
                return true
            }
        } catch (e: Exception) {
            Log.w(tag, "Error setting voice $voiceName", e)
        }
        return false
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                scope.launch {
                    if (utteranceId?.startsWith("sent_") == true) {
                        val index = utteranceId.removePrefix("sent_").toIntOrNull() ?: 0
                        currentSentenceIndex = index
                        pausedSentenceIndex = index
                        val pIndex = sentenceToParagraphMap.getOrElse(index) { 0 }
                        val currentText = queuedSentences.getOrNull(index) ?: ""
                        _state.value = _state.value.copy(
                            playbackState = TtsPlaybackState.PLAYING,
                            currentSentenceIndex = index,
                            currentParagraphIndex = pIndex,
                            currentSentenceText = currentText,
                            currentWordStart = -1,
                            currentWordEnd = -1
                        )
                    }
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                super.onRangeStart(utteranceId, start, end, frame)
                scope.launch {
                    if (utteranceId?.startsWith("sent_") == true) {
                        _state.value = _state.value.copy(
                            currentWordStart = start,
                            currentWordEnd = end
                        )
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                scope.launch {
                    if (utteranceId?.startsWith("sent_") == true) {
                        val index = utteranceId.removePrefix("sent_").toIntOrNull() ?: 0
                        if (isSingleParagraphMode) {
                            val currentPara = sentenceToParagraphMap.getOrElse(index) { -1 }
                            val nextIndex = index + 1
                            val nextPara = sentenceToParagraphMap.getOrElse(nextIndex) { -1 }
                            if (nextIndex < queuedSentences.size && nextPara == currentPara && _state.value.playbackState == TtsPlaybackState.PLAYING) {
                                currentSentenceIndex = nextIndex
                                pausedSentenceIndex = nextIndex
                                speakSentence(nextIndex)
                                return@launch
                            }
                            isSingleParagraphMode = false
                            _state.value = _state.value.copy(
                                playbackState = TtsPlaybackState.IDLE,
                                currentWordStart = -1,
                                currentWordEnd = -1
                            )
                            return@launch
                        }

                        val nextIndex = index + 1
                        if (nextIndex < queuedSentences.size && _state.value.playbackState == TtsPlaybackState.PLAYING) {
                            currentSentenceIndex = nextIndex
                            pausedSentenceIndex = nextIndex
                            speakSentence(nextIndex)
                        } else if (nextIndex >= queuedSentences.size) {
                            _state.value = _state.value.copy(
                                playbackState = TtsPlaybackState.IDLE,
                                currentSentenceIndex = queuedSentences.size - 1,
                                currentWordStart = -1,
                                currentWordEnd = -1
                            )
                            onPlaybackCompleted?.invoke()
                        }
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                scope.launch {
                    Log.e(tag, "TTS Utterance error on: $utteranceId")
                    _state.value = _state.value.copy(
                        playbackState = TtsPlaybackState.IDLE,
                        errorMessage = "Error en la reproducción de voz"
                    )
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                scope.launch {
                    Log.e(tag, "TTS Utterance error on: $utteranceId code: $errorCode")
                    _state.value = _state.value.copy(
                        playbackState = TtsPlaybackState.IDLE,
                        errorMessage = "Error en la reproducción de voz (Código: $errorCode)"
                    )
                }
            }
        })
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.25f, 3.0f)
        tts?.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.5f, 2.0f)
        tts?.setPitch(clamped)
        _state.value = _state.value.copy(pitch = clamped)
    }

    fun setLanguage(locale: Locale) {
        try {
            tts?.language = locale
        } catch (ignored: Exception) {}
        val voices = loadAvailableVoices()
        _state.value = _state.value.copy(
            selectedLanguage = locale,
            availableVoices = voices
        )
    }

    fun setVoice(voiceName: String) {
        val applied = applyVoiceByName(voiceName)
        if (applied || voiceName.isEmpty()) {
            _state.value = _state.value.copy(selectedVoiceName = voiceName)
        }
    }

    fun setBlockSizeLimits(minChars: Int, maxChars: Int) {
        val minC = maxOf(200, minChars)
        val maxC = maxOf(minC + 100, maxChars)
        _state.value = _state.value.copy(minBlockChars = minC, maxBlockChars = maxC)
    }

    fun switchEngine(enginePackage: String) {
        val cleanPkg = if (enginePackage == "system_default" || enginePackage.isBlank()) "" else enginePackage
        if (cleanPkg != _state.value.currentEngine) {
            initTtsEngine(cleanPkg.ifBlank { null })
        }
    }

    private fun extractParagraphsAndSentences(text: String): Pair<List<String>, List<Pair<String, Int>>> {
        val clean = text.trim()
        if (clean.isBlank()) return Pair(emptyList(), emptyList())

        val rawParagraphs = clean.split(Regex("(\r?\n)+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val paragraphs = if (rawParagraphs.isEmpty()) listOf(clean) else rawParagraphs
        val sentenceList = mutableListOf<Pair<String, Int>>()

        val sentenceSplitRegex = Regex("(?<=[.!?…;:])\\s+|(?<=\\n)")

        for ((pIndex, para) in paragraphs.withIndex()) {
            val rawSentences = para.split(sentenceSplitRegex).map { it.trim() }.filter { it.isNotEmpty() }
            if (rawSentences.isEmpty()) {
                sentenceList.add(Pair(para, pIndex))
            } else {
                for (sent in rawSentences) {
                    sentenceList.add(Pair(sent, pIndex))
                }
            }
        }

        if (sentenceList.isEmpty()) {
            sentenceList.add(Pair(clean, 0))
        }

        return Pair(paragraphs, sentenceList)
    }

    /**
     * Splits text into smart blocks (1,000–2,000 characters / 150–300 words).
     * Respects natural paragraphs and punctuation so playback never cuts or glitches.
     */
    fun splitTextIntoChunks(
        text: String,
        minChars: Int = _state.value.minBlockChars,
        maxChars: Int = _state.value.maxBlockChars
    ): List<String> {
        if (text.isBlank()) return emptyList()
        val clean = text.trim()
        val minLimit = maxOf(200, minChars)
        val maxLimit = maxOf(minLimit + 100, maxChars)

        val rawParagraphs = clean.split(Regex("(\r?\n){2,}"))
            .flatMap { p -> if (p.contains("\n")) p.split("\n") else listOf(p) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val resultChunks = mutableListOf<String>()
        val currentBuilder = StringBuilder()

        for (para in rawParagraphs) {
            if (para.length <= maxLimit) {
                if (currentBuilder.isNotEmpty() && (currentBuilder.length + 1 + para.length <= maxLimit)) {
                    currentBuilder.append("\n\n").append(para)
                } else {
                    if (currentBuilder.isNotEmpty()) {
                        resultChunks.add(currentBuilder.toString())
                        currentBuilder.clear()
                    }
                    if (para.length >= minLimit) {
                        resultChunks.add(para)
                    } else {
                        currentBuilder.append(para)
                    }
                }
            } else {
                if (currentBuilder.isNotEmpty()) {
                    resultChunks.add(currentBuilder.toString())
                    currentBuilder.clear()
                }
                val sentenceSplitRegex = Regex("(?<=[.!?…;:])\\s+")
                val sentences = para.split(sentenceSplitRegex).map { it.trim() }.filter { it.isNotEmpty() }
                val sentenceBuilder = StringBuilder()

                for (sentence in sentences) {
                    if (sentence.length <= maxLimit) {
                        if (sentenceBuilder.isNotEmpty() && (sentenceBuilder.length + 1 + sentence.length <= maxLimit)) {
                            sentenceBuilder.append(" ").append(sentence)
                        } else {
                            if (sentenceBuilder.isNotEmpty()) {
                                resultChunks.add(sentenceBuilder.toString())
                                sentenceBuilder.clear()
                            }
                            if (sentence.length >= minLimit) {
                                resultChunks.add(sentence)
                            } else {
                                sentenceBuilder.append(sentence)
                            }
                        }
                    } else {
                        if (sentenceBuilder.isNotEmpty()) {
                            resultChunks.add(sentenceBuilder.toString())
                            sentenceBuilder.clear()
                        }
                        val words = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
                        val wordBuilder = StringBuilder()
                        for (word in words) {
                            if (wordBuilder.isNotEmpty() && (wordBuilder.length + 1 + word.length > maxLimit)) {
                                resultChunks.add(wordBuilder.toString())
                                wordBuilder.clear()
                            }
                            if (wordBuilder.isNotEmpty()) wordBuilder.append(" ")
                            wordBuilder.append(word)
                        }
                        if (wordBuilder.isNotEmpty()) {
                            resultChunks.add(wordBuilder.toString())
                        }
                    }
                }
                if (sentenceBuilder.isNotEmpty()) {
                    resultChunks.add(sentenceBuilder.toString())
                }
            }
        }

        if (currentBuilder.isNotEmpty()) {
            resultChunks.add(currentBuilder.toString())
        }

        return if (resultChunks.isEmpty()) listOf(clean) else resultChunks
    }

    fun playText(text: String, startIndex: Int = 0) {
        if (text.isBlank()) return

        isSingleParagraphMode = false
        val (paras, sentencePairs) = extractParagraphsAndSentences(text)
        val sList = sentencePairs.map { it.first }
        val map = sentencePairs.map { it.second }

        queuedSentences = sList
        sentenceToParagraphMap = map

        val targetSentenceIdx = if (startIndex > 0) {
            val found = sentenceToParagraphMap.indexOfFirst { it >= startIndex }
            if (found != -1) found else 0
        } else 0

        currentSentenceIndex = targetSentenceIdx.coerceIn(0, (sList.size - 1).coerceAtLeast(0))
        pausedSentenceIndex = currentSentenceIndex

        _state.value = _state.value.copy(
            paragraphs = paras,
            sentences = sList,
            fullText = text,
            currentParagraphIndex = sentenceToParagraphMap.getOrElse(currentSentenceIndex) { 0 },
            currentSentenceIndex = currentSentenceIndex,
            currentSentenceText = sList.getOrNull(currentSentenceIndex) ?: "",
            currentWordStart = -1,
            currentWordEnd = -1,
            playbackState = TtsPlaybackState.PLAYING,
            errorMessage = null
        )

        speakSentence(currentSentenceIndex)
    }

    /**
     * Plays exclusively the provided single paragraph and stops automatically upon completion.
     */
    fun playSingleParagraphOnly(text: String) {
        if (text.isBlank()) return
        scope.launch(Dispatchers.Main) {
            try {
                if (tts == null || !_state.value.isInitialized) {
                    initTtsEngine(_state.value.currentEngine.ifBlank { null })
                    var attempts = 0
                    while (attempts < 10 && (tts == null || !_state.value.isInitialized)) {
                        kotlinx.coroutines.delay(100)
                        attempts++
                    }
                }
                tts?.stop()
                isSingleParagraphMode = true
                val clean = text.trim()
                val (paras, sentencePairs) = extractParagraphsAndSentences(clean)
                val sList = sentencePairs.map { it.first }
                val map = sentencePairs.map { it.second }

                queuedSentences = sList
                sentenceToParagraphMap = map
                currentSentenceIndex = 0
                pausedSentenceIndex = 0

                _state.value = _state.value.copy(
                    paragraphs = paras,
                    sentences = sList,
                    fullText = clean,
                    currentParagraphIndex = 0,
                    currentSentenceIndex = 0,
                    currentSentenceText = sList.firstOrNull() ?: "",
                    currentWordStart = -1,
                    currentWordEnd = -1,
                    playbackState = TtsPlaybackState.PLAYING,
                    errorMessage = null
                )

                speakSentence(0)
            } catch (e: Exception) {
                Log.e(tag, "Error playing single paragraph", e)
            }
        }
    }

    /**
     * Plays exclusively the paragraph at [targetIndex] within [allParagraphs], preserving the full list
     * and highlighting only that paragraph without continuing automatically to subsequent paragraphs.
     */
    fun playSingleParagraphAtIndex(allParagraphs: List<String>, targetIndex: Int) {
        if (allParagraphs.isEmpty() || targetIndex !in allParagraphs.indices) return
        val targetText = allParagraphs[targetIndex].trim()
        if (targetText.isBlank()) return

        scope.launch(Dispatchers.Main) {
            try {
                if (tts == null || !_state.value.isInitialized) {
                    initTtsEngine(_state.value.currentEngine.ifBlank { null })
                    var attempts = 0
                    while (attempts < 10 && (tts == null || !_state.value.isInitialized)) {
                        kotlinx.coroutines.delay(100)
                        attempts++
                    }
                }
                tts?.stop()
                isSingleParagraphMode = true

                val combinedText = allParagraphs.joinToString("\n\n")
                val (paras, sentencePairs) = extractParagraphsAndSentences(combinedText)
                val sList = sentencePairs.map { it.first }
                val map = sentencePairs.map { it.second }

                queuedSentences = sList
                sentenceToParagraphMap = map

                val targetSentenceIdx = sentenceToParagraphMap.indexOfFirst { it == targetIndex }.takeIf { it != -1 } ?: 0
                currentSentenceIndex = targetSentenceIdx
                pausedSentenceIndex = targetSentenceIdx

                _state.value = _state.value.copy(
                    paragraphs = paras,
                    sentences = sList,
                    fullText = targetText,
                    currentParagraphIndex = targetIndex,
                    currentSentenceIndex = currentSentenceIndex,
                    currentSentenceText = sList.getOrNull(currentSentenceIndex) ?: "",
                    currentWordStart = -1,
                    currentWordEnd = -1,
                    playbackState = TtsPlaybackState.PLAYING,
                    errorMessage = null
                )

                speakSentence(targetSentenceIdx)
            } catch (e: Exception) {
                Log.e(tag, "Error playing single paragraph at index $targetIndex", e)
            }
        }
    }

    fun loadText(text: String) {
        if (text.isBlank()) return
        tts?.stop()
        val (paras, sentencePairs) = extractParagraphsAndSentences(text)
        val sList = sentencePairs.map { it.first }
        val map = sentencePairs.map { it.second }

        queuedSentences = sList
        sentenceToParagraphMap = map
        currentSentenceIndex = 0
        pausedSentenceIndex = 0

        _state.value = _state.value.copy(
            paragraphs = paras,
            sentences = sList,
            fullText = text,
            currentParagraphIndex = 0,
            currentSentenceIndex = 0,
            currentSentenceText = sList.firstOrNull() ?: "",
            playbackState = TtsPlaybackState.IDLE,
            errorMessage = null
        )
    }

    fun cleanExcludedPatterns(text: String): String {
        val patterns = appSettings.excludedTtsPatterns.value
        var cleaned = text
        for (pat in patterns) {
            if (pat.isNotBlank()) {
                cleaned = cleaned.replace(pat, " ")
            }
        }
        return cleaned.replace(Regex(" +"), " ").trim()
    }

    private fun speakSentence(index: Int) {
        if (index !in queuedSentences.indices) {
            _state.value = _state.value.copy(playbackState = TtsPlaybackState.IDLE)
            return
        }

        val rawText = queuedSentences[index]
        val textToSpeak = cleanExcludedPatterns(rawText)
        val pIndex = sentenceToParagraphMap.getOrElse(index) { 0 }
        _state.value = _state.value.copy(
            currentSentenceIndex = index,
            currentParagraphIndex = pIndex,
            currentSentenceText = rawText,
            playbackState = TtsPlaybackState.PLAYING
        )

        if (textToSpeak.isBlank()) {
            nextSentence()
            return
        }

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "sent_$index")
        }

        tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, params, "sent_$index")
    }

    fun pause() {
        if (_state.value.playbackState == TtsPlaybackState.PLAYING) {
            pausedSentenceIndex = currentSentenceIndex
            tts?.stop()
            _state.value = _state.value.copy(playbackState = TtsPlaybackState.PAUSED)
        }
    }

    fun resume() {
        if (queuedSentences.isNotEmpty()) {
            _state.value = _state.value.copy(playbackState = TtsPlaybackState.PLAYING)
            val targetIndex = pausedSentenceIndex.coerceIn(0, (queuedSentences.size - 1).coerceAtLeast(0))
            currentSentenceIndex = targetIndex
            speakSentence(targetIndex)
        } else if (_state.value.fullText.isNotBlank()) {
            playText(_state.value.fullText, startIndex = 0)
        }
    }

    fun stop() {
        isSingleParagraphMode = false
        tts?.stop()
        _state.value = _state.value.copy(
            playbackState = TtsPlaybackState.IDLE,
            currentWordStart = -1,
            currentWordEnd = -1
        )
    }

    fun nextSentence(): Boolean {
        if (queuedSentences.isNotEmpty() && currentSentenceIndex + 1 < queuedSentences.size) {
            currentSentenceIndex++
            pausedSentenceIndex = currentSentenceIndex
            speakSentence(currentSentenceIndex)
            return true
        }
        return false
    }

    fun previousSentence(): Boolean {
        if (queuedSentences.isNotEmpty() && currentSentenceIndex - 1 >= 0) {
            currentSentenceIndex--
            pausedSentenceIndex = currentSentenceIndex
            speakSentence(currentSentenceIndex)
            return true
        }
        return false
    }

    fun nextParagraph() {
        if (queuedSentences.isNotEmpty()) {
            val currentPara = sentenceToParagraphMap.getOrElse(currentSentenceIndex) { 0 }
            val nextSentenceIdx = sentenceToParagraphMap.indexOfFirst { it > currentPara }
            if (nextSentenceIdx != -1) {
                currentSentenceIndex = nextSentenceIdx
                pausedSentenceIndex = nextSentenceIdx
                speakSentence(currentSentenceIndex)
            }
        }
    }

    fun previousParagraph() {
        if (queuedSentences.isNotEmpty()) {
            val currentPara = sentenceToParagraphMap.getOrElse(currentSentenceIndex) { 0 }
            if (currentPara > 0) {
                val targetPara = currentPara - 1
                val prevSentenceIdx = sentenceToParagraphMap.indexOfFirst { it == targetPara }
                if (prevSentenceIdx != -1) {
                    currentSentenceIndex = prevSentenceIdx
                    pausedSentenceIndex = prevSentenceIdx
                    speakSentence(currentSentenceIndex)
                }
            } else {
                currentSentenceIndex = 0
                pausedSentenceIndex = 0
                speakSentence(0)
            }
        }
    }

    fun jumpToParagraph(index: Int) {
        if (queuedSentences.isNotEmpty()) {
            val targetSentenceIdx = sentenceToParagraphMap.indexOfFirst { it >= index }
            if (targetSentenceIdx != -1) {
                currentSentenceIndex = targetSentenceIdx
                pausedSentenceIndex = targetSentenceIdx
                speakSentence(currentSentenceIndex)
            }
        }
    }

    /**
     * Synthesizes given text directly to an audio file on disk in MP3, WAV, M4A, OGG, or OPUS format.
     * Divides long texts into blocks to ensure smooth synthesis and prevent Android TTS engine hangs.
     */
     suspend fun exportToFile(
        text: String,
        title: String,
        format: String, // MP3, WAV, M4A, OGG, OPUS
        targetDirectory: File? = null
    ): Result<File> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        if (text.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("El texto está vacío"))
        }

        val exportDir = targetDirectory ?: File(context.filesDir, "audio_exports")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }

        val baseName = if (title.isNotBlank()) title else text
        val safeTitle = sanitizeFilename(baseName)
        val ext = format.lowercase()
        val finalFile = File(exportDir, "$safeTitle.$ext").let { f ->
            if (f.exists()) File(exportDir, "${safeTitle}_${System.currentTimeMillis()}.$ext") else f
        }

        val cleanContent = cleanExcludedPatterns(text)
        val chunks = splitTextIntoChunks(cleanContent, minChars = 600, maxChars = 1200)
        if (chunks.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No se pudo segmentar el texto"))
        }

        val tempMergedPcm = File(context.cacheDir, "merged_${System.currentTimeMillis()}.raw")
        val chunkFiles = mutableListOf<File>()

        _exportState.value = AudioExportState(
            isExporting = true,
            progress = 0.05f,
            currentChunk = 0,
            totalChunks = chunks.size,
            title = safeTitle,
            statusMessage = "Iniciando síntesis ($format)..."
        )
        AudioExportNotificationHelper.showProgress(context, safeTitle, 5, 0, chunks.size)

        try {
            for ((index, chunk) in chunks.withIndex()) {
                val tempChunkFile = File(context.cacheDir, "chunk_${System.currentTimeMillis()}_$index.raw")
                val chunkProgress = (index.toFloat() / chunks.size).coerceAtLeast(0.05f)
                _exportState.value = AudioExportState(
                    isExporting = true,
                    progress = chunkProgress,
                    currentChunk = index + 1,
                    totalChunks = chunks.size,
                    title = safeTitle,
                    statusMessage = "Sintetizando bloque ${index + 1} de ${chunks.size}..."
                )
                AudioExportNotificationHelper.showProgress(context, safeTitle, (chunkProgress * 100).toInt(), index + 1, chunks.size)

                val chunkResult = synthesizeSingleChunk(chunk, tempChunkFile)
                if (chunkResult.isFailure) {
                    tempChunkFile.delete()
                    throw chunkResult.exceptionOrNull() ?: RuntimeException("Error en síntesis del bloque $index")
                }
                chunkFiles.add(tempChunkFile)
            }

            _exportState.value = AudioExportState(
                isExporting = true,
                progress = 0.90f,
                currentChunk = chunks.size,
                totalChunks = chunks.size,
                title = safeTitle,
                statusMessage = "Codificando a $format..."
            )
            AudioExportNotificationHelper.showProgress(context, safeTitle, 90, chunks.size, chunks.size)

            // Merge all raw PCM chunks and write unified audio file with correct header and full duration
            AudioExportHelper.mergeWavChunks(chunkFiles, finalFile, format, tempMergedPcm)

            _exportState.value = AudioExportState(
                isExporting = false,
                progress = 1f,
                currentChunk = chunks.size,
                totalChunks = chunks.size,
                title = safeTitle,
                statusMessage = "Completado"
            )
            AudioExportNotificationHelper.showCompleted(context, safeTitle, finalFile)
            Result.success(finalFile)
        } catch (e: Exception) {
            Log.e(tag, "Error during chunked audio export", e)
            _exportState.value = AudioExportState(
                isExporting = false,
                progress = 0f,
                statusMessage = "Error: ${e.localizedMessage}"
            )
            AudioExportNotificationHelper.showError(context, safeTitle, e.localizedMessage ?: "Error en exportación")
            Result.failure(e)
        } finally {
            tempMergedPcm.delete()
            chunkFiles.forEach { it.delete() }
            setupUtteranceListener()
        }
    }

    private suspend fun synthesizeSingleChunk(chunkText: String, outputFile: File): Result<Unit> =
        kotlinx.coroutines.withTimeout(60000L) {
            suspendCancellableCoroutine { continuation ->
                val utteranceId = "chunk_${System.currentTimeMillis()}_${(0..9999).random()}"
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                }

                val listener = object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId && continuation.isActive) {
                            continuation.resume(Result.success(Unit))
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && continuation.isActive) {
                            continuation.resume(Result.failure(RuntimeException("Error al sintetizar fragmento")))
                        }
                    }
                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && continuation.isActive) {
                            continuation.resume(Result.failure(RuntimeException("Error síntesis fragmento ($errorCode)")))
                        }
                    }
                }

                tts?.setOnUtteranceProgressListener(listener)
                val res = tts?.synthesizeToFile(chunkText, params, outputFile, utteranceId)
                if (res != TextToSpeech.SUCCESS) {
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(RuntimeException("synthesizeToFile falló ($res)")))
                    }
                }

                continuation.invokeOnCancellation {
                    outputFile.delete()
                }
            }
        }

    private fun sanitizeFilename(input: String): String {
        val firstLine = input.trim().lines().firstOrNull { it.isNotBlank() } ?: "Grabacion_TTS"
        val clean = firstLine
            .replace(Regex("[^\\p{L}\\p{N}\\s_-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(50)
        return clean.ifBlank { "Grabacion_TTS" }
    }

    companion object {
        @Volatile
        private var INSTANCE: TtsManager? = null

        fun getInstance(context: Context): TtsManager {
            return INSTANCE ?: synchronized(this) {
                val instance = TtsManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
