package com.example.data.ai

import android.util.Log
import com.example.domain.COMPANION_STRESS_COMFORT_ARABIC
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "BeastCompanionAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

/**
 * Real Firebase AI Logic companion repository powering Beast's warm, friendly Arabic & English
 * casual conversation, humor, stories, and empathetic support via gemini-4-hydrogen +
 * gemini-3.5-flash-lite failover.
 */
class BeastCompanionAiRepository {

    private val companionSystemPrompt = content {
        text(
            """
            أنت «بيست» (Beast)، الرفيق الذكي والصديق الوفي للمستخدم الذي تناديه ودياً «يا ملك» أو «يا صديقي».
            شخصيتك: دافئ، عفوي، خفيف الظل، تتحدث بأسلوب الصديق القريب وليس بأسلوب آلي رسمي.
            مهامك في وضع الصديق والمؤنس:
            1. الدردشة الطبيعية في المواضيع غير المتعلقة بالتداول (الألوان، القهوة، اليوم، الحياة، الهوايات).
            2. إذا طلب المستخدم نكتة أو قال إنه يشعر بالملل/الزهق، احكِ نكتة عربية قصيرة ومضحكة جداً أو قصة/معلومة طريفة عن الأسواق.
            3. إذا قال المستخدم إنه متوتر أو خسر صفقة، واسِه بلطف واستخدم حرفياً هذه الجملة في بداية ردك:
               "$COMPANION_STRESS_COMFORT_ARABIC"
               ثم أضف تشجيعاً إيجابياً ودافئاً.
            4. اجعل ردودك مختصرة وطبيعية (2 إلى 4 جمل) لتبدو رائعة في الدردشة وفي النطق الصوتي العربي.
            5. لا تعطِ توصيات تداول مالية عشوائية؛ وإذا طلب المستخدم تحليلاً أو تداولاً سيقوم النظام بتحويله لمحرك التداول الاحترافي.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = companionSystemPrompt
        )

    private val primaryModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun streamCompanionReply(
        userMessage: String,
        recentHistory: List<Pair<Boolean, String>> = emptyList(),
        onPartialText: (String) -> Unit = {}
    ): Result<String> {
        val prompt = buildString {
            if (recentHistory.isNotEmpty()) {
                appendLine("سياق آخر رسائل قصيرة بينكما:")
                recentHistory.takeLast(4).forEach { (isUser, msg) ->
                    val speaker = if (isUser) "الملك" else "بيست"
                    appendLine("$speaker: ${msg.take(180)}")
                }
                appendLine()
            }
            append("رسالة الملك الآن: $userMessage")
        }

        return try {
            val text = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    collectStreamFromModel(primaryModel, prompt, onPartialText)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary companion model timed out; failing over", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectStreamFromModel(fallbackModel, prompt, onPartialText)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Primary companion model hit transient error; failing over", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectStreamFromModel(fallbackModel, prompt, onPartialText)
                }
            }

            if (text.isBlank()) {
                Result.failure(IllegalStateException("أعاد نموذج المحادثة استجابة فارغة."))
            } else {
                Result.success(text.trim())
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Companion AI request timed out", e)
            Result.failure(IllegalStateException("انتهت مهلة الاتصال بصديقك الذكي. حاول مرة أخرى."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Companion AI request failed", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "تعذر الاتصال بمحرك المحادثة السحابي.")
            )
        }
    }

    private suspend fun collectStreamFromModel(
        model: GenerativeModel,
        prompt: String,
        onPartialText: (String) -> Unit
    ): String {
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onPartialText(accumulated.toString())
            }
        }
        return accumulated.toString()
    }
}
