package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.data.local.UserPrefsState
import com.example.data.model.ALL_AI_TOOLS
import com.example.data.model.AiTool
import com.example.data.model.LoadableState
import com.example.data.model.MainTab
import com.example.data.model.NewsArticle
import com.example.data.model.SubScreen
import com.example.data.model.WeatherSnapshot
import com.example.ui.components.AnimatedAiOrb
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SmartAiTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    prefs: UserPrefsState,
    weatherState: LoadableState<WeatherSnapshot>,
    newsState: LoadableState<List<NewsArticle>>,
    recentConversations: List<ConversationEntity>,
    memoryCount: Int,
    isLiveAiConnected: Boolean = false,
    onNavigateTab: (MainTab) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    onOpenConversation: (Long) -> Unit,
    onQuickPrompt: (String) -> Unit,
    onOpenTool: (AiTool) -> Unit,
) {
    val ext = SmartAiTheme.colors
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_nebula_1798364574516)
    } else null

    val topNews = (newsState as? LoadableState.Success)?.data?.firstOrNull()

    Box(modifier = Modifier.fillMaxSize()) {
        // Atmospheric nebula glow backdrop on dark mode
        if (ext.isDark) {
            AsyncImage(
                model = R.drawable.img_hero_nebula_1798364574516,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .alpha(0.38f),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ext.backgroundDeep)
                        )
                    )
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Welcome back, ${prefs.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "SMART AI",
                                style = MaterialTheme.typography.headlineLarge.copy(brush = ext.accentGradient),
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.glowCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.35f)),
                            ) {
                                Text(
                                    text = if (isLiveAiConnected) "GEMINI LIVE" else "FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.glowCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onOpenSubScreen(SubScreen.MemoryManager) },
                            modifier = Modifier.testTag("home_memory_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = "AI Memory Manager",
                                tint = ext.glowPurple,
                            )
                        }
                        IconButton(
                            onClick = { onOpenSubScreen(SubScreen.SmartSearch) },
                            modifier = Modifier.testTag("home_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Smart Search",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            // Hero Central AI Orb Card
            item {
                GlassCard(
                    highlightBorder = true,
                    cornerRadius = 28.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AnimatedAiOrb(
                            size = 158.dp,
                            isActive = true,
                            onClick = { onNavigateTab(MainTab.CHAT) },
                        )
                        Text(
                            text = "How can I help you today?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Multilingual • Voice • Live Weather • News • $memoryCount Saved Memories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NeonPrimaryButton(
                                label = "Ask Smart AI",
                                onClick = { onNavigateTab(MainTab.CHAT) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_ask_ai_button"),
                            )
                            Surface(
                                onClick = { onNavigateTab(MainTab.VOICE) },
                                shape = RoundedCornerShape(16.dp),
                                color = ext.glassSurfaceStrong,
                                border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .width(56.dp)
                                    .testTag("home_voice_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Open Voice Assistant",
                                        tint = ext.glowCyan,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Firebase status notice (only shown when disconnected)
            if (!isLiveAiConnected) {
                item {
                    FirebaseNoticeBanner(
                        text = "Live weather, RSS news, voice & local filters are active. Gemini AI features run in labeled preview mode until Firebase is enabled.",
                    )
                }
            }

            // Live Weather + Latest News Dual Highlights
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Weather Card
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_weather_card"),
                        onClick = { onOpenSubScreen(SubScreen.Weather) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val isSunny = (weatherState as? LoadableState.Success)?.data?.weatherCode in listOf(0, 1)
                            Icon(
                                imageVector = if (isSunny) Icons.Rounded.WbSunny else Icons.Rounded.Cloud,
                                contentDescription = null,
                                tint = ext.glowCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Live Weather",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.glowCyan,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        when (weatherState) {
                            is LoadableState.Success -> {
                                val w = weatherState.data
                                Text(
                                    text = "${w.temperatureC.roundToInt()}°C",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = w.cityName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = w.conditionLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            is LoadableState.Loading -> {
                                Text(
                                    text = "Loading...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = prefs.selectedCity,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textTertiary,
                                )
                            }
                            is LoadableState.Error -> {
                                Text(
                                    text = "Offline",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = "Tap to retry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LoadableState.Idle -> {
                                Text(
                                    text = "Tap to load",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Image Studio Card
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_image_studio_card"),
                        onClick = { onOpenSubScreen(SubScreen.ImageStudio) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Brush,
                                contentDescription = null,
                                tint = ext.glowPurple,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Image Studio",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.glowPurple,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "8 Filters",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Enhance & Edit",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Save & Share Free",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Latest Live News Card
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_news_card"),
                    onClick = { onOpenSubScreen(SubScreen.News) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Newspaper,
                                contentDescription = null,
                                tint = ext.glowCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Live News Center",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.glowCyan,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open news center",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (topNews != null) {
                        Text(
                            text = topNews.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${topNews.source} • ${topNews.category.label} • ${topNews.pubDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (newsState is LoadableState.Loading) {
                        Text(
                            text = "Fetching live Pakistan & global RSS headlines...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Tap to load live news across 9 categories.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Smart Shortcuts
            item {
                SectionHeader(title = "Smart Shortcuts")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ShortcutChip(
                        label = "Urdu Chat",
                        icon = Icons.Rounded.Translate,
                        tint = ext.glowCyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onQuickPrompt("Assalam o Alaikum! Roman Urdu mein madad karein.") },
                    )
                    ShortcutChip(
                        label = "Math",
                        icon = Icons.Rounded.Calculate,
                        tint = ext.warning,
                        modifier = Modifier.weight(1f),
                        onClick = { onQuickPrompt("Solve 2x + 8 = 20 step by step.") },
                    )
                    ShortcutChip(
                        label = "Coding",
                        icon = Icons.Rounded.Code,
                        tint = ext.glowPurple,
                        modifier = Modifier.weight(1f),
                        onClick = { onQuickPrompt("Show a clean Kotlin coroutine example.") },
                    )
                }
            }

            // Quick AI Tools Carousel
            item {
                SectionHeader(
                    title = "Quick AI Tools",
                    actionLabel = "All 20",
                    onAction = { onNavigateTab(MainTab.TOOLS) },
                )
            }
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(ALL_AI_TOOLS.take(8), key = { it.id }) { tool ->
                        GlassCard(
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .width(132.dp)
                                .testTag("quick_tool_${tool.id}"),
                            onClick = { onOpenTool(tool) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tool.accentColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = tool.icon,
                                    contentDescription = tool.title,
                                    tint = tool.accentColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = tool.shortTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = tool.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Recent Conversations
            item {
                SectionHeader(
                    title = "Recent Conversations",
                    actionLabel = if (recentConversations.isNotEmpty()) "History" else "New",
                    onAction = {
                        if (recentConversations.isNotEmpty()) {
                            onOpenSubScreen(SubScreen.ChatHistory)
                        } else {
                            onNavigateTab(MainTab.CHAT)
                        }
                    },
                )
            }
            if (recentConversations.isEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onNavigateTab(MainTab.CHAT) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ext.glowBlue.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                                    contentDescription = null,
                                    tint = ext.glowBlue,
                                )
                            }
                            Column {
                                Text(
                                    text = "Start your first conversation",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "All chats are saved offline on your device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                items(recentConversations.take(3), key = { it.id }) { conv ->
                    GlassCard(
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenConversation(conv.id) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.glowPurple.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                                    contentDescription = null,
                                    tint = ext.glowPurple,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = conv.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatRelativeDate(conv.updatedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open chat",
                                tint = ext.textTertiary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // AI Tip Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlightBorder = false,
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Smart AI Tip",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.warning,
                            )
                            Text(
                                text = "Tap Live Weather to check real-time forecasts for Islamabad, Lahore, Karachi, Peshawar, Quetta, Battagram, or any global city using GPS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val ext = SmartAiTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = ext.glassSurface,
        border = BorderStroke(1.dp, ext.glassBorderSubtle),
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

fun formatRelativeDate(timeMillis: Long): String {
    return try {
        SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(Date(timeMillis))
    } catch (_: Exception) {
        "Recent"
    }
}
