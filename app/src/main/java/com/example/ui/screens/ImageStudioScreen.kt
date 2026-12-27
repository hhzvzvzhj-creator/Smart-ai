package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.image.LocalImageFilter
import com.example.data.image.LocalImageProcessor
import com.example.data.local.ImageHistoryEntity
import com.example.data.model.LoadableState
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.SmartAiTheme
import kotlinx.coroutines.launch
import java.io.File

private val AI_IMAGE_STYLES = listOf(
    "Cyberpunk Neon",
    "Photorealistic",
    "Digital Art",
    "Anime",
    "Watercolor",
    "3D Render",
)

@Composable
fun ImageStudioScreen(
    history: List<ImageHistoryEntity>,
    isLiveAiConnected: Boolean = false,
    imageGenState: LoadableState<Bitmap> = LoadableState.Idle,
    onBack: () -> Unit,
    onSaveHistory: (String, String, String) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onGenerateAiImage: (String, String) -> Unit,
    onClearImageGenState: () -> Unit = {},
    onShowToast: (String) -> Unit,
) {
    BackHandler { onBack() }
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var filteredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFilter by remember { mutableStateOf(LocalImageFilter.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }

    var genPrompt by remember { mutableStateOf("") }
    var genStyle by remember { mutableStateOf(AI_IMAGE_STYLES.first()) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = LocalImageProcessor.loadScaledBitmap(context, uri)
                if (bmp != null) {
                    selectedBitmap = bmp
                    selectedFilter = LocalImageFilter.ORIGINAL
                    brightness = 0f
                    contrast = 1f
                }
            }
        }
    }

    LaunchedEffect(selectedBitmap, selectedFilter, brightness, contrast) {
        val base = selectedBitmap
        filteredBitmap = if (base != null) {
            LocalImageProcessor.applyFilter(base, selectedFilter, brightness, contrast)
        } else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("AI Image Studio", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (isLiveAiConnected) "On-device filters • Live Gemini image generation" else "On-device filters free • Cloud AI generation needs Firebase",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Photo Picker & Real Local Editor
        item {
            GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                val preview = filteredBitmap
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Edited photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.2f)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ext.glassSurfaceStrong)
                            .border(1.dp, ext.glassBorderSubtle, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = ext.glowCyan, modifier = Modifier.size(36.dp))
                            Text("Pick a photo to enhance & apply artistic filters", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NeonPrimaryButton(
                        label = if (selectedBitmap == null) "Pick Photo" else "Change Photo",
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f),
                    )
                    if (preview != null) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    LocalImageProcessor.saveToGallery(context, preview, "Smart AI ${selectedFilter.label}")
                                        .onSuccess {
                                            val path = LocalImageProcessor.saveToInternalHistory(context, preview)
                                            if (path != null) {
                                                onSaveHistory("Enhanced Photo", selectedFilter.label, path)
                                            }
                                            onShowToast("Saved to Pictures/SmartAI")
                                        }
                                        .onFailure { onShowToast("Save failed: ${it.localizedMessage}") }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = ext.glowPurple.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ext.glowPurple),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Save image", tint = ext.glowPurple)
                                Text("Save", style = MaterialTheme.typography.labelLarge, color = ext.glowPurple)
                            }
                        }
                    }
                }
            }
        }

        if (selectedBitmap != null) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LocalImageFilter.entries) { filter ->
                        val active = filter == selectedFilter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = RoundedCornerShape(50),
                            color = if (active) ext.glowCyan.copy(alpha = 0.22f) else ext.glassSurface,
                            border = BorderStroke(1.dp, if (active) ext.glowCyan else ext.glassBorderSubtle),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Brightness (${brightness.toInt()})", style = MaterialTheme.typography.labelMedium)
                    Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -60f..60f)
                    Text("Contrast (${"%.2f".format(contrast)}x)", style = MaterialTheme.typography.labelMedium)
                    Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.6f)
                }
            }
        }

        // AI Text-to-Image Section (Live Gemini)
        item {
            GlassCard(highlightBorder = isLiveAiConnected, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.glowPurple)
                    Text("AI Text-to-Image Generator", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (isLiveAiConnected) {
                    Text(
                        text = "Powered by Gemini image generation (requires Firebase Blaze billing plan).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FirebaseNoticeBanner(
                        text = "Cloud AI image generation requires Firebase AI Logic (Blaze plan).",
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AI_IMAGE_STYLES) { style ->
                        val active = style == genStyle
                        Surface(
                            onClick = { genStyle = style },
                            shape = RoundedCornerShape(50),
                            color = if (active) ext.glowPurple.copy(alpha = 0.25f) else ext.glassSurfaceStrong,
                            border = BorderStroke(1.dp, if (active) ext.glowPurple else ext.glassBorderSubtle),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = style,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) ext.glowPurple else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = genPrompt,
                    onValueChange = { genPrompt = it },
                    placeholder = { Text("Describe the artwork you want to generate...") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                val isGeneratingImg = imageGenState is LoadableState.Loading
                NeonPrimaryButton(
                    label = if (isGeneratingImg) "Generating (up to 60s)..." else "Generate Artwork",
                    enabled = !isGeneratingImg,
                    onClick = {
                        onGenerateAiImage(genPrompt.ifBlank { "Futuristic neon smart city at night" }, genStyle)
                    },
                    leadingIcon = {
                        if (isGeneratingImg) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                when (imageGenState) {
                    LoadableState.Idle -> Unit
                    LoadableState.Loading -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Creating your image with Gemini. This can take 15–60 seconds...",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.glowCyan,
                        )
                    }
                    is LoadableState.Error -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = imageGenState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is LoadableState.Success -> {
                        val genBitmap = imageGenState.data
                        Spacer(modifier = Modifier.height(12.dp))
                        Image(
                            bitmap = genBitmap.asImageBitmap(),
                            contentDescription = "AI generated artwork",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.25f)),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                onClick = {
                                    scope.launch {
                                        LocalImageProcessor.saveToGallery(context, genBitmap, "Smart AI Generated")
                                            .onSuccess {
                                                val path = LocalImageProcessor.saveToInternalHistory(context, genBitmap)
                                                if (path != null) {
                                                    onSaveHistory(
                                                        genPrompt.take(28).ifBlank { "AI Artwork" },
                                                        genStyle,
                                                        path,
                                                    )
                                                }
                                                onShowToast("Saved to Pictures/SmartAI")
                                            }
                                            .onFailure { onShowToast("Save failed: ${it.localizedMessage}") }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = ext.glowCyan.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, ext.glowCyan),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Save generated image", tint = ext.glowCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Artwork", style = MaterialTheme.typography.labelLarge, color = ext.glowCyan)
                                }
                            }
                            Surface(
                                onClick = onClearImageGenState,
                                shape = RoundedCornerShape(14.dp),
                                color = ext.glassSurfaceStrong,
                                border = BorderStroke(1.dp, ext.glassBorderSubtle),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                    Text("Clear", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item { Text("Saved Studio History", style = MaterialTheme.typography.titleLarge) }
            items(history, key = { it.id }) { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AsyncImage(
                            model = File(item.imagePath),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Filter: ${item.filterName} • ${formatRelativeDate(item.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteHistory(item.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete history", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
