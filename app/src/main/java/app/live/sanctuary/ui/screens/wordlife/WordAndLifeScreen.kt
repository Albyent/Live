package app.live.sanctuary.ui.screens.wordlife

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VerseTheme
import app.live.sanctuary.ui.components.BreathingHalo
import app.live.sanctuary.ui.components.LiveActionIcon
import app.live.sanctuary.ui.components.LiveActionIconChoices
import app.live.sanctuary.ui.components.LiveCard
import app.live.sanctuary.ui.components.LiveGhostButton
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.components.LiveTone
import app.live.sanctuary.ui.components.ScriptureQuoteBlock
import app.live.sanctuary.ui.components.SectionHeader
import app.live.sanctuary.ui.components.StatusPill
import app.live.sanctuary.ui.components.formatClockSeconds
import app.live.sanctuary.ui.state.LiveUiActions
import app.live.sanctuary.ui.state.LiveUiState
import app.live.sanctuary.ui.state.NoOpLiveUiActions
import app.live.sanctuary.ui.state.PreviewFixtures
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveTextStyles
import app.live.sanctuary.ui.theme.LiveTheme
import app.live.sanctuary.ui.theme.LiveThemeTokens

private enum class BibleModeTab { BIBLE_APP, PHYSICAL_BIBLE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordAndLifeScreen(
    uiState: LiveUiState,
    actions: LiveUiActions,
    modifier: Modifier = Modifier,
    initialPhysicalMode: Boolean = false,
    onConsumedInitialMode: () -> Unit = {}
) {
    val colors = LiveThemeTokens.colors
    val prefs = uiState.preferences
    val summary = uiState.reclaimedSummary

    var bibleMode by remember { mutableStateOf(BibleModeTab.BIBLE_APP) }
    var reflectionNote by remember { mutableStateOf("") }

    LaunchedEffect(initialPhysicalMode) {
        if (initialPhysicalMode) {
            bibleMode = BibleModeTab.PHYSICAL_BIBLE
            onConsumedInitialMode()
        }
    }

    // Physical Bible quiet timer driven by ViewModel state so it survives tab switches
    val targetTotalSeconds = (prefs.morningBibleTargetMinutes.coerceAtLeast(1) * 60)
    val timerRunning = uiState.physicalBibleTimerRunning
    val elapsedSeconds = uiState.physicalBibleElapsedSeconds

    var selectedTimeSlotFilter by remember { mutableStateOf<TimeSlot?>(null) }
    var showAddActionDialog by remember { mutableStateOf(false) }

    var selectedVerseFilter by remember { mutableStateOf<String>("ALL") }
    var showAddVerseDialog by remember { mutableStateOf(false) }

    val bibleAppOptions = remember(uiState.installedApps, prefs.selectedBiblePackage, prefs.selectedBibleAppName) {
        val suggested = uiState.installedApps.filter { it.isSuggestedBible }.toMutableList()
        if (suggested.none { it.packageName == prefs.selectedBiblePackage } && prefs.selectedBiblePackage.isNotBlank()) {
            suggested.add(
                0,
                app.live.sanctuary.ui.state.InstalledAppOption(
                    packageName = prefs.selectedBiblePackage,
                    displayName = prefs.selectedBibleAppName,
                    isSuggestedSocial = false,
                    isSuggestedBible = true
                )
            )
        }
        suggested
    }

    val filteredActions = remember(uiState.liveActions, selectedTimeSlotFilter) {
        uiState.liveActions.filter { action ->
            selectedTimeSlotFilter == null ||
                action.timeSlot == selectedTimeSlotFilter ||
                action.timeSlot == TimeSlot.ANY
        }
    }

    val filteredVerses = remember(uiState.verses, selectedVerseFilter) {
        when (selectedVerseFilter) {
            "ALL" -> uiState.verses
            "FAVORITES" -> uiState.verses.filter { it.isFavorite }
            else -> uiState.verses.filter { it.theme.name == selectedVerseFilter }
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
        // Editorial Header
        item {
            Column(modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = "Word & Life",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Anchor your mornings in Scripture and fill pauses with real living",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk
                )
            }
        }

        // First & Last Scripture Ritual Hub
        item {
            LiveCard(containerColor = colors.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "First & Last Scripture",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink
                    )
                    Switch(
                        checked = prefs.morningBibleGateEnabled,
                        onCheckedChange = actions::onToggleMorningBibleGate,
                        colors = wordSwitchColors(),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle First and Last Scripture morning gate"
                        }
                    )
                }
                Text(
                    text = "Keep distracting feeds quiet each morning until you spend unhurried minutes in the Word.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )

                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = "Morning ${summary.morningWordStreak}d",
                        tone = if (summary.morningWordCompletedToday) LiveTone.SAGE else LiveTone.OCHRE,
                        leadingIcon = Icons.Rounded.LocalFireDepartment
                    )
                    StatusPill(
                        text = "Evening ${summary.eveningWordStreak}d",
                        tone = if (summary.eveningWordCompletedToday) LiveTone.SAGE else LiveTone.NEUTRAL,
                        leadingIcon = Icons.Rounded.NightsStay
                    )
                    if (summary.morningWordCompletedToday) {
                        StatusPill(
                            text = "Morning Complete",
                            tone = LiveTone.SAGE,
                            leadingIcon = Icons.Rounded.CheckCircle
                        )
                    }
                }

                if (uiState.todayReflectionNote.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LiveRadii.well))
                            .background(colors.well)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "TODAY'S REFLECTION",
                                style = LiveTextStyles.scriptureReference,
                                color = colors.sage
                            )
                            Text(
                                text = uiState.todayReflectionNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.ink
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Daily Morning Goal",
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
                            selected = prefs.morningBibleTargetMinutes == mins,
                            onClick = { actions.onSetMorningBibleTargetMinutes(mins) },
                            label = {
                                Text(
                                    text = "${mins}m",
                                    style = LiveTextStyles.tabularBody,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = wordChipColors()
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                // Mode Toggle: Bible App vs Physical Bible
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LiveRadii.button))
                        .background(colors.well)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeSegmentButton(
                        label = "Bible App",
                        selected = bibleMode == BibleModeTab.BIBLE_APP,
                        onClick = { bibleMode = BibleModeTab.BIBLE_APP },
                        modifier = Modifier.weight(1f)
                    )
                    ModeSegmentButton(
                        label = "Physical Bible",
                        selected = bibleMode == BibleModeTab.PHYSICAL_BIBLE,
                        onClick = { bibleMode = BibleModeTab.PHYSICAL_BIBLE },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (bibleMode == BibleModeTab.BIBLE_APP) {
                    Text(
                        text = "Selected Bible App",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedInk
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bibleAppOptions.forEach { app ->
                            FilterChip(
                                selected = prefs.selectedBiblePackage == app.packageName,
                                onClick = { actions.onSelectBibleApp(app.packageName, app.displayName) },
                                label = {
                                    Text(
                                        text = app.displayName,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = wordChipColors()
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LivePrimaryButton(
                            text = "Open ${prefs.selectedBibleAppName}",
                            onClick = actions::onLaunchBibleApp,
                            leadingIcon = Icons.Rounded.AutoStories
                        )
                        if (!summary.morningWordCompletedToday && !prefs.vaultArmed) {
                            LiveSecondaryButton(
                                text = "Mark Morning Done",
                                onClick = {
                                    actions.onCompleteWordRitual(
                                        isEvening = false,
                                        method = BibleRitualMethod.BIBLE_APP,
                                        minutesSpent = prefs.morningBibleTargetMinutes,
                                        reflectionNote = reflectionNote.trim()
                                    )
                                    reflectionNote = ""
                                },
                                leadingIcon = Icons.Rounded.Check,
                                tone = LiveTone.SAGE
                            )
                        }
                        LiveSecondaryButton(
                            text = "Mark Evening Done",
                            onClick = {
                                actions.onCompleteWordRitual(
                                    isEvening = true,
                                    method = BibleRitualMethod.BIBLE_APP,
                                    minutesSpent = prefs.morningBibleTargetMinutes,
                                    reflectionNote = reflectionNote.trim()
                                )
                                reflectionNote = ""
                            },
                            leadingIcon = Icons.Rounded.NightsStay
                        )
                    }
                } else {
                    // Physical Bible Quiet Timed Reading & QR Bookmark
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val remaining = (targetTotalSeconds - elapsedSeconds).coerceAtLeast(0)
                        val haloLabel = if (remaining > 0) formatClockSeconds(remaining) else formatClockSeconds(elapsedSeconds)
                        val haloSub = when {
                            remaining == 0 && elapsedSeconds > 0 -> "goal reached"
                            timerRunning -> "quiet reading"
                            elapsedSeconds > 0 -> "paused"
                            else -> "paper Bible timer"
                        }
                        BreathingHalo(
                            primaryLabel = haloLabel,
                            secondaryLabel = haloSub,
                            size = 164.dp,
                            tone = if (remaining == 0 && elapsedSeconds > 0) LiveTone.SAGE else LiveTone.OCHRE,
                            animate = timerRunning
                        )

                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LivePrimaryButton(
                                text = if (timerRunning) "Pause Timer" else if (elapsedSeconds > 0) "Resume" else "Start Reading",
                                onClick = { actions.onTogglePhysicalBibleTimer() },
                                leadingIcon = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
                            )
                            if (elapsedSeconds > 0) {
                                LiveSecondaryButton(
                                    text = "Reset",
                                    onClick = { actions.onResetPhysicalBibleTimer() },
                                    leadingIcon = Icons.Rounded.Refresh
                                )
                            }
                            LiveSecondaryButton(
                                text = "Scan Bookmark QR",
                                onClick = { actions.onRequestQrScan(AnchorKind.BIBLE_BOOKMARK) },
                                leadingIcon = Icons.Rounded.QrCodeScanner,
                                tone = LiveTone.SAGE
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = reflectionNote,
                            onValueChange = { reflectionNote = it },
                            label = { Text("Optional 1-line prayer or reflection") },
                            singleLine = true,
                            shape = RoundedCornerShape(LiveRadii.button),
                            colors = wordTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(10.dp))
                        val morningTimedGateLocked = prefs.vaultArmed &&
                            !summary.morningWordCompletedToday &&
                            elapsedSeconds < targetTotalSeconds
                        if (morningTimedGateLocked) {
                            Text(
                                text = "Vault active · ${formatClockSeconds(remaining)} remaining for timed morning completion (Bookmark QR stays instant).",
                                style = LiveTextStyles.tabularCaption,
                                color = colors.mutedInk,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )
                        }
                        val loggedMinutes = ((elapsedSeconds + 59) / 60).coerceAtLeast(prefs.morningBibleTargetMinutes)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LiveSecondaryButton(
                                text = "Complete Morning Word",
                                enabled = !morningTimedGateLocked,
                                onClick = {
                                    actions.onCompleteWordRitual(
                                        isEvening = false,
                                        method = BibleRitualMethod.PHYSICAL_TIMER,
                                        minutesSpent = loggedMinutes,
                                        reflectionNote = reflectionNote.trim()
                                    )
                                    actions.onResetPhysicalBibleTimer()
                                    reflectionNote = ""
                                },
                                leadingIcon = Icons.Rounded.Check,
                                tone = LiveTone.SAGE
                            )
                            LiveSecondaryButton(
                                text = "Complete Evening Word",
                                onClick = {
                                    actions.onCompleteWordRitual(
                                        isEvening = true,
                                        method = BibleRitualMethod.PHYSICAL_TIMER,
                                        minutesSpent = loggedMinutes,
                                        reflectionNote = reflectionNote.trim()
                                    )
                                    actions.onResetPhysicalBibleTimer()
                                    reflectionNote = ""
                                },
                                leadingIcon = Icons.Rounded.NightsStay
                            )
                        }
                    }
                }
            }
        }

        // Customizable "Live Instead" Offline Micro-Actions
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Live Instead Actions",
                subtitle = "Real-world micro-habits shown whenever you pause before scrolling",
                trailing = {
                    LiveSecondaryButton(
                        text = "Add",
                        onClick = { showAddActionDialog = true },
                        leadingIcon = Icons.Rounded.Add,
                        tone = LiveTone.SAGE
                    )
                }
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTimeSlotFilter == null,
                    onClick = { selectedTimeSlotFilter = null },
                    label = { Text("All times", maxLines = 1, softWrap = false) },
                    colors = wordChipColors()
                )
                listOf(TimeSlot.MORNING, TimeSlot.DAYTIME, TimeSlot.EVENING).forEach { slot ->
                    FilterChip(
                        selected = selectedTimeSlotFilter == slot,
                        onClick = { selectedTimeSlotFilter = slot },
                        label = {
                            Text(
                                text = slot.name.lowercase().replaceFirstChar { it.uppercase() },
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = wordChipColors()
                    )
                }
            }
        }

        item {
            LiveCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                if (filteredActions.isEmpty()) {
                    Text(
                        text = "No actions for this time of day yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    filteredActions.forEachIndexed { index, action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (action.isEnabled) colors.sageSoft else colors.well),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LiveActionIcon(action.iconKey),
                                    contentDescription = null,
                                    tint = if (action.isEnabled) colors.sageDeep else colors.subtleInk,
                                    modifier = Modifier.size(20.dp)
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
                                    text = "${action.durationMinutes}m · ${action.subtitle}",
                                    style = LiveTextStyles.tabularCaption,
                                    color = colors.mutedInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                LiveGhostButton(
                                    text = "Do now (+1 win)",
                                    onClick = { actions.onLogRedirectWin(action) },
                                    tone = LiveTone.SAGE,
                                    modifier = Modifier.offset(x = (-12).dp)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Switch(
                                    checked = action.isEnabled,
                                    onCheckedChange = { actions.onToggleLiveAction(action.id, it) },
                                    colors = wordSwitchColors(),
                                    modifier = Modifier.semantics {
                                        contentDescription = "Toggle ${action.title}"
                                    }
                                )
                                if (action.isCustom) {
                                    IconButton(
                                        onClick = { actions.onDeleteLiveAction(action.id) },
                                        modifier = Modifier.size(LiveSpacing.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete ${action.title}",
                                            tint = colors.mutedInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (index < filteredActions.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = colors.borderSubtle
                            )
                        }
                    }
                }
            }
        }

        // Scripture Pause Library
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Scripture Pause Library",
                subtitle = "Verses shown during Mindful Pause — add favorites from any translation",
                trailing = {
                    LiveSecondaryButton(
                        text = "Add Verse",
                        onClick = { showAddVerseDialog = true },
                        leadingIcon = Icons.Rounded.Add,
                        tone = LiveTone.SAGE
                    )
                }
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedVerseFilter == "ALL",
                    onClick = { selectedVerseFilter = "ALL" },
                    label = { Text("All", maxLines = 1, softWrap = false) },
                    colors = wordChipColors()
                )
                FilterChip(
                    selected = selectedVerseFilter == "FAVORITES",
                    onClick = { selectedVerseFilter = "FAVORITES" },
                    label = { Text("Favorites", maxLines = 1, softWrap = false) },
                    colors = wordChipColors()
                )
                VerseTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = selectedVerseFilter == theme.name,
                        onClick = { selectedVerseFilter = theme.name },
                        label = {
                            Text(
                                text = theme.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = wordChipColors()
                    )
                }
            }
        }

        if (filteredVerses.isEmpty()) {
            item {
                LiveCard(containerColor = colors.surface) {
                    Text(
                        text = if (selectedVerseFilter == "FAVORITES") {
                            "No favorite verses yet."
                        } else {
                            "No verses in this theme yet."
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (selectedVerseFilter == "FAVORITES") {
                            "Tap the heart on any verse to keep it close during mindful pauses."
                        } else {
                            "Add a favorite passage from any translation using Add Verse above."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedInk
                    )
                }
            }
        } else {
            items(
                count = filteredVerses.size,
                key = { idx -> filteredVerses[idx].id }
            ) { idx ->
                val verse = filteredVerses[idx]
                LiveCard(containerColor = colors.surface) {
                    ScriptureQuoteBlock(
                        text = verse.text,
                        reference = verse.reference,
                        isFavorite = verse.isFavorite,
                        onToggleFavorite = { actions.onToggleFavoriteVerse(verse.id) }
                    )
                    if (verse.isCustom) {
                        Spacer(Modifier.height(4.dp))
                        HorizontalDivider(color = colors.borderSubtle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "Custom verse",
                                tone = LiveTone.NEUTRAL
                            )
                            IconButton(
                                onClick = { actions.onDeleteScriptureVerse(verse.id) },
                                modifier = Modifier.size(LiveSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${verse.reference}",
                                    tint = colors.mutedInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddActionDialog) {
        AddLiveActionDialog(
            onDismiss = { showAddActionDialog = false },
            onSave = { title, subtitle, slot, duration, iconKey ->
                actions.onAddLiveAction(title, subtitle, slot, duration, iconKey)
                showAddActionDialog = false
            }
        )
    }

    if (showAddVerseDialog) {
        AddVerseDialog(
            onDismiss = { showAddVerseDialog = false },
            onSave = { reference, text, theme ->
                actions.onAddScriptureVerse(reference, text, theme)
                showAddVerseDialog = false
            }
        )
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LiveThemeTokens.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(LiveRadii.chip))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        shape = RoundedCornerShape(LiveRadii.chip),
        color = if (selected) colors.card else colors.well,
        border = if (selected) BorderStroke(1.dp, colors.border) else null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.ink else colors.mutedInk,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddLiveActionDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, subtitle: String, timeSlot: TimeSlot, durationMinutes: Int, iconKey: String) -> Unit
) {
    val colors = LiveThemeTokens.colors
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var selectedSlot by remember { mutableStateOf(TimeSlot.ANY) }
    var selectedDuration by remember { mutableIntStateOf(5) }
    var selectedIconKey by remember { mutableStateOf("walk") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                text = "New \"Live Instead\" Action",
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Action title (e.g. Call a friend)") },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = wordTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Short encouragement") },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = wordTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Time of day",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = {
                                Text(
                                    text = slot.name.lowercase().replaceFirstChar { it.uppercase() },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = wordChipColors()
                        )
                    }
                }
                Text(
                    text = "Duration",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(2, 5, 10, 15, 20).forEach { mins ->
                        FilterChip(
                            selected = selectedDuration == mins,
                            onClick = { selectedDuration = mins },
                            label = {
                                Text(
                                    text = "${mins}m",
                                    style = LiveTextStyles.tabularBody,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = wordChipColors()
                        )
                    }
                }
                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveActionIconChoices.forEach { (key, label) ->
                        val isSelected = selectedIconKey == key
                        Surface(
                            modifier = Modifier
                                .size(LiveSpacing.minTouchTarget)
                                .clip(RoundedCornerShape(LiveRadii.chip))
                                .selectable(
                                    selected = isSelected,
                                    role = Role.RadioButton,
                                    onClick = { selectedIconKey = key }
                                ),
                            shape = RoundedCornerShape(LiveRadii.chip),
                            color = if (isSelected) colors.sageSoft else colors.well,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.sage else colors.borderSubtle
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = LiveActionIcon(key),
                                    contentDescription = label,
                                    tint = if (isSelected) colors.sageDeep else colors.mutedInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            LivePrimaryButton(
                text = "Save Action",
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        title.trim(),
                        subtitle.trim().ifBlank { "Step away from the screen and breathe." },
                        selectedSlot,
                        selectedDuration,
                        selectedIconKey
                    )
                }
            )
        },
        dismissButton = {
            LiveGhostButton(text = "Cancel", onClick = onDismiss)
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVerseDialog(
    onDismiss: () -> Unit,
    onSave: (reference: String, text: String, theme: VerseTheme) -> Unit
) {
    val colors = LiveThemeTokens.colors
    var reference by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var selectedTheme by remember { mutableStateOf(VerseTheme.SELF_CONTROL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                text = "Add Your Own Scripture",
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("Reference (e.g. Philippians 4:8)") },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = wordTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Verse text (any translation)") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = wordTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VerseTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = selectedTheme == theme,
                            onClick = { selectedTheme = theme },
                            label = {
                                Text(
                                    text = theme.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = wordChipColors()
                        )
                    }
                }
            }
        },
        confirmButton = {
            LivePrimaryButton(
                text = "Save Verse",
                enabled = reference.isNotBlank() && text.isNotBlank(),
                onClick = { onSave(reference.trim(), text.trim(), selectedTheme) }
            )
        },
        dismissButton = {
            LiveGhostButton(text = "Cancel", onClick = onDismiss)
        }
    )
}

@Composable
private fun wordSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = LiveThemeTokens.colors.onSage,
    checkedTrackColor = LiveThemeTokens.colors.sage,
    uncheckedThumbColor = LiveThemeTokens.colors.mutedInk,
    uncheckedTrackColor = LiveThemeTokens.colors.well,
    uncheckedBorderColor = LiveThemeTokens.colors.border
)

@Composable
private fun wordChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LiveThemeTokens.colors.sageSoft,
    selectedLabelColor = LiveThemeTokens.colors.sageDeep,
    containerColor = LiveThemeTokens.colors.surface,
    labelColor = LiveThemeTokens.colors.mutedInk
)

@Composable
private fun wordTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LiveThemeTokens.colors.sage,
    unfocusedBorderColor = LiveThemeTokens.colors.border,
    focusedContainerColor = LiveThemeTokens.colors.card,
    unfocusedContainerColor = LiveThemeTokens.colors.card,
    focusedTextColor = LiveThemeTokens.colors.ink,
    unfocusedTextColor = LiveThemeTokens.colors.ink,
    focusedLabelColor = LiveThemeTokens.colors.sage,
    unfocusedLabelColor = LiveThemeTokens.colors.mutedInk,
    cursorColor = LiveThemeTokens.colors.sage
)

@Preview(name = "Word & Life Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun WordAndLifeLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        WordAndLifeScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}

@Preview(name = "Word & Life Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun WordAndLifeDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        WordAndLifeScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}
