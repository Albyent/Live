package app.live.sanctuary.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class InterceptionDecisionEngineTest {

    private val utc = ZoneId.of("UTC")

    private fun clockAt(dateTime: LocalDateTime): TimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long = dateTime.atZone(utc).toInstant().toEpochMilli()
        override fun zoneId(): ZoneId = utc
    }

    private val instagram = GuardedAppModel(
        packageName = "com.instagram.android",
        displayName = "Instagram",
        category = AppCategory.SHORT_FORM,
        isBudgeted = true,
        surgicalFeedEnabled = true
    )

    private val basePrefs = LivePreferences(
        detoxRampEnabled = false,
        manualDailyBudgetMinutes = 60,
        basePauseSeconds = 5,
        browserGuardEnabled = true,
        morningBibleGateEnabled = true,
        morningBibleTargetMinutes = 5,
        morningGateStartMinute = 5 * 60,
        morningGateEndMinute = 12 * 60,
        selectedBiblePackage = "com.sirma.mobile.bible.android",
        selectedBibleAppName = "Bible (YouVersion)",
        vaultArmed = true,
        settingsShieldEnabled = true,
        roomAnchorEnabled = true
    )

    @Test
    fun `priority 1 bounces settings tamper when solo vault armed and shield enabled`() {
        val decision = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.android.settings",
                prefs = basePrefs,
                isLiveTamperScreen = true,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 14, 0))
            )
        )
        assertTrue(decision is InterceptionDecision.BounceSettingsTamper)
        assertEquals(
            InterceptionDecisionEngine.TAMPER_REASON_TEXT,
            (decision as InterceptionDecision.BounceSettingsTamper).reason
        )
    }

    @Test
    fun `settings tamper is allowed during emergency room unlock or when vault disarmed`() {
        val unlocked = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.android.settings",
                prefs = basePrefs,
                isLiveTamperScreen = true,
                isEmergencyRoomUnlockActive = true,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 14, 0))
            )
        )
        assertEquals(InterceptionDecision.Allow, unlocked)

        val disarmed = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.android.settings",
                prefs = basePrefs.copy(vaultArmed = false),
                isLiveTamperScreen = true,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 14, 0))
            )
        )
        assertEquals(InterceptionDecision.Allow, disarmed)
    }

    @Test
    fun `priority 2 immutable safety allowlist always allows core and bible apps`() {
        val safePackages = listOf(
            "app.live.sanctuary",
            "app.live.sanctuary.debug",
            "com.google.android.dialer",
            "com.google.android.apps.maps",
            "com.android.systemui",
            "com.sirma.mobile.bible.android",
            "com.custom.launcher"
        )
        for (pkg in safePackages) {
            val decision = InterceptionDecisionEngine.evaluate(
                InterceptionDecisionEngine.EvaluationInput(
                    packageName = pkg,
                    prefs = basePrefs,
                    guardedApp = GuardedAppModel(pkg, "Test", AppCategory.OTHER, isBudgeted = true, surgicalFeedEnabled = true),
                    usedMinutesToday = 999,
                    launcherPackage = "com.custom.launcher",
                    timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 8, 0))
                )
            )
            assertEquals("Expected Allow for safe package $pkg", InterceptionDecision.Allow, decision)
        }
    }

    @Test
    fun `priority 3 emergency room unlock overrides blackout browser and budget blocks`() {
        val schedule = BlackoutScheduleModel(
            id = 1,
            label = "Bedtime",
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60,
            daysMask = TimeProvider.ALL_DAYS_MASK,
            isEnabled = true,
            kind = BlackoutKind.BEDTIME
        )
        val decision = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                appDisplayName = instagram.displayName,
                prefs = basePrefs,
                guardedApp = instagram,
                blackoutSchedules = listOf(schedule),
                usedMinutesToday = 120,
                detectedBlockedDomain = "instagram.com",
                detectedSurgicalFeed = SurgicalFeedKind.INSTAGRAM_REELS,
                isEmergencyRoomUnlockActive = true,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 23, 0))
            )
        )
        assertEquals(InterceptionDecision.Allow, decision)
    }

    @Test
    fun `priority 4 blocks browser loophole when browser guard enabled`() {
        val blocked = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.android.chrome",
                prefs = basePrefs.copy(browserGuardEnabled = true),
                detectedBlockedDomain = "tiktok.com",
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))
            )
        )
        assertEquals(
            InterceptionDecision.BlockBrowserLoophole("tiktok.com", "com.android.chrome"),
            blocked
        )

        val allowed = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.android.chrome",
                prefs = basePrefs.copy(browserGuardEnabled = false),
                detectedBlockedDomain = "tiktok.com",
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))
            )
        )
        assertEquals(InterceptionDecision.Allow, allowed)
    }

    @Test
    fun `priority 5 kills surgical feed unless disabled in preferences`() {
        val killed = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.google.android.youtube",
                appDisplayName = "YouTube",
                prefs = basePrefs,
                guardedApp = null, // Works even if YouTube is not budgeted
                detectedSurgicalFeed = SurgicalFeedKind.YOUTUBE_SHORTS,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))
            )
        )
        assertEquals(
            InterceptionDecision.KillSurgicalFeed("YouTube", SurgicalFeedKind.YOUTUBE_SHORTS),
            killed
        )

        val disabled = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = "com.google.android.youtube",
                appDisplayName = "YouTube",
                prefs = basePrefs.copy(disabledSurgicalFeeds = setOf(SurgicalFeedKind.YOUTUBE_SHORTS.name)),
                guardedApp = null,
                detectedSurgicalFeed = SurgicalFeedKind.YOUTUBE_SHORTS,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))
            )
        )
        assertEquals(InterceptionDecision.Allow, disabled)
    }

    @Test
    fun `priority 7 enforces morning bible gate inside window until completed`() {
        val morningClock = clockAt(LocalDateTime.of(2026, 5, 4, 7, 30))

        val blocked = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                appDisplayName = instagram.displayName,
                prefs = basePrefs,
                guardedApp = instagram,
                morningWordCompletedToday = false,
                bibleMinutesToday = 2,
                timeProvider = morningClock
            )
        )
        assertEquals(
            InterceptionDecision.BlockMorningBibleGate(
                appName = "Instagram",
                targetMinutes = 5,
                completedMinutes = 2,
                biblePackage = "com.sirma.mobile.bible.android",
                bibleAppName = "Bible (YouVersion)"
            ),
            blocked
        )

        // Once completed, falls through to Mindful Pause
        val completed = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                appDisplayName = instagram.displayName,
                prefs = basePrefs,
                guardedApp = instagram,
                morningWordCompletedToday = true,
                timeProvider = morningClock
            )
        )
        assertTrue(completed is InterceptionDecision.ShowMindfulPause)

        // At 12:00 (end minute exclusive), morning gate lifts
        val noon = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                appDisplayName = instagram.displayName,
                prefs = basePrefs,
                guardedApp = instagram,
                morningWordCompletedToday = false,
                timeProvider = clockAt(LocalDateTime.of(2026, 5, 4, 12, 0))
            )
        )
        assertTrue(noon is InterceptionDecision.ShowMindfulPause)
    }

    @Test
    fun `priority 8 handles overnight blackout wrap-around checking yesterday bit after midnight`() {
        // Friday-only overnight schedule: Fri 22:30 -> Sat 07:00
        val fridayMask = TimeProvider.dayOfWeekBit(DayOfWeek.FRIDAY)
        val fridayNightBlackout = BlackoutScheduleModel(
            id = 2,
            label = "Friday Sabbath Wind-Down",
            startMinuteOfDay = 22 * 60 + 30,
            endMinuteOfDay = 7 * 60,
            daysMask = fridayMask,
            isEnabled = true,
            kind = BlackoutKind.BEDTIME
        )

        // 2026-05-08 is a Friday
        val fridayEvening = clockAt(LocalDateTime.of(2026, 5, 8, 23, 15))
        val saturdayEarlyMorning = clockAt(LocalDateTime.of(2026, 5, 9, 2, 30))
        val saturdayAfterEnd = clockAt(LocalDateTime.of(2026, 5, 9, 7, 0))
        val fridayEarlyMorning = clockAt(LocalDateTime.of(2026, 5, 8, 2, 30)) // Thursday night tail -> NOT in mask

        val prefsNoMorningGate = basePrefs.copy(morningBibleGateEnabled = false)

        val dFriNight = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = prefsNoMorningGate,
                guardedApp = instagram,
                blackoutSchedules = listOf(fridayNightBlackout),
                timeProvider = fridayEvening
            )
        )
        assertTrue(dFriNight is InterceptionDecision.BlockHardBlackout)

        val dSatEarly = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = prefsNoMorningGate,
                guardedApp = instagram,
                blackoutSchedules = listOf(fridayNightBlackout),
                timeProvider = saturdayEarlyMorning
            )
        )
        assertEquals(
            InterceptionDecision.BlockHardBlackout(
                appName = "Instagram",
                scheduleLabel = "Friday Sabbath Wind-Down",
                kind = BlackoutKind.BEDTIME,
                endsAtMinuteOfDay = 7 * 60,
                allowRoomAnchorOverride = true
            ),
            dSatEarly
        )

        val dSatAfterEnd = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = prefsNoMorningGate,
                guardedApp = instagram,
                blackoutSchedules = listOf(fridayNightBlackout),
                timeProvider = saturdayAfterEnd
            )
        )
        assertTrue(dSatAfterEnd is InterceptionDecision.ShowMindfulPause)

        val dFriEarly = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = prefsNoMorningGate,
                guardedApp = instagram,
                blackoutSchedules = listOf(fridayNightBlackout),
                timeProvider = fridayEarlyMorning
            )
        )
        assertTrue(dFriEarly is InterceptionDecision.ShowMindfulPause)
    }

    @Test
    fun `priority 9 active micro-session allows matching app until expiry`() {
        val afternoon = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))
        val nowMs = afternoon.nowEpochMs()
        val active = ActiveMicroSession(
            packageName = instagram.packageName,
            appName = instagram.displayName,
            startedAtMs = nowMs - 60_000L,
            expiresAtMs = nowMs + 240_000L,
            durationMinutes = 5
        )
        val expired = active.copy(expiresAtMs = nowMs)

        val allowed = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = basePrefs,
                guardedApp = instagram,
                activeMicroSession = active,
                timeProvider = afternoon
            )
        )
        assertEquals(InterceptionDecision.Allow, allowed)

        val afterExpiry = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = basePrefs,
                guardedApp = instagram,
                activeMicroSession = expired,
                timeProvider = afternoon
            )
        )
        assertTrue(afterExpiry is InterceptionDecision.ShowMindfulPause)
    }

    @Test
    fun `priority 10 and 11 enforce shared budget exhaustion and escalating mindful pause`() {
        val afternoon = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))

        val exhausted = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = basePrefs,
                guardedApp = instagram,
                usedMinutesToday = 60,
                timeProvider = afternoon
            )
        )
        assertEquals(
            InterceptionDecision.ShowBudgetExhausted(
                appName = "Instagram",
                usedMinutes = 60,
                budgetMinutes = 60
            ),
            exhausted
        )

        val pause = InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = instagram.packageName,
                prefs = basePrefs,
                guardedApp = instagram,
                usedMinutesToday = 20,
                opensInLastHour = 4, // 5x multiplier * 5s = 25s
                timeProvider = afternoon
            )
        )
        assertEquals(
            InterceptionDecision.ShowMindfulPause(
                packageName = instagram.packageName,
                appName = "Instagram",
                pauseSeconds = 25,
                opensThisHour = 4,
                remainingBudgetMinutes = 40
            ),
            pause
        )
    }

    @Test
    fun `root feed killers allow active micro-session while sub-feature killers stay enforced`() {
        val afternoon = clockAt(LocalDateTime.of(2026, 5, 4, 15, 0))
        val nowMs = afternoon.nowEpochMs()

        val rootFeeds = listOf(
            Triple("com.zhiliaoapp.musically", "TikTok", SurgicalFeedKind.TIKTOK_FEED),
            Triple("com.reddit.frontpage", "Reddit", SurgicalFeedKind.REDDIT_FEED),
            Triple("com.twitter.android", "X", SurgicalFeedKind.X_FEED)
        )
        for ((pkg, name, feedKind) in rootFeeds) {
            val guarded = GuardedAppModel(pkg, name, AppCategory.SOCIAL, isBudgeted = true, surgicalFeedEnabled = true)
            val activeSession = ActiveMicroSession(
                packageName = pkg,
                appName = name,
                startedAtMs = nowMs - 60_000L,
                expiresAtMs = nowMs + 240_000L,
                durationMinutes = 5
            )
            val duringSession = InterceptionDecisionEngine.evaluate(
                InterceptionDecisionEngine.EvaluationInput(
                    packageName = pkg,
                    appDisplayName = name,
                    prefs = basePrefs,
                    guardedApp = guarded,
                    activeMicroSession = activeSession,
                    detectedSurgicalFeed = feedKind,
                    timeProvider = afternoon
                )
            )
            assertEquals("Expected Allow for $feedKind during active micro-session", InterceptionDecision.Allow, duringSession)

            val withoutSession = InterceptionDecisionEngine.evaluate(
                InterceptionDecisionEngine.EvaluationInput(
                    packageName = pkg,
                    appDisplayName = name,
                    prefs = basePrefs,
                    guardedApp = guarded,
                    activeMicroSession = null,
                    detectedSurgicalFeed = feedKind,
                    timeProvider = afternoon
                )
            )
            assertEquals(
                InterceptionDecision.KillSurgicalFeed(name, feedKind),
                withoutSession
            )
        }

        val subFeatures = listOf(
            Triple("com.google.android.youtube", "YouTube", SurgicalFeedKind.YOUTUBE_SHORTS),
            Triple("com.instagram.android", "Instagram", SurgicalFeedKind.INSTAGRAM_REELS)
        )
        for ((pkg, name, feedKind) in subFeatures) {
            val guarded = GuardedAppModel(pkg, name, AppCategory.SHORT_FORM, isBudgeted = true, surgicalFeedEnabled = true)
            val activeSession = ActiveMicroSession(
                packageName = pkg,
                appName = name,
                startedAtMs = nowMs - 60_000L,
                expiresAtMs = nowMs + 240_000L,
                durationMinutes = 5
            )
            val duringSession = InterceptionDecisionEngine.evaluate(
                InterceptionDecisionEngine.EvaluationInput(
                    packageName = pkg,
                    appDisplayName = name,
                    prefs = basePrefs,
                    guardedApp = guarded,
                    activeMicroSession = activeSession,
                    detectedSurgicalFeed = feedKind,
                    timeProvider = afternoon
                )
            )
            assertEquals(
                "Expected KillSurgicalFeed for $feedKind even during active micro-session",
                InterceptionDecision.KillSurgicalFeed(name, feedKind),
                duringSession
            )
        }
    }
}
