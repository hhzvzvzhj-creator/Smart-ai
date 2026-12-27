package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AppLanguage
import com.example.data.model.CityPreset
import com.example.data.model.LoadableState
import com.example.data.model.PAKISTAN_CITY_PRESETS
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.WeatherService
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.weatherConditionIcon
import com.example.ui.components.weatherConditionTint
import com.example.ui.theme.SmartAiTheme
import java.util.Locale
import kotlin.math.roundToInt

private val WEATHER_LANGUAGES = listOf(
    AppLanguage.ENGLISH,
    AppLanguage.URDU,
    AppLanguage.ROMAN_URDU,
)

@Composable
fun WeatherScreen(
    weatherState: LoadableState<WeatherSnapshot>,
    searchResults: List<CityPreset>,
    isSearchingCities: Boolean = false,
    citySearchError: String? = null,
    cityNotFoundQuery: String? = null,
    isDetectingLocation: Boolean,
    initialLanguage: AppLanguage = AppLanguage.ENGLISH,
    savedVillagePins: List<CityPreset> = emptyList(),
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearchCities: (String, Boolean) -> Unit,
    onSelectCity: (CityPreset) -> Unit,
    onDetectLocation: () -> Unit,
    onOpenMapPinPicker: (String) -> Unit = {},
    onRemoveSavedPin: (String) -> Unit = {},
) {
    BackHandler { onBack() }
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var cityQuery by remember { mutableStateOf("") }
    var displayLanguage by remember(initialLanguage) {
        mutableStateOf(
            when (initialLanguage) {
                AppLanguage.URDU, AppLanguage.PAKISTANI_URDU -> AppLanguage.URDU
                AppLanguage.ROMAN_URDU -> AppLanguage.ROMAN_URDU
                else -> AppLanguage.ENGLISH
            }
        )
    }

    val isUrdu = displayLanguage == AppLanguage.URDU
    val isRoman = displayLanguage == AppLanguage.ROMAN_URDU

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            onDetectLocation()
        }
    }

    fun requestGpsWeather() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            onDetectLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isUrdu -> "لائیو موسم"
                            isRoman -> "Live Mausam"
                            else -> "Live Weather"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = when {
                            isUrdu -> "Open-Meteo لائیو ڈیٹا • پاکستان ٹائم (PKT)"
                            isRoman -> "Open-Meteo live data • Pakistan Time (PKT)"
                            else -> "Open-Meteo Live • Asia/Karachi (PKT)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { requestGpsWeather() },
                    modifier = Modifier.testTag("weather_gps_button"),
                ) {
                    if (isDetectingLocation) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ext.glowCyan)
                    } else {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Use phone GPS location", tint = ext.glowCyan)
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("weather_refresh_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh weather")
                }
            }
        }

        // Language Toggle Chips (English / اردو / Roman Urdu)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WEATHER_LANGUAGES.forEach { lang ->
                    val selected = displayLanguage == lang
                    Surface(
                        onClick = { displayLanguage = lang },
                        shape = RoundedCornerShape(50),
                        color = if (selected) ext.glowPurple.copy(alpha = 0.25f) else ext.glassSurface,
                        border = BorderStroke(1.dp, if (selected) ext.glowPurple else ext.glassBorderSubtle),
                        modifier = Modifier.height(48.dp).testTag("weather_lang_${lang.code}"),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.URDU -> "اردو"
                                    AppLanguage.ROMAN_URDU -> "Roman Urdu"
                                    else -> "English"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ext.glowPurple else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Search any Pakistani city or village
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = cityQuery,
                    onValueChange = {
                        cityQuery = it
                        onSearchCities(it, false)
                    },
                    placeholder = {
                        Text(
                            text = when {
                                isUrdu -> "کوئی بھی شہر یا گاؤں تلاش کریں..."
                                isRoman -> "Shehar ya gaon likhein (e.g. Haripur)..."
                                else -> "Search city or village (e.g. Haripur)..."
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        when {
                            isSearchingCities -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ext.glowCyan,
                            )
                            cityQuery.isNotEmpty() -> IconButton(onClick = {
                                cityQuery = ""
                                onSearchCities("", false)
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            onSearchCities(cityQuery, true)
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag("weather_city_search"),
                )
                NeonPrimaryButton(
                    label = when {
                        isUrdu -> "تلاش"
                        isRoman -> "Go"
                        else -> "Go"
                    },
                    onClick = {
                        keyboard?.hide()
                        onSearchCities(cityQuery, true)
                    },
                    modifier = Modifier.testTag("weather_search_submit"),
                )
            }
        }

        // City search error banner
        if (!citySearchError.isNullOrBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = citySearchError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // Place not found message (never guess weather!)
        if (!cityNotFoundQuery.isNullOrBlank() && searchResults.isEmpty() && !isSearchingCities) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.LocationOff, contentDescription = null, tint = ext.warning)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = when {
                                    isUrdu -> "\"$cityNotFoundQuery\" نہیں ملا"
                                    isRoman -> "\"$cityNotFoundQuery\" nahi mila"
                                    else -> "\"$cityNotFoundQuery\" not found"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.warning,
                            )
                            Text(
                                text = WeatherService.buildNotFoundMessage(cityNotFoundQuery, displayLanguage)
                                    .replace("**", ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            NeonPrimaryButton(
                                label = when {
                                    isUrdu -> "نقشے پر اپنا گاؤں پن کریں"
                                    isRoman -> "Map par gaon pin karein"
                                    else -> "Pin Village on Map"
                                },
                                onClick = { onOpenMapPinPicker(cityNotFoundQuery) },
                                modifier = Modifier.testTag("weather_open_map_pin"),
                            )
                        }
                    }
                }
            }
        }

        // Search Results
        if (searchResults.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    searchResults.forEach { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    keyboard?.hide()
                                    cityQuery = ""
                                    onSelectCity(city)
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(city.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    city.region,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isUrdu -> "منتخب کریں"
                                    isRoman -> "Chunein"
                                    else -> "Select"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.glowCyan,
                            )
                        }
                    }
                }
            }
        }

        // Saved Village Pins (exact user coordinates remembered permanently)
        if (savedVillagePins.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedVillagePins, key = { "pin_${it.name}" }) { pin ->
                        val currentCity = (weatherState as? LoadableState.Success)?.data?.cityName
                        val selected = currentCity.equals(pin.name, ignoreCase = true)
                        Surface(
                            onClick = { onSelectCity(pin) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) ext.glowCyan.copy(alpha = 0.25f) else ext.glassSurface,
                            border = BorderStroke(1.dp, if (selected) ext.glowCyan else ext.glowPurple.copy(alpha = 0.6f)),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "📌 ${pin.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                                )
                                IconButton(
                                    onClick = { onRemoveSavedPin(pin.name) },
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove saved pin ${pin.name}",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pakistani & Global Preset Cities (includes Haripur, Mansehra, Battagram)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PAKISTAN_CITY_PRESETS, key = { it.name }) { preset ->
                    val currentCity = (weatherState as? LoadableState.Success)?.data?.cityName
                    val selected = currentCity.equals(preset.name, ignoreCase = true)
                    Surface(
                        onClick = { onSelectCity(preset) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) ext.glowBlue.copy(alpha = 0.25f) else ext.glassSurface,
                        border = BorderStroke(1.dp, if (selected) ext.glowCyan else ext.glassBorderSubtle),
                        modifier = Modifier.height(48.dp).testTag("weather_preset_${preset.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        when (weatherState) {
            is LoadableState.Loading -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = ext.glowCyan)
                            Text(
                                text = when {
                                    isUrdu -> "لائیو موسم حاصل کیا جا رہا ہے..."
                                    isRoman -> "Live mausam load ho raha hai..."
                                    else -> "Fetching live forecast from Open-Meteo..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            is LoadableState.Error -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = when {
                                isUrdu -> "لائیو موسم لوڈ نہیں ہو سکا"
                                isRoman -> "Live mausam load nahi ho saka"
                                else -> "Could not load live weather"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = weatherState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        NeonPrimaryButton(
                            label = when {
                                isUrdu -> "دوبارہ کوشش کریں"
                                isRoman -> "Dobara Koshish Karein"
                                else -> "Retry"
                            },
                            onClick = onRefresh,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                isUrdu -> "غلط یا فرضی موسم کبھی نہیں دکھایا جاتا۔"
                                isRoman -> "Andaze se ya jhoota mausam kabhi nahi dikhaya jata."
                                else -> "Smart AI never guesses or fabricates live weather data."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textTertiary,
                        )
                    }
                }
            }
            is LoadableState.Success -> {
                val w = weatherState.data
                val localizedCond = WeatherService.localizedCondition(w.weatherCode, displayLanguage)
                val rainStartText = WeatherService.formatRainStart(w, displayLanguage)
                val adviceText = WeatherService.buildWeatherAdvice(w, displayLanguage)
                val tomorrow = w.daily.getOrNull(1)

                // Hero Card (Current Live Weather)
                item {
                    val windDirLabel = if (isUrdu) {
                        WeatherService.windDirectionUrdu(w.windDirectionDeg)
                    } else {
                        WeatherService.windDirectionCompass(w.windDirectionDeg)
                    }
                    val updatedPkt = w.apiDataTimeLabel.ifBlank {
                        WeatherService.formatPakistanDateTime("", w.updatedAtMillis)
                    }
                    GlassCard(highlightBorder = true, cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ext.glowCyan.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.45f)),
                                ) {
                                    Text(
                                        text = when {
                                            isUrdu -> "موجودہ لائیو موسم • ${w.sourceName}"
                                            isRoman -> "Current Live • ${w.sourceName}"
                                            else -> "Current Live • ${w.sourceName}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.glowCyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(w.cityName, style = MaterialTheme.typography.headlineLarge)
                                Text(
                                    w.region,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${w.temperatureC.roundToInt()}°C",
                                    style = MaterialTheme.typography.displayLarge.copy(brush = ext.accentGradient),
                                )
                                Text(
                                    text = "$localizedCond • ${
                                        when {
                                            isUrdu -> "ہوا ${w.windSpeedKmh.roundToInt()} km/h $windDirLabel"
                                            isRoman -> "Hawa ${w.windSpeedKmh.roundToInt()} km/h $windDirLabel"
                                            else -> "Wind ${w.windSpeedKmh.roundToInt()} km/h $windDirLabel"
                                        }
                                    }",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Icon(
                                imageVector = weatherConditionIcon(w.weatherCode, w.isDay),
                                contentDescription = localizedCond,
                                tint = weatherConditionTint(w.weatherCode, w.isDay),
                                modifier = Modifier.size(68.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${
                                when {
                                    isUrdu -> "پاکستانی وقت (PKT):"
                                    isRoman -> "Pakistan Time (PKT):"
                                    else -> "Updated (Asia/Karachi):"
                                }
                            } $updatedPkt",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textTertiary,
                        )
                    }
                }

                // Simple Weather Advice Card
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.warning.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = ext.warning, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isUrdu -> "آج کا مشورہ"
                                        isRoman -> "Aaj ka Mashwara"
                                        else -> "Weather Advice"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.warning,
                                )
                                Text(
                                    text = adviceText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Rain detection + start & end time card
                item {
                    val mmStr = String.format(Locale.US, "%.1f", w.currentRainfallMm)
                    val rainNowHeadline = when {
                        w.isRainingNow && isUrdu -> "ابھی بارش ہو رہی ہے ($mmStr mm)"
                        w.isRainingNow && isRoman -> "Abhi barish ho rahi hai ($mmStr mm)"
                        w.isRainingNow -> "Raining right now ($mmStr mm)"
                        isUrdu -> "ابھی بارش نہیں ہو رہی ($mmStr mm)"
                        isRoman -> "Abhi barish nahi ho rahi ($mmStr mm)"
                        else -> "Not raining right now ($mmStr mm)"
                    }
                    GlassCard(highlightBorder = w.isRainingNow || w.rainChanceToday >= 40, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (w.isRainingNow) ext.glowCyan.copy(alpha = 0.22f) else ext.glowBlue.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Umbrella, contentDescription = null, tint = ext.glowCyan, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = rainNowHeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (w.isRainingNow) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = when {
                                        isUrdu -> "آج بارش کا امکان: ${w.rainChanceToday}% • $rainStartText"
                                        isRoman -> "Aaj barish ka imkaan: ${w.rainChanceToday}% • $rainStartText"
                                        else -> "Rain probability today: ${w.rainChanceToday}% • $rainStartText"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Core Metrics Grid
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "محسوس درجہ حرارت"
                                isRoman -> "Feels Like"
                                else -> "Feels Like"
                            },
                            value = "${w.feelsLikeC.roundToInt()}°C",
                            icon = Icons.Rounded.Thermostat,
                            modifier = Modifier.weight(1f),
                        )
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "نمی (Humidity)"
                                isRoman -> "Nami (Humidity)"
                                else -> "Humidity"
                            },
                            value = "${w.humidity}%",
                            icon = Icons.Rounded.WaterDrop,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    val dirLabel = if (isUrdu) {
                        WeatherService.windDirectionUrdu(w.windDirectionDeg)
                    } else {
                        WeatherService.windDirectionCompass(w.windDirectionDeg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "ہوا کی رفتار اور سمت"
                                isRoman -> "Hawa (Wind & Dir)"
                                else -> "Wind & Direction"
                            },
                            value = "${w.windSpeedKmh.roundToInt()} km/h $dirLabel",
                            icon = Icons.Rounded.Air,
                            modifier = Modifier.weight(1f),
                        )
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "بادل (Clouds)"
                                isRoman -> "Baadal (Clouds)"
                                else -> "Cloud Cover"
                            },
                            value = "${w.cloudCoverPercent}%",
                            icon = Icons.Rounded.Cloud,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    val mmStr = String.format(Locale.US, "%.1f", w.currentRainfallMm)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "موجودہ بارش (mm)"
                                isRoman -> "Mojooda Baarish"
                                else -> "Current Rainfall"
                            },
                            value = "$mmStr mm",
                            icon = Icons.Rounded.Umbrella,
                            modifier = Modifier.weight(1f),
                        )
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "ابھی بارش کا امکان"
                                isRoman -> "Abhi Rain Chance"
                                else -> "Rain Prob (Now)"
                            },
                            value = "${w.precipitationProb}%",
                            icon = Icons.Rounded.WaterDrop,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "طلوعِ آفتاب"
                                isRoman -> "Sunrise"
                                else -> "Sunrise"
                            },
                            value = w.sunrise,
                            icon = Icons.Rounded.WbSunny,
                            modifier = Modifier.weight(1f),
                        )
                        WeatherMetricTile(
                            label = when {
                                isUrdu -> "غروبِ آفتاب"
                                isRoman -> "Sunset"
                                else -> "Sunset"
                            },
                            value = w.sunset,
                            icon = Icons.Rounded.WbTwilight,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Hourly forecast (Today's next 12 hours — Forecast section)
                item {
                    Text(
                        text = when {
                            isUrdu -> "پیشگوئی: اگلے 12 گھنٹے"
                            isRoman -> "Forecast: Agle 12 Ghante"
                            else -> "Forecast: Next 12 Hours"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(w.hourly.take(12)) { item ->
                            GlassCard(cornerRadius = 16.dp, modifier = Modifier.width(100.dp)) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        item.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = weatherConditionIcon(item.weatherCode, item.isDay),
                                        contentDescription = null,
                                        tint = weatherConditionTint(item.weatherCode, item.isDay),
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text("${item.tempC.roundToInt()}°C", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${item.precipitationProb}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.glowCyan,
                                    )
                                    if (item.precipitationMm > 0.05) {
                                        Text(
                                            "${String.format(Locale.US, "%.1f", item.precipitationMm)} mm",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.textTertiary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tomorrow's Forecast Highlight Card
                if (tomorrow != null) {
                    item {
                        GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ext.glowPurple.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = ext.glowPurple, modifier = Modifier.size(20.dp))
                                    }
                                    Column {
                                        Text(
                                            text = when {
                                                isUrdu -> "کل کی پیشگوئی"
                                                isRoman -> "Kal ki Peshgoi (Tomorrow)"
                                                else -> "Tomorrow's Forecast"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ext.glowPurple,
                                        )
                                        Text(
                                            text = WeatherService.localizedCondition(tomorrow.weatherCode, displayLanguage),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${tomorrow.minTempC.roundToInt()}° / ${tomorrow.maxTempC.roundToInt()}°",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = when {
                                            isUrdu -> "بارش ${tomorrow.precipitationProb}%"
                                            isRoman -> "Baarish ${tomorrow.precipitationProb}%"
                                            else -> "Rain ${tomorrow.precipitationProb}%"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.glowCyan,
                                    )
                                }
                            }
                        }
                    }
                }

                // 7-day forecast
                item {
                    Text(
                        text = when {
                            isUrdu -> "پیشگوئی: اگلے 7 دن"
                            isRoman -> "Forecast: Agle 7 Din"
                            else -> "Forecast: Next 7 Days"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            w.daily.forEach { day ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = when (day.dayLabel) {
                                            "Today" -> if (isUrdu) "آج" else if (isRoman) "Aaj" else "Today"
                                            "Tomorrow" -> if (isUrdu) "کل" else if (isRoman) "Kal" else "Tomorrow"
                                            else -> day.dayLabel
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.width(66.dp),
                                    )
                                    Icon(
                                        imageVector = weatherConditionIcon(day.weatherCode, true),
                                        contentDescription = null,
                                        tint = weatherConditionTint(day.weatherCode, true),
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        WeatherService.localizedCondition(day.weatherCode, displayLanguage),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(46.dp)) {
                                        Text(
                                            "${day.precipitationProb}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.glowCyan,
                                        )
                                        if (day.precipitationSumMm > 0.05) {
                                            Text(
                                                "${String.format(Locale.US, "%.1f", day.precipitationSumMm)}mm",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.textTertiary,
                                            )
                                        }
                                    }
                                    Text(
                                        "${day.minTempC.roundToInt()}° / ${day.maxTempC.roundToInt()}°",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = when {
                            isUrdu -> "ماخذ: ${w.sourceName} • وقت: ایشیا/کراچی (PKT) • موجودہ موسم اور آئندہ پیشگوئی الگ الگ دکھائی جاتی ہے۔"
                            isRoman -> "Source: ${w.sourceName} • Timezone: Asia/Karachi (PKT) • Current weather aur forecast alag alag dikhaye jaate hain."
                            else -> "Source: ${w.sourceName} • Timezone: Asia/Karachi (PKT) • Current observations are shown separately from future forecasts."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textTertiary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            LoadableState.Idle -> Unit
        }
    }
}

@Composable
private fun WeatherMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val ext = SmartAiTheme.colors
    GlassCard(modifier = modifier, cornerRadius = 18.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ext.glowCyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = ext.glowCyan, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
