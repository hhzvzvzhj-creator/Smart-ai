package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MemoryExtractor
import com.example.data.local.MessageEntity
import com.example.data.local.SmartAiDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.UserScopeStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryAndResumeTest {

    private lateinit var context: Context
    private lateinit var db: SmartAiDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SmartAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testExtractFacts_NameCityPhoneWorkLikesFamily() {
        val enFacts = MemoryExtractor.extractFacts("My name is Ali and I live in Haripur. I use a Samsung A54. I work as software engineer. I like cricket. My brother's name is Bilal.")
        val byTitleEn = enFacts.associateBy { it.title }
        assertEquals("Ali", byTitleEn["Name"]?.content)
        assertEquals("Haripur", byTitleEn["City / Village"]?.content)
        assertTrue(byTitleEn["Phone"]?.content?.contains("Samsung A54", ignoreCase = true) == true)
        assertTrue(byTitleEn["Work / Study"]?.content?.contains("software engineer", ignoreCase = true) == true)
        assertEquals("cricket", byTitleEn["Likes"]?.content)
        assertTrue(byTitleEn["Family"]?.content?.contains("Bilal", ignoreCase = true) == true)

        val romanFacts = MemoryExtractor.extractFacts("Mera naam Usman hai aur main Kahal Bala mein rehta hoon.")
        val byTitleRo = romanFacts.associateBy { it.title }
        assertEquals("Usman", byTitleRo["Name"]?.content)
        assertEquals("Kahal Bala", byTitleRo["City / Village"]?.content)

        // Must ignore questions so "what is my name?" is never saved as a memory
        assertTrue(MemoryExtractor.extractFacts("What is my name?").isEmpty())
        assertTrue(MemoryExtractor.extractFacts("mera naam kya hai").isEmpty())
    }

    @Test
    fun testRecallQueryAnd10DaysAgoHistorySearch() {
        assertTrue(MemoryExtractor.isMemoryOrHistoryRecallQuery("What is my name?"))
        assertTrue(MemoryExtractor.isMemoryOrHistoryRecallQuery("Which phone do I use?"))
        assertTrue(MemoryExtractor.isMemoryOrHistoryRecallQuery("What did I tell you 10 days ago?"))
        assertTrue(MemoryExtractor.isMemoryOrHistoryRecallQuery("mera naam kya hai"))
        assertTrue(MemoryExtractor.isMemoryOrHistoryRecallQuery("10 din pehle maine kya bataya tha"))
        assertFalse(MemoryExtractor.isMemoryOrHistoryRecallQuery("Write a poem about rain"))

        val now = System.currentTimeMillis()
        val tenDaysAgo = now - TimeUnit.DAYS.toMillis(10)
        val today = now - TimeUnit.MINUTES.toMillis(5)
        val convs = listOf(
            ConversationEntity(id = 1L, title = "Intro chat", createdAt = tenDaysAgo, updatedAt = tenDaysAgo),
            ConversationEntity(id = 2L, title = "Today chat", createdAt = today, updatedAt = today),
        )
        val msgs = listOf(
            MessageEntity(id = 10L, conversationId = 1L, role = "user", content = "My name is Ali and my city is Haripur. I bought a Redmi Note 12.", timestamp = tenDaysAgo),
            MessageEntity(id = 11L, conversationId = 2L, role = "user", content = "Tell me a short joke.", timestamp = today),
        )

        val contextBlock = MemoryExtractor.buildPastChatRecallContext(
            query = "What did I tell you 10 days ago?",
            conversations = convs,
            messages = msgs,
            nowMillis = now,
        )
        assertTrue("Expected 10-day-old message in recall context: $contextBlock", contextBlock.contains("Ali"))
        assertTrue("Expected Haripur in recall context: $contextBlock", contextBlock.contains("Haripur"))
        assertTrue("Expected 10 days ago timestamp label: $contextBlock", contextBlock.contains("10 days ago"))
        println("=== TEST 10 DAYS AGO RECALL ===\n$contextBlock")
    }

    @Test
    fun testPerUserIsolationAndLocalPersistenceOnReopen() = runBlocking {
        val dao = db.dao()

        // 1. Guest saves name & city locally
        val guestConv = dao.insertConversation(ConversationEntity(title = "Guest Intro"))
        dao.insertMessage(MessageEntity(conversationId = guestConv, role = "user", content = "My name is Hamza and I live in Haripur."))
        dao.insertMemory(MemoryEntity(title = "Name", content = "Hamza", category = "Personal"))
        dao.insertMemory(MemoryEntity(title = "City / Village", content = "Haripur", category = "Personal"))
        UserScopeStorage.saveScopeSnapshot(
            context = context,
            scopeKey = UserScopeStorage.scopeKey(null),
            memories = dao.getAllMemories(),
            conversations = dao.getAllConversations(),
            messages = dao.getAllMessages(),
        )

        // 2. Switch to User A -> clear DB and restore User A (empty initially)
        dao.clearConversations()
        dao.clearMemories()
        UserScopeStorage.restoreScopeSnapshotIntoDao(context, UserScopeStorage.scopeKey("user_a_uid"), dao)
        assertTrue("User A must NOT see Guest memories", dao.getAllMemories().isEmpty())
        assertTrue("User A must NOT see Guest chats", dao.getAllConversations().isEmpty())

        // User A saves own memory
        val convA = dao.insertConversation(ConversationEntity(title = "User A Chat"))
        dao.insertMessage(MessageEntity(conversationId = convA, role = "user", content = "My name is Sara and I live in Mansehra."))
        dao.insertMemory(MemoryEntity(title = "Name", content = "Sara", category = "Personal"))
        dao.insertMemory(MemoryEntity(title = "City / Village", content = "Mansehra", category = "Personal"))
        UserScopeStorage.saveScopeSnapshot(
            context = context,
            scopeKey = UserScopeStorage.scopeKey("user_a_uid"),
            memories = dao.getAllMemories(),
            conversations = dao.getAllConversations(),
            messages = dao.getAllMessages(),
        )

        // 3. Switch to User B -> must NOT see User A or Guest
        dao.clearConversations()
        dao.clearMemories()
        UserScopeStorage.restoreScopeSnapshotIntoDao(context, UserScopeStorage.scopeKey("user_b_uid"), dao)
        assertTrue("User B must NOT see User A memories", dao.getAllMemories().isEmpty())

        // 4. Simulate close & reopen as Guest -> Hamza & Haripur must come back!
        dao.clearConversations()
        dao.clearMemories()
        UserScopeStorage.restoreScopeSnapshotIntoDao(context, UserScopeStorage.scopeKey(null), dao)
        val guestMem = dao.getAllMemories().associateBy { it.title }
        assertEquals("Hamza", guestMem["Name"]?.content)
        assertEquals("Haripur", guestMem["City / Village"]?.content)
        assertEquals(1, dao.getAllConversations().size)
        assertEquals(1, dao.getAllMessages().size)

        // 5. Simulate reopen as User A -> Sara & Mansehra must come back!
        dao.clearConversations()
        dao.clearMemories()
        UserScopeStorage.restoreScopeSnapshotIntoDao(context, UserScopeStorage.scopeKey("user_a_uid"), dao)
        val userAMem = dao.getAllMemories().associateBy { it.title }
        assertEquals("Sara", userAMem["Name"]?.content)
        assertEquals("Mansehra", userAMem["City / Village"]?.content)
        println("=== TEST REOPEN NAME & CITY ===\nGuest: ${guestMem["Name"]?.content} / ${guestMem["City / Village"]?.content}\nUserA: ${userAMem["Name"]?.content} / ${userAMem["City / Village"]?.content}")
    }

    @Test
    fun testResumeStateAndDraftPersistedAcrossBackground() = runBlocking {
        val prefs = UserPreferences(context)
        prefs.setLastResumeState(
            tab = "CHAT",
            subScreen = "NONE",
            conversationId = 42L,
            chatDraft = "barish lage gi kya",
        )
        prefs.setLastOwnerUid("user_a_uid")

        val restored = prefs.prefsFlow.first()
        assertEquals("CHAT", restored.lastTab)
        assertEquals("NONE", restored.lastSubScreen)
        assertEquals(42L, restored.lastConversationId)
        assertEquals("barish lage gi kya", restored.lastChatDraft)
        assertEquals("user_a_uid", restored.lastOwnerUid)

        // Typing a new message after returning updates draft cleanly
        prefs.setLastChatDraft("mera naam Ali hai")
        val updated = prefs.prefsFlow.first()
        assertEquals("mera naam Ali hai", updated.lastChatDraft)
        println("=== TEST PAUSE/RESUME STATE ===\ntab=${restored.lastTab}, convId=${restored.lastConversationId}, restoredDraft='${restored.lastChatDraft}', typedAfterReturn='${updated.lastChatDraft}'")
    }
}
