package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.image.LocalImageProcessor
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.model.AppLanguage
import com.example.ui.components.AnimatedAiOrb
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownText
import com.example.ui.theme.SmartAiTheme
import kotlinx.coroutines.launch

private val SUGGESTED_QUESTIONS = listOf(
    "Explain quantum computing simply",
    "Roman Urdu mein Python seekhne ka plan",
    "Write a Kotlin coroutine with timeout",
    "Translate 'Knowledge is power' to Urdu",
    "Solve 3x² - 12x + 9 = 0 step by step",
)

@Composable
fun ChatScreen(
    messages: List<MessageEntity>,
    activeLanguage: AppLanguage,
    isGenerating: Boolean,
    streamingText: String,
    isLiveAiConnected: Boolean = false,
    onSendMessage: (String, String?, Boolean, String?, Bitmap?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onEditMessage: (MessageEntity, String) -> Unit,
    onDeleteMessage: (MessageEntity) -> Unit,
    onSpeak: (String) -> Unit,
    onNewChat: () -> Unit,
    onOpenHistory: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onReadDocument: suspend (Uri) -> Pair<String, String>,
    draftText: String? = null,
    onDraftChanged: ((String) -> Unit)? = null,
    chatWeatherSnapshot: com.example.data.model.WeatherSnapshot? = null,
    onOpenFullWeather: (() -> Unit)? = null,
) {
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var localInputText by remember { mutableStateOf("") }
    val inputText = draftText ?: localInputText
    fun updateInput(newText: String) {
        if (onDraftChanged != null) onDraftChanged(newText) else localInputText = newText
    }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }

    var attachedImageUri by remember { mutableStateOf<Uri?>(null) }
    var attachedDocName by remember { mutableStateOf<String?>(null) }
    var attachedDocContent by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedImageUri = uri
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (name, snippet) = onReadDocument(uri)
                attachedDocName = name
                attachedDocContent = snippet
            }
        }
    }

    LaunchedEffect(messages.size, streamingText.length, isGenerating, chatWeatherSnapshot?.updatedAtMillis) {
        val extra = (if (isGenerating) 1 else 0) + (if (chatWeatherSnapshot != null && !isGenerating) 1 else 0)
        val lastIdx = (messages.size - 1 + extra).coerceAtLeast(0)
        if (messages.isNotEmpty() || streamingText.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(index = lastIdx) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 84.dp),
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                AnimatedAiOrb(size = 40.dp, isActive = isGenerating)
                Column {
                    Text(
                        text = "SMART AI Chat",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                    )
                    Text(
                        text = if (isGenerating) {
                            if (isLiveAiConnected) "Gemini streaming..." else "Streaming preview..."
                        } else {
                            if (isLiveAiConnected) "${activeLanguage.displayName} • Gemini AI" else "${activeLanguage.displayName} • Offline Saved"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGenerating) ext.glowCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { showLanguageMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Select language",
                            tint = ext.glowCyan,
                        )
                    }
                    DropdownMenu(
                        expanded = showLanguageMenu,
                        onDismissRequest = { showLanguageMenu = false },
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text("${lang.displayName} (${lang.nativeLabel})") },
                                onClick = {
                                    onSelectLanguage(lang)
                                    showLanguageMenu = false
                                },
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("chat_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Chat history",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("chat_new_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddComment,
                        contentDescription = "New chat",
                        tint = ext.glowPurple,
                    )
                }
            }
        }

        if (!isLiveAiConnected) {
            FirebaseNoticeBanner(
                text = "Preview Mode: Live Gemini AI requires Firebase. Messages below are saved locally and show labeled placeholder replies.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }

        // Messages List
        if (messages.isEmpty() && !isGenerating) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedAiOrb(size = 116.dp, isActive = false)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Ask Anything",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Supports English, Urdu, Pakistani Urdu, Roman Urdu, Arabic & more.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(18.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SUGGESTED_QUESTIONS) { prompt ->
                        Surface(
                            onClick = { onSendMessage(prompt, null, false, null, null) },
                            shape = RoundedCornerShape(16.dp),
                            color = ext.glassSurface,
                            border = BorderStroke(1.dp, ext.glassBorder),
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                        onShare = { LocalImageProcessor.shareText(context, msg.content, "Smart AI Response") },
                        onSpeak = { onSpeak(msg.content) },
                        onEdit = if (msg.role == "user") {
                            {
                                editingMessage = msg
                                editDraft = msg.content
                            }
                        } else null,
                        onDelete = { onDeleteMessage(msg) },
                        onRegenerate = if (msg.role == "assistant" && msg == messages.lastOrNull()) onRegenerate else null,
                    )
                }

                if (chatWeatherSnapshot != null && !isGenerating && onOpenFullWeather != null) {
                    item(key = "chat_live_weather_card_${chatWeatherSnapshot.updatedAtMillis}") {
                        com.example.ui.components.ChatLiveWeatherCard(
                            snapshot = chatWeatherSnapshot,
                            language = activeLanguage,
                            onOpenFullWeather = onOpenFullWeather,
                        )
                    }
                }

                if (isGenerating) {
                    item(key = "streaming_bubble") {
                        ChatMessageBubble(
                            message = MessageEntity(
                                id = -1,
                                conversationId = -1,
                                role = "assistant",
                                content = if (streamingText.isNotEmpty()) "$streamingText ▍" else "Thinking...",
                                isPlaceholder = !isLiveAiConnected,
                            ),
                            onCopy = {},
                            onShare = {},
                            onSpeak = {},
                            onEdit = null,
                            onDelete = {},
                            onRegenerate = null,
                        )
                    }
                }
            }
        }

        // Attachment Chips
        if (attachedImageUri != null || attachedDocName != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (attachedImageUri != null) {
                    AttachmentChip(
                        label = "Image attached",
                        icon = Icons.Rounded.Image,
                        onRemove = { attachedImageUri = null },
                    )
                }
                if (attachedDocName != null) {
                    AttachmentChip(
                        label = attachedDocName ?: "Document",
                        icon = Icons.Rounded.AttachFile,
                        onRemove = {
                            attachedDocName = null
                            attachedDocContent = null
                        },
                    )
                }
            }
        }

        // Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(ext.glassSurfaceStrong)
                .border(1.dp, ext.glassBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = "Attach image",
                    tint = ext.glowCyan,
                )
            }
            IconButton(
                onClick = {
                    documentPicker.launch(arrayOf("text/plain", "text/markdown", "text/csv", "application/pdf"))
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.AttachFile,
                    contentDescription = "Attach document",
                    tint = ext.glowPurple,
                )
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { updateInput(it) },
                placeholder = {
                    Text(
                        text = "Message Smart AI...",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
            )

            if (isGenerating) {
                IconButton(
                    onClick = onStopGeneration,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
                        .testTag("chat_stop_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop generation",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        val toSend = inputText.trim()
                        if (toSend.isNotEmpty() || attachedImageUri != null || attachedDocName != null) {
                            val imgUri = attachedImageUri
                            val docNameSnapshot = attachedDocName
                            val docContentSnapshot = attachedDocContent
                            val label = listOfNotNull(
                                if (imgUri != null) "Image" else null,
                                docNameSnapshot,
                            ).joinToString(" • ").ifBlank { null }
                            updateInput("")
                            attachedImageUri = null
                            attachedDocName = null
                            attachedDocContent = null
                            scope.launch {
                                val bmp = if (imgUri != null) {
                                    LocalImageProcessor.loadScaledBitmap(context, imgUri, maxDim = 1024)
                                } else null
                                onSendMessage(
                                    toSend.ifEmpty { "Please analyze the attached item." },
                                    label,
                                    imgUri != null,
                                    docContentSnapshot,
                                    bmp,
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ext.primaryGradient)
                        .testTag("chat_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = Color.White,
                    )
                }
            }
        }
    }

    // Edit Message Dialog
    val editing = editingMessage
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditMessage(editing, editDraft)
                        editingMessage = null
                    }
                ) { Text("Save & Resend") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AttachmentChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onRemove: () -> Unit,
) {
    val ext = SmartAiTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.glassSurfaceStrong,
        border = BorderStroke(1.dp, ext.glowCyan.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = ext.glowCyan, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSpeak: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: () -> Unit,
    onRegenerate: (() -> Unit)?,
) {
    val ext = SmartAiTheme.colors
    val isUser = message.role == "user"
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isUser) 20.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 20.dp,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(bubbleShape)
                .background(if (isUser) ext.userBubble else ext.aiBubble)
                .border(
                    width = 1.dp,
                    color = if (isUser) ext.glowCyan.copy(alpha = 0.35f) else ext.glassBorderSubtle,
                    shape = bubbleShape,
                )
                .padding(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!message.attachmentLabel.isNullOrBlank()) {
                    Text(
                        text = "📎 ${message.attachmentLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) Color.White.copy(alpha = 0.85f) else ext.glowCyan,
                    )
                }
                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                } else {
                    MarkdownText(
                        markdown = message.content,
                        textColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Actions row
        if (message.id > 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCopy) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Copy message",
                        tint = ext.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (!isUser) {
                    IconButton(onClick = onSpeak) {
                        Icon(
                            Icons.Rounded.VolumeUp,
                            contentDescription = "Speak reply",
                            tint = ext.textTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share reply",
                            tint = ext.textTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (onRegenerate != null) {
                        IconButton(onClick = onRegenerate) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Regenerate reply",
                                tint = ext.textTertiary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit message",
                            tint = ext.textTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete message",
                        tint = ext.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ChatHistoryScreen(
    conversations: List<ConversationEntity>,
    onBack: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onRename: (ConversationEntity, String) -> Unit,
    onTogglePin: (ConversationEntity) -> Unit,
    onToggleFavorite: (ConversationEntity) -> Unit,
    onDelete: (Long) -> Unit,
) {
    BackHandler { onBack() }
    val ext = SmartAiTheme.colors
    var query by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var renamingConv by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filtered = conversations.filter { conv ->
        val matchesQuery = query.isBlank() || conv.title.contains(query, ignoreCase = true)
        val matchesFav = !onlyFavorites || conv.isFavorite
        matchesQuery && matchesFav
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Chat History",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = { onlyFavorites = !onlyFavorites },
                shape = RoundedCornerShape(50),
                color = if (onlyFavorites) ext.glowPurple.copy(alpha = 0.25f) else ext.glassSurface,
                border = BorderStroke(1.dp, if (onlyFavorites) ext.glowPurple else ext.glassBorderSubtle),
                modifier = Modifier.height(48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        if (onlyFavorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (onlyFavorites) ext.glowPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text("Favorites", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search saved chats...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No matching conversations yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                items(filtered, key = { it.id }) { conv ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenConversation(conv.id) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = conv.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatRelativeDate(conv.updatedAt)} • ${AppLanguage.fromCode(conv.languageCode).displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onTogglePin(conv) }) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = "Pin chat",
                                    tint = if (conv.isPinned) ext.glowCyan else ext.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(conv) }) {
                                Icon(
                                    if (conv.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite chat",
                                    tint = if (conv.isFavorite) ext.glowPurple else ext.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = {
                                renamingConv = conv
                                renameText = conv.title
                            }) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Rename chat",
                                    tint = ext.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onDelete(conv.id) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete chat",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val toRename = renamingConv
    if (toRename != null) {
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(toRename, renameText)
                        renamingConv = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text("Cancel") }
            },
        )
    }
}
