package app.live.sanctuary.ui.screens.shield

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.SurgicalFeedKind
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.ui.components.LiveCard
import app.live.sanctuary.ui.components.LiveGhostButton
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.components.LiveTone
import app.live.sanctuary.ui.components.SectionHeader
import app.live.sanctuary.ui.components.StatusPill
import app.live.sanctuary.ui.components.formatMinuteOfDay
import app.live.sanctuary.ui.components.formatMinutesHuman
import app.live.sanctuary.ui.state.InstalledAppOption
import app.live.sanctuary.ui.state.LiveUiActions
import app.live.sanctuary.ui.state.LiveUiState
import app.live.sanctuary.ui.state.NoOpLiveUiActions
import app.live.sanctuary.ui.state.PreviewFixtures
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveTextStyles
import app.live.sanctuary.ui.theme.LiveTheme
import app.live.sanctuary.ui.theme.LiveThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShieldScreen(
    uiState: LiveUiState,
    actions: LiveUiActions,
    modifier: Modifier = Modifier
) {
    val colors = LiveThemeTokens.colors
    val prefs = uiState.preferences
    val ramp = uiState.rampStatus

    var appSearchQuery by remember { mutableStateOf("") }
    var showOnlySuggested by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var showAddDomainDialog by remember { mutableStateOf(false) }
    var showAddBlackoutDialog by remember { mutableStateOf(false) }

    val guardedPackageSet = remember(uiState.guardedApps) {
        uiState.guardedApps.map { it.packageName }.toSet()
    }

    val mergedAppOptions = remember(uiState.installedApps, uiState.guardedApps) {
        val byPkg = linkedMapOf<String, InstalledAppOption>()
        uiState.installedApps.forEach { byPkg[it.packageName] = it }
        uiState.guardedApps.forEach { guarded ->
            if (!byPkg.containsKey(guarded.packageName)) {
                byPkg[guarded.packageName] = InstalledAppOption(
                    packageName = guarded.packageName,
                    displayName = guarded.displayName,
                    isSuggestedSocial = true,
                    isSuggestedBible = false
                )
            }
        }
        byPkg.values
            .filter { !it.isSuggestedBible }
            .sortedWith(
                compareByDescending<InstalledAppOption> { it.packageName in guardedPackageSet }
                    .thenByDescending { it.isSuggestedSocial }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    val filteredApps = remember(mergedAppOptions, appSearchQuery, showOnlySuggested) {
        mergedAppOptions.filter { option ->
            val matchesFilter = !showOnlySuggested || option.isSuggestedSocial || option.packageName in guardedPackageSet
            val matchesQuery = appSearchQuery.isBlank() ||
                option.displayName.contains(appSearchQuery.trim(), ignoreCase = true) ||
                option.packageName.contains(appSearchQuery.trim(), ignoreCase = true)
            matchesFilter && matchesQuery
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
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3-Tier Shield",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.ink,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Surgical feed killers, gentle budgets, and calm blackouts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk
                    )
                }
            }
        }

        if (prefs.vaultArmed) {
            item {
                LiveCard(
                    containerColor = colors.sageSoft,
                    borderColor = colors.sage.copy(alpha = 0.35f),
                    contentPadding = PaddingValues(horizontal = LiveSpacing.cardPadding, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.sageDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Solo Vault is armed — tightening applies immediately; loosening queues a ${prefs.cooldownHours}h cooldown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.ink
                        )
                    }
                }
            }
        }

        // TIER 1: Surgical Short-Form Killers
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Tier 1 · Surgical Feed Killers",
                subtitle = "Exit infinite reels and shorts while keeping search & messages usable",
                trailing = {
                    val activeCount = SurgicalFeedKind.entries.count { it.name !in prefs.disabledSurgicalFeeds }
                    StatusPill(
                        text = "$activeCount/${SurgicalFeedKind.entries.size} active",
                        tone = LiveTone.SAGE
                    )
                }
            )
        }

        item {
            LiveCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                SurgicalFeedKind.entries.forEachIndexed { index, feedKind ->
                    val enabled = feedKind.name !in prefs.disabledSurgicalFeeds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = feedKind.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = feedKind.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { actions.onToggleSurgicalFeed(feedKind, it) },
                            colors = liveSwitchColors(),
                            modifier = Modifier.semantics {
                                contentDescription = "Toggle ${feedKind.displayName}"
                            }
                        )
                    }
                    if (index < SurgicalFeedKind.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = colors.borderSubtle
                        )
                    }
                }
            }
        }

        // Browser URL Loophole Guard
        item {
            LiveCard {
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
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = colors.sage,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Browser URL Guard",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink
                            )
                            Text(
                                text = "Close web-browser loopholes in Chrome, Edge, Brave & Firefox",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                        }
                    }
                    Switch(
                        checked = prefs.browserGuardEnabled,
                        onCheckedChange = actions::onToggleBrowserGuard,
                        colors = liveSwitchColors(),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle Browser URL Guard"
                        }
                    )
                }

                if (uiState.blockedDomains.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = colors.borderSubtle)
                    Spacer(Modifier.height(8.dp))
                    uiState.blockedDomains.forEach { domain ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = domain.domain + domain.pathPrefix,
                                style = LiveTextStyles.tabularBody,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { actions.onRemoveBlockedDomain(domain.domain, domain.pathPrefix) },
                                modifier = Modifier.size(LiveSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove ${domain.domain}",
                                    tint = colors.mutedInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                LiveSecondaryButton(
                    text = "Add Web Domain",
                    onClick = { showAddDomainDialog = true },
                    leadingIcon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // TIER 2: Guarded Apps & Detox Ramp
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Tier 2 · Guarded Apps & Detox Ramp",
                subtitle = "Step down smoothly from 12h/day instead of burning out on day one",
                trailing = {
                    StatusPill(
                        text = "${uiState.guardedApps.size} guarded",
                        tone = LiveTone.SAGE
                    )
                }
            )
        }

        // Detox Ramp Card
        item {
            LiveCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "4-Week Gentle Detox Ramp",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink
                        )
                        Text(
                            text = if (prefs.detoxRampEnabled) {
                                "Currently Week ${ramp.currentWeek}: ${formatMinutesHuman(ramp.dailyBudgetMinutes)}/day"
                            } else {
                                "Manual daily budget: ${formatMinutesHuman(prefs.manualDailyBudgetMinutes)}/day"
                            },
                            style = LiveTextStyles.tabularCaption,
                            color = colors.mutedInk
                        )
                    }
                    Switch(
                        checked = prefs.detoxRampEnabled,
                        onCheckedChange = actions::onSetDetoxRampEnabled,
                        colors = liveSwitchColors(),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle 4-Week Gentle Detox Ramp"
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                val budgets = prefs.weeklyBudgetsMinutes.ifEmpty { listOf(180, 120, 60, 30) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    budgets.forEachIndexed { index, mins ->
                        val isActiveWeek = prefs.detoxRampEnabled && (index + 1 == ramp.currentWeek)
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(LiveRadii.chip),
                            color = if (isActiveWeek) colors.sageSoft else colors.well,
                            border = BorderStroke(
                                1.dp,
                                if (isActiveWeek) colors.sage else colors.borderSubtle
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (index == budgets.lastIndex) "Wk ${index + 1}+" else "Wk ${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActiveWeek) colors.sageDeep else colors.mutedInk,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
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

                Spacer(Modifier.height(12.dp))
                val activeBudget = if (prefs.detoxRampEnabled) ramp.dailyBudgetMinutes else prefs.manualDailyBudgetMinutes
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiveSecondaryButton(
                        text = "Tighten −15m",
                        onClick = {
                            val tightened = (activeBudget - 15).coerceAtLeast(15)
                            val updatedWeekly = budgets.toMutableList()
                            if (prefs.detoxRampEnabled) {
                                val idx = (ramp.currentWeek - 1).coerceIn(0, updatedWeekly.lastIndex)
                                updatedWeekly[idx] = tightened
                            }
                            actions.onUpdateRampBudgets(updatedWeekly, if (prefs.detoxRampEnabled) prefs.manualDailyBudgetMinutes else tightened)
                        },
                        tone = LiveTone.SAGE
                    )
                    LiveSecondaryButton(
                        text = if (prefs.vaultArmed) "Raise +15m (24h)" else "Raise +15m",
                        onClick = {
                            val raised = (activeBudget + 15).coerceAtMost(360)
                            val updatedWeekly = budgets.toMutableList()
                            if (prefs.detoxRampEnabled) {
                                val idx = (ramp.currentWeek - 1).coerceIn(0, updatedWeekly.lastIndex)
                                updatedWeekly[idx] = raised
                            }
                            actions.onUpdateRampBudgets(updatedWeekly, if (prefs.detoxRampEnabled) prefs.manualDailyBudgetMinutes else raised)
                        },
                        leadingIcon = if (prefs.vaultArmed) Icons.Rounded.HourglassTop else null,
                        tone = if (prefs.vaultArmed) LiveTone.OCHRE else LiveTone.NEUTRAL
                    )
                }
            }
        }

        // Guarded Apps Picker
        item {
            LiveCard {
                Text(
                    text = "Guarded Apps",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Selected apps share your daily budget and show a calm breathing pause.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = appSearchQuery,
                    onValueChange = { appSearchQuery = it },
                    placeholder = { Text("Search installed apps") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.mutedInk
                        )
                    },
                    trailingIcon = if (appSearchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { appSearchQuery = "" },
                                modifier = Modifier.size(LiveSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.mutedInk
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = liveTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showOnlySuggested,
                        onClick = { showOnlySuggested = false },
                        label = { Text("All apps", maxLines = 1, softWrap = false) },
                        colors = liveFilterChipColors()
                    )
                    FilterChip(
                        selected = showOnlySuggested,
                        onClick = { showOnlySuggested = true },
                        label = { Text("Suggested social", maxLines = 1, softWrap = false) },
                        colors = liveFilterChipColors()
                    )
                }

                Spacer(Modifier.height(8.dp))
                if (filteredApps.isEmpty()) {
                    Text(
                        text = "No matching apps found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedInk,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    val visibleApps = if (showAllApps || appSearchQuery.isNotBlank()) {
                        filteredApps
                    } else {
                        filteredApps.take(12)
                    }
                    visibleApps.forEachIndexed { index, app ->
                        val isGuarded = app.packageName in guardedPackageSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (app.isSuggestedSocial) "Suggested feed app" else app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = isGuarded,
                                onCheckedChange = { enabled ->
                                    actions.onToggleGuardedApp(app.packageName, app.displayName, enabled)
                                },
                                colors = liveSwitchColors(),
                                modifier = Modifier.semantics {
                                    contentDescription = "Guard ${app.displayName}"
                                }
                            )
                        }
                        if (index < visibleApps.lastIndex) {
                            HorizontalDivider(color = colors.borderSubtle)
                        }
                    }
                    if (filteredApps.size > 12 && appSearchQuery.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        LiveGhostButton(
                            text = if (showAllApps) {
                                "Show fewer apps"
                            } else {
                                "Showing 12 of ${filteredApps.size} apps · Show all"
                            },
                            onClick = { showAllApps = !showAllApps },
                            tone = LiveTone.SAGE,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // TIER 3: Hard Blackout Schedules
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Tier 3 · Hard Blackout Windows",
                subtitle = "Zero-scroll quiet zones for deep work and restful sleep"
            )
        }

        item {
            LiveCard {
                if (uiState.blackoutSchedules.isEmpty()) {
                    Text(
                        text = "No blackout schedules yet. Add a Bedtime or Focus window below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk
                    )
                } else {
                    uiState.blackoutSchedules.forEachIndexed { index, schedule ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (schedule.kind == BlackoutKind.BEDTIME) {
                                            Icons.Rounded.NightsStay
                                        } else {
                                            Icons.Rounded.Schedule
                                        },
                                        contentDescription = null,
                                        tint = colors.sage,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = schedule.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${formatMinuteOfDay(schedule.startMinuteOfDay)} – ${formatMinuteOfDay(schedule.endMinuteOfDay)}",
                                    style = LiveTextStyles.tabularCaption,
                                    color = colors.mutedInk
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = schedule.isEnabled,
                                    onCheckedChange = { actions.onToggleBlackoutSchedule(schedule.id, it) },
                                    colors = liveSwitchColors(),
                                    modifier = Modifier.semantics {
                                        contentDescription = "Toggle ${schedule.label}"
                                    }
                                )
                                IconButton(
                                    onClick = { actions.onDeleteBlackoutSchedule(schedule.id) },
                                    modifier = Modifier.size(LiveSpacing.minTouchTarget)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${schedule.label}",
                                        tint = colors.mutedInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (index < uiState.blackoutSchedules.lastIndex) {
                            HorizontalDivider(color = colors.borderSubtle)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                LiveSecondaryButton(
                    text = "Add Blackout Window",
                    onClick = { showAddBlackoutDialog = true },
                    leadingIcon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddDomainDialog) {
        AddDomainDialog(
            onDismiss = { showAddDomainDialog = false },
            onAdd = { domain, path ->
                actions.onAddBlockedDomain(domain, path)
                showAddDomainDialog = false
            }
        )
    }

    if (showAddBlackoutDialog) {
        AddBlackoutDialog(
            onDismiss = { showAddBlackoutDialog = false },
            onAdd = { label, kind, startMin, endMin ->
                actions.onAddBlackoutSchedule(label, kind, startMin, endMin)
                showAddBlackoutDialog = false
            }
        )
    }
}

@Composable
private fun AddDomainDialog(
    onDismiss: () -> Unit,
    onAdd: (domain: String, pathPrefix: String) -> Unit
) {
    val colors = LiveThemeTokens.colors
    var domain by remember { mutableStateOf("") }
    var pathPrefix by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                text = "Block Web Feed Domain",
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Stop browser loopholes when an app is paused.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain (e.g. m.youtube.com)") },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = liveTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pathPrefix,
                    onValueChange = { pathPrefix = it },
                    label = { Text("Optional path (e.g. /shorts)") },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = liveTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            LivePrimaryButton(
                text = "Add Rule",
                enabled = domain.isNotBlank(),
                onClick = { onAdd(domain.trim().lowercase(), pathPrefix.trim()) }
            )
        },
        dismissButton = {
            LiveGhostButton(text = "Cancel", onClick = onDismiss)
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBlackoutDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, kind: BlackoutKind, startMinuteOfDay: Int, endMinuteOfDay: Int) -> Unit
) {
    val colors = LiveThemeTokens.colors
    val defaultLabels = remember {
        mapOf(
            BlackoutKind.BEDTIME to "Evening Rest & Wind-Down",
            BlackoutKind.MORNING to "Quiet First Hour",
            BlackoutKind.FOCUS to "Deep Focus Block"
        )
    }
    var label by remember { mutableStateOf(defaultLabels.getValue(BlackoutKind.FOCUS)) }
    var kind by remember { mutableStateOf(BlackoutKind.FOCUS) }
    var startMinute by remember { mutableIntStateOf(9 * 60) }
    var endMinute by remember { mutableIntStateOf(12 * 60) }

    fun adjustMinute(current: Int, deltaMinutes: Int): Int {
        return ((current + deltaMinutes) % 1440 + 1440) % 1440
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                text = "New Blackout Window",
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Schedule name") },
                    singleLine = true,
                    shape = RoundedCornerShape(LiveRadii.button),
                    colors = liveTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BlackoutKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = {
                                val isDefaultOrBlank = label.isBlank() || label.trim() in defaultLabels.values
                                kind = option
                                if (isDefaultOrBlank) {
                                    label = defaultLabels[option].orEmpty()
                                }
                                when (option) {
                                    BlackoutKind.BEDTIME -> {
                                        startMinute = 22 * 60
                                        endMinute = 6 * 60
                                    }
                                    BlackoutKind.MORNING -> {
                                        startMinute = 6 * 60
                                        endMinute = 8 * 60
                                    }
                                    BlackoutKind.FOCUS -> {
                                        startMinute = 9 * 60
                                        endMinute = 12 * 60
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = liveFilterChipColors()
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LiveRadii.chip))
                        .background(colors.well)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Window: ${formatMinuteOfDay(startMinute)} – ${formatMinuteOfDay(endMinute)}",
                            style = LiveTextStyles.tabularBody,
                            color = colors.ink
                        )
                        Text(
                            text = "Start time",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedInk
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TimeStepperButton(
                                text = "-1h",
                                onClick = { startMinute = adjustMinute(startMinute, -60) },
                                modifier = Modifier.weight(1f)
                            )
                            TimeStepperButton(
                                text = "+30m",
                                onClick = { startMinute = adjustMinute(startMinute, 30) },
                                modifier = Modifier.weight(1f)
                            )
                            TimeStepperButton(
                                text = "+1h",
                                onClick = { startMinute = adjustMinute(startMinute, 60) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "End time",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedInk
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TimeStepperButton(
                                text = "-1h",
                                onClick = { endMinute = adjustMinute(endMinute, -60) },
                                modifier = Modifier.weight(1f)
                            )
                            TimeStepperButton(
                                text = "+30m",
                                onClick = { endMinute = adjustMinute(endMinute, 30) },
                                modifier = Modifier.weight(1f)
                            )
                            TimeStepperButton(
                                text = "+1h",
                                onClick = { endMinute = adjustMinute(endMinute, 60) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (startMinute == endMinute) {
                            Text(
                                text = "Choose different start and end times.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.terracotta
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            LivePrimaryButton(
                text = "Add Blackout",
                enabled = label.isNotBlank() && startMinute != endMinute,
                onClick = { onAdd(label.trim(), kind, startMinute, endMinute) }
            )
        },
        dismissButton = {
            LiveGhostButton(text = "Cancel", onClick = onDismiss)
        }
    )
}

@Composable
private fun TimeStepperButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LiveThemeTokens.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = LiveSpacing.minTouchTarget),
        shape = RoundedCornerShape(LiveRadii.button),
        border = BorderStroke(1.dp, colors.border),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surface,
            contentColor = colors.ink
        )
    ) {
        Text(
            text = text,
            style = LiveTextStyles.tabularBody,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun liveTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LiveThemeTokens.colors.sage,
    unfocusedBorderColor = LiveThemeTokens.colors.border,
    focusedContainerColor = LiveThemeTokens.colors.surface,
    unfocusedContainerColor = LiveThemeTokens.colors.surface,
    focusedTextColor = LiveThemeTokens.colors.ink,
    unfocusedTextColor = LiveThemeTokens.colors.ink,
    focusedLabelColor = LiveThemeTokens.colors.sage,
    unfocusedLabelColor = LiveThemeTokens.colors.mutedInk,
    cursorColor = LiveThemeTokens.colors.sage
)

@Composable
private fun liveSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = LiveThemeTokens.colors.onSage,
    checkedTrackColor = LiveThemeTokens.colors.sage,
    uncheckedThumbColor = LiveThemeTokens.colors.mutedInk,
    uncheckedTrackColor = LiveThemeTokens.colors.well,
    uncheckedBorderColor = LiveThemeTokens.colors.border
)

@Composable
private fun liveFilterChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LiveThemeTokens.colors.sageSoft,
    selectedLabelColor = LiveThemeTokens.colors.sageDeep,
    containerColor = LiveThemeTokens.colors.surface,
    labelColor = LiveThemeTokens.colors.mutedInk
)

@Preview(name = "Shield Screen Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun ShieldScreenLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        ShieldScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}

@Preview(name = "Shield Screen Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun ShieldScreenDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        ShieldScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}
