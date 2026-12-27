package com.example.data.remote

import com.example.data.model.AppLanguage
import java.util.Locale

enum class WeatherFocus {
    RAIN,
    TEMPERATURE,
    WIND,
    HUMIDITY,
    SUNRISE_SUNSET,
    TOMORROW,
    FULL,
}

data class WeatherIntent(
    val placeQuery: String?, // null means "use phone location"
    val language: AppLanguage,
    val focus: WeatherFocus = WeatherFocus.FULL,
)

object WeatherChatHelper {

    private val WEATHER_KEYWORDS_EN = listOf(
        "weather", "forecast", "temperature", "rain", "raining", "humidity",
        "sunrise", "sunset", "wind speed", "wind", "umbrella", "hot", "cold",
    )

    private val WEATHER_KEYWORDS_ROMAN = listOf(
        "mausam", "mosam", "mosm", "baarish", "barish", "tapman", "dhoop",
        "sardi", "garmi", "garam", "thanda", "thandi", "hawa", "chhatri", "garaj", "badal", "baadal",
    )

    private val WEATHER_KEYWORDS_URDU = listOf(
        "موسم", "بارش", "درجہ حرارت", "دھوپ", "سردی", "گرمی", "گرم", "ٹھنڈا", "ٹھنڈ", "نمی", "ہوا", "بوندا باندی", "طلوع", "غروب", "بادل",
    )

    private val ROMAN_URDU_MARKERS = listOf(
        "mausam", "mosam", "mosm", "baarish", "barish", "kaisa", "kaisi", "kaise",
        "hai", "hogi", "hoga", "ho", "rahi", "raha", "lage", "lagegi", "batao", "batayein", "bata",
        "aaj", "aj", "kal", "ka", "ki", "ke", "mein", "idhar", "yahan", "shehar", "gaon", "gaun",
        "pind", "abhi", "kab", "kitna", "kitni", "kya", "garmi", "sardi", "garam", "thanda", "mere", "mera",
    )

    private val STOP_WORDS = setOf(
        // English
        "what", "is", "the", "weather", "forecast", "today", "tomorrow", "now", "right",
        "in", "at", "for", "of", "like", "how", "will", "it", "rain", "raining", "hot", "cold", "warm", "cool",
        "temperature", "temp", "humidity", "wind", "speed", "direction", "cloud", "clouds", "cloudy", "sunrise", "sunset",
        "tell", "me", "give", "show", "please", "pls", "current", "live", "update",
        "here", "my", "location", "city", "village", "town", "district", "area", "chance", "time", "when", "does",
        "start", "end", "stop", "may", "might", "be", "should", "umbrella", "outside", "there", "report",
        "about", "can", "you", "get", "check", "detailed", "full", "next", "days", "hourly",
        // Roman Urdu
        "ka", "ki", "ke", "mein", "me", "ma", "ko", "se", "par", "pe",
        "mausam", "mosam", "mosm", "kaisa", "kaisi", "kaise", "hai", "he", "hain",
        "aaj", "aj", "kal", "abhi", "batao", "batayein", "bata", "bataen", "bataye",
        "kya", "baarish", "barish", "hogi", "hoga", "ho", "rahi", "raha", "honay", "hone", "lage", "lagegi", "gi", "ga", "kab", "waqt", "baje",
        "dhoop", "sardi", "garmi", "garam", "thanda", "thandi", "hawa", "nami", "badal", "baadal", "kitna", "kitni",
        "mera", "mere", "meri", "hamara", "hamare", "apna", "apne", "yahan", "idhar", "gaon", "gaun", "pind", "shehar", "shehr", "zila",
        "wala", "wali", "detail", "tafseel", "chahiye", "btado", "bta", "do",
        "ji", "please", "bhai", "yaar", "shukriya", "zara",
        // Urdu
        "کا", "کی", "کے", "میں", "موسم", "کیسا", "کیسی", "کیسے", "ہے", "ہیں",
        "آج", "کل", "ابھی", "بتائیں", "بتاؤ", "بتادیں", "بارش", "ہوگی", "ہوگا", "ہو", "رہی", "رہا", "رہے", "لگے", "گی", "گا",
        "کب", "کیا", "کتنا", "کتنی", "یہاں", "درجہ", "حرارت", "ہوا", "نمی", "دھوپ", "بادل", "گرمی", "سردی", "گرم", "ٹھنڈا", "ٹھنڈ",
        "تفصیل", "سے", "کو", "پر", "اور", "میرا", "میرے", "میری", "ہمارا", "ہمارے", "اپنا", "اپنے", "شہر", "گاؤں", "علاقے", "ضلع", "بجے",
    )

    fun detectLanguage(text: String, fallback: AppLanguage): AppLanguage {
        val hasUrduScript = text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\uFB50'..'\uFEFF' }
        if (hasUrduScript) return AppLanguage.URDU

        val tokens = text.lowercase(Locale.US)
            .split(Regex("[^a-z]+"))
            .filter { it.isNotBlank() }
        if (tokens.any { it in ROMAN_URDU_MARKERS }) return AppLanguage.ROMAN_URDU

        return when (fallback) {
            AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> AppLanguage.URDU
            AppLanguage.ROMAN_URDU -> AppLanguage.ROMAN_URDU
            else -> AppLanguage.ENGLISH
        }
    }

    fun detectFocus(text: String): WeatherFocus {
        val lower = text.lowercase(Locale.US)
        val hasFullWord = lower.contains("full weather") || lower.contains("complete weather") ||
            lower.contains("poora mausam") || lower.contains("pura mausam") ||
            lower.contains("7 day") || lower.contains("7-day") || lower.contains("hafta") ||
            lower.contains("tafseel") || text.contains("مکمل موسم") || text.contains("تفصیل") || text.contains("سات دن")
        if (hasFullWord) return WeatherFocus.FULL

        val asksRain = lower.contains("rain") || lower.contains("barish") || lower.contains("baarish") ||
            lower.contains("umbrella") || lower.contains("chhatri") ||
            text.contains("بارش") || text.contains("بوندا باندی") || text.contains("چھتری")
        val asksTemp = lower.contains("hot") || lower.contains("cold") || lower.contains("warm") ||
            lower.contains("temperature") || lower.contains("temp") || lower.contains("degree") ||
            lower.contains("garmi") || lower.contains("sardi") || lower.contains("garam") ||
            lower.contains("thanda") || lower.contains("thandi") ||
            text.contains("گرمی") || text.contains("سردی") || text.contains("گرم") ||
            text.contains("ٹھنڈ") || text.contains("درجہ حرارت")
        val asksWind = lower.contains("wind") || lower.contains("hawa") || text.contains("ہوا")
        val asksHumidity = lower.contains("humidity") || lower.contains("nami") || text.contains("نمی")
        val asksSun = lower.contains("sunrise") || lower.contains("sunset") || lower.contains("suraj") ||
            text.contains("طلوع") || text.contains("غروب") || text.contains("سورج")
        val asksTomorrow = lower.contains("tomorrow") || Regex("\\bkal\\b").containsMatchIn(lower) || text.contains("کل")

        val asksGeneralWeather = lower.contains("weather") || lower.contains("mausam") ||
            lower.contains("mosam") || lower.contains("mosm") || lower.contains("forecast") || text.contains("موسم")

        return when {
            asksRain && !asksGeneralWeather -> WeatherFocus.RAIN
            asksTemp && !asksGeneralWeather -> WeatherFocus.TEMPERATURE
            asksWind && !asksGeneralWeather -> WeatherFocus.WIND
            asksHumidity && !asksGeneralWeather -> WeatherFocus.HUMIDITY
            asksSun && !asksGeneralWeather -> WeatherFocus.SUNRISE_SUNSET
            asksTomorrow && !asksRain && !asksTemp -> WeatherFocus.TOMORROW
            asksRain -> WeatherFocus.RAIN
            asksTemp -> WeatherFocus.TEMPERATURE
            else -> WeatherFocus.FULL
        }
    }

    fun detectWeatherQuery(prompt: String, fallbackLanguage: AppLanguage): WeatherIntent? {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)

        val isWeather = WEATHER_KEYWORDS_URDU.any { trimmed.contains(it) } ||
            WEATHER_KEYWORDS_ROMAN.any { kw -> Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(lower) } ||
            WEATHER_KEYWORDS_EN.any { kw -> Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(lower) }

        if (!isWeather) return null

        val lang = detectLanguage(trimmed, fallbackLanguage)
        val place = extractPlaceName(trimmed)
        val focus = detectFocus(trimmed)
        return WeatherIntent(placeQuery = place, language = lang, focus = focus)
    }

    private fun extractPlaceName(raw: String): String? {
        // Normalize punctuation while keeping letters (including Urdu script), spaces, and hyphens
        val cleaned = raw
            .replace(Regex("[?!؟؛.,،۔:\"'()\\[\\]{}/]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        // Try preposition patterns first ("in Haripur", "weather of Haripur")
        val enPreposition = Regex(
            "(?:in|at|for|of)\\s+([A-Za-z][A-Za-z\\s\\-]{1,40})",
            RegexOption.IGNORE_CASE,
        )
        enPreposition.find(cleaned)?.let { match ->
            val candidate = stripStopWords(match.groupValues[1])
            if (candidate.isNotBlank()) return normalizeQueryForGeocoding(candidate)
        }

        // Try Roman Urdu / Urdu possessive ("Haripur ka mausam", "Khal Bala ka mosam")
        val urPossessive = Regex(
            "(.+?)\\s+(?:ka|ki|ke|mein|me|کا|کی|کے|میں)\\s+(?:mausam|mosam|mosm|weather|baarish|barish|موسم|بارش|گرمی|سردی|درجہ)",
            RegexOption.IGNORE_CASE,
        )
        urPossessive.find(cleaned)?.let { match ->
            val candidate = stripStopWords(match.groupValues[1])
            if (candidate.isNotBlank()) return normalizeQueryForGeocoding(candidate)
        }

        // Fallback: remove stop words and keep remaining words
        val remaining = stripStopWords(cleaned)
        if (remaining.length < 2) return null
        return normalizeQueryForGeocoding(remaining)
    }

    private fun stripStopWords(text: String): String {
        val tokens = text.split(Regex("\\s+"))
            .map { it.trim() }
            .filter { token ->
                token.isNotBlank() &&
                    token.lowercase(Locale.US) !in STOP_WORDS &&
                    token !in STOP_WORDS
            }
        return tokens.joinToString(" ").trim()
    }

    private val URDU_TO_LATIN_PLACES = mapOf(
        "اسلام آباد" to "Islamabad",
        "ہری پور" to "Haripur",
        "مانسہرہ" to "Mansehra",
        "ایبٹ آباد" to "Abbottabad",
        "بٹگرام" to "Battagram",
        "پشاور" to "Peshawar",
        "لاہور" to "Lahore",
        "کراچی" to "Karachi",
        "کوئٹہ" to "Quetta",
        "راولپنڈی" to "Rawalpindi",
        "ملتان" to "Multan",
        "فیصل آباد" to "Faisalabad",
        "سیالکوٹ" to "Sialkot",
        "گوجرانوالہ" to "Gujranwala",
        "حیدرآباد" to "Hyderabad",
        "سکھر" to "Sukkur",
        "بہاولپور" to "Bahawalpur",
        "سرگودھا" to "Sargodha",
        "سوات" to "Swat",
        "مری" to "Murree",
        "گلگت" to "Gilgit",
        "ہنزہ" to "Hunza",
        "سکردو" to "Skardu",
        "استور" to "Astore",
        "چلاس" to "Chilas",
        "نگر" to "Nagar",
        "مظفر آباد" to "Muzaffarabad",
        "میرپور" to "Mirpur",
        "کوٹلی" to "Kotli",
        "مردان" to "Mardan",
        "نوشہرہ" to "Nowshera",
        "چارسدہ" to "Charsadda",
        "صوابی" to "Swabi",
        "بونیر" to "Buner",
        "شانگلہ" to "Shangla",
        "کوہستان" to "Kohistan",
        "تورغر" to "Torghar",
        "کوہاٹ" to "Kohat",
        "بنوں" to "Bannu",
        "چترال" to "Chitral",
        "دیر" to "Dir",
        "ڈیرہ اسماعیل خان" to "Dera Ismail Khan",
        "ڈیرہ غازی خان" to "Dera Ghazi Khan",
        "گوادر" to "Gwadar",
        "تربت" to "Turbat",
        "خضدار" to "Khuzdar",
        "ناران" to "Naran",
        "کاغان" to "Kaghan",
        "چکوال" to "Chakwal",
        "جہلم" to "Jhelum",
        "اٹک" to "Attock",
        "اوکاڑہ" to "Okara",
        "ساہیوال" to "Sahiwal",
    )

    fun normalizeQueryForGeocoding(query: String): String {
        val trimmed = query.trim().replace(Regex("\\s+"), " ")
        return URDU_TO_LATIN_PLACES[trimmed] ?: trimmed
    }
}
