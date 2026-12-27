package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.local.MemoryEntity
import com.example.data.model.AiTool
import com.example.data.model.AppLanguage
import com.example.data.model.NewsArticle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Placeholder implementation used while Firebase AI Logic is not enabled.
 * Clearly labels every output as a sample preview and never pretends to be
 * live Gemini output or calls any external Gemini endpoint with an embedded key.
 */
class PlaceholderAiRepository : AiRepository {
    override val isLiveCloudAiConnected: Boolean = false

    override fun streamChatResponse(
        userPrompt: String,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        hasImage: Boolean,
        documentContext: String?,
        imageBitmap: Bitmap?,
    ): Flow<String> = flow {
        val memoryLine = if (memories.isNotEmpty()) {
            "\n- Active local memories (${memories.size}): ${memories.take(3).joinToString(", ") { it.title }}"
        } else {
            "\n- Active local memories: none saved yet"
        }
        val attachmentLine = buildString {
            if (hasImage) append("\n- Image attachment detected (ready for multimodal Gemini once Firebase is enabled).")
            if (!documentContext.isNullOrBlank()) append("\n- Document loaded: ${documentContext.take(60)}")
        }

        val fullReply = buildString {
            append("**[Placeholder Preview — Firebase Required for Live Gemini AI]**\n\n")
            when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> {
                    append("آپ کا پیغام موصول ہوا: \"${userPrompt.take(160)}\"\n\n")
                    append("لائیو جیمینائی اے آئی (Gemini AI) جوابات حاصل کرنے کے لیے ایپ میں **Firebase AI Logic** فعال کرنا ضروری ہے۔ فی الحال یہ صرف ایک نمونہ (Placeholder) جواب ہے۔")
                }
                AppLanguage.ROMAN_URDU -> {
                    append("Aap ka paigham mil gaya: \"${userPrompt.take(160)}\"\n\n")
                    append("Live Gemini AI responses ke liye **Firebase AI Logic** enable karna zaroori hai. Abhi ye sirf clearly labeled placeholder preview response hai.")
                }
                AppLanguage.ARABIC -> {
                    append("تم استلام رسالتك: \"${userPrompt.take(160)}\"\n\n")
                    append("يتطلب تشغيل ردود Gemini AI المباشرة تفعيل **Firebase AI Logic**. هذه استجابة تجريبية توضيحية فقط.")
                }
                else -> {
                    append("I received your prompt in **${language.displayName}**:\n> \"${userPrompt.take(180)}\"\n\n")
                    append("Live Gemini answers, streaming reasoning, and image/PDF understanding require **Firebase AI Logic**, which is currently disabled because Firebase setup was declined.\n\n")
                    append("What works right now for free without Firebase:\n")
                    append("- **Local Chat History & AI Memory** saved offline in Room\n")
                    append("- **Live Weather** powered by Open-Meteo (Pakistan & global cities)\n")
                    append("- **Live News** via real RSS feeds across 9 categories\n")
                    append("- **Voice Input & Speech Output** via Android SpeechRecognizer & TTS\n")
                    append("- **Image Studio Local Filters** via Android Photo Picker & Bitmap processing")
                }
            }
            append("\n\n**Context Ready for When You Enable Firebase:**")
            append(memoryLine)
            append(attachmentLine)
            append("\n\n```kotlin\n// Re-enable Firebase to connect live Gemini AI\n// Provider: Firebase AI Logic (no API key required)\n```")
        }

        val words = fullReply.split(" ")
        val buffer = StringBuilder()
        for (i in words.indices) {
            if (i > 0) buffer.append(" ")
            buffer.append(words[i])
            if (i % 3 == 0 || i == words.lastIndex) {
                emit(buffer.toString())
                delay(28L)
            }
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
        delay(450L)
        val optionText = selectedOption?.let { " • Mode: **$it**" } ?: ""
        val attachmentNote = buildString {
            if (hasImage) append("\n- Image attached and ready for multimodal analysis.")
            if (!documentName.isNullOrBlank()) append("\n- Document attached: **$documentName**")
        }
        return buildString {
            append("**[Placeholder Preview — ${tool.title}]**\n")
            append("_Live Gemini generation requires Firebase AI Logic._\n\n")
            append("**Input Received** (${language.displayName}$optionText):\n")
            append("> ${input.trim().take(280)}\n")
            append(attachmentNote)
            append("\n\n**Structured Preview Output:**\n")
            append("1. **Task Detected**: ${tool.description}\n")
            append("2. **Character Count**: ${input.length} chars • **Words**: ${input.trim().split(Regex("\\s+")).count { it.isNotBlank() }}\n")
            append("3. **Next Step**: Enable Firebase setup in AI Studio to route this prompt to live Gemini AI without needing any API key.\n\n")
            append("_This response is a clearly labeled placeholder so you can test the full workflow end-to-end._")
        }
    }

    override suspend fun summarizeNewsArticle(article: NewsArticle, language: AppLanguage): String {
        delay(300L)
        return buildString {
            append("**[Placeholder AI Summary — Firebase Required]**\n\n")
            append("Live Gemini news summarization is unavailable until Firebase AI Logic is enabled. ")
            append("Here is the verified RSS excerpt from **${article.source}**:\n\n")
            append("> ${article.description}")
        }
    }

    override suspend fun requestImageGenerationPreview(prompt: String, style: String): String {
        delay(350L)
        return "Placeholder notice: Cloud text-to-image generation for \"$prompt\" ($style) requires Firebase AI Logic (which was declined during setup). " +
            "You can still use the live on-device Photo Filters, Enhancement Sliders, Save, and Share tools above for free!"
    }

    override fun generateChatTitle(firstPrompt: String): String {
        val cleaned = firstPrompt.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return "New Conversation"
        return cleaned.split(" ").take(5).joinToString(" ").take(36)
    }
}
