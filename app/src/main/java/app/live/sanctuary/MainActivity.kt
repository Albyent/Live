package app.live.sanctuary

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.live.sanctuary.anchor.NfcAnchorHandler
import app.live.sanctuary.anchor.QrCodeGenerator
import app.live.sanctuary.anchor.QrScannerSheet
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.service.XosHealthInspector
import app.live.sanctuary.service.XosWatchdogWorker
import app.live.sanctuary.ui.navigation.LiveNavHost
import app.live.sanctuary.ui.navigation.SanctuaryTab
import app.live.sanctuary.ui.state.XosPermissionTarget
import app.live.sanctuary.ui.theme.LiveTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LiveViewModel by viewModels()

    private var activeQrScanKind by mutableStateOf<AnchorKind?>(null)
    private var externalTabRequest by mutableStateOf<SanctuaryTab?>(null)
    private var openPhysicalBibleMode by mutableStateOf(false)

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshXosHealth()
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                val json = viewModel.exportBackupJsonNow()
                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: error("OutputStream unavailable")
            }.isSuccess
            viewModel.reportExportBackupResult(saved)
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            val content = runCatching {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                viewModel.handleImportedBackupJson(content)
            } else {
                viewModel.handleImportedBackupJson("")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                viewModel.sideEffects.collect { effect ->
                    handleSideEffect(effect)
                }
            }

            LiveTheme(themePreference = uiState.preferences.themePreference) {
                LiveNavHost(
                    uiState = uiState,
                    actions = viewModel,
                    externalTabRequest = externalTabRequest,
                    openPhysicalBibleMode = openPhysicalBibleMode,
                    onConsumeExternalNavigation = {
                        externalTabRequest = null
                        openPhysicalBibleMode = false
                    }
                )

                val scanKind = activeQrScanKind
                if (scanKind != null) {
                    QrScannerSheet(
                        expectedKind = scanKind,
                        title = when (scanKind) {
                            AnchorKind.ROOM -> "Scan Room Anchor QR"
                            AnchorKind.BIBLE_BOOKMARK -> "Scan Bible Bookmark QR"
                        },
                        subtitle = when (scanKind) {
                            AnchorKind.ROOM -> "Scan your printed Room Anchor in another room for a calm 15-minute override."
                            AnchorKind.BIBLE_BOOKMARK -> "Scan the bookmark tucked inside your physical Bible to complete your reading."
                        },
                        onQrScanned = { rawValue ->
                            activeQrScanKind = null
                            viewModel.handleQrOrNfcAnchorScanned(scanKind, rawValue)
                        },
                        onDismiss = { activeQrScanKind = null }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshXosHealth()
        NfcAnchorHandler.enableForegroundDispatch(this)
    }

    override fun onPause() {
        NfcAnchorHandler.disableForegroundDispatch(this)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.getBooleanExtra(XosWatchdogWorker.EXTRA_OPEN_XOS_SURVIVAL, false)) {
            externalTabRequest = SanctuaryTab.VAULT
            intent.removeExtra(XosWatchdogWorker.EXTRA_OPEN_XOS_SURVIVAL)
        }

        if (intent.getBooleanExtra(EXTRA_OPEN_PHYSICAL_BIBLE, false)) {
            externalTabRequest = SanctuaryTab.WORD_LIFE
            openPhysicalBibleMode = true
            intent.removeExtra(EXTRA_OPEN_PHYSICAL_BIBLE)
        }

        val parsed = NfcAnchorHandler.extractAnchorFromIntent(intent) ?: return
        val fullPayload = QrCodeGenerator.buildAnchorPayload(parsed.kind, parsed.token)
        viewModel.handleQrOrNfcAnchorScanned(parsed.kind, fullPayload)
    }

    private fun handleSideEffect(effect: LiveSideEffect) {
        when (effect) {
            is LiveSideEffect.OpenQrScanner -> {
                activeQrScanKind = effect.anchorKind
            }

            is LiveSideEffect.ShareQrCard -> {
                val shareIntent = QrCodeGenerator.buildShareCardIntent(
                    context = this,
                    cardUri = effect.uri,
                    chooserTitle = effect.title
                )
                runCatching { startActivity(shareIntent) }
            }

            is LiveSideEffect.OpenPermissionTarget -> {
                openPermissionTarget(effect.target)
            }

            is LiveSideEffect.LaunchPackage -> {
                val launchIntent = packageManager.getLaunchIntentForPackage(effect.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { startActivity(launchIntent) }
                } else {
                    viewModel.reportMissingApp(effect.displayName)
                }
            }

            is LiveSideEffect.RequestExportBackup -> {
                exportBackupLauncher.launch(effect.suggestedFileName)
            }

            LiveSideEffect.RequestImportBackup -> {
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }
    }

    private fun openPermissionTarget(target: XosPermissionTarget) {
        when (target) {
            XosPermissionTarget.RESTRICTED_SETTINGS ->
                XosHealthInspector.openAppInfoForRestrictedSettingsSafely(this)

            XosPermissionTarget.ACCESSIBILITY ->
                XosHealthInspector.openSafely(this, XosHealthInspector.buildAccessibilitySettingsIntent())

            XosPermissionTarget.USAGE_ACCESS ->
                XosHealthInspector.openUsageAccessSafely(this)

            XosPermissionTarget.OVERLAY ->
                XosHealthInspector.openSafely(this, XosHealthInspector.buildOverlayPermissionIntent(this))

            XosPermissionTarget.BATTERY_UNRESTRICTED ->
                XosHealthInspector.openBatterySettingsSafely(this)

            XosPermissionTarget.AUTO_START,
            XosPermissionTarget.BATTERY_LAB ->
                XosHealthInspector.openInfinixPhoneMasterSafely(this)

            XosPermissionTarget.NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    XosHealthInspector.openSafely(
                        this,
                        XosHealthInspector.buildNotificationSettingsIntent(this)
                    )
                }
            }

            XosPermissionTarget.DEVICE_ADMIN -> {
                val intent = XosHealthInspector.buildDeviceAdminEnableIntent(this)
                XosHealthInspector.openSafely(this, intent)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_PHYSICAL_BIBLE: String = "extra_open_physical_bible"
    }
}
