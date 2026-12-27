package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SmartAiDao {
    // Conversations
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversation(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE title LIKE '%' || :query || '%' ORDER BY updatedAt DESC")
    suspend fun searchConversationsByTitle(query: String): List<ConversationEntity>

    @Insert
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Query("DELETE FROM conversations")
    suspend fun clearConversations()

    // Messages
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessages(conversationId: Long): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE content LIKE '%' || :query || '%' ORDER BY timestamp DESC LIMIT 30")
    suspend fun searchMessages(query: String): List<MessageEntity>

    @Insert
    suspend fun insertMessage(message: MessageEntity): Long

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId AND id > :afterMessageId")
    suspend fun deleteMessagesAfter(conversationId: Long, afterMessageId: Long)

    // Memories
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE isEnabled = 1 ORDER BY updatedAt DESC")
    suspend fun getEnabledMemories(): List<MemoryEntity>

    @Insert
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Update
    suspend fun updateMemory(memory: MemoryEntity)

    @Delete
    suspend fun deleteMemory(memory: MemoryEntity)

    @Query("DELETE FROM memories")
    suspend fun clearMemories()

    // Favorite News
    @Query("SELECT * FROM favorite_news ORDER BY savedAt DESC")
    fun observeFavoriteNews(): Flow<List<FavoriteNewsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFavoriteNews(article: FavoriteNewsEntity)

    @Query("DELETE FROM favorite_news WHERE id = :id")
    suspend fun removeFavoriteNews(id: String)

    @Query("DELETE FROM favorite_news")
    suspend fun clearFavoriteNews()

    // Image Studio History
    @Query("SELECT * FROM image_history ORDER BY createdAt DESC LIMIT 50")
    fun observeImageHistory(): Flow<List<ImageHistoryEntity>>

    @Insert
    suspend fun insertImageHistory(item: ImageHistoryEntity): Long

    @Query("DELETE FROM image_history WHERE id = :id")
    suspend fun deleteImageHistory(id: Long)

    @Query("DELETE FROM image_history")
    suspend fun clearImageHistory()

    // Full export helpers
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    suspend fun getAllConversations(): List<ConversationEntity>

    @Query("SELECT * FROM messages ORDER BY conversationId ASC, timestamp ASC")
    suspend fun getAllMessages(): List<MessageEntity>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    suspend fun getAllMemories(): List<MemoryEntity>
}
