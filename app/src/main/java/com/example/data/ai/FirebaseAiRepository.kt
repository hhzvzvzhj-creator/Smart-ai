    package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.MemoryEntity
import com.example.data.model.AiTool
import com.example.data.model.AppLanguage
import com.example.data.model.NewsArticle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class FirebaseAiRepository : AiRepository {

    override val isLiveCloudAiConnected: Boolean
        get() = BuildConfig.GEMINI_API_KEY.isNotBlank()

    override fun streamChatResponse(
        userPrompt: String,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        hasImage: Boolean,
        documentContext: String?,
        imageBitmap: Bitmap?
    ): Flow<String> = flow {
        val memoryText = memories.joinToString("\n") { "- ${it.title}: ${it.content}" }
        val prompt = buildString {
            append("Reply in ${language.displayName} language.\n")
            if (memoryText.isNotBlank()) append("User memories:\n$memoryText\n\n")
            if (!documentContext.isNullOrBlank()) append("Document:\n$documentContext\n\n")
            append(userPrompt)
        }
        emit(generateText(prompt, imageBitmap))
    }.flowOn(Dispatchers.IO)

    override suspend fun runTool(
        tool: AiTool,
        input: String,
        selectedOption: String?,
        language: AppLanguage,
        hasImage: Boolean,
        documentName: String?,
        imageBitmap: Bitmap?
    ): String = withContext(Dispatchers.IO) {
        val prompt = "Reply in ${language.displayName} language.\n" +
            (selectedOption?.let { "Option: $it\n" } ?: "") +
            (documentName?.let { "Document name: $it\n" } ?: "") +
            input
        generateText(prompt, imageBitmap)
    }

    override suspend fun summarizeNewsArticle(
        article: NewsArticle,
        language: AppLanguage
    ): String = withContext(Dispatchers.IO) {
        generateText(
            "Summarize this news in ${language.displayName} language in simple words.\n" +
                "Title: ${article.title}\nSource: ${article.source}\n${article.description}",
            null
        )
    }

    override suspend fun generateImage(prompt: String, style: String): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text", "$prompt, style: $style")))
                    }))
                    put("generationConfig", JSONObject().apply {
                        put("responseModalities", JSONArray().put("IMAGE"))
                    })
                }
                val json = post("gemini-3.5-flash-image", body)
                val parts = json.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val data = part.optJSONObject("inlineData")?.optString("data")
                    if (!data.isNullOrBlank()) {
                        val bytes = Base64.decode(data, Base64.DEFAULT)
                        return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }
                null
            } catch (e: Exception) {
                Log.e("Gemini", "Image failed", e)
                null
            }
        }

    override suspend fun requestImageGenerationPreview(prompt: String, style: String): String =
        withContext(Dispatchers.IO) {
            generateText("Describe briefly an image of: $prompt, style: $style", null)
        }

    override fun generateChatTitle(firstPrompt: String): String =
        firstPrompt.trim().split(Regex("\\s+")).take(5).joinToString(" ")
            .ifBlank { "New Chat" }

    private fun generateText(prompt: String, imageBitmap: Bitmap?): String {
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (imageBitmap != null) {
            val stream = java.io.ByteArrayOutputStream()
            imageBitmap.compress(Bitmap.CompressFormat.JPEG, 80, stream)
            val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            parts.put(JSONObject().put("inlineData", JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", base64)
            }))
        }
        val body = JSONObject().put("contents",
            JSONArray().put(JSONObject().put("parts", parts)))
        val json = post("gemini-3.5-flash-lite," body)
        val outParts = json.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val buffer = StringBuilder()
        for (i in 0 until outParts.length()) {
            buffer.append(outParts.optJSONObject(i)?.optString("text").orEmpty())
        }
        return buffer.toString().ifBlank { "No text returned by Gemini." }
    }

    private fun post(model: String, body: JSONObject): JSONObject {
        val url = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/" +
                "$model:generateContent?key=${BuildConfig.GEMINI_API_KEY}"
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.connectTimeout = 30000
        conn.readTimeout = 60000
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
        if (code !in 200..299) throw Exception("Gemini error $code: $text")
        return JSONObject(text)
    }
}
