package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.WeatherService
import com.example.ui.theme.SmartAiTheme
import java.util.Locale
import kotlin.math.roundToInt

fun weatherConditionIcon(code: Int, isDay: Boolean = true): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    2 -> Icons.Rounded.CloudQueue
    3 -> Icons.Rounded.Cloud
    45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 56, 57 -> Icons.Rounded.Grain
    61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.Umbrella
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> if (isDay) Icons.Rounded.CloudQueue else Icons.Rounded.NightsStay
}

@Composable
fun weatherConditionTint(code: Int, isDay: Boolean = true): Color {
    val ext = SmartAiTheme.colors
    return when (code) {
        0, 1 -> if (isDay) ext.warning else ext.glowPurple
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> ext.glowCyan
        71, 73, 75, 77, 85, 86 -> Color(0xFFBAE6FD)
        95, 96, 99 -> Color(0xFFF59E0B)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * Compact live Pakistan weather card shown inside ChatScreen whenever a real-time
 * Open-Meteo / OpenWeather API response is attached to the conversation.
 */
@Composable
fun ChatLiveWeatherCard(
    snapshot: WeatherSnapshot,
    language: AppLanguage,
    onOpenFullWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = SmartAiTheme.colors
    val isUrdu = language == AppLanguage.URDU || language == AppLanguage.PAKISTANI_URDU
    val isRoman = language == AppLanguage.ROMAN_URDU
    val conditionText = WeatherService.localizedCondition(snapshot.weatherCode, language)
    val windDir = if (isUrdu) {
        WeatherService.windDirectionUrdu(snapshot.windDirectionDeg)
    } else {
        WeatherService.windDirectionCompass(snapshot.windDirectionDeg)
    }
    val mmText = String.format(Locale.US, "%.1f", snapshot.currentRainfallMm)
    val rainStatusText = when {
        snapshot.isRainingNow && isUrdu -> "ابھی بارش ہو رہی ہے • $mmText mm"
        snapshot.isRainingNow && isRoman -> "Abhi barish ho rahi hai • $mmText mm"
        snapshot.isRainingNow -> "Raining now • $mmText mm"
        isUrdu -> "ابھی بارش نہیں ہو رہی • $mmText mm"
        isRoman -> "Abhi barish nahi ho rahi • $mmText mm"
        else -> "Not raining now • $mmText mm"
    }
    val updatedLabel = snapshot.apiDataTimeLabel.ifBlank {
        WeatherService.formatPakistanDateTime("", snapshot.updatedAtMillis)
    }

    GlassCard(
        highlightBorder = true,
        cornerRadius = 20.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_live_weather_card"),
    ) {
        // Location + Live Source badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${snapshot.cityName}, Pakistan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$updatedLabel • ${snapshot.sourceName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = ext.glowCyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = if (isUrdu) "لائیو" else "LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.glowCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Temp + Icon + Condition
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${snapshot.temperatureC.roundToInt()}°C",
                    style = MaterialTheme.typography.displayMedium.copy(brush = ext.accentGradient),
                )
                Text(
                    text = when {
                        isUrdu -> "$conditionText • محسوس ${snapshot.feelsLikeC.roundToInt()}°C"
                        isRoman -> "$conditionText • Mehsoos ${snapshot.feelsLikeC.roundToInt()}°C"
                        else -> "$conditionText • Feels like ${snapshot.feelsLikeC.roundToInt()}°C"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = weatherConditionIcon(snapshot.weatherCode, snapshot.isDay),
                contentDescription = conditionText,
                tint = weatherConditionTint(snapshot.weatherCode, snapshot.isDay),
                modifier = Modifier.size(48.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Rain Status Pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (snapshot.isRainingNow) ext.glowCyan.copy(alpha = 0.18f) else ext.glassSurfaceStrong,
            border = BorderStroke(
                1.dp,
                if (snapshot.isRainingNow) ext.glowCyan.copy(alpha = 0.6f) else ext.glassBorderSubtle,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = rainStatusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (snapshot.isRainingNow) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = WeatherService.formatRainStart(snapshot, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Metrics Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactMetric(
                icon = Icons.Rounded.Umbrella,
                label = if (isUrdu) "بارش" else "Rain",
                value = "${snapshot.rainChanceToday}%",
                modifier = Modifier.weight(1f),
            )
            CompactMetric(
                icon = Icons.Rounded.Air,
                label = if (isUrdu) "ہوا" else "Wind",
                value = "${snapshot.windSpeedKmh.roundToInt()} $windDir",
                modifier = Modifier.weight(1f),
            )
            CompactMetric(
                icon = Icons.Rounded.WaterDrop,
                label = if (isUrdu) "نمی" else "Humidity",
                value = "${snapshot.humidity}%",
                modifier = Modifier.weight(1f),
            )
            CompactMetric(
                icon = Icons.Rounded.Cloud,
                label = if (isUrdu) "بادل" else "Clouds",
                value = "${snapshot.cloudCoverPercent}%",
                modifier = Modifier.weight(1f),
            )
        }

        // Compact Hourly Forecast Strip
        if (snapshot.hourly.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(snapshot.hourly.take(8)) { h ->
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.glassSurface)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = h.timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = weatherConditionIcon(h.weatherCode, h.isDay),
                                contentDescription = null,
                                tint = weatherConditionTint(h.weatherCode, h.isDay),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${h.tempC.roundToInt()}°",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = "${h.precipitationProb}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.glowCyan,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onOpenFullWeather,
            border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.glowCyan),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("chat_weather_open_full_button"),
        ) {
            Text(
                text = when {
                    isUrdu -> "7 دن کی مکمل پیشگوئی دیکھیں"
                    isRoman -> "7-Din ki Mukammal Peshgoi Dekhein"
                    else -> "View Full 7-Day Forecast"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun CompactMetric(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val ext = SmartAiTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ext.glassSurface)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = ext.glowCyan, modifier = Modifier.size(14.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
