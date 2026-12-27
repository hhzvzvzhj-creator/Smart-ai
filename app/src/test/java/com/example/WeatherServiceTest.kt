package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.CityPreset
import com.example.data.remote.WeatherChatHelper
import com.example.data.remote.WeatherFocus
import com.example.data.remote.WeatherService
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherServiceTest {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val weatherService = WeatherService(client)

    private fun assertNoMarkdownSymbols(text: String) {
        assertFalse("Found '####' in: $text", text.contains("####"))
        assertFalse("Found '##' in: $text", text.contains("##"))
        assertFalse("Found '**' in: $text", text.contains("**"))
        assertFalse("Found '*' in: $text", text.contains("*"))
        assertFalse("Found '__' in: $text", text.contains("__"))
        assertFalse("Found '_' in: $text", text.contains("_"))
        assertFalse("Found backtick in: $text", text.contains("`"))
    }

    @Test
    fun testSpellingVariantsAndStrictMatching() {
        val khalVariants = WeatherService.generateSpellingVariants("Khal Bala")
        assertTrue("Expected Kahal Bala variant for Khal Bala: $khalVariants", khalVariants.any { it.equals("Kahal Bala", ignoreCase = true) })

        val kahalVariants = WeatherService.generateSpellingVariants("Kahal Bala")
        assertTrue("Expected Khal Bala variant for Kahal Bala: $kahalVariants", kahalVariants.any { it.equals("Khal Bala", ignoreCase = true) })

        val allowedNorm = khalVariants.map { WeatherService.normalizePlaceKey(it) }.toSet()
        val allowedPhon = khalVariants.map { WeatherService.phoneticPlaceKey(it) }.toSet()

        assertTrue(WeatherService.isExactPlaceMatch("Kahal Bala", allowedNorm, allowedPhon))
        assertTrue(WeatherService.isExactPlaceMatch("Khal Bala", allowedNorm, allowedPhon))
        // Must reject unrelated fuzzy matches!
        assertFalse(WeatherService.isExactPlaceMatch("Hattian Bala", allowedNorm, allowedPhon))
        assertFalse(WeatherService.isExactPlaceMatch("Choti Bala", allowedNorm, allowedPhon))
        assertFalse(WeatherService.isExactPlaceMatch("Khal Kandiari", allowedNorm, allowedPhon))
        assertFalse(WeatherService.isExactPlaceMatch("Kahan Bala Dam Reservoir", allowedNorm, allowedPhon))
        assertFalse(WeatherService.isExactPlaceMatch("Khal", allowedNorm, allowedPhon))
    }

    @Test
    fun testSavedVillagePinTakesPriority() = runBlocking {
        val savedPin = CityPreset(
            name = "My Custom Dhok",
            region = "Saved Map Pin (33.9123, 72.9555)",
            latitude = 33.9123,
            longitude = 72.9555,
        )
        val found = weatherService.findBestPlace("My Custom Dhok", listOf(savedPin)).getOrThrow()
        assertNotNull(found)
        assertEquals(33.9123, found!!.latitude, 0.0001)
        assertEquals(72.9555, found.longitude, 0.0001)
    }

    @Test
    fun testChatIntentExtractionAndFocusedStyle() {
        val rainAsk = WeatherChatHelper.detectWeatherQuery("barish lage gi kya", AppLanguage.ENGLISH)
        assertNotNull(rainAsk)
        assertNull(rainAsk?.placeQuery)
        assertEquals(AppLanguage.ROMAN_URDU, rainAsk?.language)
        assertEquals(WeatherFocus.RAIN, rainAsk?.focus)

        val tempAsk = WeatherChatHelper.detectWeatherQuery("Haripur mein kitni garmi hai?", AppLanguage.ENGLISH)
        assertNotNull(tempAsk)
        assertEquals("Haripur", tempAsk?.placeQuery)
        assertEquals(AppLanguage.ROMAN_URDU, tempAsk?.language)
        assertEquals(WeatherFocus.TEMPERATURE, tempAsk?.focus)

        val en = WeatherChatHelper.detectWeatherQuery("What is the weather in Haripur today?", AppLanguage.ENGLISH)
        assertNotNull(en)
        assertEquals("Haripur", en?.placeQuery)
        assertEquals(AppLanguage.ENGLISH, en?.language)
        assertEquals(WeatherFocus.FULL, en?.focus)

        val roman = WeatherChatHelper.detectWeatherQuery("Kahal Bala ka mosam kaisa hai?", AppLanguage.ENGLISH)
        assertNotNull(roman)
        assertEquals("Kahal Bala", roman?.placeQuery)
        assertEquals(AppLanguage.ROMAN_URDU, roman?.language)
        assertEquals(WeatherFocus.FULL, roman?.focus)

        val ur = WeatherChatHelper.detectWeatherQuery("ہری پور کا موسم کیسا ہے؟", AppLanguage.ENGLISH)
        assertNotNull(ur)
        assertEquals("Haripur", ur?.placeQuery)
        assertEquals(AppLanguage.URDU, ur?.language)
        assertEquals(WeatherFocus.FULL, ur?.focus)

        // All 5 user examples from the specification
        val ex1 = WeatherChatHelper.detectWeatherQuery("آج بٹگرام میں بارش ہوگی؟", AppLanguage.ENGLISH)
        assertNotNull(ex1)
        assertEquals("Battagram", ex1?.placeQuery)
        assertEquals(AppLanguage.URDU, ex1?.language)
        assertEquals(WeatherFocus.RAIN, ex1?.focus)

        val ex2 = WeatherChatHelper.detectWeatherQuery("کیا میرے گاؤں میں بارش ہو رہی ہے؟", AppLanguage.ENGLISH)
        assertNotNull(ex2)
        assertNull("Expected village query without name to resolve via GPS/memory", ex2?.placeQuery)
        assertEquals(AppLanguage.URDU, ex2?.language)
        assertEquals(WeatherFocus.RAIN, ex2?.focus)

        val ex3 = WeatherChatHelper.detectWeatherQuery("کل مانسہرہ کا موسم کیسا ہوگا؟", AppLanguage.ENGLISH)
        assertNotNull(ex3)
        assertEquals("Mansehra", ex3?.placeQuery)
        assertEquals(AppLanguage.URDU, ex3?.language)
        assertEquals(WeatherFocus.TOMORROW, ex3?.focus)

        val ex4 = WeatherChatHelper.detectWeatherQuery("آج پشاور میں کتنی گرمی ہے؟", AppLanguage.ENGLISH)
        assertNotNull(ex4)
        assertEquals("Peshawar", ex4?.placeQuery)
        assertEquals(AppLanguage.URDU, ex4?.language)
        assertEquals(WeatherFocus.TEMPERATURE, ex4?.focus)

        val ex5 = WeatherChatHelper.detectWeatherQuery("Kya aj Swat mein barish hogi?", AppLanguage.ENGLISH)
        assertNotNull(ex5)
        assertEquals("Swat", ex5?.placeQuery)
        assertEquals(AppLanguage.ROMAN_URDU, ex5?.language)
        assertEquals(WeatherFocus.RAIN, ex5?.focus)

        // Wind compass helper
        assertEquals("N", WeatherService.windDirectionCompass(0))
        assertEquals("NE", WeatherService.windDirectionCompass(45))
        assertEquals("E", WeatherService.windDirectionCompass(90))
        assertEquals("SW", WeatherService.windDirectionCompass(225))
        assertEquals("NW", WeatherService.windDirectionCompass(315))

        // Ensure markdown stripper removes all unwanted symbols
        assertEquals("Hello world bold x", WeatherService.stripMarkdownSymbols("#### Hello **world** __bold__ `x`"))
    }

    @Test
    fun testCloudySkyIsNotReportedAsRaining() {
        val cloudyDry = com.example.data.model.WeatherSnapshot(
            cityName = "Battagram",
            region = "Khyber Pakhtunkhwa, Pakistan",
            latitude = 34.6789,
            longitude = 73.0251,
            temperatureC = 14.0,
            feelsLikeC = 13.0,
            humidity = 70,
            windSpeedKmh = 8.0,
            precipitationProb = 10,
            weatherCode = 3, // Overcast — NOT raining!
            conditionLabel = "Overcast",
            isDay = true,
            sunrise = "7:10 AM",
            sunset = "5:05 PM",
            hourly = emptyList(),
            daily = emptyList(),
            updatedAtMillis = System.currentTimeMillis(),
            rainChanceToday = 15,
            rainStartTime = null,
            rainEndTime = null,
            isRainingNow = false,
            currentRainfallMm = 0.0,
            cloudCoverPercent = 92,
            windDirectionDeg = 220,
            timezoneId = "Asia/Karachi",
            apiDataTimeLabel = "Dec 27, 2026 • 4:00 PM PKT",
            sourceName = "Open-Meteo",
        )
        val en = WeatherService.formatFocusedWeatherReply(cloudyDry, AppLanguage.ENGLISH, WeatherFocus.RAIN)
        assertTrue("Must explicitly say no rain right now: $en", en.contains("No rain right now", ignoreCase = true))
        assertTrue("Must mention cloud cover honestly: $en", en.contains("92%"))
        assertNoMarkdownSymbols(en)

        val ur = WeatherService.formatFocusedWeatherReply(cloudyDry, AppLanguage.URDU, WeatherFocus.RAIN)
        assertTrue("Urdu must explicitly say not raining: $ur", ur.contains("ابھی بارش نہیں ہو رہی"))
        assertNoMarkdownSymbols(ur)
    }

    @Test
    fun testLiveWeather_PakistanCities_Battagram_Swat_Mansehra_Peshawar_KahalBala() = runBlocking {
        // 1. Battagram live weather (Urdu rain + full 7-day + PKT + source + cloud cover + wind dir)
        val battagram = weatherService.findBestPlace("Battagram").getOrThrow()
        assertNotNull("Expected Battagram to be found!", battagram)
        val bWeather = weatherService.fetchWeather(
            battagram!!.name, battagram.region, battagram.latitude, battagram.longitude
        ).getOrThrow()
        assertEquals("Asia/Karachi", bWeather.timezoneId)
        assertTrue("Expected PKT timestamp: ${bWeather.apiDataTimeLabel}", bWeather.apiDataTimeLabel.contains("PKT"))
        assertEquals("Open-Meteo", bWeather.sourceName)
        assertTrue("Expected >= 12 hourly items", bWeather.hourly.size >= 12)
        assertEquals("Expected 7 daily forecast items", 7, bWeather.daily.size)
        val bRainUr = WeatherService.formatFocusedWeatherReply(bWeather, AppLanguage.URDU, WeatherFocus.RAIN)
        val bFullEn = WeatherService.formatFocusedWeatherReply(bWeather, AppLanguage.ENGLISH, WeatherFocus.FULL)
        assertNoMarkdownSymbols(bRainUr)
        assertNoMarkdownSymbols(bFullEn)
        assertTrue(bFullEn.contains("Open-Meteo"))
        assertTrue(bFullEn.contains("PKT"))
        println("=== LIVE BATTAGRAM (URDU RAIN) ===\n$bRainUr")
        println("=== LIVE BATTAGRAM (FULL) ===\n$bFullEn")

        // 2. Swat live weather (Roman Urdu rain check)
        val swat = weatherService.findBestPlace("Swat").getOrThrow()
        assertNotNull("Expected Swat to be found!", swat)
        val sWeather = weatherService.fetchWeather(
            swat!!.name, swat.region, swat.latitude, swat.longitude
        ).getOrThrow()
        val sRainRo = WeatherService.formatFocusedWeatherReply(sWeather, AppLanguage.ROMAN_URDU, WeatherFocus.RAIN)
        assertNoMarkdownSymbols(sRainRo)
        println("=== LIVE SWAT (ROMAN URDU RAIN) ===\n$sRainRo")

        // 3. Mansehra tomorrow forecast (Urdu)
        val mansehra = weatherService.findBestPlace("Mansehra").getOrThrow()
        assertNotNull("Expected Mansehra to be found!", mansehra)
        val mWeather = weatherService.fetchWeather(
            mansehra!!.name, mansehra.region, mansehra.latitude, mansehra.longitude
        ).getOrThrow()
        val mTomorrowUr = WeatherService.formatFocusedWeatherReply(mWeather, AppLanguage.URDU, WeatherFocus.TOMORROW)
        assertNoMarkdownSymbols(mTomorrowUr)
        println("=== LIVE MANSEHRA (TOMORROW URDU) ===\n$mTomorrowUr")

        // 4. Peshawar temperature (Urdu)
        val peshawar = weatherService.findBestPlace("Peshawar").getOrThrow()
        assertNotNull("Expected Peshawar to be found!", peshawar)
        val pWeather = weatherService.fetchWeather(
            peshawar!!.name, peshawar.region, peshawar.latitude, peshawar.longitude
        ).getOrThrow()
        val pTempUr = WeatherService.formatFocusedWeatherReply(pWeather, AppLanguage.URDU, WeatherFocus.TEMPERATURE)
        assertNoMarkdownSymbols(pTempUr)
        println("=== LIVE PESHAWAR (TEMP URDU) ===\n$pTempUr")

        // 5. Kahal Bala & Khal Bala spelling variant (exact village coordinates!)
        val kahalBala = weatherService.findBestPlace("Kahal Bala").getOrThrow()
        assertNotNull("Expected Kahal Bala to be found!", kahalBala)
        assertEquals(33.9361, kahalBala!!.latitude, 0.01)
        assertEquals(72.9675, kahalBala.longitude, 0.01)
        val khalBala = weatherService.findBestPlace("Khal Bala").getOrThrow()
        assertNotNull("Expected Khal Bala to resolve via spelling variant to Kahal Bala!", khalBala)
        assertEquals(33.9361, khalBala!!.latitude, 0.01)
        assertEquals(72.9675, khalBala.longitude, 0.01)

        // 6. Unmapped fake village -> MUST return null and ask for district / nearest city or map pin
        val missing = weatherService.findBestPlace("ZzqxFakeUnmappedVillage99").getOrThrow()
        assertNull("Must return null when exact village is missing", missing)
        val notFoundMsg = WeatherService.buildNotFoundMessage("ZzqxFakeUnmappedVillage99", AppLanguage.ENGLISH)
        assertNoMarkdownSymbols(notFoundMsg)
        assertTrue(notFoundMsg.contains("district", ignoreCase = true))
        assertTrue(notFoundMsg.contains("map pin screen", ignoreCase = true))
    }
}
