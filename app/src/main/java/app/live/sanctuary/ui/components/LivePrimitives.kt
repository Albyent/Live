package app.live.sanctuary.ui.components

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveTextStyles
import app.live.sanctuary.ui.theme.LiveThemeTokens
import java.util.Locale

enum class LiveTone {
    SAGE,
    OCHRE,
    TERRACOTTA,
    NEUTRAL
}

/**
 * Safely checks Android's system reduced-motion setting (`ANIMATOR_DURATION_SCALE == 0f`).
 * Returns false gracefully in Compose Previews or restricted contexts.
 */
@Composable
fun rememberPrefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun LiveCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LiveThemeTokens.colors.card,
    borderColor: Color = LiveThemeTokens.colors.border,
    contentPadding: PaddingValues = PaddingValues(LiveSpacing.cardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(LiveRadii.card)
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LivePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    tone: LiveTone = LiveTone.SAGE
) {
    val colors = LiveThemeTokens.colors
    val (bg, fg) = when (tone) {
        LiveTone.SAGE -> colors.sage to colors.onSage
        LiveTone.OCHRE -> colors.ochre to colors.onOchre
        LiveTone.TERRACOTTA -> colors.terracotta to colors.onTerracotta
        LiveTone.NEUTRAL -> colors.ink to colors.canvas
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = LiveSpacing.minTouchTarget),
        shape = RoundedCornerShape(LiveRadii.button),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = colors.well,
            disabledContentColor = colors.subtleInk
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiveSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    tone: LiveTone = LiveTone.NEUTRAL
) {
    val colors = LiveThemeTokens.colors
    val (container, border, contentColor) = when (tone) {
        LiveTone.SAGE -> Triple(colors.sageSoft, colors.sage.copy(alpha = 0.35f), colors.sageDeep)
        LiveTone.OCHRE -> Triple(colors.ochreSoft, colors.ochre.copy(alpha = 0.4f), colors.ochre)
        LiveTone.TERRACOTTA -> Triple(colors.terracottaSoft, colors.terracotta.copy(alpha = 0.4f), colors.terracotta)
        LiveTone.NEUTRAL -> Triple(colors.surface, colors.border, colors.ink)
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = LiveSpacing.minTouchTarget),
        shape = RoundedCornerShape(LiveRadii.button),
        border = BorderStroke(1.dp, if (enabled) border else colors.borderSubtle),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = container,
            contentColor = contentColor,
            disabledContainerColor = colors.well,
            disabledContentColor = colors.subtleInk
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiveGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    tone: LiveTone = LiveTone.NEUTRAL,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
) {
    val colors = LiveThemeTokens.colors
    val contentColor = when (tone) {
        LiveTone.SAGE -> colors.sage
        LiveTone.OCHRE -> colors.ochre
        LiveTone.TERRACOTTA -> colors.terracotta
        LiveTone.NEUTRAL -> colors.mutedInk
    }

    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = LiveSpacing.minTouchTarget),
        shape = RoundedCornerShape(LiveRadii.button),
        contentPadding = contentPadding,
        colors = ButtonDefaults.textButtonColors(
            contentColor = contentColor,
            disabledContentColor = colors.subtleInk
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: LiveTone = LiveTone.SAGE,
    leadingIcon: ImageVector? = null,
    showDot: Boolean = false
) {
    val colors = LiveThemeTokens.colors
    val (bg, fg, dot) = when (tone) {
        LiveTone.SAGE -> Triple(colors.sageSoft, colors.sageDeep, colors.sage)
        LiveTone.OCHRE -> Triple(colors.ochreSoft, colors.ochre, colors.ochre)
        LiveTone.TERRACOTTA -> Triple(colors.terracottaSoft, colors.terracotta, colors.terracotta)
        LiveTone.NEUTRAL -> Triple(colors.well, colors.mutedInk, colors.subtleInk)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(LiveRadii.pill))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
        }
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            style = LiveTextStyles.tabularCaption.copy(color = fg),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LiveThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 12.dp else 0.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk
                )
            }
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(top = 2.dp)) {
                trailing()
            }
        }
    }
}

/**
 * Editorial Scripture block featuring a calm sage accent bar and
 * optical hanging opening quotation mark so the left edge of the text aligns cleanly.
 */
@Composable
fun ScriptureQuoteBlock(
    text: String,
    reference: String,
    modifier: Modifier = Modifier,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null
) {
    val colors = LiveThemeTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(LiveRadii.pill))
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to colors.sage,
                            0.65f to colors.sage.copy(alpha = 0.72f),
                            1.0f to colors.sage.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Scripture quote: $text."
                    }
            ) {
                // Optical hanging opening quotation mark outside the left text alignment line
                Text(
                    text = "\u201C",
                    style = LiveTextStyles.scriptureQuote.copy(
                        fontSize = 26.sp,
                        lineHeight = 26.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Normal
                    ),
                    color = colors.sage.copy(alpha = 0.65f),
                    modifier = Modifier
                        .offset(x = (-11).dp, y = (-3).dp)
                        .clearAndSetSemantics {}
                )
                Text(
                    text = "$text\u201D",
                    style = LiveTextStyles.scriptureQuote,
                    color = colors.ink
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = reference.uppercase(Locale.getDefault()),
                    style = LiveTextStyles.scriptureReference,
                    color = colors.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isFavorite != null && onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(LiveSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove verse from favorites" else "Save verse to favorites",
                            tint = if (isFavorite) colors.ochre else colors.subtleInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Multi-stop eased gradient budget ring with crisp tabular numerals in the center.
 */
@Composable
fun BudgetProgressRing(
    usedMinutes: Int,
    dailyBudgetMinutes: Int,
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
    strokeWidth: Dp = 11.dp
) {
    val colors = LiveThemeTokens.colors
    val safeBudget = dailyBudgetMinutes.coerceAtLeast(1)
    val remainingMinutes = (dailyBudgetMinutes - usedMinutes).coerceAtLeast(0)
    val usedFraction = (usedMinutes.toFloat() / safeBudget.toFloat()).coerceIn(0f, 1f)
    val remainingFraction = (1f - usedFraction).coerceIn(0f, 1f)

    // Choose calm, cohesive multi-stop gradient based on remaining headroom
    val arcStops = remember(usedFraction, colors) {
        when {
            usedFraction >= 0.92f -> arrayOf(
                0.00f to colors.ochre,
                0.35f to colors.terracotta.copy(alpha = 0.88f),
                0.70f to colors.terracotta,
                1.00f to colors.terracotta
            )
            usedFraction >= 0.65f -> arrayOf(
                0.00f to colors.sage,
                0.40f to colors.sageDeep,
                0.75f to colors.ochre.copy(alpha = 0.90f),
                1.00f to colors.ochre
            )
            else -> arrayOf(
                0.00f to colors.sage.copy(alpha = 0.72f),
                0.35f to colors.sage,
                0.72f to colors.sageDeep,
                1.00f to colors.sage
            )
        }
    }

    val ringDescription = "Daily shared budget: ${formatMinutesHuman(remainingMinutes)} remaining of ${formatMinutesHuman(dailyBudgetMinutes)}"

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = ringDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Calm warm track
            drawArc(
                color = colors.well,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Remaining life budget arc (minimum tiny dot if > 0)
            val sweep = if (remainingMinutes == 0) 0f else (remainingFraction * 360f).coerceAtLeast(10f)
            if (sweep > 0f) {
                rotate(degrees = -90f, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arcStops,
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatMinutesHuman(remainingMinutes),
                style = LiveTextStyles.tabularDisplay.copy(fontSize = 22.sp, lineHeight = 26.sp),
                color = if (remainingMinutes == 0) colors.terracotta else colors.ink,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (remainingMinutes == 0) "budget done" else "left today",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Calm GPU-composited breathing halo for Mindful Pause & Quiet Bible Reading.
 * Automatically renders a serene static ring when the device requests reduced motion.
 */
@Composable
fun BreathingHalo(
    primaryLabel: String,
    secondaryLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
    tone: LiveTone = LiveTone.SAGE,
    animate: Boolean = true
) {
    val colors = LiveThemeTokens.colors
    val reducedMotion = rememberPrefersReducedMotion()
    val shouldAnimate = animate && !reducedMotion

    val coreColor = when (tone) {
        LiveTone.SAGE -> colors.sage
        LiveTone.OCHRE -> colors.ochre
        LiveTone.TERRACOTTA -> colors.terracotta
        LiveTone.NEUTRAL -> colors.mutedInk
    }

    val pulseState: State<Float> = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "breathing_halo")
        transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathing_scale"
        )
    } else {
        remember { mutableFloatStateOf(1.0f) }
    }

    val glowBrush = remember(coreColor) {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to coreColor.copy(alpha = 0.24f),
                0.38f to coreColor.copy(alpha = 0.14f),
                0.68f to coreColor.copy(alpha = 0.05f),
                1.00f to coreColor.copy(alpha = 0f)
            )
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                contentDescription = "$primaryLabel $secondaryLabel"
            },
        contentAlignment = Alignment.Center
    ) {
        // Multi-stop eased ambient glow (GPU transform/alpha only — zero recompositions)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pulse = pulseState.value
                    scaleX = pulse
                    scaleY = pulse
                    alpha = if (shouldAnimate) {
                        (0.55f + (pulse - 0.90f) * 1.8f).coerceIn(0.35f, 1f)
                    } else {
                        0.72f
                    }
                }
                .clip(CircleShape)
                .background(glowBrush)
        )

        // Subtle middle ring
        Box(
            modifier = Modifier
                .size(size * 0.78f)
                .graphicsLayer {
                    val pulse = pulseState.value
                    val midScale = if (shouldAnimate) {
                        0.95f + (pulse - 0.90f) * 0.45f
                    } else {
                        1.0f
                    }
                    scaleX = midScale
                    scaleY = midScale
                }
                .clip(CircleShape)
                .border(
                    width = 1.25.dp,
                    color = coreColor.copy(alpha = 0.34f),
                    shape = CircleShape
                )
        )

        // Serene core disc
        Surface(
            modifier = Modifier.size(size * 0.62f),
            shape = CircleShape,
            color = colors.card,
            border = BorderStroke(1.5.dp, coreColor.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = primaryLabel,
                    style = LiveTextStyles.tabularHero.copy(fontSize = 30.sp, lineHeight = 34.sp),
                    color = colors.ink,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Curated 16+ offline "Live Instead" icons keyed by stable string tokens.
 */
fun LiveActionIcon(iconKey: String): ImageVector = when (iconKey.lowercase(Locale.ROOT)) {
    "walk" -> Icons.AutoMirrored.Rounded.DirectionsWalk
    "water" -> Icons.Rounded.WaterDrop
    "book" -> Icons.AutoMirrored.Rounded.MenuBook
    "bible" -> Icons.Rounded.AutoStories
    "pray" -> Icons.Rounded.SelfImprovement
    "stretch" -> Icons.Rounded.AccessibilityNew
    "sun" -> Icons.Rounded.WbSunny
    "music" -> Icons.Rounded.MusicNote
    "journal" -> Icons.Rounded.EditNote
    "coffee", "tea" -> Icons.Rounded.LocalCafe
    "friend" -> Icons.Rounded.People
    "gym" -> Icons.Rounded.FitnessCenter
    "focus" -> Icons.Rounded.CenterFocusStrong
    "cook" -> Icons.Rounded.Restaurant
    "sleep", "moon" -> Icons.Rounded.Bedtime
    "leaf" -> Icons.Rounded.Spa
    "phone" -> Icons.Rounded.Call
    "heart" -> Icons.Rounded.Favorite
    "sketch" -> Icons.Rounded.Brush
    "breath" -> Icons.Rounded.Air
    else -> Icons.Rounded.Spa
}

val LiveActionIconChoices: List<Pair<String, String>> = listOf(
    "walk" to "Walk",
    "water" to "Water",
    "book" to "Read",
    "bible" to "Scripture",
    "pray" to "Pray",
    "stretch" to "Stretch",
    "sun" to "Sunlight",
    "music" to "Music",
    "journal" to "Journal",
    "coffee" to "Tea/Coffee",
    "friend" to "Friend",
    "phone" to "Call",
    "gym" to "Move",
    "focus" to "Deep Work",
    "cook" to "Cook",
    "sketch" to "Create",
    "breath" to "Breathe",
    "heart" to "Care",
    "sleep" to "Rest",
    "leaf" to "Stillness"
)

fun formatMinutesHuman(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

fun formatMinuteOfDay(minuteOfDay: Int): String {
    val normalized = ((minuteOfDay % 1440) + 1440) % 1440
    val hour24 = normalized / 60
    val minute = normalized % 60
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, suffix)
}

fun formatDurationRemaining(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0 -> String.format(Locale.US, "%dh %02dm", hours, minutes)
        minutes > 0 -> String.format(Locale.US, "%dm %02ds", minutes, seconds)
        else -> "${seconds}s"
    }
}

fun formatClockSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
