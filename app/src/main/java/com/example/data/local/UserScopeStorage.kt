package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Per-user local JSON backup store so:
 * - Signed-out (guest) users keep memories & chats permanently on the phone.
 * - Signed-in users never see another account's local memories or chats.
 * - Switching away from an account preserves its offline snapshot separately.
 */
object UserScopeStorage {

    fun scopeKey(uid: String?): String =
        if (uid.isNullOrBlank()) "guest"
        else uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)

    private fun scopeFile(context: Context, scopeKey: String): File =
        File(context.applicationContext.filesDir, "smartai_scope_$scopeKey.json")

    suspend fun saveScopeSnapshot(
        context: Context,
        scopeKey: String,
        memories: List<MemoryEntity>,
        conversations: List<ConversationEntity>,
        messages: List<MessageEntity>,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
            val memArr = JSONArray()
            memories.forEach { m ->
                memArr.put(
                    JSONObject()
                        .put("title", m.title)
                        .put("content", m.content)
                        .put("category", m.category)
                        .put("enabled", m.isEnabled)
                        .put("createdAt", m.createdAt)
                        .put("updatedAt", m.updatedAt)
                )
            }
            root.put("memories", memArr)

            val msgsByConv = messages.groupBy { it.conversationId }
            val convArr = JSONArray()
            conversations.forEach { c ->
                val cMsgs = JSONArray()
                msgsByConv[c.id].orEmpty().forEach { msg ->
                    cMsgs.put(
                        JSONObject()
                            .put("role", msg.role)
                            .put("content", msg.content)
                            .put("timestamp", msg.timestamp)
                            .put("languageCode", msg.languageCode)
                            .put("attachmentLabel", msg.attachmentLabel ?: JSONObject.NULL)
                    )
                }
                convArr.put(
                    JSONObject()
                        .put("title", c.title)
                        .put("languageCode", c.languageCode)
                        .put("isPinned", c.isPinned)
                        .put("isFavorite", c.isFavorite)
                        .put("createdAt", c.createdAt)
                        .put("updatedAt", c.updatedAt)
                        .put("messages", cMsgs)
                )
            }
            root.put("conversations", convArr)
            scopeFile(context, scopeKey).writeText(root.toString())
        }
    }

    suspend fun restoreScopeSnapshotIntoDao(
        context: Context,
        scopeKey: String,
        dao: SmartAiDao,
    ) = withContext(Dispatchers.IO) {
        val file = scopeFile(context, scopeKey)
        if (!file.exists()) return@withContext
        runCatching {
            val root = JSONObject(file.readText())
            val memArr = root.optJSONArray("memories") ?: JSONArray()
            for (i in 0 until memArr.length()) {
                val obj = memArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val content = obj.optString("content").trim()
                if (title.isEmpty() || content.isEmpty()) continue
                dao.insertMemory(
                    MemoryEntity(
                        title = title,
                        content = content,
                        category = obj.optString("category", "General"),
                        isEnabled = obj.optBoolean("enabled", true),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
            val convArr = root.optJSONArray("conversations") ?: JSONArray()
            for (i in 0 until convArr.length()) {
                val obj = convArr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "Conversation")
                val convId = dao.insertConversation(
                    ConversationEntity(
                        title = title,
                        languageCode = obj.optString("languageCode", "en"),
                        isPinned = obj.optBoolean("isPinned", false),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
                val msgArr = obj.optJSONArray("messages") ?: JSONArray()
                for (j in 0 until msgArr.length()) {
                    val m = msgArr.optJSONObject(j) ?: continue
                    val attachRaw = if (m.isNull("attachmentLabel")) null else m.optString("attachmentLabel")
                    dao.insertMessage(
                        MessageEntity(
                            conversationId = convId,
                            role = m.optString("role", "user"),
                            content = m.optString("content", ""),
                            timestamp = m.optLong("timestamp", System.currentTimeMillis()),
                            languageCode = m.optString("languageCode", "en"),
                            attachmentLabel = attachRaw,
                        )
                    )
                }
            }
        }
    }
}
