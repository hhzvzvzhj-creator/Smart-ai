package com.example.data.remote

import com.example.data.model.AppLanguage
import com.example.data.model.CityPreset
import com.example.data.model.DailyForecastItem
import com.example.data.model.HourlyForecastItem
import com.example.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

class WeatherService(
    private val client: OkHttpClient,
    private val openWeatherApiKey: String = "",
) {

    suspend fun fetchWeather(
        cityName: String,
        region: String,
        latitude: Double,
        longitude: Double,
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,cloud_cover,weather_code,wind_speed_10m,wind_direction_10m" +
                "&hourly=temperature_2m,precipitation_probability,precipitation,rain,cloud_cover,weather_code,wind_speed_10m,wind_direction_10m,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,precipitation_sum" +
                "&timezone=Asia%2FKarachi&forecast_days=7"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SmartAI-Android/1.0")
                .header("Cache-Control", "no-cache")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val primaryErr = IllegalStateException("Live weather data is temporarily unavailable (HTTP ${response.code}).")
                    return@withContext tryOpenWeatherBackup(cityName, region, latitude, longitude, primaryErr)
                }
                val body = response.body?.string()
                    ?: return@withContext tryOpenWeatherBackup(
                        cityName, region, latitude, longitude,
                        IllegalStateException("Empty live weather response."),
                    )
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val hourlyJson = json.getJSONObject("hourly")
                val dailyJson = json.getJSONObject("daily")

                val currentCode = current.optInt("weather_code", 0)
                val currentPrecipMm = current.optDouble("precipitation", 0.0)
                val currentRainMm = current.optDouble("rain", currentPrecipMm)
                val effectiveRainMm = maxOf(currentPrecipMm, currentRainMm)
                val currentCloudCover = current.optInt("cloud_cover", 0)
                val currentWindDirDeg = current.optInt("wind_direction_10m", 0)
                val currentTime = current.optString("time", "")
                val responseTz = json.optString("timezone", PAKISTAN_TIMEZONE_ID).ifBlank { PAKISTAN_TIMEZONE_ID }

                // Parse next 24 hours starting from current hour index in Asia/Karachi
                val hourlyTimes = hourlyJson.getJSONArray("time")
                val hourlyTemps = hourlyJson.getJSONArray("temperature_2m")
                val hourlyRainProb = hourlyJson.getJSONArray("precipitation_probability")
                val hourlyPrecipMm = hourlyJson.optJSONArray("precipitation")
                val hourlyRainOnlyMm = hourlyJson.optJSONArray("rain")
                val hourlyClouds = hourlyJson.optJSONArray("cloud_cover")
                val hourlyWind = hourlyJson.optJSONArray("wind_speed_10m")
                val hourlyWindDir = hourlyJson.optJSONArray("wind_direction_10m")
                val hourlyIsDay = hourlyJson.optJSONArray("is_day")
                val hourlyCodes = hourlyJson.getJSONArray("weather_code")

                var startIdx = 0
                if (currentTime.length >= 13) {
                    val hourPrefix = currentTime.substring(0, 13)
                    for (i in 0 until hourlyTimes.length()) {
                        if (hourlyTimes.optString(i).startsWith(hourPrefix)) {
                            startIdx = i
                            break
                        }
                    }
                }
                val hourlyList = mutableListOf<HourlyForecastItem>()
                val endIdx = minOf(startIdx + 24, hourlyTimes.length())
                for (i in startIdx until endIdx) {
                    val rawTime = hourlyTimes.optString(i)
                    val label = if (i == startIdx) "Now" else formatHourLabel(rawTime)
                    val hPrecip = maxOf(
                        hourlyPrecipMm?.optDouble(i, 0.0) ?: 0.0,
                        hourlyRainOnlyMm?.optDouble(i, 0.0) ?: 0.0,
                    )
                    hourlyList.add(
                        HourlyForecastItem(
                            timeLabel = label,
                            tempC = hourlyTemps.optDouble(i, 0.0),
                            precipitationProb = hourlyRainProb.optInt(i, 0),
                            weatherCode = hourlyCodes.optInt(i, 0),
                            precipitationMm = hPrecip,
                            cloudCoverPercent = hourlyClouds?.optInt(i, 0) ?: 0,
                            windSpeedKmh = hourlyWind?.optDouble(i, 0.0) ?: 0.0,
                            windDirectionDeg = hourlyWindDir?.optInt(i, 0) ?: 0,
                            isDay = (hourlyIsDay?.optInt(i, 1) ?: 1) == 1,
                        )
                    )
                }

                // Parse 7-day forecast
                val dailyDates = dailyJson.getJSONArray("time")
                val dailyMax = dailyJson.getJSONArray("temperature_2m_max")
                val dailyMin = dailyJson.getJSONArray("temperature_2m_min")
                val dailyRain = dailyJson.getJSONArray("precipitation_probability_max")
                val dailyPrecipSum = dailyJson.optJSONArray("precipitation_sum")
                val dailyCodes = dailyJson.getJSONArray("weather_code")
                val sunrises = dailyJson.getJSONArray("sunrise")
                val sunsets = dailyJson.getJSONArray("sunset")

                val dailyList = mutableListOf<DailyForecastItem>()
                for (i in 0 until dailyDates.length()) {
                    val rawDate = dailyDates.optString(i)
                    val dayLabel = when (i) {
                        0 -> "Today"
                        1 -> "Tomorrow"
                        else -> formatDayLabel(rawDate)
                    }
                    dailyList.add(
                        DailyForecastItem(
                            dayLabel = dayLabel,
                            minTempC = dailyMin.optDouble(i, 0.0),
                            maxTempC = dailyMax.optDouble(i, 0.0),
                            precipitationProb = dailyRain.optInt(i, 0),
                            weatherCode = dailyCodes.optInt(i, 0),
                            precipitationSumMm = dailyPrecipSum?.optDouble(i, 0.0) ?: 0.0,
                        )
                    )
                }

                val todaySunrise = if (sunrises.length() > 0) formatTimeOnly(sunrises.optString(0)) else "--:--"
                val todaySunset = if (sunsets.length() > 0) formatTimeOnly(sunsets.optString(0)) else "--:--"
                val currentRainProb = hourlyList.firstOrNull()?.precipitationProb ?: 0

                val todayDatePrefix = if (currentTime.length >= 10) currentTime.substring(0, 10) else ""
                var todayMaxHourlyProb = currentRainProb
                for (i in startIdx until hourlyTimes.length()) {
                    if (todayDatePrefix.isNotEmpty() && !hourlyTimes.optString(i).startsWith(todayDatePrefix)) break
                    todayMaxHourlyProb = maxOf(todayMaxHourlyProb, hourlyRainProb.optInt(i, 0))
                }
                val rainChanceToday = maxOf(
                    dailyList.firstOrNull()?.precipitationProb ?: 0,
                    todayMaxHourlyProb,
                )

                // Strict rain detection: NEVER say it is raining just because the sky is cloudy
                val isRainingNow = effectiveRainMm > 0.05 || isRainWeatherCode(currentCode)
                var rainStartIdx = if (isRainingNow) 0 else -1
                if (rainStartIdx == -1) {
                    for (i in 1 until hourlyList.size) {
                        val item = hourlyList[i]
                        if (item.precipitationMm >= 0.1 || item.precipitationProb >= 40 || isRainWeatherCode(item.weatherCode)) {
                            rainStartIdx = i
                            break
                        }
                    }
                }
                val rainStartTime: String? = when (rainStartIdx) {
                    -1 -> null
                    0 -> "Now"
                    else -> hourlyList[rainStartIdx].timeLabel
                }
                var rainEndTime: String? = null
                if (rainStartIdx >= 0) {
                    for (i in (rainStartIdx + 1) until hourlyList.size) {
                        val item = hourlyList[i]
                        val stillRainy = item.precipitationMm >= 0.05 || item.precipitationProb >= 35 || isRainWeatherCode(item.weatherCode)
                        if (!stillRainy) {
                            rainEndTime = item.timeLabel
                            break
                        }
                    }
                }

                val nowMillis = System.currentTimeMillis()
                val dataTimeLabel = formatPakistanDateTime(currentTime, nowMillis)

                Result.success(
                    WeatherSnapshot(
                        cityName = cityName,
                        region = region,
                        latitude = latitude,
                        longitude = longitude,
                        temperatureC = current.optDouble("temperature_2m", 0.0),
                        feelsLikeC = current.optDouble("apparent_temperature", 0.0),
                        humidity = current.optInt("relative_humidity_2m", 0),
                        windSpeedKmh = current.optDouble("wind_speed_10m", 0.0),
                        precipitationProb = currentRainProb,
                        weatherCode = currentCode,
                        conditionLabel = wmoCodeToDescription(currentCode),
                        isDay = current.optInt("is_day", 1) == 1,
                        sunrise = todaySunrise,
                        sunset = todaySunset,
                        hourly = hourlyList,
                        daily = dailyList,
                        updatedAtMillis = nowMillis,
                        rainChanceToday = rainChanceToday,
                        rainStartTime = rainStartTime,
                        rainEndTime = rainEndTime,
                        isRainingNow = isRainingNow,
                        currentRainfallMm = effectiveRainMm,
                        cloudCoverPercent = currentCloudCover,
                        windDirectionDeg = currentWindDirDeg,
                        timezoneId = responseTz,
                        apiDataTimeLabel = dataTimeLabel,
                        sourceName = "Open-Meteo",
                    )
                )
            }
        } catch (e: Exception) {
            tryOpenWeatherBackup(cityName, region, latitude, longitude, e)
        }
    }

    /**
     * Optional OpenWeather backup invoked strictly when Open-Meteo fails AND an API key is provided.
     * Never hardcodes keys and never fabricates data.
     */
    private fun tryOpenWeatherBackup(
        cityName: String,
        region: String,
        latitude: Double,
        longitude: Double,
        primaryError: Exception,
    ): Result<WeatherSnapshot> {
        val key = openWeatherApiKey.trim()
        if (key.isEmpty()) {
            return Result.failure(primaryError)
        }
        return try {
            val url = "https://api.openweathermap.org/data/2.5/weather" +
                "?lat=$latitude&lon=$longitude&units=metric&appid=$key"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SmartAI-Android/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(primaryError)
                }
                val body = response.body?.string() ?: return Result.failure(primaryError)
                val json = JSONObject(body)
                val main = json.getJSONObject("main")
                val wind = json.optJSONObject("wind")
                val clouds = json.optJSONObject("clouds")
                val rain = json.optJSONObject("rain")
                val sys = json.optJSONObject("sys")
                val weatherObj = json.optJSONArray("weather")?.optJSONObject(0)
                val owmId = weatherObj?.optInt("id", 800) ?: 800
                val mappedCode = openWeatherIdToWmo(owmId)
                val rain1hMm = rain?.optDouble("1h", 0.0) ?: 0.0
                val isRaining = rain1hMm > 0.05 || isRainWeatherCode(mappedCode)
                val nowMillis = System.currentTimeMillis()
                val pkFmt = SimpleDateFormat("h:mm a", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone(PAKISTAN_TIMEZONE_ID)
                }
                val sunriseStr = sys?.optLong("sunrise", 0L)?.takeIf { it > 0L }
                    ?.let { pkFmt.format(Date(it * 1000L)) } ?: "--:--"
                val sunsetStr = sys?.optLong("sunset", 0L)?.takeIf { it > 0L }
                    ?.let { pkFmt.format(Date(it * 1000L)) } ?: "--:--"
                Result.success(
                    WeatherSnapshot(
                        cityName = cityName,
                        region = region,
                        latitude = latitude,
                        longitude = longitude,
                        temperatureC = main.optDouble("temp", 0.0),
                        feelsLikeC = main.optDouble("feels_like", main.optDouble("temp", 0.0)),
                        humidity = main.optInt("humidity", 0),
                        windSpeedKmh = (wind?.optDouble("speed", 0.0) ?: 0.0) * 3.6,
                        precipitationProb = if (isRaining) 80 else 0,
                        weatherCode = mappedCode,
                        conditionLabel = wmoCodeToDescription(mappedCode),
                        isDay = true,
                        sunrise = sunriseStr,
                        sunset = sunsetStr,
                        hourly = emptyList(),
                        daily = emptyList(),
                        updatedAtMillis = nowMillis,
                        rainChanceToday = if (isRaining) 80 else 0,
                        rainStartTime = if (isRaining) "Now" else null,
                        rainEndTime = null,
                        isRainingNow = isRaining,
                        currentRainfallMm = rain1hMm,
                        cloudCoverPercent = clouds?.optInt("all", 0) ?: 0,
                        windDirectionDeg = wind?.optInt("deg", 0) ?: 0,
                        timezoneId = PAKISTAN_TIMEZONE_ID,
                        apiDataTimeLabel = formatPakistanDateTime("", nowMillis),
                        sourceName = "OpenWeather",
                    )
                )
            }
        } catch (_: Exception) {
            Result.failure(primaryError)
        }
    }

    /**
     * Exact-place geocoding pipeline for Pakistan cities and villages:
     * 1. Nominatim OpenStreetMap search API (countrycodes=pk)
     * 2. Photon geocoding API (filtered strictly to PK)
     * 3. Open-Meteo Geocoding API (PK first; global fallback only for exact non-PK cities)
     *
     * Automatically tries Roman-Urdu / Pakistani spelling variants (e.g., Kahal Bala <-> Khal Bala).
     * Strictly rejects unrelated fuzzy matches, bus stops, reservoirs, or nearby districts/cities.
     * Never substitutes a nearby place when the requested village is not found.
     */
    suspend fun searchCities(
        query: String,
        savedPins: List<CityPreset> = emptyList(),
    ): Result<List<CityPreset>> = withContext(Dispatchers.IO) {
        val cleaned = query.trim().replace(Regex("\\s+"), " ")
        if (cleaned.length < 2) return@withContext Result.success(emptyList())

        // 0. Always check permanently saved user map pins first
        findSavedPin(cleaned, savedPins)?.let { pin ->
            return@withContext Result.success(listOf(pin))
        }

        val variants = generateSpellingVariants(cleaned)
        val allowedNormKeys = variants.map { normalizePlaceKey(it) }.toSet()
        val allowedPhoneticKeys = variants.map { phoneticPlaceKey(it) }.toSet()

        try {
            var lastError: Exception? = null

            // 1. Nominatim OpenStreetMap search API with countrycodes=pk
            for (variant in variants) {
                val res = executeNominatimQuery(variant, allowedNormKeys, allowedPhoneticKeys)
                if (res.isFailure) {
                    lastError = res.exceptionOrNull() as? Exception
                    continue
                }
                val list = res.getOrDefault(emptyList())
                if (list.isNotEmpty()) {
                    return@withContext Result.success(list)
                }
            }

            // 2. Photon geocoding API (filtered strictly to PK settlements)
            for (variant in variants) {
                val res = executePhotonQuery(variant, allowedNormKeys, allowedPhoneticKeys)
                if (res.isFailure) {
                    lastError = res.exceptionOrNull() as? Exception
                    continue
                }
                val list = res.getOrDefault(emptyList())
                if (list.isNotEmpty()) {
                    return@withContext Result.success(list)
                }
            }

            // 3. Open-Meteo Geocoding API (PK strict matches first, global exact city fallback)
            for (variant in variants) {
                val res = executeOpenMeteoGeocodeQuery(
                    name = variant,
                    count = 12,
                    allowedNormKeys = allowedNormKeys,
                    allowedPhoneticKeys = allowedPhoneticKeys,
                    pkOnly = true,
                )
                if (res.isFailure) {
                    lastError = res.exceptionOrNull() as? Exception
                    continue
                }
                val list = res.getOrDefault(emptyList())
                if (list.isNotEmpty()) {
                    return@withContext Result.success(list)
                }
            }

            // Global exact city fallback (e.g. London, Dubai) via Open-Meteo only
            val globalRes = executeOpenMeteoGeocodeQuery(
                name = cleaned,
                count = 8,
                allowedNormKeys = allowedNormKeys,
                allowedPhoneticKeys = allowedPhoneticKeys,
                pkOnly = false,
            )
            if (globalRes.isSuccess) {
                val globalList = globalRes.getOrDefault(emptyList())
                if (globalList.isNotEmpty()) {
                    return@withContext Result.success(globalList)
                }
            } else {
                lastError = globalRes.exceptionOrNull() as? Exception
            }

            if (lastError != null) {
                Result.failure(lastError)
            } else {
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun findBestPlace(
        query: String,
        savedPins: List<CityPreset> = emptyList(),
    ): Result<CityPreset?> {
        val cleaned = query.trim().replace(Regex("\\s+"), " ")
        findSavedPin(cleaned, savedPins)?.let { return Result.success(it) }

        return searchCities(cleaned, savedPins).map { list ->
            val qNorm = normalizePlaceKey(cleaned)
            val variants = generateSpellingVariants(cleaned)
            val qPhon = phoneticPlaceKey(cleaned)
            list.firstOrNull {
                normalizePlaceKey(it.name) == qNorm && it.region.contains("Pakistan", ignoreCase = true)
            } ?: list.firstOrNull {
                it.region.contains("Pakistan", ignoreCase = true) &&
                    (variants.any { v -> normalizePlaceKey(v) == normalizePlaceKey(it.name) } ||
                        phoneticPlaceKey(it.name) == qPhon)
            } ?: list.firstOrNull {
                normalizePlaceKey(it.name) == qNorm
            } ?: list.firstOrNull()
        }
    }

    private fun executeNominatimQuery(
        name: String,
        allowedNormKeys: Set<String>,
        allowedPhoneticKeys: Set<String>,
    ): Result<List<CityPreset>> {
        return try {
            val encoded = URLEncoder.encode(name, "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search" +
                "?q=$encoded&format=jsonv2&countrycodes=pk&limit=8&addressdetails=1&accept-language=en"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", NOMINATIM_USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("Nominatim search failed (HTTP ${response.code}).")
                    )
                }
                val body = response.body?.string() ?: return Result.success(emptyList())
                val results = JSONArray(body)
                val ranked = mutableListOf<Pair<Double, CityPreset>>()
                val seen = mutableSetOf<String>()

                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val category = obj.optString("category", "")
                    val type = obj.optString("type", "")
                    val addressType = obj.optString("addresstype", "")
                    val address = obj.optJSONObject("address")
                    val countryCode = address?.optString("country_code", "") ?: ""
                    if (countryCode.isNotBlank() && !countryCode.equals("pk", ignoreCase = true)) continue

                    // Accept genuine settlements (and administrative towns/cities, not roads/bus stops/water)
                    val isSettlement = category.equals("place", ignoreCase = true) &&
                        type.lowercase(Locale.US) in SETTLEMENT_TYPES
                    val isAdminSettlement = category.equals("boundary", ignoreCase = true) &&
                        addressType.lowercase(Locale.US) in setOf("city", "town", "village", "municipality")
                    if (!isSettlement && !isAdminSettlement) continue

                    val placeName = obj.optString("name", "").trim()
                    val addrCandidate = listOfNotNull(
                        address?.optString("village"),
                        address?.optString("town"),
                        address?.optString("city"),
                        address?.optString("suburb"),
                        address?.optString("hamlet"),
                        address?.optString("locality"),
                    ).firstOrNull { it.isNotBlank() }.orEmpty().trim()
                    val candidateName = placeName.ifBlank { addrCandidate }
                    if (candidateName.isBlank()) continue

                    if (!isExactPlaceMatch(candidateName, allowedNormKeys, allowedPhoneticKeys) &&
                        !isExactPlaceMatch(addrCandidate, allowedNormKeys, allowedPhoneticKeys)
                    ) continue

                    val lat = obj.optString("lat", "").toDoubleOrNull() ?: obj.optDouble("lat", Double.NaN)
                    val lon = obj.optString("lon", "").toDoubleOrNull() ?: obj.optDouble("lon", Double.NaN)
                    if (lat.isNaN() || lon.isNaN()) continue

                    val tehsil = address?.optString("municipality", "")
                        ?.ifBlank { address.optString("subdistrict", "") }
                        .orEmpty()
                    val district = address?.optString("county", "")
                        ?.ifBlank { address.optString("district", "") }
                        .orEmpty()
                    val state = address?.optString("state", "").orEmpty()
                    val region = listOf(tehsil, district, state, "Pakistan")
                        .filter { it.isNotBlank() && !it.equals(candidateName, ignoreCase = true) }
                        .distinct()
                        .joinToString(", ")

                    val dedupKey = "${normalizePlaceKey(candidateName)}_${"%.3f".format(Locale.US, lat)}_${"%.3f".format(Locale.US, lon)}"
                    if (!seen.add(dedupKey)) continue

                    val importance = obj.optDouble("importance", 0.0)
                    val typeBoost = when (type.lowercase(Locale.US)) {
                        "city" -> 3.0
                        "town" -> 2.2
                        "village" -> 1.8
                        "suburb", "hamlet", "locality" -> 1.5
                        else -> 1.0
                    }
                    ranked.add(
                        (typeBoost + importance) to CityPreset(
                            name = candidateName,
                            region = region.ifBlank { "Pakistan" },
                            latitude = lat,
                            longitude = lon,
                        )
                    )
                }

                Result.success(ranked.sortedByDescending { it.first }.map { it.second })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executePhotonQuery(
        name: String,
        allowedNormKeys: Set<String>,
        allowedPhoneticKeys: Set<String>,
    ): Result<List<CityPreset>> {
        return try {
            val encoded = URLEncoder.encode(name, "UTF-8")
            val url = "https://photon.komoot.io/api/?q=$encoded&limit=8&lang=en"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", NOMINATIM_USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("Photon search failed (HTTP ${response.code}).")
                    )
                }
                val body = response.body?.string() ?: return Result.success(emptyList())
                val json = JSONObject(body)
                val features = json.optJSONArray("features") ?: return Result.success(emptyList())
                val ranked = mutableListOf<Pair<Double, CityPreset>>()
                val seen = mutableSetOf<String>()

                for (i in 0 until features.length()) {
                    val feature = features.optJSONObject(i) ?: continue
                    val props = feature.optJSONObject("properties") ?: continue
                    val countryCode = props.optString("countrycode", "")
                    if (!countryCode.equals("PK", ignoreCase = true)) continue

                    val osmKey = props.optString("osm_key", "")
                    val osmValue = props.optString("osm_value", "")
                    if (!osmKey.equals("place", ignoreCase = true) ||
                        osmValue.lowercase(Locale.US) !in SETTLEMENT_TYPES
                    ) continue

                    val candidateName = props.optString("name", "").trim()
                    if (candidateName.isBlank()) continue
                    if (!isExactPlaceMatch(candidateName, allowedNormKeys, allowedPhoneticKeys)) continue

                    val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                    if (coords.length() < 2) continue
                    val lon = coords.optDouble(0, Double.NaN)
                    val lat = coords.optDouble(1, Double.NaN)
                    if (lat.isNaN() || lon.isNaN()) continue

                    val county = props.optString("county", "")
                    val state = props.optString("state", "")
                    val region = listOf(county, state, "Pakistan")
                        .filter { it.isNotBlank() && !it.equals(candidateName, ignoreCase = true) }
                        .distinct()
                        .joinToString(", ")

                    val dedupKey = "${normalizePlaceKey(candidateName)}_${"%.3f".format(Locale.US, lat)}_${"%.3f".format(Locale.US, lon)}"
                    if (!seen.add(dedupKey)) continue

                    val score = when (osmValue.lowercase(Locale.US)) {
                        "city" -> 3.0
                        "town" -> 2.2
                        "village" -> 1.8
                        else -> 1.4
                    }
                    ranked.add(
                        score to CityPreset(
                            name = candidateName,
                            region = region.ifBlank { "Pakistan" },
                            latitude = lat,
                            longitude = lon,
                        )
                    )
                }

                Result.success(ranked.sortedByDescending { it.first }.map { it.second })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeOpenMeteoGeocodeQuery(
        name: String,
        count: Int,
        allowedNormKeys: Set<String>,
        allowedPhoneticKeys: Set<String>,
        pkOnly: Boolean,
    ): Result<List<CityPreset>> {
        return try {
            val encoded = URLEncoder.encode(name, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=$count&language=en&format=json"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", NOMINATIM_USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("City search failed (HTTP ${response.code}).")
                    )
                }
                val body = response.body?.string() ?: return Result.success(emptyList())
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return Result.success(emptyList())
                val pkList = mutableListOf<CityPreset>()
                val otherList = mutableListOf<CityPreset>()

                for (i in 0 until results.length()) {
                    val obj = results.getJSONObject(i)
                    val candidateName = obj.optString("name", "").trim()
                    if (!isExactPlaceMatch(candidateName, allowedNormKeys, allowedPhoneticKeys)) continue

                    val countryCode = obj.optString("country_code", "")
                    val isPk = countryCode.equals("PK", ignoreCase = true)
                    if (pkOnly && !isPk) continue

                    val admin2 = obj.optString("admin2", "")
                    val admin1 = obj.optString("admin1", "")
                    val country = obj.optString("country", "")
                    val region = listOf(admin2, admin1, country)
                        .filter { it.isNotBlank() && !it.equals(candidateName, ignoreCase = true) }
                        .distinct()
                        .joinToString(", ")

                    val preset = CityPreset(
                        name = candidateName,
                        region = region.ifBlank { if (isPk) "Pakistan" else "Global" },
                        latitude = obj.optDouble("latitude"),
                        longitude = obj.optDouble("longitude"),
                    )
                    if (isPk) {
                        pkList.add(preset)
                    } else {
                        otherList.add(preset)
                    }
                }
                Result.success(if (pkOnly) pkList else (pkList + otherList))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun formatHourLabel(iso: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
            val date = parser.parse(iso) ?: return iso.takeLast(5)
            SimpleDateFormat("h a", Locale.US).format(date)
        } catch (_: Exception) {
            iso.takeLast(5)
        }
    }

    private fun formatTimeOnly(iso: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
            val date = parser.parse(iso) ?: return iso.takeLast(5)
            SimpleDateFormat("h:mm a", Locale.US).format(date)
        } catch (_: Exception) {
            iso.takeLast(5)
        }
    }

    private fun formatDayLabel(iso: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(iso) ?: return iso
            SimpleDateFormat("EEE", Locale.US).format(date)
        } catch (_: Exception) {
            iso
        }
    }

    companion object {
        const val NOMINATIM_USER_AGENT = "SmartAI-Android/1.0 (weather-place-lookup)"
        const val PAKISTAN_TIMEZONE_ID = "Asia/Karachi"

        fun formatPakistanDateTime(apiIso: String, fallbackMillis: Long): String {
            val tz = TimeZone.getTimeZone(PAKISTAN_TIMEZONE_ID)
            if (apiIso.length >= 16) {
                runCatching {
                    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply { timeZone = tz }
                    val parsed = parser.parse(apiIso.substring(0, 16))
                    if (parsed != null) {
                        val out = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).apply { timeZone = tz }
                        return "${out.format(parsed)} PKT"
                    }
                }
            }
            val out = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).apply { timeZone = tz }
            return "${out.format(Date(fallbackMillis))} PKT"
        }

        fun windDirectionCompass(degrees: Int): String {
            val norm = ((degrees % 360) + 360) % 360
            return when {
                norm < 23 || norm >= 338 -> "N"
                norm < 68 -> "NE"
                norm < 113 -> "E"
                norm < 158 -> "SE"
                norm < 203 -> "S"
                norm < 248 -> "SW"
                norm < 293 -> "W"
                else -> "NW"
            }
        }

        fun windDirectionUrdu(degrees: Int): String = when (windDirectionCompass(degrees)) {
            "N" -> "شمال"
            "NE" -> "شمال مشرق"
            "E" -> "مشرق"
            "SE" -> "جنوب مشرق"
            "S" -> "جنوب"
            "SW" -> "جنوب مغرب"
            "W" -> "مغرب"
            else -> "شمال مغرب"
        }

        fun openWeatherIdToWmo(id: Int): Int = when (id) {
            in 200..232 -> 95
            in 300..321 -> 51
            500, 520 -> 61
            501, 521 -> 63
            in 502..531 -> 65
            in 600..622 -> 73
            in 701..781 -> 45
            800 -> 0
            801 -> 1
            802 -> 2
            803, 804 -> 3
            else -> 2
        }

        private val SETTLEMENT_TYPES = setOf(
            "city", "town", "village", "hamlet", "suburb", "locality",
            "neighbourhood", "quarter", "isolated_dwelling", "farm",
        )

        fun normalizePlaceKey(value: String): String =
            value.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

        /**
         * Deterministic Roman-Urdu / Pakistani transliteration key so e.g.
         * "Khal Bala" and "Kahal Bala" match identically without matching unrelated villages.
         */
        fun phoneticPlaceKey(value: String): String {
            val words = normalizePlaceKey(value).split(" ").filter { it.isNotBlank() }
            return words.joinToString(" ") { w ->
                var s = w
                s = s.replace("kah", "kh")
                s = s.replace("kh", "k")
                s = s.replace("ph", "f")
                s = s.replace("q", "k")
                s = s.replace("w", "v")
                s = s.replace("aa", "a")
                s = s.replace("ee", "i")
                s = s.replace("oo", "u")
                s = s.replace("ou", "u")
                s = s.replace(Regex("(.)\\1+"), "$1")
                s
            }
        }

        fun isExactPlaceMatch(
            candidateName: String,
            allowedNormKeys: Set<String>,
            allowedPhoneticKeys: Set<String>,
        ): Boolean {
            if (candidateName.isBlank()) return false
            val norm = normalizePlaceKey(candidateName)
            if (norm.isBlank()) return false
            if (norm in allowedNormKeys) return true
            val phon = phoneticPlaceKey(candidateName)
            return phon.isNotBlank() && phon in allowedPhoneticKeys
        }

        fun findSavedPin(query: String, savedPins: List<CityPreset>): CityPreset? {
            if (savedPins.isEmpty()) return null
            val cleaned = WeatherChatHelper.normalizeQueryForGeocoding(query)
            val variants = generateSpellingVariants(cleaned)
            val allowedNorm = variants.map { normalizePlaceKey(it) }.toSet()
            val allowedPhon = variants.map { phoneticPlaceKey(it) }.toSet()
            return savedPins.firstOrNull { pin ->
                isExactPlaceMatch(pin.name, allowedNorm, allowedPhon)
            }
        }

        /**
         * Automatically generates realistic Pakistani / Roman-Urdu spelling variants while
         * keeping full multi-word place names intact so we never accidentally match a different town.
         */
        fun generateSpellingVariants(query: String): List<String> {
            val cleaned = query.trim().replace(Regex("\\s+"), " ")
            if (cleaned.isEmpty()) return emptyList()

            val variants = linkedSetOf(cleaned)
            val words = cleaned.split(" ").filter { it.isNotBlank() }

            // Word-level Roman-Urdu spelling swaps
            val wordVariants = words.map { word ->
                val list = linkedSetOf(word)
                val lower = word.lowercase(Locale.US)
                if (lower.startsWith("kh") && lower.length > 2) {
                    list.add("Kah" + word.substring(2))
                }
                if (lower.startsWith("kah") && lower.length > 3) {
                    list.add("Kh" + word.substring(3))
                }
                if (lower.contains("aa")) list.add(lower.replace("aa", "a"))
                if (lower.contains("ee")) list.add(lower.replace("ee", "i"))
                if (lower.contains("oo")) list.add(lower.replace("oo", "u"))
                if (lower.contains("ph")) list.add(lower.replace("ph", "f"))
                if (lower.contains("f")) list.add(lower.replace("f", "ph"))
                if (lower.contains("q")) list.add(lower.replace("q", "k"))
                if (lower.contains("w")) list.add(lower.replace("w", "v"))
                if (lower.contains("payin")) list.add(lower.replace("payin", "pain"))
                if (lower.contains("pain")) list.add(lower.replace("pain", "payin"))
                if (lower.contains("chh")) list.add(lower.replace("chh", "ch"))
                if (lower.contains("tt")) list.add(lower.replace("tt", "t"))
                if (lower.contains("ll")) list.add(lower.replace("ll", "l"))
                list.toList()
            }

            // Build full-name combinations prioritizing first word swaps (e.g., Khal Bala -> Kahal Bala)
            for (idx in words.indices) {
                for (alt in wordVariants[idx]) {
                    if (alt.equals(words[idx], ignoreCase = true)) continue
                    val rebuilt = words.toMutableList()
                    rebuilt[idx] = alt
                    variants.add(rebuilt.joinToString(" "))
                    if (variants.size >= 8) break
                }
                if (variants.size >= 8) break
            }

            if (cleaned.contains(" ") && variants.size < 8) {
                variants.add(cleaned.replace(" ", "-"))
            }
            if (cleaned.contains("-") && variants.size < 8) {
                variants.add(cleaned.replace("-", " "))
            }
            return variants.toList().take(8)
        }

        fun isRainWeatherCode(code: Int): Boolean =
            code in setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)

        fun wmoCodeToDescription(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Light Drizzle"
            56, 57 -> "Freezing Drizzle"
            61 -> "Light Rain"
            63 -> "Moderate Rain"
            65 -> "Heavy Rain"
            66, 67 -> "Freezing Rain"
            71, 73, 75 -> "Snowfall"
            77 -> "Snow Grains"
            80, 81, 82 -> "Rain Showers"
            85, 86 -> "Snow Showers"
            95 -> "Thunderstorm"
            96, 99 -> "Thunderstorm w/ Hail"
            else -> "Variable Sky"
        }

        fun wmoCodeToUrdu(code: Int): String = when (code) {
            0 -> "صاف آسمان"
            1 -> "زیادہ تر صاف"
            2 -> "جزوی ابر آلود"
            3 -> "مکمل ابر آلود"
            45, 48 -> "دھند"
            51, 53, 55 -> "ہلکی بوندا باندی"
            56, 57 -> "منجمد بوندا باندی"
            61 -> "ہلکی بارش"
            63 -> "معتدل بارش"
            65 -> "تیز بارش"
            66, 67 -> "منجمد بارش"
            71, 73, 75 -> "برفباری"
            77 -> "برف کے دانے"
            80, 81, 82 -> "بارش کی بوچھاڑ"
            85, 86 -> "برف کی بوچھاڑ"
            95 -> "گرج چمک کے ساتھ طوفان"
            96, 99 -> "گرج چمک اور ژالہ باری"
            else -> "بدلتا ہوا موسم"
        }

        fun wmoCodeToRomanUrdu(code: Int): String = when (code) {
            0 -> "Saaf Aasman"
            1 -> "Zyada tar Saaf"
            2 -> "Halkay Baadal"
            3 -> "Gehray Baadal"
            45, 48 -> "Dhund"
            51, 53, 55 -> "Halki Boonda Baandi"
            56, 57 -> "Thandi Boonda Baandi"
            61 -> "Halki Baarish"
            63 -> "Darmiyani Baarish"
            65 -> "Tez Baarish"
            66, 67 -> "Thandi Baarish"
            71, 73, 75 -> "Barfbari"
            77 -> "Barf ke Daanay"
            80, 81, 82 -> "Baarish ki Bochar"
            85, 86 -> "Barf ki Bochar"
            95 -> "Garaj Chamak wala Toofan"
            96, 99 -> "Toofan aur Jhalabari"
            else -> "Badalta hua Mausam"
        }

        fun localizedCondition(code: Int, language: AppLanguage): String = when (language) {
            AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> wmoCodeToUrdu(code)
            AppLanguage.ROMAN_URDU -> wmoCodeToRomanUrdu(code)
            else -> wmoCodeToDescription(code)
        }

        fun buildWeatherAdvice(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val isStorm = snapshot.weatherCode in setOf(95, 96, 99)
            val needsUmbrella = snapshot.isRainingNow || snapshot.rainChanceToday >= 40
            val isCold = snapshot.temperatureC <= 14.0 || snapshot.feelsLikeC <= 13.0
            val isHot = snapshot.temperatureC >= 32.0 || snapshot.feelsLikeC >= 34.0
            val isWindy = snapshot.windSpeedKmh >= 30.0
            val isFoggy = snapshot.weatherCode in setOf(45, 48)

            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> buildString {
                    if (isStorm) append("گرج چمک کے طوفان کا امکان ہے، بلا ضرورت باہر نہ نکلیں۔ ")
                    if (needsUmbrella) append("چھتری اپنے ساتھ رکھیں۔ ")
                    if (isCold) append("گرم کپڑے اور جیکٹ پہنیں۔ ")
                    if (isHot) append("ہلکے کپڑے پہنیں اور زیادہ پانی پئیں۔ ")
                    if (isWindy) append("تیز ہوا چل رہی ہے، سفر میں احتیاط کریں۔ ")
                    if (isFoggy) append("دھند ہے، گاڑی آہستہ اور فوگ لائٹس کے ساتھ چلائیں۔ ")
                    if (isEmpty()) append("موسم خوشگوار ہے، باہر کے کاموں کے لیے اچھا وقت ہے۔")
                }.trim()

                AppLanguage.ROMAN_URDU -> buildString {
                    if (isStorm) append("Garaj chamak ke toofan ka imkaan hai, ehtiyat karein aur mehfooz jagah rahein. ")
                    if (needsUmbrella) append("Chhatri (umbrella) apne saath rakhein. ")
                    if (isCold) append("Garam kapray aur jacket pehnein. ")
                    if (isHot) append("Halkay kapray pehnein aur pani zyada piyein. ")
                    if (isWindy) append("Tez hawa chal rahi hai, safar mein ehtiyat karein. ")
                    if (isFoggy) append("Dhund hai, drive karte waqt aahista aur fog lights on rakhein. ")
                    if (isEmpty()) append("Mausam khushgawar hai, bahar ke kaamon ke liye acha waqt hai.")
                }.trim()

                else -> buildString {
                    if (isStorm) append("Thunderstorm alert — stay indoors when possible. ")
                    if (needsUmbrella) append("Carry an umbrella today. ")
                    if (isCold) append("Wear warm clothes or a jacket. ")
                    if (isHot) append("Wear light clothes and stay hydrated. ")
                    if (isWindy) append("Gusty winds — take care while traveling. ")
                    if (isFoggy) append("Foggy visibility — drive cautiously. ")
                    if (isEmpty()) append("Pleasant weather for outdoor activities.")
                }.trim()
            }
        }

        fun formatRainStart(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val start = snapshot.rainStartTime
            val end = snapshot.rainEndTime
            val mmText = String.format(Locale.US, "%.1f", snapshot.currentRainfallMm)
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> when {
                    snapshot.isRainingNow && end != null ->
                        "ابھی بارش ہو رہی ہے ($mmText mm)، تقریباً $end تک رک سکتی ہے"
                    snapshot.isRainingNow ->
                        "ابھی بارش ہو رہی ہے ($mmText mm)"
                    start != null && end != null ->
                        "تقریباً $start سے $end تک بارش متوقع ہے"
                    start != null ->
                        "تقریباً $start پر بارش شروع ہو سکتی ہے"
                    else ->
                        "اگلے 24 گھنٹوں میں بارش کا خاص امکان نہیں"
                }
                AppLanguage.ROMAN_URDU -> when {
                    snapshot.isRainingNow && end != null ->
                        "Abhi barish ho rahi hai ($mmText mm), taqreeban $end tak ruk sakti hai"
                    snapshot.isRainingNow ->
                        "Abhi barish ho rahi hai ($mmText mm)"
                    start != null && end != null ->
                        "Taqreeban $start se $end tak barish mutawaqqe hai"
                    start != null ->
                        "Taqreeban $start par barish shuru ho sakti hai"
                    else ->
                        "Agle 24 ghanton mein barish ka khaas imkaan nahi"
                }
                else -> when {
                    snapshot.isRainingNow && end != null ->
                        "Raining now ($mmText mm), expected to ease around $end"
                    snapshot.isRainingNow ->
                        "Raining right now ($mmText mm)"
                    start != null && end != null ->
                        "Expected from about $start to $end"
                    start != null ->
                        "May start around $start"
                    else ->
                        "No significant rain expected in next 24 hours"
                }
            }
        }

        fun stripMarkdownSymbols(text: String): String =
            text.replace(Regex("(?m)^#{1,6}\\s*"), "")
                .replace("**", "")
                .replace("__", "")
                .replace("*", "")
                .replace("_", "")
                .replace("`", "")
                .trim()

        fun formatFocusedWeatherReply(
            snapshot: WeatherSnapshot,
            language: AppLanguage,
            focus: WeatherFocus,
        ): String {
            val raw = when (focus) {
                WeatherFocus.RAIN -> formatRainOnly(snapshot, language)
                WeatherFocus.TEMPERATURE -> formatTemperatureOnly(snapshot, language)
                WeatherFocus.WIND -> formatWindOnly(snapshot, language)
                WeatherFocus.HUMIDITY -> formatHumidityOnly(snapshot, language)
                WeatherFocus.SUNRISE_SUNSET -> formatSunOnly(snapshot, language)
                WeatherFocus.TOMORROW -> formatTomorrowOnly(snapshot, language)
                WeatherFocus.FULL -> formatDetailedWeatherReport(snapshot, language)
            }
            return stripMarkdownSymbols(raw)
        }

        private fun formatRainOnly(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val chance = snapshot.rainChanceToday
            val willRain = snapshot.isRainingNow || chance >= 40
            val start = snapshot.rainStartTime
            val end = snapshot.rainEndTime
            val mm = String.format(Locale.US, "%.1f", snapshot.currentRainfallMm)
            val updated = snapshot.apiDataTimeLabel.ifBlank { formatPakistanDateTime("", snapshot.updatedAtMillis) }
            val cloudyButDry = !snapshot.isRainingNow && snapshot.cloudCoverPercent >= 60
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> when {
                    snapshot.isRainingNow && end != null ->
                        "جی ہاں، ${snapshot.cityName} میں ابھی بارش ہو رہی ہے ($mm mm)، امکان $chance فیصد ہے۔ متوقع اختتام: $end۔ ($updated • ${snapshot.sourceName})"
                    snapshot.isRainingNow ->
                        "جی ہاں، ${snapshot.cityName} میں ابھی بارش ہو رہی ہے ($mm mm)، امکان $chance فیصد ہے۔ ($updated • ${snapshot.sourceName})"
                    willRain && start != null && end != null ->
                        "ابھی بارش نہیں ہو رہی ($mm mm)، لیکن آج بارش کا امکان $chance فیصد ہے۔ متوقع وقت: $start سے $end تک۔ ($updated • ${snapshot.sourceName})"
                    willRain && start != null ->
                        "ابھی بارش نہیں ہو رہی ($mm mm)، لیکن آج بارش کا امکان $chance فیصد ہے (تقریباً $start سے)۔ ($updated • ${snapshot.sourceName})"
                    willRain ->
                        "ابھی بارش نہیں ہو رہی ($mm mm)، آج بارش کا امکان $chance فیصد ہے۔ ($updated • ${snapshot.sourceName})"
                    cloudyButDry ->
                        "نہیں، بادل ضرور ہیں (${snapshot.cloudCoverPercent}%) لیکن ابھی بارش نہیں ہو رہی ($mm mm)۔ آج امکان صرف $chance فیصد ہے۔ ($updated • ${snapshot.sourceName})"
                    else ->
                        "نہیں، ${snapshot.cityName} میں ابھی بارش نہیں ہو رہی ($mm mm) اور آج امکان صرف $chance فیصد ہے۔ ($updated • ${snapshot.sourceName})"
                }
                AppLanguage.ROMAN_URDU -> when {
                    snapshot.isRainingNow && end != null ->
                        "Haan, ${snapshot.cityName} mein abhi barish ho rahi hai ($mm mm), chance $chance percent hai. Khatam hone ka waqt: $end. ($updated • ${snapshot.sourceName})"
                    snapshot.isRainingNow ->
                        "Haan, ${snapshot.cityName} mein abhi barish ho rahi hai ($mm mm), chance $chance percent hai. ($updated • ${snapshot.sourceName})"
                    willRain && start != null && end != null ->
                        "Abhi barish nahi ho rahi ($mm mm), lekin aaj chance $chance percent hai. Mutawaqqe waqt: $start se $end. ($updated • ${snapshot.sourceName})"
                    willRain && start != null ->
                        "Abhi barish nahi ho rahi ($mm mm), lekin aaj barish lage gi (taqreeban $start se), chance $chance percent hai. ($updated • ${snapshot.sourceName})"
                    willRain ->
                        "Abhi barish nahi ho rahi ($mm mm), aaj barish lage gi, chance $chance percent hai. ($updated • ${snapshot.sourceName})"
                    cloudyButDry ->
                        "Nahi, badal zaroor hain (${snapshot.cloudCoverPercent}%) lekin barish nahi ho rahi ($mm mm). Chance sirf $chance percent hai. ($updated • ${snapshot.sourceName})"
                    else ->
                        "Nahi, ${snapshot.cityName} mein barish nahi lage gi, chance $chance percent hai ($mm mm). ($updated • ${snapshot.sourceName})"
                }
                else -> when {
                    snapshot.isRainingNow && end != null ->
                        "Yes, it is raining now in ${snapshot.cityName} ($mm mm), chance $chance%, expected to ease around $end. ($updated • ${snapshot.sourceName})"
                    snapshot.isRainingNow ->
                        "Yes, it is raining now in ${snapshot.cityName} ($mm mm), chance $chance%. ($updated • ${snapshot.sourceName})"
                    willRain && start != null && end != null ->
                        "Not raining right now ($mm mm), but rain is forecast today ($chance%), expected from $start to $end. ($updated • ${snapshot.sourceName})"
                    willRain && start != null ->
                        "Not raining right now ($mm mm), but rain is likely around $start ($chance% chance). ($updated • ${snapshot.sourceName})"
                    willRain ->
                        "Not raining right now ($mm mm), rain chance today is $chance%. ($updated • ${snapshot.sourceName})"
                    cloudyButDry ->
                        "No rain right now ($mm mm) despite ${snapshot.cloudCoverPercent}% cloud cover. Rain chance today is $chance%. ($updated • ${snapshot.sourceName})"
                    else ->
                        "No rain expected today in ${snapshot.cityName} ($mm mm now, chance $chance%). ($updated • ${snapshot.sourceName})"
                }
            }
        }

        private fun formatTemperatureOnly(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val temp = snapshot.temperatureC.roundToInt()
            val feels = snapshot.feelsLikeC.roundToInt()
            val updated = snapshot.apiDataTimeLabel.ifBlank { formatPakistanDateTime("", snapshot.updatedAtMillis) }
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                    "${snapshot.cityName} میں ابھی درجہ حرارت $temp ڈگری ہے (محسوس $feels ڈگری)۔ ($updated • ${snapshot.sourceName})"
                AppLanguage.ROMAN_URDU ->
                    "${snapshot.cityName} mein abhi $temp degree hai (mehsoos $feels degree). ($updated • ${snapshot.sourceName})"
                else ->
                    "Current temperature in ${snapshot.cityName} is $temp°C (feels like $feels°C). ($updated • ${snapshot.sourceName})"
            }
        }

        private fun formatWindOnly(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val wind = snapshot.windSpeedKmh.roundToInt()
            val dirEn = windDirectionCompass(snapshot.windDirectionDeg)
            val dirUr = windDirectionUrdu(snapshot.windDirectionDeg)
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> "ہوا کی رفتار $wind کلومیٹر فی گھنٹہ ہے (سمت: $dirUr)۔"
                AppLanguage.ROMAN_URDU -> "Hawa ki raftaar $wind km/h hai (direction: $dirEn)."
                else -> "Wind speed is $wind km/h ($dirEn)."
            }
        }

        private fun formatHumidityOnly(snapshot: WeatherSnapshot, language: AppLanguage): String {
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> "ہوا میں نمی ${snapshot.humidity} فیصد ہے اور بادل ${snapshot.cloudCoverPercent} فیصد ہیں۔"
                AppLanguage.ROMAN_URDU -> "Nami ${snapshot.humidity} percent hai aur badal ${snapshot.cloudCoverPercent} percent hain."
                else -> "Humidity is ${snapshot.humidity}% with ${snapshot.cloudCoverPercent}% cloud cover."
            }
        }

        private fun formatSunOnly(snapshot: WeatherSnapshot, language: AppLanguage): String {
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> "طلوع آفتاب ${snapshot.sunrise} اور غروب آفتاب ${snapshot.sunset}۔"
                AppLanguage.ROMAN_URDU -> "Suraj ${snapshot.sunrise} ko niklega aur ${snapshot.sunset} ko doobega."
                else -> "Sunrise is ${snapshot.sunrise} and sunset is ${snapshot.sunset}."
            }
        }

        private fun formatTomorrowOnly(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val tomorrow = snapshot.daily.getOrNull(1) ?: return formatDetailedWeatherReport(snapshot, language)
            val cond = localizedCondition(tomorrow.weatherCode, language)
            val min = tomorrow.minTempC.roundToInt()
            val max = tomorrow.maxTempC.roundToInt()
            val rain = tomorrow.precipitationProb
            val rainMm = String.format(Locale.US, "%.1f", tomorrow.precipitationSumMm)
            return when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                    "کل کی پیشگوئی (${snapshot.cityName}): $cond، کم از کم $min ڈگری اور زیادہ سے زیادہ $max ڈگری۔ بارش کا امکان $rain فیصد (متوقع مقدار $rainMm mm)۔ ماخذ: ${snapshot.sourceName}"
                AppLanguage.ROMAN_URDU ->
                    "Kal ki peshgoi (${snapshot.cityName}): $cond, temperature $min se $max degree, barish ka chance $rain percent ($rainMm mm). Source: ${snapshot.sourceName}"
                else ->
                    "Tomorrow's forecast for ${snapshot.cityName}: $cond, $min°C to $max°C, rain chance $rain% ($rainMm mm total). Source: ${snapshot.sourceName}"
            }
        }

        fun formatDetailedWeatherReport(snapshot: WeatherSnapshot, language: AppLanguage): String {
            val temp = snapshot.temperatureC.roundToInt()
            val feels = snapshot.feelsLikeC.roundToInt()
            val wind = snapshot.windSpeedKmh.roundToInt()
            val dirEn = windDirectionCompass(snapshot.windDirectionDeg)
            val dirUr = windDirectionUrdu(snapshot.windDirectionDeg)
            val mm = String.format(Locale.US, "%.1f", snapshot.currentRainfallMm)
            val condition = localizedCondition(snapshot.weatherCode, language)
            val updated = snapshot.apiDataTimeLabel.ifBlank { formatPakistanDateTime("", snapshot.updatedAtMillis) }
            val rainStatusEn = if (snapshot.isRainingNow) "Raining now ($mm mm)" else "Not raining right now ($mm mm)"
            val rainStatusRo = if (snapshot.isRainingNow) "Abhi barish ho rahi hai ($mm mm)" else "Abhi barish nahi ho rahi ($mm mm)"
            val rainStatusUr = if (snapshot.isRainingNow) "ابھی بارش ہو رہی ہے ($mm mm)" else "ابھی بارش نہیں ہو رہی ($mm mm)"
            val timingLine = formatRainStart(snapshot, language)

            val text = when (language) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                    "مقام: ${snapshot.cityName}، ${snapshot.region}\n" +
                        "موجودہ درجہ حرارت: $temp ڈگری (محسوس $feels ڈگری) • کیفیت: $condition\n" +
                        "بارش کی صورتحال: $rainStatusUr • آج امکان: ${snapshot.rainChanceToday} فیصد ($timingLine)\n" +
                        "ہوا: $wind km/h ($dirUr) • نمی: ${snapshot.humidity}% • بادل: ${snapshot.cloudCoverPercent}%\n" +
                        "طلوع: ${snapshot.sunrise} • غروب: ${snapshot.sunset} • اپڈیٹ: $updated • ماخذ: ${snapshot.sourceName}"

                AppLanguage.ROMAN_URDU ->
                    "Location: ${snapshot.cityName}, ${snapshot.region}\n" +
                        "Temperature: $temp degree (feels like $feels) • Condition: $condition\n" +
                        "Rain status: $rainStatusRo • Chance today: ${snapshot.rainChanceToday}% ($timingLine)\n" +
                        "Wind: $wind km/h ($dirEn) • Humidity: ${snapshot.humidity}% • Clouds: ${snapshot.cloudCoverPercent}%\n" +
                        "Sunrise: ${snapshot.sunrise} • Sunset: ${snapshot.sunset} • Updated: $updated • Source: ${snapshot.sourceName}"

                else ->
                    "Location: ${snapshot.cityName}, ${snapshot.region}\n" +
                        "Temperature: $temp°C (feels like $feels°C) • Condition: $condition\n" +
                        "Rain status: $rainStatusEn • Rain probability: ${snapshot.rainChanceToday}% ($timingLine)\n" +
                        "Wind: $wind km/h $dirEn • Humidity: ${snapshot.humidity}% • Cloud cover: ${snapshot.cloudCoverPercent}%\n" +
                        "Sunrise: ${snapshot.sunrise} • Sunset: ${snapshot.sunset} • Updated: $updated • Source: ${snapshot.sourceName}"
            }
            return stripMarkdownSymbols(text)
        }

        fun buildNotFoundMessage(place: String, language: AppLanguage): String = when (language) {
            AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                "$place کے درست کوآرڈینیٹس نہیں ملے۔ میں قریبی شہر کا غلط موسم نہیں بتاتا۔ براہِ کرم اس گاؤں کا ضلع یا قریبی شہر لکھیں، یا نقشے پر اپنا گاؤں ایک بار پن کریں / Use My Location دبائیں۔"
            AppLanguage.ROMAN_URDU ->
                "$place ke exact coordinates nahi mile. Main qareebi shehar ka ghalat mausam nahi batata. Baraye meharbani is gaon ka zila (district) ya qareebi shehar likhein, ya map pin screen par apna gaon aik baar tap karein / Use My Location dabayein."
            else ->
                "Exact coordinates for $place were not found. I never show weather for a nearby city instead. Please share the district or nearest city, or tap your village once on the map pin screen / press Use My Location."
        }

        fun buildLocationNeededMessage(language: AppLanguage): String = when (language) {
            AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                "براہِ کرم شہر، گاؤں یا ضلع کا نام لکھیں، یا لائیو لوکیشن کی اجازت دیں۔"
            AppLanguage.ROMAN_URDU ->
                "Shehar, gaon ya zila ka naam likhein ya phone ki location permission allow karein."
            else ->
                "Please enter a city, village, or district name, or allow location permission."
        }
    }
}
