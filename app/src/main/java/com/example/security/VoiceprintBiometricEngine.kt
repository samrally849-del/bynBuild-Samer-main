package com.example.security

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

data class VoiceMatchResult(
    val isMatch: Boolean,
    val score: Double,
    val reasonArabic: String
)

object VoiceprintBiometricEngine {

    const val SAMPLE_RATE = 16000
    const val RECORD_DURATION_MS = 2800L
    const val MIN_RMS_THRESHOLD = 0.008
    const val MATCH_SCORE_THRESHOLD = 0.78

    // 16 logarithmically spaced speech formant bands (130 Hz .. 3600 Hz)
    private val BAND_FREQUENCIES_HZ = doubleArrayOf(
        130.0, 170.0, 220.0, 285.0,
        365.0, 465.0, 595.0, 760.0,
        960.0, 1210.0, 1520.0, 1900.0,
        2350.0, 2850.0, 3250.0, 3600.0
    )

    @SuppressLint("MissingPermission")
    suspend fun recordVoiceSamples(
        durationMs: Long = RECORD_DURATION_MS,
        onLevelUpdate: (Float) -> Unit = {}
    ): Result<ShortArray> = withContext(Dispatchers.IO) {
        runCatching {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                throw IllegalStateException("الميكروفون غير متاح على هذا الجهاز.")
            }

            val totalSamples = ((SAMPLE_RATE * durationMs) / 1000L).toInt().coerceAtLeast(SAMPLE_RATE)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                (minBuf * 2).coerceAtLeast(8192)
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder.release() }
                throw IllegalStateException("تعذر تشغيل الميكروفون لتسجيل بصمة الصوت.")
            }

            val captured = ShortArray(totalSamples)
            val chunk = ShortArray(1024)
            var offset = 0
            try {
                recorder.startRecording()
                while (offset < totalSamples) {
                    val toRead = minOf(chunk.size, totalSamples - offset)
                    val read = recorder.read(chunk, 0, toRead)
                    if (read <= 0) break
                    System.arraycopy(chunk, 0, captured, offset, read)
                    offset += read

                    var sq = 0.0
                    for (i in 0 until read) {
                        val norm = chunk[i] / 32768.0
                        sq += norm * norm
                    }
                    val rms = sqrt(sq / read.coerceAtLeast(1)).toFloat()
                    onLevelUpdate((rms * 4.5f).coerceIn(0f, 1f))
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }

            if (offset < SAMPLE_RATE / 2) {
                throw IllegalStateException("التسجيل الصوتي قصير جداً، حاول التحدث بوضوح.")
            }
            captured.copyOf(offset)
        }
    }

    fun extractVoiceprint(
        samples: ShortArray,
        secretPhrase: String,
        sampleRate: Int = SAMPLE_RATE,
        nowMs: Long = System.currentTimeMillis()
    ): Result<VoiceprintTemplate> {
        if (samples.size < sampleRate / 4) {
            return Result.failure(IllegalArgumentException("العينة الصوتية قصيرة جداً"))
        }

        val floatSamples = DoubleArray(samples.size) { samples[it] / 32768.0 }
        val rms = sqrt(floatSamples.sumOf { it * it } / floatSamples.size)
        if (rms < MIN_RMS_THRESHOLD) {
            return Result.failure(IllegalStateException("الصوت منخفض جداً — تحدّث بوضوح قرب الميكروفون"))
        }

        // Trim leading/trailing silence using adaptive energy gate
        val threshold = (rms * 0.25).coerceAtLeast(0.005)
        var start = 0
        var end = floatSamples.lastIndex
        while (start < end && abs(floatSamples[start]) < threshold) start++
        while (end > start && abs(floatSamples[end]) < threshold) end--
        val active = if (end - start >= sampleRate / 5) {
            floatSamples.copyOfRange(start, end + 1)
        } else {
            floatSamples
        }

        // 16-band spectral signature (Goertzel across windowed frames)
        val bands = computeNormalizedSpectralProfile(active, sampleRate)
        val envelope = computeTemporalEnvelope(active, segments = 8)
        val pitchHz = estimateFundamentalPitchHz(active, sampleRate)
        val zcr = computeZeroCrossingRate(active)

        val normPhrase = normalizePhrase(secretPhrase)
        val phraseHash = sha256Hex(normPhrase)
        val hint = if (normPhrase.length >= 4) {
            "${normPhrase.take(2)}•••${normPhrase.takeLast(2)}"
        } else {
            "العبارة السرية المسجلة"
        }

        return Result.success(
            VoiceprintTemplate(
                spectralBands = bands,
                temporalEnvelope = envelope,
                pitchHz = pitchHz,
                zeroCrossingRate = zcr,
                secretPhraseHash = phraseHash,
                secretPhraseHint = hint,
                enrolledAtMs = nowMs
            )
        )
    }

    fun matchVoiceprints(
        enrolled: VoiceprintTemplate,
        candidate: VoiceprintTemplate,
        spokenPhraseConfirmation: String? = null
    ): VoiceMatchResult {
        if (!spokenPhraseConfirmation.isNullOrBlank() && enrolled.secretPhraseHash.isNotBlank()) {
            val candidateHash = sha256Hex(normalizePhrase(spokenPhraseConfirmation))
            if (candidateHash != enrolled.secretPhraseHash) {
                return VoiceMatchResult(
                    isMatch = false,
                    score = 0.2,
                    reasonArabic = "العبارة السرية غير مطابقة للعبارة المسجلة"
                )
            }
        }

        val spectralSim = cosineSimilarity(enrolled.spectralBands, candidate.spectralBands)
        val envelopeSim = cosineSimilarity(enrolled.temporalEnvelope, candidate.temporalEnvelope)

        val pitchRatioDiff = if (enrolled.pitchHz > 40.0 && candidate.pitchHz > 40.0) {
            abs(enrolled.pitchHz - candidate.pitchHz) / maxOf(enrolled.pitchHz, candidate.pitchHz)
        } else {
            0.25
        }
        val pitchScore = (1.0 - pitchRatioDiff * 1.4).coerceIn(0.0, 1.0)

        val zcrDiff = abs(enrolled.zeroCrossingRate - candidate.zeroCrossingRate)
        val zcrScore = (1.0 - zcrDiff * 4.0).coerceIn(0.0, 1.0)

        val combined = (spectralSim * 0.62) +
            (envelopeSim * 0.16) +
            (pitchScore * 0.14) +
            (zcrScore * 0.08)

        val matched = combined >= MATCH_SCORE_THRESHOLD
        val reason = if (matched) {
            "تطابقت البصمة الصوتية بنسبة ${(combined * 100).toInt()}%"
        } else {
            "لم تتطابق البصمة الصوتية (${(combined * 100).toInt()}%) — انتقل لكلمة المرور"
        }

        return VoiceMatchResult(
            isMatch = matched,
            score = combined,
            reasonArabic = reason
        )
    }

    private fun computeNormalizedSpectralProfile(samples: DoubleArray, sampleRate: Int): List<Double> {
        val frameSize = 512.coerceAtMost(samples.size)
        val hop = (frameSize / 2).coerceAtLeast(128)
        val accum = DoubleArray(BAND_FREQUENCIES_HZ.size)
        var frameCount = 0

        var pos = 0
        while (pos + frameSize <= samples.size) {
            val frame = DoubleArray(frameSize) { idx ->
                val hann = 0.5 * (1.0 - cos((2.0 * PI * idx) / (frameSize - 1)))
                samples[pos + idx] * hann
            }
            for (b in BAND_FREQUENCIES_HZ.indices) {
                val power = goertzelMagnitude(frame, BAND_FREQUENCIES_HZ[b], sampleRate)
                accum[b] += ln(1.0 + power)
            }
            frameCount++
            pos += hop
        }

        if (frameCount == 0) {
            for (b in BAND_FREQUENCIES_HZ.indices) {
                accum[b] = ln(1.0 + goertzelMagnitude(samples, BAND_FREQUENCIES_HZ[b], sampleRate))
            }
        } else {
            for (b in accum.indices) accum[b] /= frameCount.toDouble()
        }

        val norm = sqrt(accum.sumOf { it * it })
        return if (norm > 1e-9) accum.map { it / norm } else accum.toList()
    }

    private fun goertzelMagnitude(frame: DoubleArray, targetHz: Double, sampleRate: Int): Double {
        val n = frame.size
        val k = (0.5 + (n * targetHz) / sampleRate).toInt().coerceAtLeast(1)
        val omega = (2.0 * PI * k) / n
        val coeff = 2.0 * cos(omega)
        var q0 = 0.0
        var q1 = 0.0
        var q2 = 0.0
        for (sample in frame) {
            q0 = coeff * q1 - q2 + sample
            q2 = q1
            q1 = q0
        }
        val real = q1 - q2 * cos(omega)
        val imag = q2 * sin(omega)
        return sqrt(real * real + imag * imag)
    }

    private fun computeTemporalEnvelope(samples: DoubleArray, segments: Int): List<Double> {
        val segLen = (samples.size / segments).coerceAtLeast(1)
        val env = List(segments) { segIdx ->
            val start = segIdx * segLen
            val end = if (segIdx == segments - 1) samples.size else minOf(samples.size, start + segLen)
            var sq = 0.0
            for (i in start until end) sq += samples[i] * samples[i]
            sqrt(sq / (end - start).coerceAtLeast(1))
        }
        val norm = sqrt(env.sumOf { it * it })
        return if (norm > 1e-9) env.map { it / norm } else env
    }

    private fun estimateFundamentalPitchHz(samples: DoubleArray, sampleRate: Int): Double {
        val analyzeLen = minOf(samples.size, sampleRate / 2)
        val minLag = (sampleRate / 340).coerceAtLeast(16)
        val maxLag = (sampleRate / 75).coerceAtMost(analyzeLen / 2)
        if (maxLag <= minLag) return 140.0

        var bestLag = minLag
        var bestCorr = -1.0
        for (lag in minLag..maxLag) {
            var num = 0.0
            var d1 = 0.0
            var d2 = 0.0
            var i = 0
            while (i + lag < analyzeLen) {
                val a = samples[i]
                val b = samples[i + lag]
                num += a * b
                d1 += a * a
                d2 += b * b
                i += 2
            }
            val denom = sqrt(d1 * d2)
            val corr = if (denom > 1e-9) num / denom else 0.0
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return if (bestCorr > 0.25) sampleRate.toDouble() / bestLag.toDouble() else 140.0
    }

    private fun computeZeroCrossingRate(samples: DoubleArray): Double {
        if (samples.size < 2) return 0.0
        var crossings = 0
        for (i in 1 until samples.size) {
            if ((samples[i - 1] >= 0.0 && samples[i] < 0.0) ||
                (samples[i - 1] < 0.0 && samples[i] >= 0.0)
            ) {
                crossings++
            }
        }
        return crossings.toDouble() / (samples.size - 1).toDouble()
    }

    private fun cosineSimilarity(a: List<Double>, b: List<Double>): Double {
        val n = minOf(a.size, b.size)
        if (n == 0) return 0.0
        var dot = 0.0
        var n1 = 0.0
        var n2 = 0.0
        for (i in 0 until n) {
            dot += a[i] * b[i]
            n1 += a[i] * a[i]
            n2 += b[i] * b[i]
        }
        val denom = sqrt(n1) * sqrt(n2)
        return if (denom > 1e-9) (dot / denom).coerceIn(0.0, 1.0) else 0.0
    }

    fun normalizePhrase(phrase: String): String =
        phrase.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
