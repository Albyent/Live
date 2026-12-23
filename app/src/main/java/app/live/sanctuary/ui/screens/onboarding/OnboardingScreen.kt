package app.live.sanctuary.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.ui.components.LiveCard
import app.live.sanctuary.ui.components.LiveGhostButton
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.components.LiveTone
import app.live.sanctuary.ui.components.ScriptureQuoteBlock
import app.live.sanctuary.ui.components.StatusPill
import app.live.sanctuary.ui.components.formatMinutesHuman
import app.live.sanctuary.ui.state.LiveUiActions
import app.live.sanctuary.ui.state.LiveUiState
import app.live.sanctuary.ui.state.NoOpLiveUiActions
import app.live.sanctuary.ui.state.PreviewFixtures
import app.live.sanctuary.ui.state.XosPermissionTarget
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveTextStyles
import app.live.sanctuary.ui.theme.LiveTheme
import app.live.sanctuary.ui.theme.LiveThemeTokens

private const val TOTAL_STEPS = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    uiState: LiveUiState,
    actions: LiveUiActions,
    modifier: Modifier = Modifier
) {
    val colors = LiveThemeTokens.colors
    val prefs = uiState.preferences

    var step by remember { mutableIntStateOf(0) }
    var baselineDailyMinutes by remember { mutableIntStateOf(prefs.baselineDailyMinutes.coerceAtLeast(180)) }

    val defaultSuggestedSocial = remember(uiState.installedApps, uiState.guardedApps) {
        val fromInstalled = uiState.installedApps.filter { it.isSuggestedSocial }.map { it.packageName }.toSet()
        val fromGuarded = uiState.guardedApps.map { it.packageName }.toSet()
        (fromInstalled + fromGuarded).ifEmpty {
            setOf(
                "com.google.android.youtube",
                "com.instagram.android",
                "com.zhiliaoapp.musically",
                "com.facebook.katana"
            )
        }
    }
    var selectedPackages by remember(defaultSuggestedSocial) { mutableStateOf(defaultSuggestedSocial) }
    var showAllSocialApps by remember { mutableStateOf(false) }
    var enableDetoxRamp by remember { mutableStateOf(true) }
    val weeklyBudgets = remember { listOf(180, 120, 60, 30) }
    val manualBudget = 90

    var morningGateEnabled by remember { mutableStateOf(true) }
    var morningTargetMinutes by remember { mutableIntStateOf(5) }
    var selectedBiblePackage by remember { mutableStateOf(prefs.selectedBiblePackage) }
    var selectedBibleAppName by remember { mutableStateOf(prefs.selectedBibleAppName) }
    var armVaultNow by remember { mutableStateOf(false) }

    val socialOptions = remember(uiState.installedApps) {
        uiState.installedApps.filter { !it.isSuggestedBible }
            .sortedByDescending { it.isSuggestedSocial }
    }
    val bibleOptions = remember(uiState.installedApps) {
        uiState.installedApps.filter { it.isSuggestedBible }
    }

    LaunchedEffect(bibleOptions) {
        if (bibleOptions.isNotEmpty() && bibleOptions.none { it.packageName == selectedBiblePackage }) {
            val firstBible = bibleOptions.first()
            selectedBiblePackage = firstBible.packageName
            selectedBibleAppName = firstBible.displayName
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Top Step Progress Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = LiveSpacing.screenHorizontal, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Spa,
                        contentDescription = null,
                        tint = colors.sage,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Live Sanctuary",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink
                    )
                }
                StatusPill(
                    text = "Step ${step + 1} of $TOTAL_STEPS",
                    tone = LiveTone.SAGE
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / TOTAL_STEPS.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(LiveRadii.pill)),
                color = colors.sage,
                trackColor = colors.well
            )
        }

        // Step Body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = LiveSpacing.screenHorizontal,
                vertical = 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(LiveSpacing.cardGap)
        ) {
            when (step) {
                0 -> {
                    item {
                        Text(
                            text = "Take your days back, gently.",
                            style = MaterialTheme.typography.displayMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No guilt, no loud alarms, no accounts. Just a quiet sanctuary on your phone that slows down the endless scroll so you can live again.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.mutedInk
                        )
                    }
                    item {
                        LiveCard(containerColor = colors.surface) {
                            Text(
                                text = "Honest Starting Baseline",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.ink
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Roughly how much daily screen time are you stepping down from right now?",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                            Spacer(Modifier.height(14.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(360, 480, 600, 720, 840).forEach { mins ->
                                    FilterChip(
                                        selected = baselineDailyMinutes == mins,
                                        onClick = { baselineDailyMinutes = mins },
                                        label = {
                                            Text(
                                                text = "${mins / 60}h/day",
                                                style = LiveTextStyles.tabularBody,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = onboardingChipColors()
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            val firstMonthReclaimedHours = ((baselineDailyMinutes - 98).coerceAtLeast(60) * 30) / 60
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(LiveRadii.well))
                                    .background(colors.sageSoft)
                                    .padding(14.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "~${firstMonthReclaimedHours} hours",
                                        style = LiveTextStyles.tabularHero,
                                        color = colors.sageDeep
                                    )
                                    Text(
                                        text = "estimated life reclaimed in your first 30 days on the gentle Detox Ramp.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.ink
                                    )
                                }
                            }
                        }
                    }
                    item {
                        LiveCard(containerColor = colors.surface) {
                            ScriptureQuoteBlock(
                                text = "Teach us to number our days, that we may gain a heart of wisdom.",
                                reference = "Psalm 90:12"
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        Text(
                            text = "Choose apps & Detox Ramp",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Going from 12 hours to zero overnight causes relapse. Live steps you down steadily week by week while cutting Reels & Shorts immediately.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk
                        )
                    }
                    item {
                        LiveCard(containerColor = colors.surface) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "4-Week Gentle Detox Ramp",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.ink
                                    )
                                    Text(
                                        text = if (enableDetoxRamp) {
                                            "3h → 2h → 1h → 30m shared daily cap"
                                        } else {
                                            "Manual shared daily cap: ${formatMinutesHuman(manualBudget)}/day"
                                        },
                                        style = LiveTextStyles.tabularCaption,
                                        color = colors.mutedInk
                                    )
                                }
                                Switch(
                                    checked = enableDetoxRamp,
                                    onCheckedChange = { enableDetoxRamp = it },
                                    colors = onboardingSwitchColors(),
                                    modifier = Modifier.semantics {
                                        contentDescription = "Toggle 4-Week Gentle Detox Ramp"
                                    }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                weeklyBudgets.forEachIndexed { idx, mins ->
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(LiveRadii.chip),
                                        color = if (enableDetoxRamp && idx == 0) colors.sageSoft else colors.well,
                                        border = BorderStroke(
                                            1.dp,
                                            if (enableDetoxRamp && idx == 0) colors.sage else colors.borderSubtle
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (idx == 3) "Wk 4+" else "Wk ${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.mutedInk,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = formatMinutesHuman(mins),
                                                style = LiveTextStyles.tabularBody,
                                                color = colors.ink,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        LiveCard {
                            Text(
                                text = "Apps to guard (${selectedPackages.size} selected)",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink
                            )
                            Spacer(Modifier.height(10.dp))
                            val visibleSocialOptions = if (showAllSocialApps) {
                                socialOptions
                            } else {
                                socialOptions.take(14)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                visibleSocialOptions.forEach { app ->
                                    val selected = app.packageName in selectedPackages
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedPackages = if (selected) {
                                                selectedPackages - app.packageName
                                            } else {
                                                selectedPackages + app.packageName
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = app.displayName,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = onboardingChipColors()
                                    )
                                }
                            }
                            if (socialOptions.size > 14) {
                                Spacer(Modifier.height(6.dp))
                                LiveGhostButton(
                                    text = if (showAllSocialApps) {
                                        "Show fewer apps"
                                    } else {
                                        "Show all ${socialOptions.size} apps"
                                    },
                                    onClick = { showAllSocialApps = !showAllSocialApps },
                                    tone = LiveTone.SAGE,
                                    modifier = Modifier.offset(x = (-12).dp)
                                )
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Text(
                            text = "First & Last Scripture",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Before feeds wake up each morning, spend a few quiet minutes in Scripture — using your Bible app or a physical paper Bible.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk
                        )
                    }
                    item {
                        LiveCard(containerColor = colors.surface) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Morning Bible Gate",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.ink
                                    )
                                    Text(
                                        text = "Keeps social apps calm until your morning Word is complete",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedInk
                                    )
                                }
                                Switch(
                                    checked = morningGateEnabled,
                                    onCheckedChange = { morningGateEnabled = it },
                                    colors = onboardingSwitchColors(),
                                    modifier = Modifier.semantics {
                                        contentDescription = "Toggle Morning Bible Gate"
                                    }
                                )
                            }
                            if (morningGateEnabled) {
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Morning reading goal",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedInk
                                )
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(3, 5, 10, 15).forEach { mins ->
                                        FilterChip(
                                            selected = morningTargetMinutes == mins,
                                            onClick = { morningTargetMinutes = mins },
                                            label = {
                                                Text(
                                                    text = "${mins} min",
                                                    style = LiveTextStyles.tabularBody,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            colors = onboardingChipColors()
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Choose Bible app (you can also use a paper Bible anytime)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedInk
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (bibleOptions.isEmpty()) {
                                        StatusPill(
                                            text = selectedBibleAppName,
                                            tone = LiveTone.SAGE,
                                            leadingIcon = Icons.Rounded.AutoStories
                                        )
                                    } else {
                                        bibleOptions.forEach { app ->
                                            FilterChip(
                                                selected = selectedBiblePackage == app.packageName,
                                                onClick = {
                                                    selectedBiblePackage = app.packageName
                                                    selectedBibleAppName = app.displayName
                                                },
                                                label = {
                                                    Text(
                                                        text = app.displayName,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = onboardingChipColors()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Text(
                            text = "Infinix XOS Survival Setup",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Grant these offline permissions so your Infinix Zero 30 5G keeps Live quietly protecting you all day. You can finish any remaining step later in Vault.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk
                        )
                    }
                    item {
                        val h = uiState.xosHealth
                        LiveCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                            OnboardingPermissionRow(
                                title = "Allow Restricted Settings",
                                detail = "For sideloaded APKs: App Info → ⋮ → Allow restricted settings.",
                                granted = h.accessibilityEnabled,
                                buttonLabel = "App Info",
                                onClick = { actions.onOpenXosPermission(XosPermissionTarget.RESTRICTED_SETTINGS) }
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                            OnboardingPermissionRow(
                                title = "Accessibility Shield",
                                detail = "Closes Reels, Shorts, and opens your breathing pause.",
                                granted = h.accessibilityEnabled,
                                buttonLabel = "Enable",
                                onClick = { actions.onOpenXosPermission(XosPermissionTarget.ACCESSIBILITY) }
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                            OnboardingPermissionRow(
                                title = "Usage Access",
                                detail = "Measures your shared budget & Bible reading minutes locally.",
                                granted = h.usageStatsGranted,
                                buttonLabel = "Grant",
                                onClick = { actions.onOpenXosPermission(XosPermissionTarget.USAGE_ACCESS) }
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                            OnboardingPermissionRow(
                                title = "Display Over Other Apps",
                                detail = "Presents the calm sanctuary overlay above distracting feeds.",
                                granted = h.overlayGranted,
                                buttonLabel = "Allow",
                                onClick = { actions.onOpenXosPermission(XosPermissionTarget.OVERLAY) }
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                            OnboardingPermissionRow(
                                title = "Unrestricted Battery & XOS Auto-start",
                                detail = "Keeps Live alive through Infinix Phone Master cleanup.",
                                granted = h.batteryUnrestricted,
                                buttonLabel = "Configure",
                                onClick = { actions.onOpenXosPermission(XosPermissionTarget.BATTERY_UNRESTRICTED) }
                            )
                        }
                    }
                }

                else -> {
                    item {
                        Text(
                            text = "Your sanctuary is ready.",
                            style = MaterialTheme.typography.displayMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Everything stays 100% offline on your phone. Take it one breath, one pause, one day at a time.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.mutedInk
                        )
                    }
                    item {
                        LiveCard(containerColor = colors.surface) {
                            SummaryLine("Starting baseline", "${baselineDailyMinutes / 60}h/day")
                            Spacer(Modifier.height(8.dp))
                            SummaryLine("Guarded apps", "${selectedPackages.size} apps")
                            Spacer(Modifier.height(8.dp))
                            SummaryLine(
                                label = if (enableDetoxRamp) "Week 1 budget" else "Daily budget",
                                value = if (enableDetoxRamp) {
                                    "${formatMinutesHuman(weeklyBudgets.first())}/day (ramping to ${formatMinutesHuman(weeklyBudgets.last())})"
                                } else {
                                    "${formatMinutesHuman(manualBudget)}/day"
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                            SummaryLine(
                                "Morning Word",
                                if (morningGateEnabled) "${morningTargetMinutes}m before feeds" else "Optional"
                            )
                        }
                    }
                    item {
                        LiveCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = colors.sage,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Arm Solo Vault now",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.ink
                                        )
                                        Text(
                                            text = "Adds a 24h cooldown before loosening limits (you can also arm later in Vault).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedInk
                                        )
                                    }
                                }
                                Switch(
                                    checked = armVaultNow,
                                    onCheckedChange = { armVaultNow = it },
                                    colors = onboardingSwitchColors(),
                                    modifier = Modifier.semantics {
                                        contentDescription = "Toggle Arm Solo Vault now"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Navigation Bar (warm surface extends seamlessly behind gesture bar)
        Surface(
            color = colors.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = colors.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = LiveSpacing.screenHorizontal, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        LiveGhostButton(
                            text = "Back",
                            onClick = { step = (step - 1).coerceAtLeast(0) },
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                            modifier = Modifier.offset(x = (-12).dp)
                        )
                    } else {
                        Spacer(Modifier.width(4.dp))
                    }

                    if (step < TOTAL_STEPS - 1) {
                        LivePrimaryButton(
                            text = "Continue",
                            onClick = { step = (step + 1).coerceAtMost(TOTAL_STEPS - 1) },
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward
                        )
                    } else {
                        LivePrimaryButton(
                            text = "Enter Sanctuary",
                            onClick = {
                                actions.onCompleteOnboarding(
                                    baselineDailyMinutes = baselineDailyMinutes,
                                    selectedGuardedPackages = selectedPackages,
                                    enableDetoxRamp = enableDetoxRamp,
                                    weeklyBudgetsMinutes = weeklyBudgets,
                                    morningBibleGateEnabled = morningGateEnabled,
                                    morningBibleTargetMinutes = morningTargetMinutes,
                                    selectedBiblePackage = selectedBiblePackage,
                                    selectedBibleAppName = selectedBibleAppName,
                                    armVaultNow = armVaultNow
                                )
                            },
                            leadingIcon = Icons.Rounded.Spa
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    title: String,
    detail: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    val colors = LiveThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) colors.sage else colors.ochre,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
            }
        }
        LiveSecondaryButton(
            text = if (granted) "Done" else buttonLabel,
            onClick = onClick,
            tone = if (granted) LiveTone.SAGE else LiveTone.NEUTRAL
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    val colors = LiveThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk
        )
        Text(
            text = value,
            style = LiveTextStyles.tabularBody,
            color = colors.ink
        )
    }
}

@Composable
private fun onboardingChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LiveThemeTokens.colors.sageSoft,
    selectedLabelColor = LiveThemeTokens.colors.sageDeep,
    containerColor = LiveThemeTokens.colors.surface,
    labelColor = LiveThemeTokens.colors.mutedInk
)

@Composable
private fun onboardingSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = LiveThemeTokens.colors.onSage,
    checkedTrackColor = LiveThemeTokens.colors.sage,
    uncheckedThumbColor = LiveThemeTokens.colors.mutedInk,
    uncheckedTrackColor = LiveThemeTokens.colors.well,
    uncheckedBorderColor = LiveThemeTokens.colors.border
)

@Preview(name = "Onboarding Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun OnboardingWelcomeLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        OnboardingScreen(
            uiState = PreviewFixtures.sampleOnboardingUiState,
            actions = NoOpLiveUiActions
        )
    }
}

@Preview(name = "Onboarding Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun OnboardingWelcomeDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        OnboardingScreen(
            uiState = PreviewFixtures.sampleOnboardingUiState,
            actions = NoOpLiveUiActions
        )
    }
}
