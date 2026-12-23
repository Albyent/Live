package app.live.sanctuary.domain

/**
 * Pure, deterministic interception policy evaluator.
 */
object InterceptionDecisionEngine {

    const val TAMPER_REASON_TEXT: String =
        "Solo Vault is armed — finish a 24h cooldown or scan your Room Anchor to change protection."

    private val ROOT_FEED_KINDS: Set<SurgicalFeedKind> = setOf(
        SurgicalFeedKind.TIKTOK_FEED,
        SurgicalFeedKind.REDDIT_FEED,
        SurgicalFeedKind.X_FEED
    )

    data class EvaluationInput(
        val packageName: String,
        val appDisplayName: String = packageName,
        val prefs: LivePreferences,
        val guardedApp: GuardedAppModel? = null,
        val blackoutSchedules: List<BlackoutScheduleModel> = emptyList(),
        val activeMicroSession: ActiveMicroSession? = null,
        val usedMinutesToday: Int = 0,
        val opensInLastHour: Int = 1,
        val morningWordCompletedToday: Boolean = false,
        val bibleMinutesToday: Int = 0,
        val detectedSurgicalFeed: SurgicalFeedKind? = null,
        val detectedBlockedDomain: String? = null,
        val isLiveTamperScreen: Boolean = false,
        val isEmergencyRoomUnlockActive: Boolean = false,
        val launcherPackage: String? = null,
        val extraSafePackages: Set<String> = emptySet(),
        val timeProvider: TimeProvider = SystemTimeProvider
    )

    fun evaluate(input: EvaluationInput): InterceptionDecision {
        val prefs = input.prefs

        // 1. Settings tamper shield when Solo Vault is armed
        if (input.isLiveTamperScreen &&
            prefs.vaultArmed &&
            prefs.settingsShieldEnabled &&
            !input.isEmergencyRoomUnlockActive
        ) {
            return InterceptionDecision.BounceSettingsTamper(TAMPER_REASON_TEXT)
        }

        // 2. Immutable safety allowlist (emergency, phone, messages, maps, alarms, launcher, Live, Bible)
        if (SafetyAllowlist.isImmutableSafetyPackage(
                packageName = input.packageName,
                biblePackage = prefs.selectedBiblePackage,
                launcherPackage = input.launcherPackage,
                extraSafePackages = input.extraSafePackages
            )
        ) {
            return InterceptionDecision.Allow
        }

        // 3. Temporary emergency Room Anchor override
        if (input.isEmergencyRoomUnlockActive) {
            return InterceptionDecision.Allow
        }

        // 4. Browser loophole guard
        if (input.detectedBlockedDomain != null && prefs.browserGuardEnabled) {
            return InterceptionDecision.BlockBrowserLoophole(
                domain = input.detectedBlockedDomain,
                browserPackage = input.packageName
            )
        }

        val activeSession = input.activeMicroSession
        val hasActiveMicroSessionForApp = activeSession != null &&
            activeSession.packageName == input.packageName &&
            activeSession.isActive(input.timeProvider.nowEpochMs())

        // 5. Surgical short-form feed kill (works even when app is not budgeted).
        // Root-feed killers yield to an active intentional micro-session for the same package,
        // while sub-feature killers (Shorts, Reels, Explore, Spotlight) remain enforced.
        if (input.detectedSurgicalFeed != null &&
            input.detectedSurgicalFeed.name !in prefs.disabledSurgicalFeeds
        ) {
            val allowRootFeedDuringSession =
                input.detectedSurgicalFeed in ROOT_FEED_KINDS && hasActiveMicroSessionForApp
            if (!allowRootFeedDuringSession) {
                return InterceptionDecision.KillSurgicalFeed(
                    appName = input.appDisplayName,
                    feedKind = input.detectedSurgicalFeed
                )
            }
        }

        // 6. Guarded & budgeted app gate
        val guarded = input.guardedApp
        if (guarded == null || !guarded.isBudgeted) {
            return InterceptionDecision.Allow
        }

        val displayName = guarded.displayName.ifBlank { input.appDisplayName }
        val nowMinute = input.timeProvider.currentMinuteOfDay()

        // 7. Morning Bible Gate
        if (prefs.morningBibleGateEnabled &&
            !input.morningWordCompletedToday &&
            isMinuteInWindow(
                minuteOfDay = nowMinute,
                startMinute = prefs.morningGateStartMinute,
                endMinute = prefs.morningGateEndMinute
            )
        ) {
            return InterceptionDecision.BlockMorningBibleGate(
                appName = displayName,
                targetMinutes = prefs.morningBibleTargetMinutes,
                completedMinutes = input.bibleMinutesToday.coerceAtLeast(0),
                biblePackage = prefs.selectedBiblePackage,
                bibleAppName = prefs.selectedBibleAppName
            )
        }

        // 8. Hard Blackout Schedule check (handles overnight wrap-around accurately)
        val activeBlackout = input.blackoutSchedules.firstOrNull { schedule ->
            isScheduleActive(schedule, input.timeProvider)
        }
        if (activeBlackout != null) {
            return InterceptionDecision.BlockHardBlackout(
                appName = displayName,
                scheduleLabel = activeBlackout.label,
                kind = activeBlackout.kind,
                endsAtMinuteOfDay = activeBlackout.endMinuteOfDay,
                allowRoomAnchorOverride = prefs.roomAnchorEnabled
            )
        }

        // 9. Active intentional micro-session check
        if (hasActiveMicroSessionForApp) {
            return InterceptionDecision.Allow
        }

        // 10. Shared daily detox budget check
        val rampStatus = DetoxRampCalculator.computeStatus(prefs, input.timeProvider)
        if (input.usedMinutesToday >= rampStatus.dailyBudgetMinutes) {
            return InterceptionDecision.ShowBudgetExhausted(
                appName = displayName,
                usedMinutes = input.usedMinutesToday,
                budgetMinutes = rampStatus.dailyBudgetMinutes
            )
        }

        // 11. Mindful Pause with escalating friction
        val pauseSeconds = DetoxRampCalculator.computeEscalatingPauseSeconds(
            basePauseSeconds = prefs.basePauseSeconds,
            opensInLastHour = input.opensInLastHour
        )
        val remainingBudget = (rampStatus.dailyBudgetMinutes - input.usedMinutesToday).coerceAtLeast(0)
        return InterceptionDecision.ShowMindfulPause(
            packageName = input.packageName,
            appName = displayName,
            pauseSeconds = pauseSeconds,
            opensThisHour = input.opensInLastHour.coerceAtLeast(1),
            remainingBudgetMinutes = remainingBudget
        )
    }

    /**
     * Checks whether [minuteOfDay] (0..1439) lies within [startMinute, endMinute),
     * safely supporting overnight wrap-around windows where startMinute > endMinute.
     */
    fun isMinuteInWindow(
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int
    ): Boolean {
        val now = minuteOfDay.coerceIn(0, 1439)
        val start = startMinute.coerceIn(0, 1439)
        val end = endMinute.coerceIn(0, 1439)
        if (start == end) return false
        return if (start < end) {
            now in start until end
        } else {
            now >= start || now < end
        }
    }

    /**
     * Evaluates whether a [BlackoutScheduleModel] is currently active at [timeProvider].
     * For overnight schedules (startMinuteOfDay > endMinuteOfDay), the early-morning tail
     * (now < endMinuteOfDay) checks yesterday's day-of-week bit.
     */
    fun isScheduleActive(
        schedule: BlackoutScheduleModel,
        timeProvider: TimeProvider = SystemTimeProvider
    ): Boolean {
        if (!schedule.isEnabled) return false
        val start = schedule.startMinuteOfDay.coerceIn(0, 1439)
        val end = schedule.endMinuteOfDay.coerceIn(0, 1439)
        if (start == end) return false

        val now = timeProvider.currentMinuteOfDay()
        val today = timeProvider.todayDate()
        val todayBit = TimeProvider.dayOfWeekBit(today.dayOfWeek)

        return if (start < end) {
            (schedule.daysMask and todayBit) != 0 && now in start until end
        } else {
            if (now >= start) {
                (schedule.daysMask and todayBit) != 0
            } else if (now < end) {
                val yesterdayBit = TimeProvider.dayOfWeekBit(today.minusDays(1).dayOfWeek)
                (schedule.daysMask and yesterdayBit) != 0
            } else {
                false
            }
        }
    }
}
