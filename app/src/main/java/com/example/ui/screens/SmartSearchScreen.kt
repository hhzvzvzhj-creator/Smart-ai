package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.CityPreset
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.SmartAiTheme
import com.example.ui.viewmodel.SearchResultsState

@Composable
fun SmartSearchScreen(
    searchState: SearchResultsState,
    isLiveAiConnected: Boolean = false,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onOpenConversation: (Long) -> Unit,
    onSelectWeatherCity: (CityPreset) -> Unit,
) {
    BackHandler { onBack() }
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    var query by remember { mutableStateOf(searchState.query) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Smart Search", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Chats • Memories • Live News • Weather Cities",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search chats, news, or city...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                NeonPrimaryButton(
                    label = "Go",
                    onClick = { onSearch(query) },
                )
            }
        }

        if (!isLiveAiConnected) {
            item {
                FirebaseNoticeBanner(
                    text = "Local chat/memory search, RSS news matches, and Open-Meteo city search are live. Web AI summaries require Firebase AI Logic.",
                )
            }
        }

        if (searchState.isSearching) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = ext.glowCyan)
                }
            }
        }

        if (searchState.aiPreviewSummary.isNotBlank()) {
            item {
                GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Text("Overview", style = MaterialTheme.typography.titleSmall, color = ext.glowCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(searchState.aiPreviewSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (searchState.matchingCities.isNotEmpty()) {
            item { Text("Weather Cities", style = MaterialTheme.typography.titleMedium) }
            items(searchState.matchingCities.take(4)) { city ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectWeatherCity(city) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.LocationCity, contentDescription = null, tint = ext.glowCyan)
                        Column {
                            Text(city.name, style = MaterialTheme.typography.titleSmall)
                            Text(city.region, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (searchState.matchingConversations.isNotEmpty()) {
            item { Text("Saved Conversations", style = MaterialTheme.typography.titleMedium) }
            items(searchState.matchingConversations, key = { it.id }) { conv ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenConversation(conv.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = ext.glowPurple)
                        Column {
                            Text(conv.title, style = MaterialTheme.typography.titleSmall)
                            Text(formatRelativeDate(conv.updatedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (searchState.matchingMemories.isNotEmpty()) {
            item { Text("Saved Memories", style = MaterialTheme.typography.titleMedium) }
            items(searchState.matchingMemories, key = { it.id }) { mem ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = ext.glowCyan)
                        Column {
                            Text(mem.title, style = MaterialTheme.typography.titleSmall)
                            Text(mem.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (searchState.matchingNews.isNotEmpty()) {
            item { Text("Live News Matches", style = MaterialTheme.typography.titleMedium) }
            items(searchState.matchingNews, key = { it.id }) { article ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url))) }
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = ext.glowBlue)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(article.title, style = MaterialTheme.typography.titleSmall)
                            Text("${article.source} • ${article.pubDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open article", tint = ext.glowCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
