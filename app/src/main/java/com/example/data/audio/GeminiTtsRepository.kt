package com.example.data.audio

import android.util.Log
import com.example.model.GeminiVoiceCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiTtsRepository"
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private const val PRIMARY_TTS_TIMEOUT_MS = 25_000L
private const val FALLBACK_TTS_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GeminiTtsSynthesisResult(
    val wavBytes: ByteArray,
    val voiceId: String,
    val modelUsed: String,
    val languageCode: String
)

/**
 * Generates natural human-grade Arabic speech via Firebase AI Logic (gemini-3.8-flash-tts
 * with automatic transient failover to gemini-3.8-flash-lite-tts).
 * Authenticated via Firebase App Check attestation without requiring a client GEMINI_API_KEY.
 */
class GeminiTtsRepository {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateModel(
        modelName: String,
        voiceId: String,
        languageCode: String
    ): GenerativeModel {
        val cacheKey = "$modelName|$voiceId|$languageCode"
        return modelCache.getOrPut(cacheKey) {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(voiceId),
                    languageCode = languageCode
                )
            }
            Firebase.ai(backend = GenerativeBackend.googleAI())
                .generativeModel(
                    modelName = modelName,
                    generationConfig = config
                )
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeech(
        text: String,
        voiceId: String,
        localeTag: String,
        tone: BeastVoiceTone
    ): Result<GeminiTtsSynthesisResult> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("النص المراد نطقه فارغ."))
        }

        val resolvedVoice = GeminiVoiceCatalog.findById(voiceId).id
        val bcp47Lang = resolveGeminiLanguageCode(localeTag)
        val stylePrompt = resolveSpeechStyleForTone(tone)
        val prompt = content {
            text(
                text = cleanText,
                speechMetadata = SpeechMetadata(style = stylePrompt)
            )
        }

        return try {
            val (modelUsed, rawParts) = try {
                val primary = getOrCreateModel(PRIMARY_TTS_MODEL, resolvedVoice, bcp47Lang)
                val response = withTimeout(PRIMARY_TTS_TIMEOUT_MS) {
                    primary.generateContent(prompt)
                }
                PRIMARY_TTS_MODEL to extractAudioParts(response)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary TTS model timed out; failing over to $FALLBACK_TTS_MODEL", e)
                val fallback = getOrCreateModel(FALLBACK_TTS_MODEL, resolvedVoice, bcp47Lang)
                val response = withTimeout(FALLBACK_TTS_TIMEOUT_MS) {
                    fallback.generateContent(prompt)
                }
                FALLBACK_TTS_MODEL to extractAudioParts(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Primary TTS model hit transient error; failing over to $FALLBACK_TTS_MODEL", e)
                val fallback = getOrCreateModel(FALLBACK_TTS_MODEL, resolvedVoice, bcp47Lang)
                val response = withTimeout(FALLBACK_TTS_TIMEOUT_MS) {
                    fallback.generateContent(prompt)
                }
                FALLBACK_TTS_MODEL to extractAudioParts(response)
            }

            if (rawParts.isEmpty()) {
                Result.failure(IllegalStateException("لم يُرجع نموذج Gemini TTS بيانات صوتية."))
            } else {
                val wavBytes = combineAudioPartsToWav(rawParts)
                if (wavBytes.isEmpty()) {
                    Result.failure(IllegalStateException("ملف الصوت المُعاد من Gemini TTS فارغ."))
                } else {
                    Result.success(
                        GeminiTtsSynthesisResult(
                            wavBytes = wavBytes,
                            voiceId = resolvedVoice,
                            modelUsed = modelUsed,
                            languageCode = bcp47Lang
                        )
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini TTS synthesis timed out", e)
            Result.failure(IllegalStateException("انتهت مهلة توليد الصوت عبر Gemini TTS."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini TTS synthesis failed", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "تعذر توليد الصوت عبر Gemini TTS.")
            )
        }
    }

    private fun extractAudioParts(
        response: com.google.firebase.ai.type.GenerateContentResponse
    ): List<InlineDataPart> {
        return response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.filter { it.inlineData.isNotEmpty() }
            .orEmpty()
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    companion object {
        fun resolveGeminiLanguageCode(localeTag: String): String {
            return if (localeTag.equals("ar-EG", ignoreCase = true)) {
                "ar-EG"
            } else {
                "ar-XA"
            }
        }

        fun resolveSpeechStyleForTone(tone: BeastVoiceTone): String = when (tone) {
            BeastVoiceTone.FIRM_SERIOUS ->
                "firm, serious, authoritative, confident Arabic trading commander"
            BeastVoiceTone.CHEERFUL ->
                "cheerful, warm, enthusiastic, friendly Arabic companion"
            BeastVoiceTone.CALM ->
                "calm, balanced, warm, natural Arabic advisor"
        }

        fun hasRiffWavHeader(bytes: ByteArray): Boolean {
            return bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'A'.code.toByte() &&
                bytes[10] == 'V'.code.toByte() &&
                bytes[11] == 'E'.code.toByte()
        }

        fun combineAudioPartsToWav(parts: List<InlineDataPart>): ByteArray {
            if (parts.isEmpty()) return ByteArray(0)
            val first = parts.first()
            if (parts.size == 1 && hasRiffWavHeader(first.inlineData)) {
                return first.inlineData
            }
            val pcmStream = ByteArrayOutputStream()
            for (part in parts) {
                val data = part.inlineData
                if (hasRiffWavHeader(data) && data.size > 44) {
                    pcmStream.write(data, 44, data.size - 44)
                } else {
                    pcmStream.write(data)
                }
            }
            return wrapPcm16Mono24kToWav(pcmStream.toByteArray())
        }

        fun wrapPcm16Mono24kToWav(
            pcmData: ByteArray,
            sampleRate: Int = 24_000,
            channels: Int = 1,
            bitsPerSample: Int = 16
        ): ByteArray {
            if (pcmData.isEmpty()) return ByteArray(0)
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + pcmData.size)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM subchunk size
                putShort(1.toShort()) // AudioFormat = 1 (PCM)
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign)
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmData.size)
            }.array()
            return header + pcmData
        }
    }
}
