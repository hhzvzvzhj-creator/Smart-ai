package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.image.LocalImageProcessor
import com.example.data.local.UserPrefsState
import com.example.data.model.AppLanguage
import com.example.data.model.SubScreen
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.SmartAiTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    prefs: UserPrefsState,
    conversationCount: Int,
    memoryCount: Int,
    savedNewsCount: Int,
    signedInName: String? = null,
    signedInEmail: String? = null,
    isSignedIn: Boolean = false,
    isAuthBusy: Boolean = false,
    isSyncingCloud: Boolean = false,
    lastSyncStatus: String? = null,
    isLiveAiConnected: Boolean = false,
    onGoogleSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSyncToCloud: () -> Unit = {},
    onPullCloudMemories: () -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetAutoRead: (Boolean) -> Unit,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetDisplayName: (String) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    onExportJson: suspend () -> String,
    onClearAllData: () -> Unit,
) {
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf(prefs.displayName) }
    var showLimitsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Profile & Settings",
                style = MaterialTheme.typography.headlineLarge.copy(brush = ext.accentGradient),
            )
        }

        // Local Guest Profile Card
        item {
            GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(ext.primaryGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSignedIn && !signedInName.isNullOrBlank()) signedInName else prefs.displayName,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = if (isSignedIn) {
                                signedInEmail ?: "Signed in with Google"
                            } else {
                                "Guest Mode • Local Offline Storage"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = {
                        nameDraft = prefs.displayName
                        showNameDialog = true
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit display name", tint = ext.glowCyan)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatColumn("Chats", "$conversationCount")
                    StatColumn("Memories", "$memoryCount")
                    StatColumn("Saved News", "$savedNewsCount")
                }
            }
        }

        // Google Sign-In & Cloud Firestore Sync Card
        item {
            GlassCard(highlightBorder = isSignedIn, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = if (isSignedIn) ext.success else ext.glowCyan,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSignedIn) "Cloud Sync Ready" else "Firebase Cloud Backup",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (isSignedIn) {
                                "Signed in via Google. Sync your chats, memories & saved news across devices."
                            } else {
                                "Sign in with Google to back up chats & memories to Cloud Firestore."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (!isSignedIn) {
                    NeonPrimaryButton(
                        label = if (isAuthBusy) "Signing in..." else "Sign in with Google",
                        enabled = !isAuthBusy,
                        onClick = onGoogleSignIn,
                        leadingIcon = {
                            if (isAuthBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button"),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        NeonPrimaryButton(
                            label = if (isSyncingCloud) "Syncing..." else "Sync Now",
                            enabled = !isSyncingCloud,
                            onClick = onSyncToCloud,
                            leadingIcon = {
                                if (isSyncingCloud) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("cloud_sync_now_button"),
                        )
                        Surface(
                            onClick = { if (!isSyncingCloud) onPullCloudMemories() },
                            shape = RoundedCornerShape(16.dp),
                            color = ext.glassSurfaceStrong,
                            border = BorderStroke(1.dp, ext.glowPurple.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("cloud_pull_memories_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                modifier = Modifier.padding(horizontal = 8.dp),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = ext.glowPurple, modifier = Modifier.size(16.dp))
                                Text("Pull Memories", style = MaterialTheme.typography.labelLarge, color = ext.glowPurple)
                            }
                        }
                    }
                    if (!lastSyncStatus.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = lastSyncStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.glowCyan,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        onClick = { if (!isAuthBusy) onSignOut() },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, ext.glassBorderSubtle),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_sign_out_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Text("Sign Out", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Theme Selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = ext.glowPurple)
                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        val active = prefs.themeMode == mode
                        Surface(
                            onClick = { onSetThemeMode(mode) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) ext.glowBlue.copy(alpha = 0.25f) else ext.glassSurfaceStrong,
                            border = BorderStroke(1.dp, if (active) ext.glowCyan else ext.glassBorderSubtle),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("theme_${mode.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Language Selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = ext.glowCyan)
                    Text("Preferred Language", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppLanguage.entries) { lang ->
                        val active = prefs.languageCode == lang.code
                        Surface(
                            onClick = { onSetLanguage(lang) },
                            shape = RoundedCornerShape(50),
                            color = if (active) ext.glowPurple.copy(alpha = 0.25f) else ext.glassSurfaceStrong,
                            border = BorderStroke(1.dp, if (active) ext.glowPurple else ext.glassBorderSubtle),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "${lang.displayName} (${lang.nativeLabel})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) ext.glowPurple else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Toggles
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingToggleRow(
                    title = "AI Memory Enabled",
                    subtitle = "Save & reference approved local notes",
                    icon = Icons.Rounded.Psychology,
                    checked = prefs.memoryEnabled,
                    onCheckedChange = onSetMemoryEnabled,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Auto-Read Voice Replies",
                    subtitle = "Speak assistant responses automatically",
                    icon = Icons.Rounded.VolumeUp,
                    checked = prefs.autoReadReplies,
                    onCheckedChange = onSetAutoRead,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Weather & News Alerts",
                    subtitle = "In-app update indicators preference",
                    icon = Icons.Rounded.Notifications,
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = onSetNotifications,
                )
            }
        }

        // Actions
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingActionRow("Manage AI Memories", "$memoryCount local items saved", Icons.Rounded.Psychology) {
                    onOpenSubScreen(SubScreen.MemoryManager)
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingActionRow("Export My Data (JSON)", "Share chats & memories backup", Icons.Rounded.Download) {
                    scope.launch {
                        val json = onExportJson()
                        LocalImageProcessor.shareText(context, json, "Smart AI Data Export (JSON)")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingActionRow("Free Tier & API Usage Limits", "Transparent service disclosures", Icons.Rounded.Info) {
                    showLimitsDialog = true
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingActionRow("About Smart AI", "Version 1.0 • No Subscriptions", Icons.Rounded.Info) {
                    showAboutDialog = true
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingActionRow(
                    title = "Delete All Local Data",
                    subtitle = "Wipe chats, memories, saved news & studio history",
                    icon = Icons.Rounded.DeleteForever,
                    tint = MaterialTheme.colorScheme.error,
                ) {
                    showClearDialog = true
                }
            }
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Edit Profile Name") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetDisplayName(nameDraft)
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showLimitsDialog) {
        AlertDialog(
            onDismissRequest = { showLimitsDialog = false },
            title = { Text("Free Tier & API Limits") },
            text = {
                Text(
                    "• Smart AI has zero paid subscriptions and zero locked premium tiers.\n" +
                        "• Gemini AI Chat, Voice Q&A, News Summaries, and 20 Tools run via Firebase AI Logic with App Check protection (no API key required).\n" +
                        "• Cloud Backup & Sync uses Firebase Authentication (Google Sign-In) and Cloud Firestore.\n" +
                        "• Gemini Image Generation requires the Firebase Blaze billing plan.\n" +
                        "• Live Weather uses Open-Meteo's free tier (~10,000 requests/day).\n" +
                        "• Live News fetches public RSS feeds directly (Dawn, BBC, Google News).\n" +
                        "• Voice recognition & speech playback use on-device Android APIs.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showLimitsDialog = false }) { Text("Got It") }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Smart AI") },
            text = {
                Text(
                    "Smart AI — Your Intelligent AI Assistant.\n\n" +
                        "Built with Kotlin, Jetpack Compose, Material 3, Room offline storage, DataStore, Open-Meteo live weather, live RSS news, and Android Speech APIs.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Delete All Local Data?") },
            text = { Text("This will permanently erase your local chat history, memories, bookmarked news, and image studio history.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllData()
                    showClearDialog = false
                }) { Text("Delete Everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = SmartAiTheme.colors.glowCyan)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = SmartAiTheme.colors.glowCyan)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = SmartAiTheme.colors.glowCyan,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
