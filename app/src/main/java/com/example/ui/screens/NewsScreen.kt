package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.image.LocalImageProcessor
import com.example.data.local.FavoriteNewsEntity
import com.example.data.model.LoadableState
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownText
import com.example.ui.theme.SmartAiTheme

@Composable
fun NewsScreen(
    selectedCategory: NewsCategory,
    newsState: LoadableState<List<NewsArticle>>,
    favorites: List<FavoriteNewsEntity>,
    summaryText: String?,
    isSummarizing: Boolean,
    onBack: () -> Unit,
    onSelectCategory: (NewsCategory) -> Unit,
    onToggleFavorite: (NewsArticle) -> Unit,
    onSummarize: (NewsArticle) -> Unit,
    onDismissSummary: () -> Unit,
) {
    BackHandler { onBack() }
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showSavedOnly by remember { mutableStateOf(false) }

    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }

    val articles: List<NewsArticle> = if (showSavedOnly) {
        favorites.map {
            NewsArticle(
                id = it.id,
                title = it.title,
                description = it.description,
                source = it.source,
                url = it.url,
                category = NewsCategory.entries.firstOrNull { c -> c.label == it.category } ?: NewsCategory.PAKISTAN,
                pubDate = it.pubDate,
                isBreaking = false,
            )
        }
    } else {
        (newsState as? LoadableState.Success)?.data.orEmpty()
    }.filter {
        searchQuery.isBlank() ||
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.source.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live News Center", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Live RSS feeds • No invented breaking news",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showSavedOnly = !showSavedOnly }) {
                    Icon(
                        if (showSavedOnly) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Saved articles",
                        tint = if (showSavedOnly) ext.glowPurple else MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(onClick = { onSelectCategory(selectedCategory) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh news")
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search headlines or source...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!showSavedOnly) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NewsCategory.entries) { cat ->
                        val active = cat == selectedCategory
                        Surface(
                            onClick = { onSelectCategory(cat) },
                            shape = RoundedCornerShape(50),
                            color = if (active) ext.glowBlue.copy(alpha = 0.25f) else ext.glassSurface,
                            border = BorderStroke(1.dp, if (active) ext.glowCyan else ext.glassBorderSubtle),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    cat.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!showSavedOnly && newsState is LoadableState.Loading) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = ext.glowCyan)
                }
            }
        } else if (!showSavedOnly && newsState is LoadableState.Error) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Unable to load ${selectedCategory.label} feed", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(newsState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (articles.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (showSavedOnly) "No saved articles yet. Bookmark any headline to keep it offline."
                        else "No headlines matched your filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(articles, key = { it.id }) { article ->
                val isSaved = favoriteIds.contains(article.id)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (article.isBreaking) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        "LATEST",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                article.source,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.glowCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            article.pubDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textTertiary,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(article.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        article.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { onSummarize(article) }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("AI Summary")
                        }
                        Row {
                            IconButton(onClick = { onToggleFavorite(article) }) {
                                Icon(
                                    if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = "Save article",
                                    tint = if (isSaved) ext.glowPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = {
                                LocalImageProcessor.shareText(context, "${article.title}\n${article.url}", article.source)
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share article")
                            }
                            IconButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url)))
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open original article", tint = ext.glowCyan)
                            }
                        }
                    }
                }
            }
        }
    }

    if (isSummarizing || summaryText != null) {
        AlertDialog(
            onDismissRequest = onDismissSummary,
            title = { Text("Article Summary Preview") },
            text = {
                if (isSummarizing) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Preparing summary preview...")
                    }
                } else {
                    MarkdownText(markdown = summaryText.orEmpty())
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissSummary) { Text("Close") }
            },
        )
    }
}
