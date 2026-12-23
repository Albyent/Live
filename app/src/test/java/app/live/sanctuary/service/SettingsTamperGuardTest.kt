package app.live.sanctuary.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTamperGuardTest {

    @Test
    fun blocksLiveAppInfoWithForceStopOrUninstall() {
        val texts = listOf("App info", "Live", "Open", "Uninstall", "Force stop", "Notifications")
        assertTrue(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun blocksPackageInstallerUninstallDialogForLive() {
        val texts = listOf("Live", "Do you want to uninstall this app?", "Cancel", "Uninstall")
        assertTrue(
            SettingsTamperGuard.isLiveTamperScreen("com.google.android.packageinstaller", texts)
        )
        assertTrue(
            SettingsTamperGuard.isLiveTamperScreen("com.android.packageinstaller", texts)
        )
    }

    @Test
    fun blocksAccessibilityDisableScreenForLiveSanctuaryGuard() {
        val texts = listOf(
            "Accessibility",
            "Live Sanctuary Guard",
            "Use Live Sanctuary Guard",
            "Turn off"
        )
        assertTrue(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun blocksAccessibilityDetailToggleWithStopForLiveSanctuaryGuard() {
        val texts = listOf(
            "Live Sanctuary Guard",
            "Use Live Sanctuary Guard",
            "Stop"
        )
        assertTrue(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun blocksDeviceAdminDeactivationAndRemovalForLive() {
        val deactivateTexts = listOf(
            "Device admin app",
            "Live Solo Vault Protection",
            "Deactivate this device admin app",
            "Cancel"
        )
        assertTrue(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", deactivateTexts))

        val removeTexts = listOf(
            "Live Solo Vault Protection",
            "Remove active admin",
            "Cancel"
        )
        assertTrue(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", removeTexts))
    }

    @Test
    fun allowsTopLevelAccessibilityServiceListContainingLive() {
        val texts = listOf(
            "Accessibility",
            "Downloaded apps",
            "Live Sanctuary Guard",
            "TalkBack"
        )
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun allowsDeviceAdminActivationPromptForLive() {
        val texts = listOf(
            "Activate this device admin app?",
            "Live Solo Vault Protection",
            "Activate",
            "Cancel"
        )
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun blocksTranssionPhoneMasterForceStopForLive() {
        val texts = listOf("Phone Master", "app.live.sanctuary", "Force stop", "Deactivate")
        assertTrue(SettingsTamperGuard.isLiveTamperScreen("com.transsion.phonemaster", texts))
    }

    @Test
    fun allowsWifiSettingsScreen() {
        val texts = listOf("Network & internet", "Wi-Fi", "Use Wi-Fi", "Saved networks", "Turn off")
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun allowsBluetoothSettingsScreen() {
        val texts = listOf("Connected devices", "Bluetooth", "Pair new device", "Turn off")
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun allowsBatterySettingsScreen() {
        val texts = listOf("Battery", "Battery usage", "Battery saver", "Turn off", "Stop service")
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun allowsDisplayAndLiveWallpaperSettingsScreen() {
        val texts = listOf("Display", "Brightness level", "Dark theme", "Live Wallpaper", "Turn off")
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun allowsSoundAndLiveCaptionSettingsScreen() {
        val texts = listOf("Sound & vibration", "Live Caption", "Use Live Caption", "Turn off")
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", texts))
    }

    @Test
    fun allowsOtherAppsAppInfoScreen() {
        val instagramAppInfo = listOf(
            "App info",
            "Instagram",
            "Open",
            "Uninstall",
            "Force stop",
            "Storage & cache"
        )
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.android.settings", instagramAppInfo))
    }

    @Test
    fun ignoresNonSettingsPackagesEvenWhenMatchingTextsAppear() {
        val texts = listOf("Live", "Live Sanctuary Guard", "Uninstall", "Force stop", "Accessibility")
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("app.live.sanctuary", texts))
        assertFalse(SettingsTamperGuard.isLiveTamperScreen("com.whatsapp", texts))
    }
}
