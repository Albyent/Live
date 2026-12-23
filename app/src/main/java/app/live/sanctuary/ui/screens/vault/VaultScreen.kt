package app.live.sanctuary.ui.screens.vault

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.ui.components.LiveCard
import app.live.sanctuary.ui.components.LiveGhostButton
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.components.LiveTone
import app.live.sanctuary.ui.components.SectionHeader
import app.live.sanctuary.ui.components.StatusPill
import app.live.sanctuary.ui.components.formatDurationRemaining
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
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultScreen(
    uiState: LiveUiState,
    actions: LiveUiActions,
    modifier: Modifier = Modifier
) {
    val colors = LiveThemeTokens.colors
    val prefs = uiState.preferences
    val health = uiState.xosHealth

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.pendingCooldowns.size) {
        if (uiState.pendingCooldowns.isNotEmpty()) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    var showRecentsTip by remember { mutableStateOf(false) }

    val coreChecksPassed = listOf(
        health.accessibilityEnabled,
        health.usageStatsGranted,
        health.overlayGranted,
        health.batteryUnrestricted
    ).count { it }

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
                    text = "Solo Vault",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Calm commitment without needing an accountability partner",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk
                )
            }
        }

        // Ironclad Solo Vault Card
        item {
            LiveCard(containerColor = colors.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ironclad Solo Mode",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink
                    )
                    StatusPill(
                        text = if (prefs.vaultArmed) "Armed" else "Open",
                        tone = if (prefs.vaultArmed) LiveTone.SAGE else LiveTone.NEUTRAL,
                        leadingIcon = if (prefs.vaultArmed) Icons.Rounded.Lock else Icons.Rounded.LockOpen
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tightening your rules applies right away. Loosening any limit, removing an app, or disarming enters a calm ${prefs.cooldownHours}-hour cooldown so late-night urges never undo your week.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
                Spacer(Modifier.height(14.dp))
                if (prefs.vaultArmed) {
                    LiveSecondaryButton(
                        text = "Request Disarm (${prefs.cooldownHours}h Cooldown)",
                        onClick = { actions.onSetVaultArmed(false) },
                        leadingIcon = Icons.Rounded.HourglassTop,
                        tone = LiveTone.OCHRE,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LivePrimaryButton(
                        text = "Arm Solo Vault",
                        onClick = { actions.onSetVaultArmed(true) },
                        leadingIcon = Icons.Rounded.Lock,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = colors.borderSubtle)
                Spacer(Modifier.height(10.dp))

                // Settings Shield Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = colors.sage,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Settings Shield",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Text(
                                text = "Gently bounces impulsive visits to Accessibility or Force Stop",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                        }
                    }
                    Switch(
                        checked = prefs.settingsShieldEnabled,
                        onCheckedChange = actions::onToggleSettingsShield,
                        colors = vaultSwitchColors(),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle Settings Shield"
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = colors.borderSubtle)
                Spacer(Modifier.height(10.dp))

                // Optional Device Admin Guard
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = colors.sage,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Uninstall Protection (Device Admin)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Text(
                                text = "Optional extra layer so Live cannot be removed in a rushed moment",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk
                            )
                        }
                    }
                    Switch(
                        checked = health.deviceAdminEnabled,
                        onCheckedChange = { actions.onToggleDeviceAdmin() },
                        colors = vaultSwitchColors(),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle Uninstall Protection Device Admin"
                        }
                    )
                }
            }
        }

        // Pending 24h Cooldowns
        if (uiState.pendingCooldowns.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Pending Cooldowns",
                    subtitle = "Scheduled loosening changes waiting for clarity tomorrow",
                    trailing = {
                        StatusPill(
                            text = "${uiState.pendingCooldowns.size} queued",
                            tone = LiveTone.OCHRE,
                            leadingIcon = Icons.Rounded.HourglassTop
                        )
                    }
                )
            }
            item {
                LiveCard {
                    uiState.pendingCooldowns.forEachIndexed { index, cooldown ->
                        val remainingMs = (cooldown.unlocksAtMs - nowMs).coerceAtLeast(0L)
                        val isMature = remainingMs == 0L

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = cooldown.summaryText,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.ink
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = if (isMature) {
                                            "Cooldown finished · ready to apply"
                                        } else {
                                            formatUnlockMoment(cooldown.unlocksAtMs, nowMs)
                                        },
                                        style = LiveTextStyles.tabularCaption,
                                        color = colors.mutedInk
                                    )
                                }
                                StatusPill(
                                    text = if (isMature) "Ready" else formatDurationRemaining(remainingMs),
                                    tone = if (isMature) LiveTone.SAGE else LiveTone.OCHRE
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LiveSecondaryButton(
                                    text = "Cancel Change",
                                    onClick = { actions.onCancelCooldown(cooldown.id) },
                                    leadingIcon = Icons.Rounded.Close,
                                    tone = LiveTone.SAGE
                                )
                                if (isMature) {
                                    LivePrimaryButton(
                                        text = "Apply Now",
                                        onClick = { actions.onApplyMatureCooldown(cooldown.id) },
                                        tone = LiveTone.OCHRE
                                    )
                                }
                            }
                        }
                        if (index < uiState.pendingCooldowns.lastIndex) {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = colors.borderSubtle)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }

        // Physical Anchors (QR + NFC)
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Physical Anchors",
                subtitle = "Print a quiet QR card for another room or inside your paper Bible"
            )
        }

        item {
            LiveCard {
                AnchorRow(
                    title = "Room Anchor QR",
                    description = "Place in another room to require getting out of bed for an emergency unlock.",
                    configured = uiState.roomAnchorConfigured,
                    onGenerateShare = { actions.onGenerateAndShareAnchorQr(AnchorKind.ROOM) },
                    onScanTest = { actions.onRequestQrScan(AnchorKind.ROOM) }
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.borderSubtle)
                Spacer(Modifier.height(12.dp))
                AnchorRow(
                    title = "Bible Bookmark QR",
                    description = "Tuck inside your physical Bible to unlock the Morning Gate when you open it.",
                    configured = uiState.bibleBookmarkConfigured,
                    onGenerateShare = { actions.onGenerateAndShareAnchorQr(AnchorKind.BIBLE_BOOKMARK) },
                    onScanTest = { actions.onRequestQrScan(AnchorKind.BIBLE_BOOKMARK) }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LiveRadii.chip))
                        .background(colors.well)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Nfc,
                        contentDescription = null,
                        tint = colors.sage,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "QR-first by design — print or save your anchor QR card above. Optional: tap any NDEF NFC tag containing your Live anchor payload to verify hands-free.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedInk
                    )
                }
            }
        }

        // Infinix Zero 30 5G (XOS) Survival Center
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Infinix Zero 30 5G · XOS Survival",
                subtitle = "Keep Live running smoothly without XOS Phone Master killing the shield",
                trailing = {
                    StatusPill(
                        text = "$coreChecksPassed/4 Core",
                        tone = if (health.coreHealthy) LiveTone.SAGE else LiveTone.OCHRE,
                        leadingIcon = if (health.coreHealthy) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber
                    )
                }
            )
        }

        item {
            LiveCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                XosChecklistItem(
                    title = "1. Allow Restricted Settings",
                    subtitle = "Tap App Info → top-right ⋮ menu → Allow restricted settings (Android 13+ sideloads).",
                    granted = health.accessibilityEnabled,
                    actionLabel = "App Info",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.RESTRICTED_SETTINGS) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                XosChecklistItem(
                    title = "2. Accessibility Service",
                    subtitle = "Detects Reels, Shorts, browser loopholes, and opens calm pauses.",
                    granted = health.accessibilityEnabled,
                    actionLabel = "Enable",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.ACCESSIBILITY) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                XosChecklistItem(
                    title = "3. Usage Access",
                    subtitle = "Tracks your shared daily budget and Bible reading minutes offline.",
                    granted = health.usageStatsGranted,
                    actionLabel = "Grant",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.USAGE_ACCESS) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                XosChecklistItem(
                    title = "4. Display Over Other Apps",
                    subtitle = "Shows the warm breathing overlay calmly above distracting feeds.",
                    granted = health.overlayGranted,
                    actionLabel = "Allow",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.OVERLAY) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                XosChecklistItem(
                    title = "5. Unrestricted Battery",
                    subtitle = "Prevents Android Doze from pausing your budget timer.",
                    granted = health.batteryUnrestricted,
                    actionLabel = "Configure",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.BATTERY_UNRESTRICTED) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                XosChecklistItem(
                    title = "6. XOS Phone Master · Auto-start",
                    subtitle = "Enable Live in Auto-start Management so protection resumes after reboot.",
                    granted = null,
                    actionLabel = "Open",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.AUTO_START) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                XosChecklistItem(
                    title = "7. XOS Battery Lab · Keep Alive",
                    subtitle = "Exempt Live from aggressive background freezing on Infinix XOS.",
                    granted = null,
                    actionLabel = "Open",
                    onClick = { actions.onOpenXosPermission(XosPermissionTarget.BATTERY_LAB) }
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.borderSubtle)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = colors.sage,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "8. Lock Live in Recents",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                        }
                        LiveGhostButton(
                            text = if (showRecentsTip) "Hide Tip" else "How To",
                            onClick = { showRecentsTip = !showRecentsTip },
                            tone = LiveTone.SAGE,
                            modifier = Modifier.offset(x = 12.dp)
                        )
                    }
                    if (showRecentsTip) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Open the Recent Apps switcher on your Infinix Zero 30, pull down slightly on the Live card (or tap the card menu), and tap the Padlock icon so \"Clear All\" never closes Live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedInk
                        )
                    }
                }
            }
        }

        // Theme Preference
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Appearance",
                subtitle = "Warm paper linen by day, deep charcoal OLED by night"
            )
        }

        item {
            LiveCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LiveRadii.button))
                        .background(colors.well)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeOptionTile(
                        label = "System",
                        selected = prefs.themePreference == ThemePreference.SYSTEM,
                        onClick = { actions.onSetThemePreference(ThemePreference.SYSTEM) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeOptionTile(
                        label = "Linen Light",
                        selected = prefs.themePreference == ThemePreference.LIGHT,
                        onClick = { actions.onSetThemePreference(ThemePreference.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeOptionTile(
                        label = "OLED Dark",
                        selected = prefs.themePreference == ThemePreference.DARK,
                        onClick = { actions.onSetThemePreference(ThemePreference.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Offline Local Backup
        item {
            LiveCard {
                Text(
                    text = "Private Local Backup",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "100% offline. Export your schedules, verses, and Live Instead actions to a local JSON file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveSecondaryButton(
                        text = "Export JSON",
                        onClick = actions::onExportBackup,
                        leadingIcon = Icons.Rounded.FileUpload
                    )
                    LiveSecondaryButton(
                        text = "Import JSON",
                        onClick = actions::onImportBackup,
                        leadingIcon = Icons.Rounded.FileDownload
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnchorRow(
    title: String,
    description: String,
    configured: Boolean,
    onGenerateShare: () -> Unit,
    onScanTest: () -> Unit
) {
    val colors = LiveThemeTokens.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    tint = colors.sage,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink
                )
            }
            StatusPill(
                text = if (configured) "Paired" else "Not Paired",
                tone = if (configured) LiveTone.SAGE else LiveTone.NEUTRAL
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedInk
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiveSecondaryButton(
                text = "Generate & Share QR",
                onClick = onGenerateShare,
                leadingIcon = Icons.Rounded.Share,
                tone = LiveTone.SAGE
            )
            LiveSecondaryButton(
                text = "Test Scan",
                onClick = onScanTest,
                leadingIcon = Icons.Rounded.QrCodeScanner
            )
        }
    }
}

@Composable
private fun XosChecklistItem(
    title: String,
    subtitle: String,
    granted: Boolean?,
    actionLabel: String,
    onClick: () -> Unit
) {
    val colors = LiveThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                imageVector = when (granted) {
                    true -> Icons.Rounded.CheckCircle
                    false -> Icons.Rounded.WarningAmber
                    null -> Icons.Rounded.PhoneAndroid
                },
                contentDescription = null,
                tint = when (granted) {
                    true -> colors.sage
                    false -> colors.ochre
                    null -> colors.mutedInk
                },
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk
                )
            }
        }
        LiveSecondaryButton(
            text = if (granted == true) "Done" else actionLabel,
            onClick = onClick,
            tone = if (granted == true) LiveTone.SAGE else LiveTone.NEUTRAL
        )
    }
}

@Composable
private fun ThemeOptionTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LiveThemeTokens.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(LiveRadii.chip))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            ),
        shape = RoundedCornerShape(LiveRadii.chip),
        color = if (selected) colors.card else colors.well,
        border = if (selected) BorderStroke(1.dp, colors.border) else null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.ink else colors.mutedInk,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun vaultSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = LiveThemeTokens.colors.onSage,
    checkedTrackColor = LiveThemeTokens.colors.sage,
    uncheckedThumbColor = LiveThemeTokens.colors.mutedInk,
    uncheckedTrackColor = LiveThemeTokens.colors.well,
    uncheckedBorderColor = LiveThemeTokens.colors.border
)

private fun formatUnlockMoment(unlocksAtMs: Long, nowMs: Long): String {
    val zone = ZoneId.systemDefault()
    val unlockZoned = Instant.ofEpochMilli(unlocksAtMs).atZone(zone)
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val unlockDate = unlockZoned.toLocalDate()
    val timeText = unlockZoned.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
    return when (unlockDate) {
        today -> "Unlocks at $timeText"
        today.plusDays(1) -> "Unlocks tomorrow at $timeText"
        else -> "Unlocks ${unlockDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))} at $timeText"
    }
}

@Preview(name = "Vault Screen Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun VaultScreenLightPreview() {
    LiveTheme(themePreference = ThemePreference.LIGHT) {
        VaultScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}

@Preview(name = "Vault Screen Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun VaultScreenDarkPreview() {
    LiveTheme(themePreference = ThemePreference.DARK) {
        VaultScreen(
            uiState = PreviewFixtures.sampleUiState,
            actions = NoOpLiveUiActions
        )
    }
}
