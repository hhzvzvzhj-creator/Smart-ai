package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpCenter
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainTab(val label: String) {
    HOME("Home"),
    CHAT("Chat"),
    VOICE("Voice"),
    TOOLS("Tools"),
    PROFILE("Profile"),
}

sealed interface SubScreen {
    data object None : SubScreen
    data object Weather : SubScreen
    data object News : SubScreen
    data object ImageStudio : SubScreen
    data object SmartSearch : SubScreen
    data object MemoryManager : SubScreen
    data object ChatHistory : SubScreen
    data class ToolWorkspace(val tool: AiTool) : SubScreen
}

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocale: String,
) {
    ENGLISH("en", "English", "English", "en-US"),
    URDU("ur", "Urdu", "اردو", "ur-PK"),
    PAKISTANI_URDU("ur-PK", "Pakistani Urdu", "پاکستانی اردو", "ur-PK"),
    ROMAN_URDU("ur-Latn", "Roman Urdu", "Roman Urdu", "en-PK"),
    ARABIC("ar", "Arabic", "العربية", "ar-SA"),
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN"),
    SPANISH("es", "Spanish", "Español", "es-ES"),
    FRENCH("fr", "French", "Français", "fr-FR");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class AiToolCategory(val label: String) {
    ALL("All"),
    WRITING("Writing"),
    LEARNING("Learning"),
    TECH("Tech"),
    BUSINESS("Business"),
    MEDIA("Media"),
}

data class AiTool(
    val id: String,
    val title: String,
    val shortTitle: String,
    val description: String,
    val category: AiToolCategory,
    val icon: ImageVector,
    val accentHex: Long,
    val inputHint: String,
    val samplePrompt: String,
    val supportsImage: Boolean = false,
    val supportsDocument: Boolean = false,
    val quickOptions: List<String> = emptyList(),
) {
    val accentColor: Color get() = Color(accentHex)
}

val ALL_AI_TOOLS: List<AiTool> = listOf(
    AiTool(
        id = "writer",
        title = "AI Writer",
        shortTitle = "Writer",
        description = "Draft articles, essays, captions, and structured prose.",
        category = AiToolCategory.WRITING,
        icon = Icons.Rounded.EditNote,
        accentHex = 0xFF3B82F6,
        inputHint = "Describe what you want to write...",
        samplePrompt = "Write a short motivational article about learning AI in Pakistan.",
        quickOptions = listOf("Professional", "Friendly", "Persuasive", "Short"),
    ),
    AiTool(
        id = "translator",
        title = "AI Translator",
        shortTitle = "Translate",
        description = "Translate between Urdu, Roman Urdu, English, Arabic & more.",
        category = AiToolCategory.WRITING,
        icon = Icons.Rounded.Translate,
        accentHex = 0xFF22D3EE,
        inputHint = "Paste text to translate...",
        samplePrompt = "Translate to Urdu and Roman Urdu: Knowledge is the light of the future.",
        quickOptions = listOf("To Urdu", "To Roman Urdu", "To English", "To Arabic"),
    ),
    AiTool(
        id = "summarizer",
        title = "AI Summarizer",
        shortTitle = "Summarize",
        description = "Condense long notes, articles, or reports into crisp key points.",
        category = AiToolCategory.LEARNING,
        icon = Icons.AutoMirrored.Rounded.Article,
        accentHex = 0xFF8B5CF6,
        inputHint = "Paste text or attach a document to summarize...",
        samplePrompt = "Summarize the key benefits of renewable solar energy for households.",
        supportsDocument = true,
        quickOptions = listOf("Bullet Points", "1 Paragraph", "Executive Brief", "ELI5"),
    ),
    AiTool(
        id = "homework",
        title = "AI Homework Helper",
        shortTitle = "Homework",
        description = "Step-by-step explanations for school and university tasks.",
        category = AiToolCategory.LEARNING,
        icon = Icons.Rounded.School,
        accentHex = 0xFF10B981,
        inputHint = "Enter your homework question...",
        samplePrompt = "Explain Newton's Third Law of Motion with two everyday examples.",
        supportsImage = true,
        quickOptions = listOf("Step-by-Step", "Simple Explanation", "Quiz Me"),
    ),
    AiTool(
        id = "math",
        title = "AI Math Solver",
        shortTitle = "Math",
        description = "Solve algebra, calculus, geometry, and word problems.",
        category = AiToolCategory.LEARNING,
        icon = Icons.Rounded.Calculate,
        accentHex = 0xFFF59E0B,
        inputHint = "Enter an equation or math problem...",
        samplePrompt = "Solve 3x² - 12x + 9 = 0 step by step.",
        supportsImage = true,
        quickOptions = listOf("Show Steps", "Verify Answer", "Practice Similar"),
    ),
    AiTool(
        id = "coding",
        title = "AI Coding Assistant",
        shortTitle = "Code",
        description = "Write, debug, optimize, and explain Kotlin, Python, JS & SQL.",
        category = AiToolCategory.TECH,
        icon = Icons.Rounded.Code,
        accentHex = 0xFF06B6D4,
        inputHint = "Describe the code or paste a snippet to debug...",
        samplePrompt = "Write a Kotlin coroutine example that safely fetches API data with timeout.",
        quickOptions = listOf("Kotlin", "Python", "JavaScript", "Debug Code"),
    ),
    AiTool(
        id = "image_analyzer",
        title = "AI Image Analyzer",
        shortTitle = "Vision",
        description = "Pick a photo to inspect text, objects, diagrams, and details.",
        category = AiToolCategory.MEDIA,
        icon = Icons.Rounded.ImageSearch,
        accentHex = 0xFFEC4899,
        inputHint = "Ask a question about your selected image...",
        samplePrompt = "Describe what is visible in this image and summarize key details.",
        supportsImage = true,
        quickOptions = listOf("Describe", "Extract Text", "Explain Diagram"),
    ),
    AiTool(
        id = "story",
        title = "AI Story Generator",
        shortTitle = "Story",
        description = "Create imaginative fiction, kids stories, and scripts.",
        category = AiToolCategory.MEDIA,
        icon = Icons.Rounded.AutoStories,
        accentHex = 0xFFA855F7,
        inputHint = "Give a plot, characters, or setting...",
        samplePrompt = "Write a short sci-fi story set in northern mountains of Battagram in 2050.",
        quickOptions = listOf("Sci-Fi", "Kids", "Moral Story", "Adventure"),
    ),
    AiTool(
        id = "email",
        title = "AI Email Writer",
        shortTitle = "Email",
        description = "Compose polished job, client, support, and academic emails.",
        category = AiToolCategory.BUSINESS,
        icon = Icons.Rounded.Email,
        accentHex = 0xFF60A5FA,
        inputHint = "Describe the email purpose and recipient...",
        samplePrompt = "Write a polite follow-up email after a software developer interview.",
        quickOptions = listOf("Formal", "Concise", "Apology", "Follow-up"),
    ),
    AiTool(
        id = "grammar",
        title = "AI Grammar Checker",
        shortTitle = "Grammar",
        description = "Fix spelling, punctuation, clarity, and sentence structure.",
        category = AiToolCategory.WRITING,
        icon = Icons.Rounded.Spellcheck,
        accentHex = 0xFF14B8A6,
        inputHint = "Paste text to proofread...",
        samplePrompt = "Check and improve: She don't like going to school because its very far.",
        quickOptions = listOf("Fix Only", "Explain Changes", "Academic Polish"),
    ),
    AiTool(
        id = "rewriter",
        title = "AI Text Rewriter",
        shortTitle = "Rewrite",
        description = "Paraphrase text cleanly for better flow, tone, or simplicity.",
        category = AiToolCategory.WRITING,
        icon = Icons.Rounded.AutoFixHigh,
        accentHex = 0xFF6366F1,
        inputHint = "Paste text to rewrite...",
        samplePrompt = "Rewrite in a clearer, more engaging way for social media readers.",
        quickOptions = listOf("Simpler", "More Formal", "Shorter", "Creative"),
    ),
    AiTool(
        id = "doc_reader",
        title = "AI Document Reader",
        shortTitle = "Docs",
        description = "Open local text, markdown, or CSV files and analyze contents.",
        category = AiToolCategory.BUSINESS,
        icon = Icons.Rounded.Description,
        accentHex = 0xFF0EA5E9,
        inputHint = "Pick a file or paste document content...",
        samplePrompt = "Extract action items, deadlines, and key decisions from this document.",
        supportsDocument = true,
        quickOptions = listOf("Key Takeaways", "Action Items", "Q&A"),
    ),
    AiTool(
        id = "business",
        title = "AI Business Assistant",
        shortTitle = "Business",
        description = "Plan pitches, SWOT analyses, marketing, and product strategies.",
        category = AiToolCategory.BUSINESS,
        icon = Icons.Rounded.BusinessCenter,
        accentHex = 0xFFF97316,
        inputHint = "Describe your business goal or challenge...",
        samplePrompt = "Create a lean launch plan for a solar-powered phone charging kiosk.",
        quickOptions = listOf("SWOT", "Pitch Deck", "Pricing", "Marketing"),
    ),
    AiTool(
        id = "study",
        title = "AI Study Assistant",
        shortTitle = "Study",
        description = "Build study schedules, flashcards, and exam revision sheets.",
        category = AiToolCategory.LEARNING,
        icon = Icons.AutoMirrored.Rounded.MenuBook,
        accentHex = 0xFF22C55E,
        inputHint = "Enter a topic or exam syllabus...",
        samplePrompt = "Create 5 active-recall flashcards on Photosynthesis for Biology.",
        quickOptions = listOf("Flashcards", "Study Plan", "Mock Quiz"),
    ),
    AiTool(
        id = "qa",
        title = "AI Question Answering",
        shortTitle = "Q&A",
        description = "Clear direct answers to general knowledge, science, and tech.",
        category = AiToolCategory.LEARNING,
        icon = Icons.AutoMirrored.Rounded.HelpCenter,
        accentHex = 0xFF38BDF8,
        inputHint = "Ask any question...",
        samplePrompt = "How do satellite internet constellations deliver broadband to rural valleys?",
        quickOptions = listOf("Quick Answer", "Deep Dive", "Pros & Cons"),
    ),
    AiTool(
        id = "idea",
        title = "AI Idea Generator",
        shortTitle = "Ideas",
        description = "Brainstorm app ideas, YouTube topics, names, and campaigns.",
        category = AiToolCategory.BUSINESS,
        icon = Icons.Rounded.Lightbulb,
        accentHex = 0xFFEAB308,
        inputHint = "What do you want to brainstorm?",
        samplePrompt = "Generate 10 practical Android app ideas for students in South Asia.",
        quickOptions = listOf("Startup Ideas", "Content Topics", "App Names"),
    ),
    AiTool(
        id = "explainer",
        title = "AI Explanation Tool",
        shortTitle = "Explain",
        description = "Break down hard concepts using intuitive analogies.",
        category = AiToolCategory.LEARNING,
        icon = Icons.Rounded.AutoAwesome,
        accentHex = 0xFFC084FC,
        inputHint = "What concept should be explained?",
        samplePrompt = "Explain quantum computing like I am 12 years old.",
        quickOptions = listOf("Like I'm 12", "With Analogy", "Technical"),
    ),
    AiTool(
        id = "speech",
        title = "AI Speech Assistant",
        shortTitle = "Speech",
        description = "Write speeches, presentations, debates, and spoken scripts.",
        category = AiToolCategory.MEDIA,
        icon = Icons.Rounded.RecordVoiceOver,
        accentHex = 0xFFF43F5E,
        inputHint = "Describe the occasion and duration...",
        samplePrompt = "Write a 2-minute welcome speech for a college technology festival.",
        quickOptions = listOf("2 Minutes", "Inspirational", "Debate"),
    ),
    AiTool(
        id = "pdf",
        title = "AI PDF Assistant",
        shortTitle = "PDF",
        description = "Select a PDF or text file to inspect metadata, size & prepare notes.",
        category = AiToolCategory.TECH,
        icon = Icons.Rounded.PictureAsPdf,
        accentHex = 0xFFEF4444,
        inputHint = "Select a PDF/document or enter notes...",
        samplePrompt = "Prepare a structured outline and key question list from this file.",
        supportsDocument = true,
        quickOptions = listOf("Outline", "Key Points", "Questions"),
    ),
    AiTool(
        id = "content_creator",
        title = "AI Content Creator",
        shortTitle = "Content",
        description = "Hooks, scripts, hashtags, and posts for YouTube, TikTok & LinkedIn.",
        category = AiToolCategory.MEDIA,
        icon = Icons.AutoMirrored.Rounded.Chat,
        accentHex = 0xFF818CF8,
        inputHint = "Describe your topic and target platform...",
        samplePrompt = "Write a 60-second YouTube Shorts script about 3 free AI productivity tips.",
        quickOptions = listOf("YouTube Short", "LinkedIn", "Instagram", "Thread"),
    ),
)

data class CityPreset(
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
)

val PAKISTAN_CITY_PRESETS = listOf(
    CityPreset("Islamabad", "Islamabad, Pakistan", 33.6844, 73.0479),
    CityPreset("Haripur", "Khyber Pakhtunkhwa, Pakistan", 33.9978, 72.9349),
    CityPreset("Mansehra", "Khyber Pakhtunkhwa, Pakistan", 34.3302, 73.1968),
    CityPreset("Battagram", "Khyber Pakhtunkhwa, Pakistan", 34.6789, 73.0251),
    CityPreset("Abbottabad", "Khyber Pakhtunkhwa, Pakistan", 34.1688, 73.2215),
    CityPreset("Swat", "Khyber Pakhtunkhwa, Pakistan", 34.7717, 72.3600),
    CityPreset("Peshawar", "Khyber Pakhtunkhwa, Pakistan", 34.0151, 71.5249),
    CityPreset("Lahore", "Punjab, Pakistan", 31.5497, 74.3436),
    CityPreset("Karachi", "Sindh, Pakistan", 24.8607, 67.0011),
    CityPreset("Quetta", "Balochistan, Pakistan", 30.1798, 66.9750),
    CityPreset("Gilgit", "Gilgit-Baltistan, Pakistan", 35.9208, 74.3080),
    CityPreset("Hunza", "Gilgit-Baltistan, Pakistan", 36.3167, 74.6500),
    CityPreset("London", "UK", 51.5072, -0.1276),
    CityPreset("Dubai", "UAE", 25.2048, 55.2708),
)

data class HourlyForecastItem(
    val timeLabel: String,
    val tempC: Double,
    val precipitationProb: Int,
    val weatherCode: Int,
    val precipitationMm: Double = 0.0,
    val cloudCoverPercent: Int = 0,
    val windSpeedKmh: Double = 0.0,
    val windDirectionDeg: Int = 0,
    val isDay: Boolean = true,
)

data class DailyForecastItem(
    val dayLabel: String,
    val minTempC: Double,
    val maxTempC: Double,
    val precipitationProb: Int,
    val weatherCode: Int,
    val precipitationSumMm: Double = 0.0,
)

data class WeatherSnapshot(
    val cityName: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidity: Int,
    val windSpeedKmh: Double,
    val precipitationProb: Int,
    val weatherCode: Int,
    val conditionLabel: String,
    val isDay: Boolean,
    val sunrise: String,
    val sunset: String,
    val hourly: List<HourlyForecastItem>,
    val daily: List<DailyForecastItem>,
    val updatedAtMillis: Long,
    val rainChanceToday: Int = precipitationProb,
    val rainStartTime: String? = null,
    val rainEndTime: String? = null,
    val isRainingNow: Boolean = false,
    val currentRainfallMm: Double = 0.0,
    val cloudCoverPercent: Int = 0,
    val windDirectionDeg: Int = 0,
    val timezoneId: String = "Asia/Karachi",
    val apiDataTimeLabel: String = "",
    val sourceName: String = "Open-Meteo",
)

enum class NewsCategory(val label: String, val feedUrl: String) {
    PAKISTAN("Pakistan", "https://www.dawn.com/feeds/home"),
    INTERNATIONAL("World", "https://feeds.bbci.co.uk/news/world/rss.xml"),
    TECHNOLOGY("Tech", "https://feeds.bbci.co.uk/news/technology/rss.xml"),
    AI("AI", "https://news.google.com/rss/search?q=artificial+intelligence&hl=en-US&gl=US&ceid=US:en"),
    SCIENCE("Science", "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml"),
    BUSINESS("Business", "https://feeds.bbci.co.uk/news/business/rss.xml"),
    SPORTS("Sports", "https://feeds.bbci.co.uk/sport/rss.xml"),
    EDUCATION("Education", "https://news.google.com/rss/search?q=education+university+science&hl=en-US&gl=US&ceid=US:en"),
    ENTERTAINMENT("Entertainment", "https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml"),
}

data class NewsArticle(
    val id: String,
    val title: String,
    val description: String,
    val source: String,
    val url: String,
    val category: NewsCategory,
    val pubDate: String,
    val isBreaking: Boolean = false,
)

sealed interface LoadableState<out T> {
    data object Idle : LoadableState<Nothing>
    data object Loading : LoadableState<Nothing>
    data class Success<T>(val data: T) : LoadableState<T>
    data class Error(val message: String) : LoadableState<Nothing>
}
