package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SmartAiTheme
import kotlin.math.sin

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    highlightBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = SmartAiTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(listOf(ext.glowCyan.copy(alpha = 0.65f), ext.glowPurple.copy(alpha = 0.55f)))
    } else {
        Brush.linearGradient(listOf(ext.glassBorder, ext.glassBorderSubtle))
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clip(shape).clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    Column(
        modifier = modifier
            .then(clickableModifier)
            .background(ext.glassSurface, shape)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun AnimatedAiOrb(
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    isActive: Boolean = false,
    amplitude: Float = 0f,
    onClick: (() -> Unit)? = null,
) {
    val ext = SmartAiTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "orb")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 900 else 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 4500 else 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation",
    )
    val dynamicScale = pulse + (amplitude * 0.14f)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ai_orb_avatar_1798364572978)
    } else null

    Box(
        modifier = modifier
            .size(size)
            .then(if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        // Outer radial neon glow halo
        Canvas(modifier = Modifier.fillMaxSize().scale(dynamicScale)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ext.glowCyan.copy(alpha = if (isActive) 0.42f else 0.28f),
                        ext.glowPurple.copy(alpha = if (isActive) 0.30f else 0.18f),
                        Color.Transparent,
                    ),
                ),
                radius = this.size.minDimension / 2f,
            )
        }

        // Orbiting neon ring
        Canvas(
            modifier = Modifier
                .size(size * 0.88f)
                .rotate(rotation),
        ) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        ext.glowCyan,
                        ext.glowBlue,
                        ext.glowPurple,
                        Color.Transparent,
                    )
                ),
                startAngle = 0f,
                sweepAngle = 290f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx()),
            )
        }

        // Inner holographic orb asset
        Box(
            modifier = Modifier
                .size(size * 0.72f)
                .scale(0.96f + amplitude * 0.08f)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(ext.glowCyan.copy(alpha = 0.8f), ext.glowPurple.copy(alpha = 0.8f))),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = R.drawable.img_ai_orb_avatar_1798364572978,
                contentDescription = "Smart AI assistant orb",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun LiveWaveformView(
    isActive: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 22,
) {
    val ext = SmartAiTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(modifier = modifier.height(54.dp).fillMaxWidth()) {
        val barWidth = (size.width / (barCount * 1.85f)).coerceAtLeast(3.dp.toPx())
        val gap = (size.width - (barWidth * barCount)) / (barCount - 1).coerceAtLeast(1)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val normalizedPos = i.toFloat() / barCount
            val envelope = sin(normalizedPos * Math.PI).toFloat()
            val waveVal = if (isActive) {
                val base = 0.25f + (rmsLevel * 0.75f)
                val osc = (sin(phase + i * 0.55f).toFloat() + 1f) / 2f
                (base * (0.35f + 0.65f * osc) * (0.4f + 0.6f * envelope)).coerceIn(0.12f, 1f)
            } else {
                0.12f + 0.08f * envelope
            }
            val barHeight = (size.height * waveVal).coerceAtLeast(6.dp.toPx())
            val x = i * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(ext.glowCyan, ext.glowPurple)),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                alpha = if (isActive) 0.95f else 0.4f,
            )
        }
    }
}

@Composable
fun FirebaseNoticeBanner(
    text: String = "Gemini AI requires Firebase setup. Showing clearly labeled placeholder preview outputs.",
    modifier: Modifier = Modifier,
) {
    val ext = SmartAiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ext.warning.copy(alpha = if (ext.isDark) 0.14f else 0.12f))
            .border(1.dp, ext.warning.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = ext.warning,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = SmartAiTheme.colors.glowCyan,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun NeonPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val ext = SmartAiTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(ext.primaryGradient, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .height(48.dp)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadingIcon?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val ext = SmartAiTheme.colors
    val clipboard = LocalClipboardManager.current
    val segments = markdown.split("```")

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEachIndexed { index, segment ->
            if (index % 2 == 1) {
                val lines = segment.lines()
                val lang = lines.firstOrNull()?.trim().orEmpty()
                val code = if (lines.size > 1 && lang.length <= 16 && !lang.contains(" ")) {
                    lines.drop(1).joinToString("\n").trimEnd()
                } else {
                    segment.trim()
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.codeBackground)
                        .border(1.dp, ext.glassBorderSubtle, RoundedCornerShape(12.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(start = 12.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = lang.ifBlank { "code" },
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.glowCyan,
                        )
                        IconButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy code",
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                val clean = segment.trim()
                if (clean.isNotEmpty()) {
                    val annotated = buildMarkdownAnnotatedString(clean, ext.glowCyan)
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                    )
                }
            }
        }
    }
}

private fun buildMarkdownAnnotatedString(text: String, accent: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(text.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(text[i]); i++
                    }
                }
                text[i] == '_' && (i == 0 || text[i - 1].isWhitespace() || text[i - 1] == '\n') -> {
                    val end = text.indexOf('_', i + 1)
                    if (end > i + 1 && !text.substring(i + 1, end).contains('\n')) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(text[i]); i++
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = accent,
                                fontSize = 13.sp,
                            )
                        ) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(text[i]); i++
                    }
                }
                else -> {
                    append(text[i]); i++
                }
            }
        }
    }
}

@Composable
fun SplashScreenOverlay() {
    val ext = SmartAiTheme.colors
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_nebula_1798364574516)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.backgroundDeep),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = R.drawable.img_hero_nebula_1798364574516,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.55f),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            AnimatedAiOrb(size = 180.dp, isActive = true)
            Text(
                text = "SMART AI",
                style = MaterialTheme.typography.displayMedium.copy(
                    brush = ext.accentGradient,
                ),
            )
            Text(
                text = "Your Intelligent AI Assistant",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = ext.glassSurface,
                border = BorderStroke(1.dp, ext.glassBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ext.glowCyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "100% Free • No Subscriptions",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
