package app.live.sanctuary.ui.screens.home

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.ui.components.BudgetProgressRing
import app.live.sanctuary.ui.components.LiveActionIcon
import app.live.sanctuary.ui.components.LiveCard
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.components.LiveTone
import app.live.sanctuary.ui.components.ScriptureQuoteBlock
import app.live.sanctuary.ui.components.SectionHeader
import app.live.sanctuary.ui.components.StatusPill
import app.live.sanctuary.ui.components.formatClockSeconds
import app.live.sanctuary.ui.components.formatMinuteOfDay
import app.live.sanctuary.ui.components.formatMinutesHuman
import app.live.sanctuary.ui.state.LiveUiActions
import app.live.sanctuary.ui.state.LiveUiState
import app.live.sanctuary.ui.state.NoOpLiveUiActions
import app.live.sanctuary.ui.state.PreviewFixtures
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveTextStyles
import app.live.sanctuary.ui.theme.LiveTheme
import app.live.sanctuary.ui.theme.LiveThemeTokens
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SanctuaryHomeScreen(
    uiState: LiveUiState,
    actions: LiveUiActions,
    modifier: Modifier = Modifier,
    onOpenSurvivalCenter: () -> Unit = {},
    onOpenWordAndLife: (physicalMode: Boolean) -> Unit = {}
) {
    val colors = LiveThemeTokens.colors
    val summary = uiState.reclaimedSummary
    val prefs = uiState.preferences
    val ramp = uiState.rampStatus
    val activeActions = remember(uiState.liveActions) {
        uiState.liveActions.filter { it.isEnabled }
    }
    val eveningWindDownMinute = remember(uiState.blackoutSchedules, prefs.eveningWindDownMinute) {
        uiState.blackoutSchedules
            .firstOrNull { it.isEnabled && it.kind == BlackoutKind.BEDTIME }
            ?.startMinuteOfDay
            ?: prefs.eveningWindDownMinute
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.activeMicroSession) {
        if (uiState.activeMicroSession != null) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(
            horizontal = LiveSpacing.screenHorizontal,
            vertical = LiveSpacing.screenVertical
        ),
        verticalArrangement = Arrangement.spacedBy(LiveSpacing.cardGap)
    ) {
        // Editorial Sanctuary Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sanctuary",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.ink,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Calm space to live beyond the scroll",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk
                    )
                }
                Spacer(Modifier.width(12.dp))
                StatusPill(
                    text = if (prefs.vaultArmed) "Vault Armed" else "Vault Open",
                    tone = if (prefs.vaultArmed) LiveTone.SAGE else LiveTone.NEUTRAL,
                    leadingIcon = if (prefs.vaultArmed) Icons.Rounded.Lock else Icons.Rounded.Shield
                )
            }
        }

        // Conditional Infinix XOS Health Callout
        if (!uiState.xosHealth.coreHealthy) {
            item {
                val missingCount = listOf(
                    uiState.xosHealth.accessibilityEnabled,
                    uiState.xosHealth.usageStatsGranted,
                    uiState.xosHealth.overlayGranted,
                    uiState.xosHealth.batteryUnrestricted
                ).count { !it }

                LiveCard(
                    containerColor = colors.ochreSoft,
                    borderColor = colors.ochre.copy(alpha = 0.4f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.ochre,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Keep Live awake on ${uiState.xosHealth.manufacturer}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink
                            )
                            Text(
                                text = "$missingCount core shield permission${if (missingCount == 1) "" else "s"} need attention so XOS does not pause protection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LiveSecondaryButton(
                        text = "Open XOS Survival Center",
                        onClick = onOpenSurvivalCenter,
                        tone = LiveTone.OCHRE,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Active Micro-Session Banner (when user intentionally unlocked a short window)
        uiState.activeMicroSession?.takeIf { it.isActive(nowMs) }?.let { session ->
            item {
                val secondsLeft = session.remainingSeconds(nowMs)
                LiveCard(
                    containerColor = colors.sageSoft,
                    borderColor = colors.sage.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = colors.sageDeep,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Intentional window · ${session.appName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Shield returns calmly when the timer closes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedInk
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        StatusPill(
                            text = formatClockSeconds(secondsLeft),
                            tone = LiveTone.SAGE
                        )
                    }
                }
            }
        }

        // Hero Card: Reclaimed Life Today
        item {
            LiveCard(
                containerColor = colors.surface,
                borderColor = colors.border
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECLAIMED LIFE",
                        style = LiveTextStyles.scriptureReference,
                        color = colors.sage
                    )
                    StatusPill(
                        text = "vs ${formatMinutesHuman(summary.baselineMinutesPerDay)}/day baseline",
                        tone = LiveTone.NEUTRAL
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatMinutesHuman(summary.reclaimedMinutesToday),
                        style = LiveTextStyles.tabularHero,
                        color = colors.ink
                    )
                    Text(
                        text = "taken back today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Every quiet pause is time given back to real life, presence, and rest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricWell(
                        label = "Lifetime reclaimed",
                        value = String.format(Locale.US, "%.1fh", summary.reclaimedHoursTotal),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricWell(
                        label = "Redirect wins",
                        value = "${summary.redirectWinsToday} today",
                        subValue = "${summary.redirectWinsTotal} total",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // First & Last Bible Gate Card
        item {
            val bibleProgress = (summary.bibleMinutesToday.toFloat() / summary.bibleTargetMinutes.coerceAtLeast(1).toFloat())
                .coerceIn(0f, 1f)
            val dayWordComplete = summary.morningWordCompletedToday && summary.eveningWordCompletedToday

            LiveCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "First & Last Word",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                dayWordComplete -> "Morning & evening Scripture complete. Rest in peace tonight."
                                summary.morningWordCompletedToday -> "Morning Scripture complete · Evening at ${formatMinuteOfDay(eveningWindDownMinute)}"
                                else -> "Begin with ${summary.bibleTargetMinutes} min in Scripture before feeds open"
                            },
                            style = LiveTextStyles.tabularCaption,
                            color = colors.mutedInk
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    StatusPill(
                        text = when {
                            dayWordComplete -> "Day Complete"
                            summary.morningWordCompletedToday -> "Morning Done"
                            else -> "${summary.bibleMinutesToday}/${summary.bibleTargetMinutes}m"
                        },
                        tone = if (summary.morningWordCompletedToday) LiveTone.SAGE else LiveTone.OCHRE,
                        leadingIcon = if (summary.morningWordCompletedToday) Icons.Rounded.CheckCircle else Icons.Rounded.AutoStories
                    )
                }

                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { bibleProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(LiveRadii.pill)),
                    color = colors.sage,
                    trackColor = colors.well
                )

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = "Morning ${summary.morningWordStreak}d streak",
                        tone = LiveTone.SAGE,
                        leadingIcon = Icons.Rounded.LocalFireDepartment
                    )
                    StatusPill(
                        text = "Evening ${summary.eveningWordStreak}d streak",
                        tone = if (summary.eveningWordCompletedToday) LiveTone.SAGE else LiveTone.NEUTRAL,
                        leadingIcon = Icons.Rounded.NightsStay
                    )
                }

                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LivePrimaryButton(
                        text = "Open Bible",
                        onClick = actions::onLaunchBibleApp,
                        leadingIcon = Icons.Rounded.AutoStories
                    )
                    LiveSecondaryButton(
                        text = "Physical Bible",
                        onClick = { onOpenWordAndLife(true) },
                        leadingIcon = Icons.Rounded.Timer,
                        tone = LiveTone.SAGE
                    )
                    if (uiState.bibleBookmarkConfigured) {
                        LiveSecondaryButton(
                            text = "Scan Bookmark",
                            onClick = { actions.onRequestQrScan(AnchorKind.BIBLE_BOOKMARK) },
                            leadingIcon = Icons.Rounded.QrCodeScanner
                        )
                    }
                    if (!summary.eveningWordCompletedToday) {
                        LiveSecondaryButton(
                            text = "Evening Wind-Down",
                            onClick = { onOpenWordAndLife(false) },
                            leadingIcon = Icons.Rounded.NightsStay
                        )
                    }
                }
            }
        }

        // Shared Budget Ring & Detox Ramp Card
        item {
            LiveCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shared Daily Budget",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink
                    )
                    StatusPill(
                        text = if (ramp.isRampEnabled) {
                            "Week ${ramp.currentWeek} of ${ramp.totalWeeks}"
                        } else {
                            "Manual Cap"
                        },
                        tone = LiveTone.SAGE
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BudgetProgressRing(
                        usedMinutes = summary.usedMinutesToday,
                        dailyBudgetMinutes = summary.dailyBudgetMinutes,
                        size = 126.dp,
                        strokeWidth = 10.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BudgetStatRow(
                            label = "Used today",
                            value = formatMinutesHuman(summary.usedMinutesToday)
                        )
                        BudgetStatRow(
                            label = "Daily cap",
                            value = formatMinutesHuman(summary.dailyBudgetMinutes)
                        )
                        if (ramp.isRampEnabled && ramp.nextWeekBudgetMinutes != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(LiveRadii.chip))
                                    .background(colors.well)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Steps gently to ${formatMinutesHuman(ramp.nextWeekBudgetMinutes)} in ${ramp.daysUntilNextStep}d",
                                    style = LiveTextStyles.tabularCaption,
                                    color = colors.mutedInk
                                )
                            }
                        } else {
                            Text(
                                text = "Shared across ${uiState.guardedApps.size} guarded apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                        }
                    }
                }
            }
        }

        // Quick "Live Instead" Redirect Shelf
        if (activeActions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "Live Instead",
                    subtitle = "Tap an offline step right now to log a Redirect Win"
                )
            }
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(activeActions, key = { it.id }) { action ->
                        LiveCard(
                            modifier = Modifier.width(196.dp),
                            onClick = { actions.onLogRedirectWin(action) },
                            contentPadding = PaddingValues(
                                horizontal = LiveSpacing.cardPadding,
                                vertical = 12.dp
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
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
                                StatusPill(
                                    text = "${action.durationMinutes}m",
                                    tone = LiveTone.NEUTRAL
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = action.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = action.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Daily Grounding Scripture
        uiState.dailyVerse?.let { verse ->
            item {
                LiveCard(containerColor = colors.surface) {
                    ScriptureQuoteBlock(
                        text = verse.text,
                        reference = verse.reference,
                        isFavorite = verse.isFavorite,
                        onToggleFavorite = { actions.onToggleFavoriteVerse(verse.id) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroMetricWell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subValue: String? = null
) {
    val colors = LiveThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LiveRadii.well))
            .background(colors.well)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = LiveTextStyles.tabularMetric,
            color = colors.ink,
            maxLines = 1,
            softWrap = false
        )
        if (!subValue.isNullOrBlank()) {
            Text(
                text = subValue,
                style = LiveTextStyles.tabularCaption,
                color = colors.subtleInk,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun BudgetStatRow(
    label: String,
    value: String
) {
    val colors = LiveThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedInk
        )
        Text(
            text = value,
            style = LiveTextStyles.tabularBody,
            color = colors.ink,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Preview(name = "Sanctuary Home Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun SanctuaryHomeLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        SanctuaryHomeScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}

@Preview(name = "Sanctuary Home Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun SanctuaryHomeDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        SanctuaryHomeScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}
