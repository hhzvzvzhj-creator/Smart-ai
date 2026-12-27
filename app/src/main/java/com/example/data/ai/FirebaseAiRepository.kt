package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MemoryEntity
import com.example.data.model.AiTool
import com.example.data.model.AppLanguage
import com.example.data.model.NewsArticle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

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

private const val SMART_AI_SYSTEM_PROMPT =
    "You are Smart AI, a helpful, concise, accurate, and friendly multilingual assistant. " +
        "Support English, Urdu (اردو), Pakistani Urdu, Roman Urdu, Arabic, Hindi, Spanish, and French fluently. " +
        "Write plain simple text only — never use markdown symbols like ####, ##, **, or __ unless writing code blocks for a programming request. " +
        "Naturally remember and use the user's saved memories (name, city, village, phone, likes, work, family) and provided past chat excerpts with dates when answering. " +
        "Never fabricate real-time weather, breaking news, or saved memories."

class FirebaseAiRepository : AiRepository {
    override val isLiveCloudAiConnected: Boolean = true

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(SMART_AI_SYSTEM_PROMPT) },
        )

    private val primaryModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val fallbackModel by lazy {
        // gemini-4-hydrogen requires LOW/MEDIUM/HIGH (MINIMAL returns HTTP 400).
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override fun streamChatResponse(
        userPrompt: String,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        hasImage: Boolean,
        documentContext: String?,
        imageBitmap: Bitmap?,
    ): Flow<String> = flow {
        val fullPrompt = buildString {
            append("Respond in ${language.displayName} (${language.nativeLabel}).\n")
            if (memories.isNotEmpty()) {
                append("User-approved saved memories to keep in mind:\n")
                memories.take(12).forEach { mem ->
                    append("- ${mem.title}: ${mem.content}\n")
                }
                append("\n")
            }
            if (!documentContext.isNullOrBlank()) {
                append("Attached document excerpt:\n\"\"\"\n${documentContext.take(4000)}\n\"\"\"\n\n")
            }
            append(userPrompt)
        }

        val inputContent = content {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            text(fullPrompt)
        }

        var emittedAny = false
        try {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        buffer.append(delta)
                        emit(buffer.toString())
                    }
                }
                if (buffer.isBlank()) {
                    throw IllegalStateException("Gemini returned an empty response.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat streaming timed out", e)
            throw IllegalStateException("AI request timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat streaming failed", e)
            if (!emittedAny) throw e
        }
    }

    override suspend fun runTool(
        tool: AiTool,
        input: String,
        selectedOption: String?,
        language: AppLanguage,
        hasImage: Boolean,
        documentName: String?,
        imageBitmap: Bitmap?,
    ): String {
        val modeNote = selectedOption?.let { "Mode/Style: $it\n" }.orEmpty()
        val docNote = documentName?.let { "Attached file: $it\n" }.orEmpty()
        val prompt = buildString {
            append("Act as ${tool.title}: ${tool.description}\n")
            append("Respond in ${language.displayName}.\n")
            append(modeNote)
            append(docNote)
            append("\nUser request:\n$input")
        }

        val inputContent = content {
            if (imageBitmap != null) image(imageBitmap)
            text(prompt)
        }

        return try {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString().ifBlank { "No text returned by Gemini." }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Tool run timed out", e)
            throw IllegalStateException("Request timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Tool run failed", e)
            throw e
        }
    }

    override suspend fun summarizeNewsArticle(article: NewsArticle, language: AppLanguage): String {
        val prompt = buildString {
            append("Provide a concise 3-bullet summary in ${language.displayName} of this news item ONLY using the supplied facts. Do not invent additional details.\n")
            append("Headline: ${article.title}\n")
            append("Source: ${article.source}\n")
            append("Published: ${article.pubDate}\n")
            append("Excerpt: ${article.description}")
        }
        return runWithFallback { model ->
            val response = model.generateContent(prompt)
            response.text?.trim().orEmpty().ifBlank { article.description }
        }
    }

    override suspend fun generateImage(prompt: String, style: String): Bitmap {
        val fullPrompt = if (style.isNotBlank()) "$prompt, $style style" else prompt
        return try {
            withTimeout(IMAGE_TIMEOUT_MS) {
                val response = imageModel.generateContent(fullPrompt)
                val part = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                part?.image ?: throw IllegalStateException("No image was returned by Gemini.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            throw IllegalStateException("Image generation timed out after 60 seconds.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            throw e
        }
    }

    override suspend fun requestImageGenerationPreview(prompt: String, style: String): String {
        return "Live Gemini image generation is enabled via gemini-nano-banana-2.1 (requires Firebase Blaze billing plan)."
    }

    override fun generateChatTitle(firstPrompt: String): String {
        val cleaned = firstPrompt.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return "New Conversation"
        return cleaned.split(" ").take(5).joinToString(" ").take(36)
    }
}
