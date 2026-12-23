package app.live.sanctuary.ui.intervention

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.LiveActionModel
import app.live.sanctuary.domain.ScriptureVerseModel
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.ui.components.BreathingHalo
import app.live.sanctuary.ui.components.LiveActionIcon
import app.live.sanctuary.ui.components.LiveCard
import app.live.sanctuary.ui.components.LiveGhostButton
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.components.LiveTone
import app.live.sanctuary.ui.components.ScriptureQuoteBlock
import app.live.sanctuary.ui.components.StatusPill
import app.live.sanctuary.ui.components.formatMinuteOfDay
import app.live.sanctuary.ui.components.formatMinutesHuman
import app.live.sanctuary.ui.state.PreviewFixtures
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveTextStyles
import app.live.sanctuary.ui.theme.LiveTheme
import app.live.sanctuary.ui.theme.LiveThemeTokens
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterventionScreen(
    decision: InterceptionDecision,
    verse: ScriptureVerseModel,
    suggestedActions: List<LiveActionModel>,
    onReturnHome: () -> Unit,
    onSelectLiveAction: (LiveActionModel) -> Unit,
    onContinueWithMicroSession: (durationMinutes: Int) -> Unit,
    onOpenBibleApp: () -> Unit,
    onScanBibleBookmarkQr: () -> Unit,
    onStartPhysicalBibleReading: () -> Unit,
    onScanRoomAnchorQr: () -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    val colors = LiveThemeTokens.colors
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .systemBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = LiveSpacing.screenHorizontal, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LiveSpacing.cardGap)
    ) {
        if (!errorMessage.isNullOrBlank()) {
            LiveCard(
                containerColor = colors.terracottaSoft,
                borderColor = colors.terracotta.copy(alpha = 0.45f),
                contentPadding = PaddingValues(horizontal = LiveSpacing.cardPadding, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.terracotta,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.terracotta
                    )
                }
            }
        }

        when (decision) {
            is InterceptionDecision.ShowMindfulPause -> {
                MindfulPauseBody(
                    decision = decision,
                    verse = verse,
                    suggestedActions = suggestedActions,
                    onReturnHome = onReturnHome,
                    onSelectLiveAction = onSelectLiveAction,
                    onContinueWithMicroSession = onContinueWithMicroSession
                )
            }

            is InterceptionDecision.BlockMorningBibleGate -> {
                MorningBibleGateBody(
                    decision = decision,
                    verse = verse,
                    onOpenBibleApp = onOpenBibleApp,
                    onScanBibleBookmarkQr = onScanBibleBookmarkQr,
                    onStartPhysicalBibleReading = onStartPhysicalBibleReading,
                    onReturnHome = onReturnHome
                )
            }

            is InterceptionDecision.BlockHardBlackout -> {
                HardBlackoutBody(
                    decision = decision,
                    verse = verse,
                    suggestedActions = suggestedActions,
                    onReturnHome = onReturnHome,
                    onSelectLiveAction = onSelectLiveAction,
                    onScanRoomAnchorQr = onScanRoomAnchorQr
                )
            }

            is InterceptionDecision.ShowBudgetExhausted -> {
                StatusPill(
                    text = "${decision.appName} · Budget Complete",
                    tone = LiveTone.OCHRE,
                    leadingIcon = Icons.Rounded.Timer
                )
                Text(
                    text = "Today's screen budget is complete.",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "You used ${formatMinutesHuman(decision.usedMinutes)} of your ${formatMinutesHuman(decision.budgetMinutes)} shared cap. Tomorrow brings a fresh start.",
                    style = LiveTextStyles.tabularBody,
                    color = colors.mutedInk,
                    textAlign = TextAlign.Center
                )
                LiveCard(containerColor = colors.surface) {
                    ScriptureQuoteBlock(text = verse.text, reference = verse.reference)
                }
                LiveInsteadListCard(
                    actions = suggestedActions,
                    onSelectLiveAction = onSelectLiveAction
                )
                LivePrimaryButton(
                    text = "Return Home",
                    onClick = onReturnHome,
                    leadingIcon = Icons.Rounded.Home,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is InterceptionDecision.BlockBrowserLoophole -> {
                StatusPill(
                    text = "Web Feed Shielded",
                    tone = LiveTone.SAGE,
                    leadingIcon = Icons.Rounded.Language
                )
                Text(
                    text = "Browser feed paused",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "${decision.domain} is inside your Browser URL Guard so web loopholes stay quietly closed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                    textAlign = TextAlign.Center
                )
                LiveCard(containerColor = colors.surface) {
                    ScriptureQuoteBlock(text = verse.text, reference = verse.reference)
                }
                LiveInsteadListCard(
                    actions = suggestedActions,
                    onSelectLiveAction = onSelectLiveAction
                )
                LivePrimaryButton(
                    text = "Return Home",
                    onClick = onReturnHome,
                    leadingIcon = Icons.Rounded.Home,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is InterceptionDecision.KillSurgicalFeed -> {
                StatusPill(
                    text = decision.feedKind.displayName,
                    tone = LiveTone.SAGE,
                    leadingIcon = Icons.Rounded.Spa
                )
                Text(
                    text = "${decision.feedKind.displayName} paused",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Infinite short-form scrolling is gently closed. Search, messages, and intentional long-form videos stay available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                    textAlign = TextAlign.Center
                )
                LiveCard(containerColor = colors.surface) {
                    ScriptureQuoteBlock(text = verse.text, reference = verse.reference)
                }
                LiveInsteadListCard(
                    actions = suggestedActions,
                    onSelectLiveAction = onSelectLiveAction
                )
                LivePrimaryButton(
                    text = "Return Home",
                    onClick = onReturnHome,
                    leadingIcon = Icons.Rounded.Home,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is InterceptionDecision.BounceSettingsTamper -> {
                Spacer(Modifier.height(16.dp))
                StatusPill(
                    text = "Solo Vault Shield",
                    tone = LiveTone.OCHRE,
                    leadingIcon = Icons.Rounded.Security
                )
                Text(
                    text = "Your commitment is holding steady.",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = decision.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                    textAlign = TextAlign.Center
                )
                LiveCard(containerColor = colors.surface) {
                    Text(
                        text = "Need to adjust a rule? Open Live → Vault to request a calm 24-hour cooldown change for tomorrow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedInk
                    )
                }
                LivePrimaryButton(
                    text = "Return Home",
                    onClick = onReturnHome,
                    leadingIcon = Icons.Rounded.Home,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            InterceptionDecision.Allow -> {
                Spacer(Modifier.height(48.dp))
                LivePrimaryButton(
                    text = "Return Home",
                    onClick = onReturnHome,
                    leadingIcon = Icons.Rounded.Home
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MindfulPauseBody(
    decision: InterceptionDecision.ShowMindfulPause,
    verse: ScriptureVerseModel,
    suggestedActions: List<LiveActionModel>,
    onReturnHome: () -> Unit,
    onSelectLiveAction: (LiveActionModel) -> Unit,
    onContinueWithMicroSession: (durationMinutes: Int) -> Unit
) {
    val colors = LiveThemeTokens.colors
    var remainingSeconds by remember(decision.packageName, decision.pauseSeconds) {
        mutableIntStateOf(decision.pauseSeconds.coerceAtLeast(0))
    }

    LaunchedEffect(decision.packageName, decision.pauseSeconds) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
        }
    }

    val openOrdinal = when {
        decision.opensThisHour <= 1 -> "1st open this hour"
        decision.opensThisHour == 2 -> "2nd open this hour"
        decision.opensThisHour == 3 -> "3rd open this hour"
        else -> "${decision.opensThisHour}th open this hour"
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        StatusPill(
            text = decision.appName,
            tone = LiveTone.SAGE,
            leadingIcon = Icons.Rounded.Spa
        )
        StatusPill(
            text = openOrdinal,
            tone = LiveTone.NEUTRAL
        )
        StatusPill(
            text = "${formatMinutesHuman(decision.remainingBudgetMinutes)} left",
            tone = LiveTone.OCHRE
        )
    }

    Spacer(Modifier.height(4.dp))
    BreathingHalo(
        primaryLabel = if (remainingSeconds > 0) "${remainingSeconds}s" else "Peace",
        secondaryLabel = if (remainingSeconds > 0) "breathe slowly" else "choose freely",
        size = 186.dp,
        tone = LiveTone.SAGE,
        animate = remainingSeconds > 0
    )

    LiveCard(containerColor = colors.surface) {
        ScriptureQuoteBlock(
            text = verse.text,
            reference = verse.reference
        )
    }

    LiveInsteadListCard(
        actions = suggestedActions,
        onSelectLiveAction = onSelectLiveAction
    )

    LivePrimaryButton(
        text = "Leave ${decision.appName} & Live",
        onClick = onReturnHome,
        leadingIcon = Icons.Rounded.Home,
        modifier = Modifier.fillMaxWidth()
    )

    // Calm secondary micro-session unlock (only active once countdown reaches 0)
    val allowedDurations = remember(decision.remainingBudgetMinutes) {
        val standard = listOf(2, 5, 10).filter { it <= decision.remainingBudgetMinutes }
        when {
            standard.isNotEmpty() -> standard
            decision.remainingBudgetMinutes > 0 -> listOf(decision.remainingBudgetMinutes)
            else -> emptyList()
        }
    }

    LiveCard(
        containerColor = colors.card,
        borderColor = colors.borderSubtle,
        contentPadding = PaddingValues(horizontal = LiveSpacing.cardPadding, vertical = 12.dp)
    ) {
        Text(
            text = if (remainingSeconds > 0) {
                "Take a breath first — intentional window unlocks in ${remainingSeconds}s"
            } else {
                "Continue intentionally for a brief window"
            },
            style = LiveTextStyles.tabularCaption,
            color = colors.mutedInk
        )
        if (allowedDurations.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                allowedDurations.forEach { mins ->
                    LiveSecondaryButton(
                        text = "Open ${mins}m",
                        enabled = remainingSeconds == 0,
                        onClick = { onContinueWithMicroSession(mins) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MorningBibleGateBody(
    decision: InterceptionDecision.BlockMorningBibleGate,
    verse: ScriptureVerseModel,
    onOpenBibleApp: () -> Unit,
    onScanBibleBookmarkQr: () -> Unit,
    onStartPhysicalBibleReading: () -> Unit,
    onReturnHome: () -> Unit
) {
    val colors = LiveThemeTokens.colors
    val progress = (decision.completedMinutes.toFloat() / decision.targetMinutes.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Spacer(Modifier.height(8.dp))
    StatusPill(
        text = "First & Last Scripture",
        tone = LiveTone.SAGE,
        leadingIcon = Icons.Rounded.AutoStories
    )
    Text(
        text = "Begin the morning in peace.",
        style = MaterialTheme.typography.headlineLarge,
        color = colors.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() }
    )
    Text(
        text = "${decision.appName} is resting quietly while you take ${decision.targetMinutes} unhurried minutes in the Word.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.mutedInk,
        textAlign = TextAlign.Center
    )

    LiveCard(containerColor = colors.surface) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Morning Reading Progress",
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink
            )
            Text(
                text = "${decision.completedMinutes} / ${decision.targetMinutes} min",
                style = LiveTextStyles.tabularBody,
                color = colors.sageDeep
            )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(LiveRadii.pill)),
            color = colors.sage,
            trackColor = colors.well
        )
    }

    LiveCard(containerColor = colors.surface) {
        ScriptureQuoteBlock(text = verse.text, reference = verse.reference)
    }

    LivePrimaryButton(
        text = "Open ${decision.bibleAppName}",
        onClick = onOpenBibleApp,
        leadingIcon = Icons.Rounded.AutoStories,
        modifier = Modifier.fillMaxWidth()
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        LiveSecondaryButton(
            text = "Scan Bible Bookmark QR",
            onClick = onScanBibleBookmarkQr,
            leadingIcon = Icons.Rounded.QrCodeScanner,
            tone = LiveTone.SAGE
        )
        LiveSecondaryButton(
            text = "Timed Physical Reading",
            onClick = onStartPhysicalBibleReading,
            leadingIcon = Icons.Rounded.Timer
        )
    }

    LiveGhostButton(
        text = "Return Home",
        onClick = onReturnHome,
        leadingIcon = Icons.Rounded.Home
    )
}

@Composable
private fun HardBlackoutBody(
    decision: InterceptionDecision.BlockHardBlackout,
    verse: ScriptureVerseModel,
    suggestedActions: List<LiveActionModel>,
    onReturnHome: () -> Unit,
    onSelectLiveAction: (LiveActionModel) -> Unit,
    onScanRoomAnchorQr: () -> Unit
) {
    val colors = LiveThemeTokens.colors
    val icon = if (decision.kind == BlackoutKind.BEDTIME) Icons.Rounded.NightsStay else Icons.Rounded.Schedule

    Spacer(Modifier.height(6.dp))
    StatusPill(
        text = decision.scheduleLabel,
        tone = LiveTone.OCHRE,
        leadingIcon = icon
    )
    Text(
        text = if (decision.kind == BlackoutKind.BEDTIME) {
            "Time to rest, not scroll."
        } else {
            "Quiet focus window active."
        },
        style = MaterialTheme.typography.headlineLarge,
        color = colors.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() }
    )
    Text(
        text = "${decision.appName} stays resting until ${formatMinuteOfDay(decision.endsAtMinuteOfDay)}.",
        style = LiveTextStyles.tabularBody,
        color = colors.mutedInk,
        textAlign = TextAlign.Center
    )

    LiveCard(containerColor = colors.surface) {
        ScriptureQuoteBlock(text = verse.text, reference = verse.reference)
    }

    LiveInsteadListCard(
        actions = suggestedActions,
        onSelectLiveAction = onSelectLiveAction
    )

    LivePrimaryButton(
        text = "Return Home",
        onClick = onReturnHome,
        leadingIcon = Icons.Rounded.Home,
        modifier = Modifier.fillMaxWidth()
    )

    if (decision.allowRoomAnchorOverride) {
        LiveSecondaryButton(
            text = "Emergency · Scan Room Anchor",
            onClick = onScanRoomAnchorQr,
            leadingIcon = Icons.Rounded.QrCodeScanner,
            tone = LiveTone.OCHRE,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LiveInsteadListCard(
    actions: List<LiveActionModel>,
    onSelectLiveAction: (LiveActionModel) -> Unit
) {
    val colors = LiveThemeTokens.colors
    val visible = actions.filter { it.isEnabled }.take(3)
    if (visible.isEmpty()) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "LIVE INSTEAD",
            style = LiveTextStyles.scriptureReference,
            color = colors.sage
        )
        visible.forEach { action ->
            LiveCard(
                onClick = { onSelectLiveAction(action) },
                contentPadding = PaddingValues(horizontal = LiveSpacing.cardPadding, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.sageSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LiveActionIcon(action.iconKey),
                            contentDescription = null,
                            tint = colors.sageDeep,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = action.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = "${action.durationMinutes}m",
                        tone = LiveTone.SAGE
                    )
                }
            }
        }
    }
}

@Preview(name = "Intervention Pause Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InterventionPauseLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        InterventionScreen(
            decision = PreviewFixtures.samplePauseDecision,
            verse = PreviewFixtures.sampleUiState.verses.first(),
            suggestedActions = PreviewFixtures.sampleUiState.liveActions,
            onReturnHome = {},
            onSelectLiveAction = {},
            onContinueWithMicroSession = {},
            onOpenBibleApp = {},
            onScanBibleBookmarkQr = {},
            onStartPhysicalBibleReading = {},
            onScanRoomAnchorQr = {}
        )
    }
}

@Preview(name = "Intervention Pause Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InterventionPauseDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        InterventionScreen(
            decision = PreviewFixtures.samplePauseDecision,
            verse = PreviewFixtures.sampleUiState.verses.first(),
            suggestedActions = PreviewFixtures.sampleUiState.liveActions,
            onReturnHome = {},
            onSelectLiveAction = {},
            onContinueWithMicroSession = {},
            onOpenBibleApp = {},
            onScanBibleBookmarkQr = {},
            onStartPhysicalBibleReading = {},
            onScanRoomAnchorQr = {}
        )
    }
}

@Preview(name = "Intervention Morning Gate Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InterventionMorningGateLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        InterventionScreen(
            decision = PreviewFixtures.sampleMorningGateDecision,
            verse = PreviewFixtures.sampleUiState.verses[1],
            suggestedActions = PreviewFixtures.sampleUiState.liveActions,
            onReturnHome = {},
            onSelectLiveAction = {},
            onContinueWithMicroSession = {},
            onOpenBibleApp = {},
            onScanBibleBookmarkQr = {},
            onStartPhysicalBibleReading = {},
            onScanRoomAnchorQr = {}
        )
    }
}

@Preview(name = "Intervention Morning Gate Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InterventionMorningGateDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        InterventionScreen(
            decision = PreviewFixtures.sampleMorningGateDecision,
            verse = PreviewFixtures.sampleUiState.verses[1],
            suggestedActions = PreviewFixtures.sampleUiState.liveActions,
            onReturnHome = {},
            onSelectLiveAction = {},
            onContinueWithMicroSession = {},
            onOpenBibleApp = {},
            onScanBibleBookmarkQr = {},
            onStartPhysicalBibleReading = {},
            onScanRoomAnchorQr = {}
        )
    }
}
