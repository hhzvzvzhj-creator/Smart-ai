package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "General",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val languageCode: String = "en",
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val languageCode: String = "en",
    val attachmentLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudFavoriteNews(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val source: String = "",
    val url: String = "",
    val category: String = "",
    val pubDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

class CloudSyncRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync data to Firebase Firestore.")
    }

    fun currentUserIdOrNull(): String? = auth.currentUser?.uid

    suspend fun loadAllMemories(): Result<List<CloudMemory>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            path = "users/$uid/memories"
            val snap = db.collection("users").document(uid).collection("memories").get().await()
            val list = snap.toObjects(CloudMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun loadAllConversationsWithMessages(): Result<List<Pair<CloudConversation, List<CloudChatMessage>>>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            path = "users/$uid/conversations"
            val convSnap = db.collection("users").document(uid).collection("conversations").get().await()
            val conversations = convSnap.toObjects(CloudConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val result = conversations.map { conv ->
                val msgSnap = db.collection("users").document(uid)
                    .collection("conversations").document(conv.id)
                    .collection("messages").get().await()
                val msgs = msgSnap.toObjects(CloudChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.id.removePrefix("msg_").toIntOrNull() ?: Int.MAX_VALUE }, { it.createdAt?.toDate()?.time ?: 0L }))
                conv to msgs
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeMemories(): Flow<List<CloudMemory>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            db.collection("users").document(uid).collection("memories")
                .snapshots()
                .map { snap -> snap.toObjects(CloudMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertMemory(
        memoryId: String?,
        title: String,
        content: String,
        category: String,
        enabled: Boolean,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(120)
            val safeContent = content.trim().take(2000)
            val safeCategory = category.trim().ifBlank { "General" }.take(40)
            require(safeTitle.isNotEmpty() && safeContent.isNotEmpty()) { "Title and content are required." }

            val col = db.collection("users").document(uid).collection("memories")
            if (memoryId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "enabled" to enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(memoryId)
                path = docRef.path
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "title" to safeTitle,
                            "content" to safeContent,
                            "category" to safeCategory,
                            "enabled" to enabled,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "title" to safeTitle,
                            "content" to safeContent,
                            "category" to safeCategory,
                            "enabled" to enabled,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                Result.success(memoryId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("memories").document(memoryId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncConversationWithMessages(
        convKey: String,
        title: String,
        languageCode: String,
        pinned: Boolean,
        favorite: Boolean,
        messages: List<Triple<String, String, String?>>, // (role, content, attachmentLabel)
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$convKey"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("conversations").document(convKey)
            path = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title.trim().ifBlank { "Conversation" }.take(120),
                        "languageCode" to languageCode.take(16).ifBlank { "en" },
                        "pinned" to pinned,
                        "favorite" to favorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to title.trim().ifBlank { "Conversation" }.take(120),
                        "languageCode" to languageCode.take(16).ifBlank { "en" },
                        "pinned" to pinned,
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            val msgCol = docRef.collection("messages")
            messages.forEachIndexed { idx, (role, content, attach) ->
                val msgId = "msg_$idx"
                val safeRole = if (role == "assistant") "assistant" else "user"
                val payload = mapOf(
                    "userId" to uid,
                    "role" to safeRole,
                    "content" to content.take(20000).ifBlank { "..." },
                    "languageCode" to languageCode.take(16).ifBlank { "en" },
                    "attachmentLabel" to attach?.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                val mRef = msgCol.document(msgId)
                if (!mRef.get().await().exists()) {
                    mRef.set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncFavoriteNews(
        articleId: String,
        title: String,
        description: String,
        source: String,
        url: String,
        category: String,
        pubDate: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorite_news/$articleId"
        return try {
            val uid = requireUserId()
            val safeId = articleId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "news_item" }
            val docRef = db.collection("users").document(uid).collection("favorite_news").document(safeId)
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.take(300).ifBlank { "Article" },
                    "description" to description.take(1000),
                    "source" to source.take(120).ifBlank { "News" },
                    "url" to url.take(1000).ifBlank { "https://news.google.com" },
                    "category" to category.take(60).ifBlank { "General" },
                    "pubDate" to pubDate.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
