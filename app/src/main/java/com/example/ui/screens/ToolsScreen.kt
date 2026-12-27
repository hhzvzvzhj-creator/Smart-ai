package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.image.LocalImageProcessor
import com.example.data.model.ALL_AI_TOOLS
import com.example.data.model.AiTool
import com.example.data.model.AiToolCategory
import com.example.data.model.SubScreen
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownText
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.SmartAiTheme
import kotlinx.coroutines.launch

@Composable
fun ToolsScreen(
    onOpenTool: (AiTool) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
) {
    val ext = SmartAiTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(AiToolCategory.ALL) }

    val filteredTools = ALL_AI_TOOLS.filter { tool ->
        val matchesCategory = selectedCategory == AiToolCategory.ALL || tool.category == selectedCategory
        val matchesQuery = searchQuery.isBlank() ||
            tool.title.contains(searchQuery, ignoreCase = true) ||
            tool.description.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesQuery
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "AI Tools Center",
                    style = MaterialTheme.typography.headlineLarge.copy(brush = ext.accentGradient),
                )
                Text(
                    text = "20 Free AI Tools • Weather • Live News • Image Studio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Featured Live Hubs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HubTile(
                    title = "Weather",
                    subtitle = "Live Open-Meteo",
                    icon = Icons.Rounded.Cloud,
                    color = ext.glowCyan,
                    modifier = Modifier.weight(1f).testTag("tools_weather_tile"),
                    onClick = { onOpenSubScreen(SubScreen.Weather) },
                )
                HubTile(
                    title = "News",
                    subtitle = "9 Live RSS Feeds",
                    icon = Icons.Rounded.Newspaper,
                    color = ext.glowBlue,
                    modifier = Modifier.weight(1f).testTag("tools_news_tile"),
                    onClick = { onOpenSubScreen(SubScreen.News) },
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HubTile(
                    title = "Image Studio",
                    subtitle = "Filters & Edit",
                    icon = Icons.Rounded.Brush,
                    color = ext.glowPurple,
                    modifier = Modifier.weight(1f).testTag("tools_image_studio_tile"),
                    onClick = { onOpenSubScreen(SubScreen.ImageStudio) },
                )
                HubTile(
                    title = "Smart Search",
                    subtitle = "Chats, News & Cities",
                    icon = Icons.Rounded.Search,
                    color = ext.success,
                    modifier = Modifier.weight(1f).testTag("tools_search_tile"),
                    onClick = { onOpenSubScreen(SubScreen.SmartSearch) },
                )
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search all 20 AI tools...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Category pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiToolCategory.entries) { cat ->
                    val active = cat == selectedCategory
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(50),
                        color = if (active) ext.glowBlue.copy(alpha = 0.24f) else ext.glassSurface,
                        border = BorderStroke(1.dp, if (active) ext.glowCyan else ext.glassBorderSubtle),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Grid of 20 Tools rendered in rows of 2 for smooth nested scrolling
        items(filteredTools.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { tool ->
                    GlassCard(
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_card_${tool.id}"),
                        onClick = { onOpenTool(tool) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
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
                            Text(
                                text = tool.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textTertiary,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = tool.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tool.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        highlightBorder = true,
        onClick = onClick,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ToolWorkspaceScreen(
    tool: AiTool,
    output: String,
    isRunning: Boolean,
    isLiveAiConnected: Boolean = false,
    onBack: () -> Unit,
    onRunTool: (String, String?, Boolean, String?, Bitmap?) -> Unit,
    onSaveToChat: (String, String) -> Unit,
    onReadDocument: suspend (Uri) -> Pair<String, String>,
) {
    BackHandler { onBack() }
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf("") }
    var selectedOption by remember { mutableStateOf(tool.quickOptions.firstOrNull()) }
    var attachedImage by remember { mutableStateOf<Uri?>(null) }
    var docName by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) attachedImage = uri }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (name, snippet) = onReadDocument(uri)
                docName = name
                if (input.isBlank()) input = snippet.take(1200)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tool.accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(tool.icon, contentDescription = null, tint = tool.accentColor)
                }
                Column {
                    Text(tool.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        tool.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (!isLiveAiConnected) {
            item {
                FirebaseNoticeBanner(
                    text = "This tool runs in labeled preview mode because live Gemini AI requires Firebase setup.",
                )
            }
        }

        if (tool.quickOptions.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tool.quickOptions) { option ->
                        val active = option == selectedOption
                        Surface(
                            onClick = { selectedOption = option },
                            shape = RoundedCornerShape(50),
                            color = if (active) tool.accentColor.copy(alpha = 0.25f) else ext.glassSurface,
                            border = BorderStroke(1.dp, if (active) tool.accentColor else ext.glassBorderSubtle),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) tool.accentColor else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(tool.inputHint) },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tool_input_field"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { input = tool.samplePrompt },
                        shape = RoundedCornerShape(12.dp),
                        color = ext.glassSurfaceStrong,
                        border = BorderStroke(1.dp, ext.glassBorderSubtle),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("Try Sample", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (tool.supportsImage) {
                        IconButton(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(
                                Icons.Rounded.Image,
                                contentDescription = "Pick image",
                                tint = if (attachedImage != null) ext.glowCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (tool.supportsDocument) {
                        IconButton(onClick = {
                            docPicker.launch(arrayOf("text/plain", "text/markdown", "text/csv", "application/pdf"))
                        }) {
                            Icon(
                                Icons.Rounded.AttachFile,
                                contentDescription = "Pick document",
                                tint = if (docName != null) ext.glowPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    NeonPrimaryButton(
                        label = if (isRunning) "Running..." else "Generate",
                        enabled = !isRunning,
                        onClick = {
                            val imgUri = attachedImage
                            scope.launch {
                                val bmp = if (imgUri != null) {
                                    LocalImageProcessor.loadScaledBitmap(context, imgUri, maxDim = 1024)
                                } else null
                                onRunTool(input, selectedOption, imgUri != null, docName, bmp)
                            }
                        },
                        leadingIcon = {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        },
                        modifier = Modifier.testTag("tool_generate_button"),
                    )
                }
                if (attachedImage != null || docName != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = listOfNotNull(
                            if (attachedImage != null) "Image attached" else null,
                            docName?.let { "File: $it" },
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.glowCyan,
                    )
                }
            }
        }

        if (output.isNotBlank()) {
            item {
                GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Output Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.glowCyan,
                        )
                        Row {
                            IconButton(onClick = { clipboard.setText(AnnotatedString(output)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output")
                            }
                            IconButton(onClick = { LocalImageProcessor.shareText(context, output, tool.title) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share output")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MarkdownText(markdown = output)
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        onClick = { onSaveToChat(input.ifBlank { tool.samplePrompt }, output) },
                        shape = RoundedCornerShape(12.dp),
                        color = ext.glowPurple.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, ext.glowPurple.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Continue in Chat", style = MaterialTheme.typography.labelLarge, color = ext.glowPurple)
                        }
                    }
                }
            }
        }
    }
}
