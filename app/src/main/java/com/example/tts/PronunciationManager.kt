package com.example.tts

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.TtsAccent
import com.example.data.model.TtsSpeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed class TtsState(val labelFa: String) {
    data object Initializing : TtsState("در حال آماده‌سازی موتور تلفظ...")
    data class Ready(val activeAccent: TtsAccent, val isOfflineReady: Boolean) :
        TtsState(
            if (isOfflineReady) "آماده و آفلاین (${activeAccent.languageTag})"
            else "آماده (${activeAccent.languageTag} — بررسی داده آفلاین)"
        )
    data class Speaking(val text: String) : TtsState("در حال پخش تلفظ...")
    data class EnglishVoiceUnavailable(val requestedAccent: TtsAccent) :
        TtsState("صدای ${requestedAccent.labelFa} روی دستگاه نصب نیست.")
    data class OfflineVoiceUnavailable(val requestedAccent: TtsAccent) :
        TtsState("صدای آفلاین ${requestedAccent.labelFa} در دسترس نیست؛ برای نصب یا انتخاب موتور TTS اقدام کنید.")
    data class GenericEnglishAvailable(val requestedAccent: TtsAccent, val isOfflineReady: Boolean) :
        TtsState(if (isOfflineReady) "صدای عمومی انگلیسی به‌صورت آفلاین آماده است؛ لهجه دقیق ${requestedAccent.labelFa} تأیید نشده." else "صدای عمومی انگلیسی در دسترس است، اما ممکن است به اینترنت نیاز داشته باشد؛ لهجه دقیق ${requestedAccent.labelFa} تأیید نشده.")
    data object EngineUnavailable :
        TtsState("موتور تبدیل متن به گفتار (TTS) در دسترس نیست.")
    data class PlaybackFailed(val reasonFa: String) : TtsState(reasonFa)
}

/**
 * Reliable offline-first TextToSpeech manager.
 * - Verifies actual voice availability without silently substituting accents.
 * - Checks voice.isNetworkConnectionRequired to report true offline status.
 * - Prevents overlapping playback via QUEUE_FLUSH and explicit stop().
 * - Supports one-shot background pronunciation from notification actions.
 */
class PronunciationManager(private val context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var currentAccent: TtsAccent = TtsAccent.US
    private var currentSpeed: TtsSpeed = TtsSpeed.NORMAL
    private var isInitialized: Boolean = false
    private var pendingSpeak: Triple<String, TtsAccent, TtsSpeed>? = null

    private val _ttsState = MutableStateFlow<TtsState>(TtsState.Initializing)
    val ttsState: StateFlow<TtsState> = _ttsState.asStateFlow()

    init {
        initEngine()
    }

    private fun initEngine() {
        _ttsState.value = TtsState.Initializing
        try {
            tts = TextToSpeech(appContext, this)
        } catch (_: Exception) {
            isInitialized = false
            _ttsState.value = TtsState.EngineUnavailable
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isInitialized = false
            _ttsState.value = TtsState.EngineUnavailable
            return
        }
        isInitialized = true
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // State updated on speak() call
            }

            override fun onDone(utteranceId: String?) {
                val evaluated = evaluateVoiceState(engine, currentAccent)
                _ttsState.value = evaluated
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _ttsState.value = TtsState.PlaybackFailed("پخش تلفظ با خطا مواجه شد.")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _ttsState.value = TtsState.PlaybackFailed("پخش تلفظ ناموفق بود. تنظیمات TTS را بررسی کنید.")
            }
        })

        _ttsState.value = evaluateVoiceState(engine, currentAccent)
        pendingSpeak?.let { (text, accent, speed) ->
            pendingSpeak = null
            speak(text, accent, speed)
        }
    }

    fun checkAccentStatus(accent: TtsAccent): TtsState {
        currentAccent = accent
        val engine = tts
        if (!isInitialized || engine == null) return _ttsState.value
        val state = evaluateVoiceState(engine, accent)
        _ttsState.value = state
        return state
    }

    fun speak(text: String, accent: TtsAccent, speed: TtsSpeed = currentSpeed) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        currentAccent = accent
        currentSpeed = speed

        val engine = tts
        if (!isInitialized || engine == null) {
            pendingSpeak = Triple(clean, accent, speed)
            if (_ttsState.value is TtsState.EngineUnavailable) {
                initEngine()
            }
            return
        }

        val voiceState = evaluateVoiceState(engine, accent)
        if (voiceState is TtsState.EnglishVoiceUnavailable || voiceState is TtsState.EngineUnavailable) {
            _ttsState.value = voiceState
            return
        }

        try {
            // Stop any overlapping audio before starting new utterance
            engine.stop()
            val locale = Locale.forLanguageTag(accent.languageTag)
            val exactOffline = findBestVoice(engine, locale, requireOffline = true)
            val genericOffline = findGenericEnglishVoice(engine, requireOffline = true)
            val exactAny = findBestVoice(engine, locale, requireOffline = false)
            val genericAny = findGenericEnglishVoice(engine, requireOffline = false)
            when {
                exactOffline != null -> engine.voice = exactOffline
                genericOffline != null -> {
                    engine.voice = genericOffline
                    _ttsState.value = TtsState.GenericEnglishAvailable(accent, isOfflineReady = true)
                }
                exactAny != null -> {
                    engine.voice = exactAny
                    _ttsState.value = TtsState.OfflineVoiceUnavailable(accent)
                }
                genericAny != null -> {
                    engine.voice = genericAny
                    _ttsState.value = TtsState.GenericEnglishAvailable(accent, isOfflineReady = false)
                }
                else -> engine.language = locale
            }
            engine.setSpeechRate(speed.rate)
            engine.setPitch(1.0f)

            val utteranceId = UUID.randomUUID().toString()
            _ttsState.value = TtsState.Speaking(clean)
            val result = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result == TextToSpeech.ERROR) {
                _ttsState.value = TtsState.PlaybackFailed("شروع پخش تلفظ ناموفق بود.")
            }
        } catch (_: Exception) {
            _ttsState.value = TtsState.PlaybackFailed("خطا در موتور تلفظ دستگاه.")
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        val engine = tts
        if (isInitialized && engine != null) {
            _ttsState.value = evaluateVoiceState(engine, currentAccent)
        }
    }

    fun openInstallVoiceData() {
        val settingsIntent = Intent(TextToSpeech.Engine.ACTION_TTS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedSettings = runCatching { appContext.startActivity(settingsIntent) }.isSuccess
        if (!openedSettings) runCatching { appContext.startActivity(installIntent) }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isInitialized = false
    }

    private fun evaluateVoiceState(engine: TextToSpeech, accent: TtsAccent): TtsState {
        val locale = Locale.forLanguageTag(accent.languageTag)
        val langSupport = engine.isLanguageAvailable(locale)
        if (langSupport == TextToSpeech.LANG_NOT_SUPPORTED) {
            return TtsState.EnglishVoiceUnavailable(accent)
        }

        val voices = engine.voices
        val exactVoices = voices.orEmpty().filter { voice ->
            voice.locale.language.equals(locale.language, ignoreCase = true) &&
                voice.locale.country.equals(locale.country, ignoreCase = true)
        }
        val genericEnglishVoices = voices.orEmpty().filter { voice ->
            voice.locale.language.equals("en", ignoreCase = true) &&
                voice.locale.country.isBlank()
        }

        if (exactVoices.any { !it.isNetworkConnectionRequired }) {
            return TtsState.Ready(accent, isOfflineReady = true)
        }
        if (genericEnglishVoices.any { !it.isNetworkConnectionRequired }) {
            return TtsState.GenericEnglishAvailable(accent, isOfflineReady = true)
        }
        if (exactVoices.isNotEmpty()) {
            return TtsState.OfflineVoiceUnavailable(accent)
        }
        if (genericEnglishVoices.isNotEmpty()) {
            return TtsState.GenericEnglishAvailable(accent, isOfflineReady = false)
        }
        if (langSupport >= TextToSpeech.LANG_AVAILABLE) {
            // The engine reports language support but exposes no matching Voice object.
            // Ask the engine for the requested locale rather than rejecting playback.
            return TtsState.Ready(accent, isOfflineReady = false)
        }
        return TtsState.OfflineVoiceUnavailable(accent)
    }

    private fun findGenericEnglishVoice(engine: TextToSpeech, requireOffline: Boolean): Voice? {
        return engine.voices.orEmpty()
            .filter { voice ->
                voice.locale.language.equals("en", ignoreCase = true) &&
                    voice.locale.country.isBlank() &&
                    (!requireOffline || !voice.isNetworkConnectionRequired)
            }
            .maxByOrNull { it.quality }
    }

    private fun findBestVoice(
        engine: TextToSpeech,
        locale: Locale,
        requireOffline: Boolean
    ): Voice? {
        return engine.voices.orEmpty()
            .filter { v ->
                v.locale.language.equals(locale.language, ignoreCase = true) &&
                    v.locale.country.equals(locale.country, ignoreCase = true) &&
                    (!requireOffline || !v.isNetworkConnectionRequired)
            }
            .maxByOrNull { it.quality }
    }

    companion object {
        /**
         * Plays a single pronunciation from background components (e.g., notification action)
         * without opening an Activity, then cleanly releases resources.
         */
        fun speakOneShot(
            context: Context,
            text: String,
            accent: TtsAccent,
            speed: TtsSpeed = TtsSpeed.NORMAL,
            onComplete: () -> Unit
        ) {
            var oneShot: TextToSpeech? = null
            var finished = false
            fun finish() {
                if (finished) return
                finished = true
                runCatching {
                    oneShot?.stop()
                    oneShot?.shutdown()
                }
                onComplete()
            }

            try {
                oneShot = TextToSpeech(context.applicationContext) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        finish()
                        return@TextToSpeech
                    }
                    val engine = oneShot ?: run { finish(); return@TextToSpeech }
                    val locale = Locale.forLanguageTag(accent.languageTag)
                    if (engine.isLanguageAvailable(locale) < TextToSpeech.LANG_AVAILABLE) {
                        finish()
                        return@TextToSpeech
                    }
                    engine.language = locale
                    engine.setSpeechRate(speed.rate)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) { finish() }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { finish() }
                        override fun onError(utteranceId: String?, errorCode: Int) { finish() }
                    })
                    val res = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
                    if (res == TextToSpeech.ERROR) finish()
                }
            } catch (_: Exception) {
                finish()
            }
        }
    }
}
