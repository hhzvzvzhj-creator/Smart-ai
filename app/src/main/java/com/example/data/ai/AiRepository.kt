package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.local.MemoryEntity
import com.example.data.model.AiTool
import com.example.data.model.AppLanguage
import com.example.data.model.NewsArticle
import kotlinx.coroutines.flow.Flow

interface AiRepository {
    val isLiveCloudAiConnected: Boolean

    fun streamChatResponse(
        userPrompt: String,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        hasImage: Boolean = false,
        documentContext: String? = null,
        imageBitmap: Bitmap? = null,
    ): Flow<String>

    suspend fun runTool(
        tool: AiTool,
        input: String,
        selectedOption: String?,
        language: AppLanguage,
        hasImage: Boolean = false,
        documentName: String? = null,
        imageBitmap: Bitmap? = null,
    ): String

    suspend fun summarizeNewsArticle(article: NewsArticle, language: AppLanguage): String

    suspend fun generateImage(prompt: String, style: String): Bitmap? = null

    suspend fun requestImageGenerationPreview(prompt: String, style: String): String

    fun generateChatTitle(firstPrompt: String): String
}
