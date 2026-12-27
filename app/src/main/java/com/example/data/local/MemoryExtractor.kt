package com.example.data.local

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ExtractedMemoryFact(
    val title: String,
    val content: String,
    val category: String,
)

object MemoryExtractor {

    /**
     * Automatically extracts durable personal facts the user shares in English, Roman Urdu, or Urdu:
     * Name, City / Village, Phone, Work / Study, Likes, and Family details.
     */
    fun extractFacts(userMessage: String): List<ExtractedMemoryFact> {
        val text = userMessage.trim().replace(Regex("\\s+"), " ")
        if (text.length < 4) return emptyList()
        // Ignore questions so we never save "what is my name" as a memory
        if (text.endsWith("?") || text.endsWith("؟")) return emptyList()
        val lower = text.lowercase(Locale.US)
        if (isQuestionText(text, lower)) return emptyList()

        val facts = mutableListOf<ExtractedMemoryFact>()

        // 1. Name
        val namePatterns = listOf(
            Regex("\\b(?:my name is|call me|i am named)\\s+([A-Za-z][A-Za-z\\s]{1,30}?)(?:\\s+(?:and|from|in|living|working)\\b|[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b(?:mera naam|mera name|mai|main)\\s+([A-Za-z][A-Za-z\\s]{1,25}?)\\s+(?:hai|he|hoon|hun)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:میرا نام)\\s+([^۔،!?\\n]{2,25}?)\\s+(?:ہے)"),
        )
        for (p in namePatterns) {
            val match = p.find(text) ?: continue
            val value = match.groupValues[1].trim().trimEnd('.', ',', '!')
            val skip = setOf("a", "an", "the", "from", "in", "good", "fine", "happy", "sad", "asking", "here", "back", "student", "developer", "teacher", "doctor", "engineer", "worker", "kya", "kon", "kaun", "ghar", "Haripur", "Islamabad", "Lahore", "Karachi")
            if (value.length in 2..30 && value.lowercase(Locale.US) !in skip &&
                !value.lowercase(Locale.US).startsWith("from ") &&
                !value.lowercase(Locale.US).startsWith("living ") &&
                !value.lowercase(Locale.US).startsWith("working ") &&
                !value.lowercase(Locale.US).contains("rehta") &&
                !value.lowercase(Locale.US).contains("parhta") &&
                !value.lowercase(Locale.US).contains("use ")
            ) {
                if (p.pattern.contains("mai|main") && !lower.contains("mera naam") && !lower.contains("mera name")) {
                    continue
                }
                facts.add(ExtractedMemoryFact("Name", value, "Personal"))
                break
            }
        }

        // 2. City / Village
        val cityPatterns = listOf(
            Regex("\\b(?:i live in|i am from|i'm from|im from|my city is|my village is|my hometown is)\\s+([A-Za-z][A-Za-z\\s\\-]{1,35}?)(?:\\s+(?:and|in|pakistan|district|with)\\b|[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b(?:mera shehar|mera city|mera gaon|mera village)\\s+([A-Za-z][A-Za-z\\s\\-]{1,35}?)\\s+(?:hai|he)\\b", RegexOption.IGNORE_CASE),
            Regex("\\b(?:main|mai|mein)\\s+([A-Za-z][A-Za-z\\s\\-]{1,30}?)\\s+(?:mein|me|se)\\s+(?:rehta|rehti|rahta|hoon|hun)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:میرا شہر|میرا گاؤں)\\s+([^۔،!?\\n]{2,30}?)\\s+(?:ہے)"),
            Regex("(?:میں)\\s+([^۔،!?\\n]{2,30}?)\\s+(?:میں رہتا ہوں|میں رہتی ہوں|سے ہوں)"),
        )
        for (p in cityPatterns) {
            val match = p.find(text) ?: continue
            val value = match.groupValues[1].trim().trimEnd('.', ',', '!')
            if (value.length in 2..35 && !value.equals("here", true) && !value.equals("pakistan", true)) {
                facts.add(ExtractedMemoryFact("City / Village", value, "Personal"))
                break
            }
        }

        // 3. Phone model / device
        val phonePatterns = listOf(
            Regex("\\b(?:i use|i have|my phone is|i am using)\\s+(?:a\\s+|an\\s+)?((?:samsung|iphone|redmi|xiaomi|oppo|vivo|realme|infinix|tecno|pixel|oneplus|nokia|huawei|honor|motorola|poco)[A-Za-z0-9\\s\\-+]{1,30}?)(?:\\s+(?:and|with|for|phone|mobile)\\b|[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b(?:mera phone|mera mobile|mere paas)\\s+([A-Za-z0-9][A-Za-z0-9\\s\\-+]{1,30}?)\\s+(?:hai|he)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:میرا فون|میرا موبائل)\\s+([^۔،!?\\n]{2,30}?)\\s+(?:ہے)"),
        )
        for (p in phonePatterns) {
            val match = p.find(text) ?: continue
            val value = match.groupValues[1].trim().trimEnd('.', ',', '!')
            if (value.length in 2..35) {
                facts.add(ExtractedMemoryFact("Phone", value, "Device"))
                break
            }
        }

        // 4. Work / Study
        val workPatterns = listOf(
            Regex("\\b(?:i work as|my job is|i study)\\s+(?:a\\s+|an\\s+)?([A-Za-z][A-Za-z\\s]{2,40}?)(?:[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b(?:i am a|i'm a|im a)\\s+(student|teacher|doctor|engineer|developer|programmer|designer|driver|farmer|shopkeeper|business\\s*man|freelancer|accountant|nurse|lawyer|student\\s+of\\s+[A-Za-z\\s]+)(?:[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b(?:mera kaam|meri job)\\s+([A-Za-z0-9\\s]{2,35}?)\\s+(?:hai|he)\\b", RegexOption.IGNORE_CASE),
        )
        for (p in workPatterns) {
            val match = p.find(text) ?: continue
            val value = match.groupValues[1].trim().trimEnd('.', ',', '!')
            if (value.length in 2..40) {
                facts.add(ExtractedMemoryFact("Work / Study", value, "Work"))
                break
            }
        }

        // 5. Likes / Favorites
        val likePatterns = listOf(
            Regex("\\b(?:i like|i love|my favorite .*? is)\\s+([A-Za-z0-9][A-Za-z0-9\\s]{1,40}?)(?:[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b(?:mujhe|mujhko)\\s+([A-Za-z0-9\\s]{2,35}?)\\s+(?:pasand hai|bahut pasand hai|acha lagta hai|achi lagti hai)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:مجھے)\\s+([^۔،!?\\n]{2,35}?)\\s+(?:پسند ہے)"),
        )
        for (p in likePatterns) {
            val match = p.find(text) ?: continue
            val value = match.groupValues[1].trim().trimEnd('.', ',', '!')
            if (value.length in 2..40) {
                facts.add(ExtractedMemoryFact("Likes", value, "Preference"))
                break
            }
        }

        // 6. Family details
        val familyPatterns = listOf(
            Regex("\\b(my\\s+(?:father|mother|brother|sister|wife|husband|son|daughter|uncle|aunt|dad|mom)(?:'s\\s+name)?\\s+is\\s+[A-Za-z][A-Za-z\\s]{1,35}?)(?:[.,!]|$)", RegexOption.IGNORE_CASE),
            Regex("\\b((?:mera|meri|mere)\\s+(?:bhai|behan|bhen|abbu|abu|ammi|ami|baap|walid|walida|biwi|beta|beti)\\s+(?:ka naam\\s+)?[A-Za-z][A-Za-z\\s]{1,30}?\\s+(?:hai|he))\\b", RegexOption.IGNORE_CASE),
        )
        for (p in familyPatterns) {
            val match = p.find(text) ?: continue
            val value = match.groupValues[1].trim().trimEnd('.', ',', '!')
            if (value.length in 4..60) {
                facts.add(ExtractedMemoryFact("Family", value, "Family"))
                break
            }
        }

        return facts.distinctBy { it.title }
    }

    private fun isQuestionText(text: String, lower: String): Boolean {
        val starts = listOf("what ", "who ", "where ", "when ", "why ", "how ", "which ", "kya ", "kaun ", "kab ", "kahan ", "kis ", "kaise ")
        if (starts.any { lower.startsWith(it) }) return true
        val contains = listOf("kya hai", "what is", "tell me", "batao", "batayein", "کیا ہے", "کون", "کب", "کہاں")
        return contains.any { lower.contains(it) || text.contains(it) }
    }

    fun isMemoryOrHistoryRecallQuery(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        val markers = listOf(
            "what is my name", "what's my name", "do you remember", "do you know my",
            "what did i tell", "what did i say", "what did we talk", "days ago",
            "last week", "yesterday", "earlier chat", "old chat", "previous chat",
            "which phone", "what phone", "where do i live", "which city", "my village",
            "mera naam kya", "mera name kya", "mera shehar", "mera gaon", "mera city",
            "kaun sa phone", "konsa phone", "maine kya kaha", "maine kya bataya",
            "pichli chat", "pichle hafte", "pehle kya baat", "yaad hai", "din pehle",
            "میرا نام کیا", "میرا شہر", "میرا گاؤں", "کون سا فون", "یاد ہے", "پچھلی بات", "پچھلے ہفتے", "دن پہلے",
        )
        return markers.any { lower.contains(it) || text.contains(it) }
    }

    fun buildPastChatRecallContext(
        query: String,
        conversations: List<ConversationEntity>,
        messages: List<MessageEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        if (messages.isEmpty()) return ""
        val convMap = conversations.associateBy { it.id }
        val lowerQuery = query.lowercase(Locale.US)
        val tokens = lowerQuery
            .split(Regex("[^a-z0-9\\u0600-\\u06FF]+"))
            .filter { it.length >= 3 && it !in RECALL_STOP_WORDS }

        // Parse "N days ago" or "last week" or "yesterday" window if present
        val daysMatch = Regex("(\\d+)\\s+(?:days?|din)\\s+(?:ago|pehle)", RegexOption.IGNORE_CASE).find(lowerQuery)
        val targetDaysAgo: Int? = when {
            daysMatch != null -> daysMatch.groupValues[1].toIntOrNull()
            lowerQuery.contains("yesterday") || lowerQuery.contains("kal ") || query.contains("کل") -> 1
            lowerQuery.contains("last week") || lowerQuery.contains("pichle hafte") || query.contains("پچھلے ہفتے") -> 7
            else -> null
        }

        val scored = messages.map { msg ->
            val msgLower = msg.content.lowercase(Locale.US)
            var score = 0
            tokens.forEach { t -> if (msgLower.contains(t)) score += 3 }
            if (targetDaysAgo != null) {
                val ageDays = TimeUnit.MILLISECONDS.toDays((nowMillis - msg.timestamp).coerceAtLeast(0L)).toInt()
                val diff = kotlin.math.abs(ageDays - targetDaysAgo)
                if (diff <= 2) score += 6
                else if (diff <= 5) score += 2
            }
            if (msg.role == "user") score += 1
            score to msg
        }

        val relevant = scored
            .filter { it.first > 1 || targetDaysAgo != null }
            .sortedWith(compareByDescending<Pair<Int, MessageEntity>> { it.first }.thenByDescending { it.second.timestamp })
            .take(16)
            .map { it.second }
            .ifEmpty { messages.sortedByDescending { it.timestamp }.take(10) }

        val dateFmt = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US)
        return buildString {
            append("Saved past conversations (do not invent anything not shown here):\n")
            relevant.sortedBy { it.timestamp }.forEach { msg ->
                val title = convMap[msg.conversationId]?.title ?: "Chat"
                val ageDays = TimeUnit.MILLISECONDS.toDays((nowMillis - msg.timestamp).coerceAtLeast(0L))
                val ageLabel = when (ageDays) {
                    0L -> "today"
                    1L -> "1 day ago"
                    else -> "$ageDays days ago"
                }
                val whenText = "${dateFmt.format(Date(msg.timestamp))} ($ageLabel)"
                append("[$whenText | $title] ${msg.role}: ${msg.content.take(300)}\n")
            }
        }
    }

    private val RECALL_STOP_WORDS = setOf(
        "what", "did", "tell", "you", "about", "the", "that", "this", "was", "were",
        "have", "has", "had", "with", "from", "when", "where", "which", "your", "name",
        "days", "ago", "last", "week", "talk", "said", "remember", "know", "old", "chat",
        "maine", "kya", "kaha", "bataya", "baat", "din", "pehle", "hafta", "hafte", "mera",
        "meri", "mere", "hai", "tha", "thi", "the",
    )
}
