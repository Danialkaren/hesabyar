package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "MarketSearchRepo"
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
    "deadline exceeded",
)

data class SearchCitation(
    val title: String,
    val url: String
)

data class GroundedAnswer(
    val text: String,
    val citations: List<SearchCitation>,
    val modelUsed: String
)

/**
 * Provides live, Google Search grounded market prices, inflation/currency checks,
 * and practical Persian financial advice via Firebase AI Logic (gemini-4-hydrogen + googleSearch).
 */
class MarketSearchRepository {

    private val systemPrompt = content {
        text(
            """
            شما دستیار هوشمند استعلام بازار و برنامه‌ریزی مالی اپلیکیشن «حساب‌یار» برای صاحبان مغازه و خانواده‌های ایرانی هستید.
            قوانین پاسخ‌دهی:
            1. همیشه به زبان فارسی روان، دقیق، محترمانه و مختصر بنویسید.
            2. برای قیمت روز طلا، سکه، ارز، کالاهای اساسی، نرخ سود بانکی، تورم و اخبار اقتصادی، حتماً از ابزار جستجوی گوگل استفاده کنید و تاریخ/بازه تقریبی نرخ را ذکر کنید.
            3. اعداد و مبالغ را خوانا با ارقام فارسی و واحد مشخص (تومان یا ریال) نمایش دهید.
            4. اگر نرخی در بازار نوسان دارد یا منابع مختلف کمی تفاوت دارند، بازه دقیق را شفاف بیان کنید و هرگز عدد ساختگی ننویسید.
            5. از markdown سنگین یا جدول‌های پیچیده خودداری کنید؛ از تیتر کوتاه و بولت‌های تمیز استفاده کنید.
            6. در توصیه‌های پس‌انداز و مغازه‌داری، واقع‌بین، محتاط و کاربردی باشید.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    suspend fun askWithSearchStream(
        query: String,
        budgetContext: String?,
        onStreamingText: (String) -> Unit
    ): GroundedAnswer {
        val fullPrompt = buildString {
            append(query.trim())
            if (!budgetContext.isNullOrBlank()) {
                append("\n\nخلاصه اختیاری وضعیت مالی کاربر (برای تحلیل بهتر):\n")
                append(budgetContext)
            }
        }

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                executeStream(primaryModel, "gemini-4-hydrogen", fullPrompt, onStreamingText)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out; falling back to flash-lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStream(fallbackModel, "gemini-3.5-flash-lite", fullPrompt, onStreamingText)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary gemini-4-hydrogen hit transient failure; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStream(fallbackModel, "gemini-3.5-flash-lite", fullPrompt, onStreamingText)
            }
        }
    }

    private suspend fun executeStream(
        model: GenerativeModel,
        modelName: String,
        prompt: String,
        onStreamingText: (String) -> Unit
    ): GroundedAnswer {
        val textBuffer = StringBuilder()
        val citationMap = LinkedHashMap<String, SearchCitation>()

        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                textBuffer.append(delta)
                onStreamingText(textBuffer.toString())
            }
            val meta = chunk.candidates.firstOrNull()?.groundingMetadata
            val chunks = meta?.groundingChunks.orEmpty()
            for (gChunk in chunks) {
                val web = gChunk.web ?: continue
                val uri = web.uri?.trim().orEmpty()
                if (uri.startsWith("http://") || uri.startsWith("https://")) {
                    val title = web.title?.trim().takeIf { !it.isNullOrEmpty() } ?: uri
                    citationMap.putIfAbsent(uri, SearchCitation(title = title, url = uri))
                }
            }
        }

        val finalText = textBuffer.toString().trim()
        check(finalText.isNotEmpty()) { "پاسخی از سرویس جستجو دریافت نشد." }
        return GroundedAnswer(
            text = finalText,
            citations = citationMap.values.toList(),
            modelUsed = modelName
        )
    }
}
