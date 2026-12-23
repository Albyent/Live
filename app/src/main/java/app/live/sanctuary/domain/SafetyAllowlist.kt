package app.live.sanctuary.domain

/**
 * Immutable safety allowlist.
 *
 * Core emergency, telephony, messaging, navigation, alarm, launcher, system UI,
 * Live itself, and the user's chosen Bible app can NEVER be blocked or added
 * to guarded/budgeted apps.
 */
object SafetyAllowlist {

    val SELF_PACKAGES: Set<String> = setOf(
        "app.live.sanctuary",
        "app.live.sanctuary.debug"
    )

    val SYSTEM_AND_EMERGENCY_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.cellbroadcastreceiver",
        "com.google.android.cellbroadcastreceiver"
    )

    val DIALER_AND_CONTACTS_PACKAGES: Set<String> = setOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.transsion.dialer",
        "com.sh.smart.caller",
        "com.miui.dialer",
        "com.oneplus.dialer",
        "com.oplus.dialer",
        "com.google.android.contacts",
        "com.android.contacts",
        "com.samsung.android.app.contacts",
        "com.transsion.contacts",
        "com.asus.contacts"
    )

    val MESSAGING_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.android.messaging",
        "com.samsung.android.messaging",
        "com.transsion.messaging"
    )

    val CLOCK_AND_ALARM_PACKAGES: Set<String> = setOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.transsion.deskclock",
        "com.oneplus.deskclock",
        "com.coloros.alarmclock",
        "com.miui.clock"
    )

    val NAVIGATION_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.maps",
        "com.waze",
        "net.osmand",
        "net.osmand.plus",
        "app.organicmaps"
    )

    val KNOWN_LAUNCHER_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher",
        "com.android.launcher3",
        "com.sec.android.app.launcher",
        "com.transsion.XOSLauncher",
        "com.transsion.hilauncher",
        "com.miui.home",
        "com.oppo.launcher",
        "com.oneplus.launcher",
        "com.huawei.android.launcher",
        "com.teslacoilsw.launcher",
        "bitpit.launcher",
        "ch.deletescape.lawnchair.plah",
        "app.lawnchair"
    )

    val KNOWN_BIBLE_PACKAGES: Map<String, String> = mapOf(
        "com.sirma.mobile.bible.android" to "Bible (YouVersion)",
        "org.jw.jwlibrary.mobile" to "JW Library",
        "com.faithlife.android.bible" to "Logos Bible",
        "com.oliveTree.bible" to "Olive Tree Bible",
        "com.olivetree.bible" to "Olive Tree Bible",
        "net.bible.android.activity" to "AndBible",
        "com.blueletterbible.android" to "Blue Letter Bible",
        "com.crossway.esv" to "ESV Bible",
        "com.dwellapp.dwell" to "Dwell Audio Bible",
        "com.tecarta.bible" to "Tecarta Bible",
        "com.biblegateway.app" to "Bible Gateway"
    )

    val IMMUTABLE_CORE_PACKAGES: Set<String> =
        SELF_PACKAGES +
            SYSTEM_AND_EMERGENCY_PACKAGES +
            DIALER_AND_CONTACTS_PACKAGES +
            MESSAGING_PACKAGES +
            CLOCK_AND_ALARM_PACKAGES +
            NAVIGATION_PACKAGES +
            KNOWN_LAUNCHER_PACKAGES

    /**
     * Returns true if [packageName] is permanently protected from blocking or guarding.
     */
    fun isImmutableSafetyPackage(
        packageName: String,
        biblePackage: String,
        launcherPackage: String? = null,
        extraSafePackages: Set<String> = emptySet()
    ): Boolean {
        val normalized = packageName.trim()
        if (normalized.isEmpty()) return false

        if (normalized in IMMUTABLE_CORE_PACKAGES) return true
        if (biblePackage.isNotBlank() && normalized == biblePackage.trim()) return true
        if (!launcherPackage.isNullOrBlank() && normalized == launcherPackage.trim()) return true
        if (normalized in extraSafePackages) return true

        return false
    }
}
