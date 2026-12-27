package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.UserPrefsState
import com.example.data.voice.VoiceUiState
import com.example.ui.components.AnimatedAiOrb
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveWaveformView
import com.example.ui.theme.SmartAiTheme

private val VOICE_LOCALES = listOf(
    "English" to "en-US",
    "Urdu (PK)" to "ur-PK",
    "Arabic" to "ar-SA",
    "Hindi" to "hi-IN",
)

@Composable
fun VoiceScreen(
    voiceState: VoiceUiState,
    prefs: UserPrefsState,
    transcriptLog: List<Pair<String, String>>,
    isLiveAiConnected: Boolean = false,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onReplayText: (String) -> Unit,
    onSelectVoiceLocale: (String) -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onSelectVoiceName: (String) -> Unit,
) {
    val ext = SmartAiTheme.colors
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            onStartListening()
        } else {
            permissionDenied = true
        }
    }

    fun triggerMic() {
        if (voiceState.isListening) {
            onStopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onStartListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Voice Assistant",
                    style = MaterialTheme.typography.headlineLarge.copy(brush = ext.accentGradient),
                )
                Text(
                    text = if (isLiveAiConnected) "Live Gemini AI • Android Speech & TTS" else "On-Device Speech-to-Text & Text-to-Speech",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!isLiveAiConnected) {
            item {
                FirebaseNoticeBanner(
                    text = "Voice recognition & playback are real on-device Android APIs. AI replies use placeholder preview until Firebase AI Logic is enabled.",
                )
            }
        }

        // Language selector pills
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(VOICE_LOCALES) { (label, locale) ->
                    val selected = prefs.voiceLanguageCode == locale
                    Surface(
                        onClick = { onSelectVoiceLocale(locale) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) ext.glowBlue.copy(alpha = 0.24f) else ext.glassSurface,
                        border = BorderStroke(1.dp, if (selected) ext.glowCyan else ext.glassBorderSubtle),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Central Interactive Voice Orb
        item {
            GlassCard(
                highlightBorder = voiceState.isListening || voiceState.isSpeaking,
                cornerRadius = 28.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AnimatedAiOrb(
                        size = 186.dp,
                        isActive = voiceState.isListening || voiceState.isSpeaking,
                        amplitude = if (voiceState.isListening) voiceState.rmsDb else if (voiceState.isSpeaking) 0.55f else 0f,
                        onClick = { triggerMic() },
                    )

                    LiveWaveformView(
                        isActive = voiceState.isListening || voiceState.isSpeaking,
                        rmsLevel = if (voiceState.isListening) voiceState.rmsDb else 0.48f,
                    )

                    Text(
                        text = voiceState.statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (voiceState.isListening) ext.glowCyan else MaterialTheme.colorScheme.onSurface,
                    )

                    if (voiceState.partialTranscript.isNotBlank()) {
                        Text(
                            text = "\"${voiceState.partialTranscript}\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (permissionDenied) {
                        Text(
                            text = "Microphone permission is required for voice input. Allow access to speak.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (voiceState.errorMessage != null) {
                        Text(
                            text = voiceState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Stop TTS
                        IconButton(
                            onClick = onStopSpeaking,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(ext.glassSurfaceStrong),
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = "Stop speaking",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        // Primary Mic Button
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(
                                    if (voiceState.isListening) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        ext.glowBlue
                                    }
                                )
                                .clickable { triggerMic() }
                                .testTag("voice_mic_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (voiceState.isListening) "Stop listening" else "Start listening",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }

                        // Replay last answer
                        IconButton(
                            onClick = {
                                val last = transcriptLog.firstOrNull()?.second
                                if (!last.isNullOrBlank()) {
                                    onReplayText(last)
                                } else {
                                    onReplayText("Hello! Smart AI Voice Assistant is ready.")
                                }
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(ext.glassSurfaceStrong),
                        ) {
                            Icon(
                                Icons.Rounded.Replay,
                                contentDescription = "Replay voice",
                                tint = ext.glowCyan,
                            )
                        }
                    }
                }
            }
        }

        // Voice Speed & Selection Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Speaking Speed", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${"%.1f".format(prefs.voiceSpeed)}x",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.glowCyan,
                    )
                }
                Slider(
                    value = prefs.voiceSpeed,
                    onValueChange = onChangeSpeed,
                    valueRange = 0.6f..1.8f,
                    colors = SliderDefaults.colors(
                        thumbColor = ext.glowCyan,
                        activeTrackColor = ext.glowBlue,
                    ),
                )
                if (voiceState.availableVoices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Available Device Voices",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(voiceState.availableVoices.take(8)) { voiceName ->
                            val isSelected = voiceName == voiceState.selectedVoiceName
                            Surface(
                                onClick = { onSelectVoiceName(voiceName) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) ext.glowPurple.copy(alpha = 0.25f) else ext.glassSurfaceStrong,
                                border = BorderStroke(1.dp, if (isSelected) ext.glowPurple else ext.glassBorderSubtle),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = voiceName.take(18),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transcript Log
        if (transcriptLog.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Voice Exchanges",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            items(transcriptLog) { (userText, replyText) ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "You: $userText",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.glowCyan,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = replyText.replace(Regex("[*_`#>]"), "").take(280),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { onReplayText(replyText) }) {
                            Icon(
                                Icons.Rounded.VolumeUp,
                                contentDescription = "Speak reply",
                                tint = ext.glowPurple,
                            )
                        }
                    }
                }
            }
        }
    }
}
