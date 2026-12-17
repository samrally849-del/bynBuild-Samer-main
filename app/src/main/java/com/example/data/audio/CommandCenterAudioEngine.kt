package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Base64
import com.example.domain.BrutalHonestyEngine
import com.example.model.ExternalTtsProvider
import com.example.model.GeminiVoiceCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin

enum class BeastVoiceTone(
    val speechRate: Float,
    val speechPitch: Float,
    val arabicLabel: String
) {
    FIRM_SERIOUS(speechRate = 0.84f, speechPitch = 0.78f, arabicLabel = "نبرة حازمة وجادة"),
    CHEERFUL(speechRate = 1.00f, speechPitch = 1.14f, arabicLabel = "نبرة متفائلة ومبتهجة"),
    CALM(speechRate = 0.90f, speechPitch = 1.00f, arabicLabel = "نبرة هادئة متزنة")
}

data class VoiceDescriptor(
    val name: String,
    val localeTag: String,
    val quality: Int,
    val isNetworkRequired: Boolean
)

data class VoiceEngineStatus(
    val activeEngineLabel: String = "محرك الجهاز العصبي (ar-SA)",
    val selectedVoiceName: String = "بانتظار التهيئة...",
    val isNeuralOrNatural: Boolean = false,
    val isExternalActive: Boolean = false,
    val speechRate: Float = 0.9f,
    val speechPitch: Float = 1.0f,
    val localeTag: String = "ar-SA",
    val lastError: String? = null
)

/**
 * Unified Natural Arabic Text-to-Speech Voice Assistant (Beast) and cinematic ambient hum
 * synthesizer. Prioritizes Neural/Natural on-device Arabic voices at rate=0.9f, pitch=1.0f,
 * with optional ElevenLabs or Google Cloud TTS human-grade cloud synthesis.
 */
class CommandCenterAudioEngine(
    context: Context,
    private val geminiTtsRepository: GeminiTtsRepository? = null
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    @Volatile
    private var pendingSpeech: String? = null

    @Volatile
    private var selectedDeviceVoice: Voice? = null

    @Volatile
    private var externalProvider: ExternalTtsProvider = ExternalTtsProvider.GEMINI_TTS

    @Volatile
    private var externalApiKey: String = ""

    @Volatile
    private var voiceLocaleTag: String = DEFAULT_LOCALE_TAG

    @Volatile
    private var geminiVoiceName: String = GeminiVoiceCatalog.DEFAULT_VOICE_ID

    private var mediaPlayer: MediaPlayer? = null
    private var externalSpeechJob: Job? = null
    private var speechWatchdogJob: Job? = null

    private val _voiceStatus = MutableStateFlow(VoiceEngineStatus())
    val voiceStatus: StateFlow<VoiceEngineStatus> = _voiceStatus.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastSpokenText = MutableStateFlow("")
    val lastSpokenText: StateFlow<String> = _lastSpokenText.asStateFlow()

    private val _activeVoiceTone = MutableStateFlow(BeastVoiceTone.CALM)
    val activeVoiceTone: StateFlow<BeastVoiceTone> = _activeVoiceTone.asStateFlow()

    @Volatile
    private var activeSpeechTone: BeastVoiceTone = BeastVoiceTone.CALM

    private val recentSpokenLock = Any()
    private val recentSpokenTexts = ArrayDeque<Pair<String, Long>>()

    private val muted = AtomicBoolean(false)
    private val humRunning = AtomicBoolean(false)
    private var humThread: Thread? = null

    val isMuted: Boolean
        get() = muted.get()

    fun updateVoiceSettings(
        provider: ExternalTtsProvider,
        apiKey: String,
        localeTag: String,
        geminiVoiceName: String = this.geminiVoiceName
    ) {
        val cleanLocale = if (localeTag == "ar-EG") "ar-EG" else DEFAULT_LOCALE_TAG
        val cleanKey = apiKey.trim()
        val cleanGeminiVoice = GeminiVoiceCatalog.findById(geminiVoiceName).id
        val localeChanged = cleanLocale != voiceLocaleTag
        externalProvider = provider
        externalApiKey = cleanKey
        voiceLocaleTag = cleanLocale
        this.geminiVoiceName = cleanGeminiVoice

        if (ttsReady && localeChanged) {
            applyDeviceArabicVoiceAndTuning()
        } else {
            if (tts == null) {
                ensureTtsInitialized()
            }
            refreshStatusLabel()
        }
    }

    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
        if (isMuted) {
            stopAmbientHum()
            stopAllSpeech()
        }
    }

    fun stopAllSpeech() {
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        externalSpeechJob?.cancel()
        externalSpeechJob = null
        runCatching { tts?.stop() }
        stopMediaPlayer()
        _isSpeaking.value = false
    }

    fun isLikelyEchoOfAppSpeech(transcript: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val snapshot = synchronized(recentSpokenLock) {
            recentSpokenTexts.filter { nowMillis - it.second <= ECHO_MEMORY_WINDOW_MS }
        }
        return isLikelyEchoMatch(transcript, snapshot, nowMillis)
    }

    private fun beginSpeakingSession(naturalText: String) {
        val norm = normalizeArabicVoiceText(naturalText)
        val now = System.currentTimeMillis()
        if (norm.isNotBlank()) {
            synchronized(recentSpokenLock) {
                recentSpokenTexts.addLast(norm to now)
                while (recentSpokenTexts.size > 12) {
                    recentSpokenTexts.removeFirst()
                }
            }
        }
        _lastSpokenText.value = naturalText
        _isSpeaking.value = true
        speechWatchdogJob?.cancel()
        val fallbackDurationMs = (naturalText.length * 115L).coerceIn(8_000L, 45_000L)
        speechWatchdogJob = scope.launch {
            delay(fallbackDurationMs)
            _isSpeaking.value = false
        }
    }

    private fun finishSpeakingSession() {
        speechWatchdogJob?.cancel()
        speechWatchdogJob = null
        _isSpeaking.value = false
    }

    fun speakArabic(
        text: String,
        tone: BeastVoiceTone? = null
    ) {
        if (muted.get() || text.isBlank()) return
        val naturalText = preprocessArabicForNaturalSpeech(text)
        if (naturalText.isBlank()) return

        val resolvedTone = tone ?: BrutalHonestyEngine.resolveVoiceToneForText(naturalText)
        activeSpeechTone = resolvedTone
        _activeVoiceTone.value = resolvedTone

        beginSpeakingSession(naturalText)

        val key = externalApiKey.trim()
        val resolvedCloud = resolveExternalProvider(externalProvider, key)
        if (externalProvider == ExternalTtsProvider.GEMINI_TTS && geminiTtsRepository != null) {
            speakViaGeminiTts(
                rawText = naturalText,
                voiceId = geminiVoiceName,
                localeTag = voiceLocaleTag,
                tone = resolvedTone
            )
            return
        }

        if (resolvedCloud != null && key.isNotEmpty()) {
            speakViaExternalTts(
                rawText = naturalText,
                provider = resolvedCloud,
                apiKey = key,
                localeTag = voiceLocaleTag
            )
            return
        }

        if (externalProvider == ExternalTtsProvider.AUTO && geminiTtsRepository != null) {
            speakViaGeminiTts(
                rawText = naturalText,
                voiceId = geminiVoiceName,
                localeTag = voiceLocaleTag,
                tone = resolvedTone
            )
            return
        }

        speakViaDeviceTts(naturalText)
    }

    private fun speakViaGeminiTts(
        rawText: String,
        voiceId: String,
        localeTag: String,
        tone: BeastVoiceTone
    ) {
        val repo = geminiTtsRepository
        if (repo == null) {
            speakViaDeviceTts(rawText)
            return
        }

        externalSpeechJob?.cancel()
        runCatching { tts?.stop() }
        stopMediaPlayer()

        externalSpeechJob = scope.launch {
            val result = repo.synthesizeSpeech(
                text = rawText,
                voiceId = voiceId,
                localeTag = localeTag,
                tone = tone
            )
            result.fold(
                onSuccess = { synth ->
                    if (muted.get()) {
                        finishSpeakingSession()
                        return@fold
                    }
                    val played = playAudioBytesWithTuning(
                        audioBytes = synth.wavBytes,
                        fileExtension = "wav",
                        applyPitchSpeedTuning = false
                    )
                    if (played) {
                        val voiceMeta = GeminiVoiceCatalog.findById(synth.voiceId)
                        _voiceStatus.value = _voiceStatus.value.copy(
                            activeEngineLabel = "Gemini TTS (${synth.modelUsed})",
                            selectedVoiceName = "${voiceMeta.id} (${voiceMeta.arabicName})",
                            isNeuralOrNatural = true,
                            isExternalActive = true,
                            speechRate = 1.0f,
                            speechPitch = 1.0f,
                            localeTag = synth.languageCode,
                            lastError = null
                        )
                    } else {
                        _voiceStatus.value = _voiceStatus.value.copy(
                            isExternalActive = false,
                            lastError = "تعذر تشغيل صوت Gemini TTS، تم التحويل لصوت الجهاز المدمج."
                        )
                        speakViaDeviceTts(rawText)
                    }
                },
                onFailure = { err ->
                    _voiceStatus.value = _voiceStatus.value.copy(
                        isExternalActive = false,
                        lastError = "تعذر Gemini TTS (${err.localizedMessage ?: "خطأ اتصال"}) — تم التبديل لصوت الجهاز."
                    )
                    speakViaDeviceTts(rawText)
                }
            )
        }
    }

    private fun speakViaExternalTts(
        rawText: String,
        provider: ExternalTtsProvider,
        apiKey: String,
        localeTag: String
    ) {
        externalSpeechJob?.cancel()
        runCatching { tts?.stop() }
        stopMediaPlayer()

        externalSpeechJob = scope.launch {
            val result = runCatching {
                when (provider) {
                    ExternalTtsProvider.ELEVENLABS -> fetchElevenLabsMp3(rawText, apiKey)
                    ExternalTtsProvider.GOOGLE_CLOUD -> fetchGoogleCloudMp3(rawText, apiKey, localeTag)
                    ExternalTtsProvider.AUTO, ExternalTtsProvider.GEMINI_TTS -> error("Unresolved provider")
                }
            }

            result.fold(
                onSuccess = { mp3Bytes ->
                    if (muted.get()) {
                        finishSpeakingSession()
                        return@fold
                    }
                    val played = playAudioBytesWithTuning(
                        audioBytes = mp3Bytes,
                        fileExtension = "mp3",
                        applyPitchSpeedTuning = true
                    )
                    if (played) {
                        val engineName = if (provider == ExternalTtsProvider.ELEVENLABS) {
                            "ElevenLabs (صوت بشري فائق)"
                        } else {
                            "Google Cloud WaveNet ($localeTag)"
                        }
                        _voiceStatus.value = _voiceStatus.value.copy(
                            activeEngineLabel = engineName,
                            selectedVoiceName = if (provider == ExternalTtsProvider.ELEVENLABS) "Daniel Multilingual v2" else "ar-XA-Wavenet-B",
                            isNeuralOrNatural = true,
                            isExternalActive = true,
                            speechRate = NATURAL_SPEECH_RATE,
                            speechPitch = NATURAL_SPEECH_PITCH,
                            localeTag = localeTag,
                            lastError = null
                        )
                    } else {
                        _voiceStatus.value = _voiceStatus.value.copy(
                            isExternalActive = false,
                            lastError = "تعذر تشغيل ملف الصوت الخارجي، تم التحويل لصوت الجهاز."
                        )
                        speakViaDeviceTts(rawText)
                    }
                },
                onFailure = { err ->
                    _voiceStatus.value = _voiceStatus.value.copy(
                        isExternalActive = false,
                        lastError = "تعذر الاتصال بالصوت الخارجي (${err.localizedMessage ?: "خطأ شبكة"})، تم استخدام صوت الجهاز."
                    )
                    speakViaDeviceTts(rawText)
                }
            )
        }
    }

    private fun speakViaDeviceTts(cleanedText: String) {
        ensureTtsInitialized()
        if (ttsReady) {
            val status = runCatching {
                applyDeviceArabicVoiceAndTuning()
                tts?.speak(
                    cleanedText,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "ai_cmd_${System.currentTimeMillis()}"
                ) ?: TextToSpeech.ERROR
            }.getOrDefault(TextToSpeech.ERROR)
            if (status != TextToSpeech.SUCCESS) {
                finishSpeakingSession()
            }
        } else {
            pendingSpeech = cleanedText
        }
    }

    private fun fetchElevenLabsMp3(text: String, apiKey: String): ByteArray {
        val voiceId = ELEVENLABS_VOICE_ID
        val json = JSONObject().apply {
            put("text", text)
            put("model_id", "eleven_multilingual_v2")
            put("language_code", "ar")
            put(
                "voice_settings",
                JSONObject().apply {
                    put("stability", 0.55)
                    put("similarity_boost", 0.80)
                    put("style", 0.35)
                    put("use_speaker_boost", true)
                }
            )
        }
        val req = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
            .header("xi-api-key", apiKey)
            .header("Accept", "audio/mpeg")
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val bytes = resp.body?.bytes() ?: ByteArray(0)
            if (!resp.isSuccessful || bytes.isEmpty()) {
                throw IllegalStateException("ElevenLabs HTTP ${resp.code}")
            }
            return bytes
        }
    }

    private fun fetchGoogleCloudMp3(text: String, apiKey: String, localeTag: String): ByteArray {
        val voiceName = if (localeTag == "ar-EG") "ar-XA-Wavenet-B" else "ar-XA-Wavenet-B"
        val json = JSONObject().apply {
            put("input", JSONObject().apply { put("text", text) })
            put(
                "voice",
                JSONObject().apply {
                    put("languageCode", "ar-XA")
                    put("name", voiceName)
                    put("ssmlGender", "MALE")
                }
            )
            put(
                "audioConfig",
                JSONObject().apply {
                    put("audioEncoding", "MP3")
                    put("speakingRate", NATURAL_SPEECH_RATE.toDouble())
                    put("pitch", 0.0)
                }
            )
        }
        val req = Request.Builder()
            .url("https://texttospeech.googleapis.com/v1/text:synthesize?key=$apiKey")
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful || raw.isBlank()) {
                throw IllegalStateException("Google TTS HTTP ${resp.code}")
            }
            val parsed = JSONObject(raw)
            val audioB64 = parsed.optString("audioContent", "")
            if (audioB64.isBlank()) {
                throw IllegalStateException("Empty Google TTS audioContent")
            }
            return Base64.decode(audioB64, Base64.DEFAULT)
        }
    }

    private fun playAudioBytesWithTuning(
        audioBytes: ByteArray,
        fileExtension: String = "mp3",
        applyPitchSpeedTuning: Boolean = true
    ): Boolean {
        return runCatching {
            val cacheFile = File(appContext.cacheDir, "beast_voice_tts.$fileExtension")
            FileOutputStream(cacheFile).use { fos ->
                fos.write(audioBytes)
            }
            stopMediaPlayer()
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(cacheFile.absolutePath)
                prepare()
                if (applyPitchSpeedTuning) {
                    runCatching {
                        val isEleven = resolveExternalProvider(externalProvider, externalApiKey) == ExternalTtsProvider.ELEVENLABS
                        val tone = activeSpeechTone
                        val params = playbackParams
                        params.speed = if (isEleven) tone.speechRate else (tone.speechRate / NATURAL_SPEECH_RATE).coerceIn(0.85f, 1.15f)
                        params.pitch = tone.speechPitch
                        playbackParams = params
                    }
                }
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    finishSpeakingSession()
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    finishSpeakingSession()
                    true
                }
                start()
            }
            mediaPlayer = player
            true
        }.getOrDefault(false)
    }

    private fun stopMediaPlayer() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    fun startAmbientHum() {
        if (muted.get() || humRunning.get()) return
        if (!humRunning.compareAndSet(false, true)) return

        val thread = Thread {
            val sampleRate = 22050
            val minBuffer = runCatching {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrElse { -1 }

            if (minBuffer <= 0) {
                humRunning.set(false)
                return@Thread
            }

            val bufferSamples = (minBuffer / 2).coerceAtLeast(1024)
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    humRunning.set(false)
                    runCatching { track.release() }
                    return@Thread
                }

                track.play()
                val pcm = ShortArray(bufferSamples)
                var sampleIndex = 0L
                val twoPi = 2.0 * PI

                while (humRunning.get() && !muted.get()) {
                    for (i in pcm.indices) {
                        val t = sampleIndex.toDouble() / sampleRate
                        val fadeIn = (t / 0.5).coerceIn(0.0, 1.0)
                        val lfo = 0.72 + 0.28 * sin(twoPi * 0.22 * t)
                        val wave = (0.62 * sin(twoPi * 64.0 * t)) +
                            (0.24 * sin(twoPi * 96.0 * t)) +
                            (0.14 * sin(twoPi * 128.0 * t))
                        val sample = (wave * lfo * fadeIn * 0.045 * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = sample.toShort()
                        sampleIndex++
                    }
                    val written = track.write(pcm, 0, pcm.size)
                    if (written < 0) break
                }
            } catch (_: Throwable) {
                // Gracefully ignore audio hardware unavailability
            } finally {
                humRunning.set(false)
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.stop()
                    track?.release()
                }
            }
        }.apply {
            name = "CommandCenterHumThread"
            isDaemon = true
        }
        humThread = thread
        thread.start()
    }

    fun stopAmbientHum() {
        humRunning.set(false)
        humThread = null
    }

    fun release() {
        stopAmbientHum()
        stopAllSpeech()
        scope.cancel()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
    }

    private fun ensureTtsInitialized() {
        if (tts != null) return
        synchronized(this) {
            if (tts != null) return
            runCatching {
                tts = TextToSpeech(appContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _isSpeaking.value = true
                            }

                            override fun onDone(utteranceId: String?) {
                                finishSpeakingSession()
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                finishSpeakingSession()
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                finishSpeakingSession()
                            }

                            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                                if (!interrupted) {
                                    finishSpeakingSession()
                                }
                            }
                        })
                        applyDeviceArabicVoiceAndTuning()
                        ttsReady = true
                        val pending = pendingSpeech
                        pendingSpeech = null
                        if (!pending.isNullOrBlank() && !muted.get()) {
                            beginSpeakingSession(pending)
                            val speakCode = runCatching {
                                tts?.speak(
                                    pending,
                                    TextToSpeech.QUEUE_FLUSH,
                                    null,
                                    "ai_cmd_pending"
                                ) ?: TextToSpeech.ERROR
                            }.getOrDefault(TextToSpeech.ERROR)
                            if (speakCode != TextToSpeech.SUCCESS) {
                                finishSpeakingSession()
                            }
                        } else {
                            finishSpeakingSession()
                        }
                    } else {
                        finishSpeakingSession()
                    }
                }
            }.onFailure {
                finishSpeakingSession()
            }
        }
    }

    private fun applyDeviceArabicVoiceAndTuning() {
        val engine = tts ?: return
        val targetLocale = Locale.forLanguageTag(voiceLocaleTag)
        val availableVoices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())

        val bestVoice = selectBestArabicVoice(
            voices = availableVoices,
            preferredLocaleTag = voiceLocaleTag
        )
        selectedDeviceVoice = bestVoice

        if (bestVoice != null) {
            runCatching {
                engine.voice = bestVoice
                engine.language = bestVoice.locale
            }
        } else {
            val langResult = runCatching { engine.setLanguage(targetLocale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                val fallbackLocale = if (voiceLocaleTag == "ar-EG") {
                    Locale.forLanguageTag("ar-SA")
                } else {
                    Locale.forLanguageTag("ar-EG")
                }
                val fallbackRes = runCatching { engine.setLanguage(fallbackLocale) }
                    .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (fallbackRes == TextToSpeech.LANG_MISSING_DATA ||
                    fallbackRes == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    runCatching { engine.setLanguage(Locale.forLanguageTag("ar")) }
                }
            }
        }

        // Apply active Beast emotional tone (Firm Serious / Cheerful / Calm)
        val tone = activeSpeechTone
        engine.setSpeechRate(tone.speechRate)
        engine.setPitch(tone.speechPitch)

        refreshStatusLabel()
    }

    private fun refreshStatusLabel() {
        val key = externalApiKey.trim()
        val resolvedCloud = resolveExternalProvider(externalProvider, key)
        if (externalProvider == ExternalTtsProvider.GEMINI_TTS ||
            (externalProvider == ExternalTtsProvider.AUTO && resolvedCloud == null && geminiTtsRepository != null)
        ) {
            val voiceMeta = GeminiVoiceCatalog.findById(geminiVoiceName)
            _voiceStatus.value = VoiceEngineStatus(
                activeEngineLabel = "Gemini 3.8 Flash TTS ($voiceLocaleTag)",
                selectedVoiceName = "${voiceMeta.id} (${voiceMeta.arabicName})",
                isNeuralOrNatural = true,
                isExternalActive = true,
                speechRate = 1.0f,
                speechPitch = 1.0f,
                localeTag = voiceLocaleTag,
                lastError = _voiceStatus.value.lastError
            )
            return
        }

        if (resolvedCloud != null && key.isNotEmpty()) {
            _voiceStatus.value = VoiceEngineStatus(
                activeEngineLabel = if (resolvedCloud == ExternalTtsProvider.ELEVENLABS) {
                    "ElevenLabs جاهز (صوت بشري)"
                } else {
                    "Google Cloud TTS جاهز ($voiceLocaleTag)"
                },
                selectedVoiceName = if (resolvedCloud == ExternalTtsProvider.ELEVENLABS) {
                    "Daniel Multilingual v2"
                } else {
                    "ar-XA-Wavenet-B"
                },
                isNeuralOrNatural = true,
                isExternalActive = true,
                speechRate = NATURAL_SPEECH_RATE,
                speechPitch = NATURAL_SPEECH_PITCH,
                localeTag = voiceLocaleTag,
                lastError = null
            )
            return
        }

        val voice = selectedDeviceVoice
        val voiceName = voice?.name ?: "صوت عربي افتراضي ($voiceLocaleTag)"
        val isNeural = voice != null && isNeuralOrNaturalVoiceName(voice.name)
        _voiceStatus.value = VoiceEngineStatus(
            activeEngineLabel = if (isNeural) {
                "صوت الجهاز العصبي/الطبيعي ($voiceLocaleTag)"
            } else {
                "صوت الجهاز العربي ($voiceLocaleTag)"
            },
            selectedVoiceName = voiceName,
            isNeuralOrNatural = isNeural,
            isExternalActive = false,
            speechRate = NATURAL_SPEECH_RATE,
            speechPitch = NATURAL_SPEECH_PITCH,
            localeTag = voiceLocaleTag,
            lastError = null
        )
    }

    companion object {
        const val NATURAL_SPEECH_RATE = 0.9f
        const val NATURAL_SPEECH_PITCH = 1.0f
        const val DEFAULT_LOCALE_TAG = "ar-SA"
        const val ECHO_MEMORY_WINDOW_MS = 20_000L
        const val POST_SPEECH_MIC_COOLDOWN_MS = 2_000L
        private const val ELEVENLABS_VOICE_ID = "onwK4e9ZLuTAKqWW03F9"

        fun isLikelyEchoMatch(
            transcript: String,
            recentSpokenNormalized: List<Pair<String, Long>>,
            nowMillis: Long = System.currentTimeMillis()
        ): Boolean {
            val heardNorm = normalizeArabicVoiceText(transcript)
            if (heardNorm.length < 4) return false
            val heardWords = heardNorm.split(' ').filter { it.length >= 2 }
            if (heardWords.isEmpty()) return false

            for ((spokenNorm, spokenAt) in recentSpokenNormalized) {
                if (nowMillis - spokenAt > ECHO_MEMORY_WINDOW_MS) continue
                if (spokenNorm.isBlank()) continue
                if (spokenNorm.contains(heardNorm) || heardNorm.contains(spokenNorm)) {
                    return true
                }
                val spokenWords = spokenNorm.split(' ').toSet()
                val overlapCount = heardWords.count { spokenWords.contains(it) }
                if (heardWords.size >= 2 && overlapCount.toDouble() / heardWords.size.toDouble() >= 0.65) {
                    return true
                }
            }
            return false
        }

        fun isNeuralOrNaturalVoiceName(name: String): Boolean {
            val lower = name.lowercase(Locale.ROOT)
            return lower.contains("neural") ||
                lower.contains("natural") ||
                lower.contains("wavenet") ||
                lower.contains("studio") ||
                lower.contains("journey") ||
                lower.contains("hd") ||
                lower.contains("network")
        }

        fun scoreArabicVoiceDescriptor(
            descriptor: VoiceDescriptor,
            preferredLocaleTag: String
        ): Int {
            val lang = descriptor.localeTag.lowercase(Locale.ROOT)
            if (!lang.startsWith("ar")) return Int.MIN_VALUE

            val preferredLower = preferredLocaleTag.lowercase(Locale.ROOT)
            val nameLower = descriptor.name.lowercase(Locale.ROOT)
            var score = 100

            // Dialect priority: requested ar-SA or ar-EG first, then other Arabic dialects
            when {
                lang == preferredLower -> score += 140
                lang == "ar-sa" || lang == "ar-eg" -> score += 90
                lang == "ar-xa" || lang == "ar" -> score += 60
                else -> score += 35
            }

            // Highest priority for Neural / Natural voices
            if (isNeuralOrNaturalVoiceName(nameLower)) {
                score += 220
            }

            // Android TTS quality tier
            score += when {
                descriptor.quality >= Voice.QUALITY_VERY_HIGH -> 100
                descriptor.quality >= Voice.QUALITY_HIGH -> 70
                descriptor.quality >= Voice.QUALITY_NORMAL -> 30
                else -> -60
            }

            // Prefer offline neural if equal, but never pick robotic espeak over neural
            if (!descriptor.isNetworkRequired) {
                score += 20
            }
            if (nameLower.contains("espeak") || nameLower.contains("robot")) {
                score -= 200
            }

            return score
        }

        fun selectBestArabicVoiceDescriptor(
            descriptors: Collection<VoiceDescriptor>,
            preferredLocaleTag: String
        ): VoiceDescriptor? {
            return descriptors
                .filter { it.localeTag.lowercase(Locale.ROOT).startsWith("ar") }
                .maxByOrNull { scoreArabicVoiceDescriptor(it, preferredLocaleTag) }
        }

        fun selectBestArabicVoice(
            voices: Collection<Voice>,
            preferredLocaleTag: String
        ): Voice? {
            return voices
                .filter { it.locale.language.equals("ar", ignoreCase = true) }
                .maxByOrNull { v ->
                    scoreArabicVoiceDescriptor(
                        VoiceDescriptor(
                            name = v.name,
                            localeTag = v.locale.toLanguageTag(),
                            quality = v.quality,
                            isNetworkRequired = v.isNetworkConnectionRequired
                        ),
                        preferredLocaleTag = preferredLocaleTag
                    )
                }
        }

        fun resolveExternalProvider(
            selected: ExternalTtsProvider,
            apiKey: String
        ): ExternalTtsProvider? {
            val clean = apiKey.trim()
            if (selected == ExternalTtsProvider.GEMINI_TTS) return null
            if (clean.isEmpty()) return null
            return when (selected) {
                ExternalTtsProvider.GEMINI_TTS -> null
                ExternalTtsProvider.ELEVENLABS -> ExternalTtsProvider.ELEVENLABS
                ExternalTtsProvider.GOOGLE_CLOUD -> ExternalTtsProvider.GOOGLE_CLOUD
                ExternalTtsProvider.AUTO -> {
                    if (clean.startsWith("AIza")) {
                        ExternalTtsProvider.GOOGLE_CLOUD
                    } else {
                        ExternalTtsProvider.ELEVENLABS
                    }
                }
            }
        }

        fun preprocessArabicForNaturalSpeech(raw: String): String {
            if (raw.isBlank()) return ""
            var text = raw
                .replace("XAU/USD", "الذهب")
                .replace("XAG/USD", "الفضة")
                .replace("EUR/USD", "اليورو دولار")
                .replace("GBP/USD", "الباوند دولار")
                .replace("USD/JPY", "الدولار ين")
                .replace("BTC/USD", "البيتكوين")
                .replace("ETH/USD", "الإيثيريوم")
                .replace("US30", "الداو جونز")
                .replace("NAS100", "الناسداك")
                .replace("BUY", "شراء")
                .replace("SELL", "بيع")
                .replace("•", "، ")
                .replace("—", "، ")
                .replace("|", "، ")
                .replace(":", "، ")

            // Strip emojis & non-verbal symbol glyphs so TTS sounds clean and human
            val sb = StringBuilder(text.length)
            var i = 0
            while (i < text.length) {
                val cp = text.codePointAt(i)
                val charCount = Character.charCount(cp)
                val type = Character.getType(cp)
                val isEmojiOrSymbol = type == Character.OTHER_SYMBOL.toInt() ||
                    type == Character.SURROGATE.toInt() ||
                    cp in 0x1F000..0x1FAFF ||
                    cp in 0x2600..0x27BF ||
                    cp == 0xFE0F ||
                    cp == 0x200D
                if (!isEmojiOrSymbol) {
                    sb.appendCodePoint(cp)
                }
                i += charCount
            }

            return sb.toString()
                .replace(Regex("\\s+"), " ")
                .replace(Regex("(،\\s*){2,}"), "، ")
                .trim()
        }
    }
}
