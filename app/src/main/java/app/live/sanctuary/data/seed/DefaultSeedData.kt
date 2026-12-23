package app.live.sanctuary.data.seed

import app.live.sanctuary.data.db.BlackoutScheduleEntity
import app.live.sanctuary.data.db.BlockedDomainEntity
import app.live.sanctuary.data.db.GuardedAppEntity
import app.live.sanctuary.data.db.LiveActionEntity
import app.live.sanctuary.data.db.ScriptureVerseEntity
import app.live.sanctuary.domain.AppCategory
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.TimeProvider
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VerseTheme

/**
 * Curated offline seed catalog for Scripture verses (World English Bible, Public Domain),
 * "Live Instead" micro-actions, browser loopholes, blackout schedules, and known distracting apps.
 */
object DefaultSeedData {

    private const val WEEKDAYS_MASK: Int = 0b0011111 // Mon..Fri

    val scriptureVerses: List<ScriptureVerseEntity> = listOf(
        ScriptureVerseEntity(
            reference = "Ephesians 5:15–16",
            text = "Therefore watch carefully how you walk, not as unwise, but as wise, redeeming the time, because the days are evil.",
            theme = VerseTheme.TIME,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseEntity(
            reference = "Psalm 46:10",
            text = "Be still, and know that I am God. I will be exalted among the nations. I will be exalted in the earth.",
            theme = VerseTheme.PRESENCE,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseEntity(
            reference = "Psalm 90:12",
            text = "So teach us to count our days, that we may gain a heart of wisdom.",
            theme = VerseTheme.TIME,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Proverbs 4:23",
            text = "Keep your heart with all diligence, for out of it is the wellspring of life.",
            theme = VerseTheme.SELF_CONTROL,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseEntity(
            reference = "1 Corinthians 6:12",
            text = "All things are lawful for me, but not all things are expedient. All things are lawful for me, but I will not be brought under the power of anything.",
            theme = VerseTheme.SELF_CONTROL,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Galatians 5:22–23",
            text = "But the fruit of the Spirit is love, joy, peace, patience, kindness, goodness, faith, gentleness, and self-control. Against such things there is no law.",
            theme = VerseTheme.SELF_CONTROL,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Philippians 4:6–8",
            text = "In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God. And the peace of God, which surpasses all understanding, will guard your hearts and your thoughts in Christ Jesus.",
            theme = VerseTheme.ANXIETY,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseEntity(
            reference = "Lamentations 3:22–23",
            text = "It is because of Yahweh's loving kindnesses that we are not consumed, because his mercies don't fail. They are new every morning. Great is your faithfulness.",
            theme = VerseTheme.MORNING,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseEntity(
            reference = "Psalm 143:8",
            text = "Cause me to hear your loving kindness in the morning, for I trust in you. Cause me to know the way in which I should walk, for I lift up my soul to you.",
            theme = VerseTheme.MORNING,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Psalm 4:8",
            text = "In peace I will both lay myself down and sleep, for you alone, Yahweh, make me live in safety.",
            theme = VerseTheme.EVENING,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseEntity(
            reference = "Matthew 11:28",
            text = "Come to me, all you who labor and are heavily burdened, and I will give you rest.",
            theme = VerseTheme.ANXIETY,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Isaiah 26:3",
            text = "You will keep whoever's mind is steadfast in perfect peace, because he trusts in you.",
            theme = VerseTheme.ANXIETY,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Romans 12:2",
            text = "Don't be conformed to this world, but be transformed by the renewing of your mind, so that you may prove what is the good, well-pleasing, and perfect will of God.",
            theme = VerseTheme.SELF_CONTROL,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "James 1:19",
            text = "So, then, my beloved brothers, let every man be swift to hear, slow to speak, and slow to anger.",
            theme = VerseTheme.PRESENCE,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Colossians 3:2",
            text = "Set your mind on the things that are above, not on the things that are on the earth.",
            theme = VerseTheme.PRESENCE,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Psalm 119:105",
            text = "Your word is a lamp to my feet, and a light for my path.",
            theme = VerseTheme.MORNING,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "2 Timothy 1:7",
            text = "For God didn't give us a spirit of fear, but of power, love, and self-control.",
            theme = VerseTheme.ANXIETY,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Psalm 19:14",
            text = "Let the words of my mouth and the meditation of my heart be acceptable in your sight, Yahweh, my rock, and my redeemer.",
            theme = VerseTheme.EVENING,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Psalm 63:1",
            text = "God, you are my God. I will earnestly seek you. My soul thirsts for you. My flesh longs for you, in a dry and weary land, where there is no water.",
            theme = VerseTheme.MORNING,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseEntity(
            reference = "Psalm 127:2",
            text = "It is vain for you to rise up early, to stay up late, eating the bread of toil, for he gives sleep to his loved ones.",
            theme = VerseTheme.EVENING,
            isCustom = false,
            isFavorite = false
        )
    )

    val liveActions: List<LiveActionEntity> = listOf(
        LiveActionEntity(
            title = "Read one Psalm aloud",
            subtitle = "Slow down with a real page or your Bible app before the noise starts.",
            timeSlot = TimeSlot.MORNING,
            durationMinutes = 5,
            iconKey = "book",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Step outside into morning light",
            subtitle = "Feel the air for 5 minutes and pray a sentence of gratitude.",
            timeSlot = TimeSlot.MORNING,
            durationMinutes = 5,
            iconKey = "sun",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Drink a full glass of water",
            subtitle = "Pause in the kitchen without your phone in hand.",
            timeSlot = TimeSlot.ANY,
            durationMinutes = 2,
            iconKey = "water",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Take a 10-minute walk",
            subtitle = "Leave the screen in your pocket and notice three things around you.",
            timeSlot = TimeSlot.DAYTIME,
            durationMinutes = 10,
            iconKey = "walk",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Pray for one person by name",
            subtitle = "Lift up a friend or family member, then send them an encouraging note.",
            timeSlot = TimeSlot.ANY,
            durationMinutes = 3,
            iconKey = "pray",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Do 20 push-ups or stretch",
            subtitle = "Channel restless energy back into your body instead of a feed.",
            timeSlot = TimeSlot.DAYTIME,
            durationMinutes = 4,
            iconKey = "stretch",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Write 3 lines on paper",
            subtitle = "Capture what is weighing on your mind so you stop numbing it.",
            timeSlot = TimeSlot.ANY,
            durationMinutes = 5,
            iconKey = "journal",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Call or visit someone you love",
            subtitle = "Trade passive scrolling for a real voice and real presence.",
            timeSlot = TimeSlot.DAYTIME,
            durationMinutes = 10,
            iconKey = "phone",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Read 5 pages of a physical book",
            subtitle = "Let your attention deepen on one thought at a time.",
            timeSlot = TimeSlot.ANY,
            durationMinutes = 10,
            iconKey = "book",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Tidy one small surface",
            subtitle = "Clear your desk or nightstand for instant calm.",
            timeSlot = TimeSlot.DAYTIME,
            durationMinutes = 5,
            iconKey = "heart",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Sketch, build, or practice a craft",
            subtitle = "Make something with your hands instead of consuming someone else's feed.",
            timeSlot = TimeSlot.DAYTIME,
            durationMinutes = 15,
            iconKey = "sketch",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Brew warm tea and unwind",
            subtitle = "Set the phone on its charger away from the bed.",
            timeSlot = TimeSlot.EVENING,
            durationMinutes = 10,
            iconKey = "tea",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Evening Examen: 3 gratitudes",
            subtitle = "Thank God for three quiet mercies from today before sleep.",
            timeSlot = TimeSlot.EVENING,
            durationMinutes = 5,
            iconKey = "moon",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionEntity(
            title = "Ten slow breaths in silence",
            subtitle = "Inhale for 4, hold for 4, exhale for 6 — let the urge pass.",
            timeSlot = TimeSlot.ANY,
            durationMinutes = 2,
            iconKey = "breath",
            isCustom = false,
            isEnabled = true
        )
    )

    val blockedDomains: List<BlockedDomainEntity> = listOf(
        BlockedDomainEntity(domain = "instagram.com", pathPrefix = "", isEnabled = true),
        BlockedDomainEntity(domain = "tiktok.com", pathPrefix = "", isEnabled = true),
        BlockedDomainEntity(domain = "youtube.com", pathPrefix = "/shorts", isEnabled = true),
        BlockedDomainEntity(domain = "m.youtube.com", pathPrefix = "/shorts", isEnabled = true),
        BlockedDomainEntity(domain = "facebook.com", pathPrefix = "/reel", isEnabled = true),
        BlockedDomainEntity(domain = "reddit.com", pathPrefix = "", isEnabled = true),
        BlockedDomainEntity(domain = "x.com", pathPrefix = "", isEnabled = true),
        BlockedDomainEntity(domain = "twitter.com", pathPrefix = "", isEnabled = true)
    )

    val blackoutSchedules: List<BlackoutScheduleEntity> = listOf(
        BlackoutScheduleEntity(
            label = "Bedtime Wind-Down",
            startMinuteOfDay = 22 * 60 + 30, // 22:30
            endMinuteOfDay = 7 * 60,         // 07:00
            daysMask = TimeProvider.ALL_DAYS_MASK,
            isEnabled = true,
            kind = BlackoutKind.BEDTIME
        ),
        BlackoutScheduleEntity(
            label = "Deep Focus",
            startMinuteOfDay = 9 * 60,       // 09:00
            endMinuteOfDay = 11 * 60 + 30,   // 11:30
            daysMask = WEEKDAYS_MASK,
            isEnabled = false,
            kind = BlackoutKind.FOCUS
        )
    )

    val knownDistractingApps: List<GuardedAppEntity> = listOf(
        GuardedAppEntity(
            packageName = "com.google.android.youtube",
            displayName = "YouTube",
            category = AppCategory.VIDEO,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.instagram.android",
            displayName = "Instagram",
            category = AppCategory.SHORT_FORM,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.zhiliaoapp.musically",
            displayName = "TikTok",
            category = AppCategory.SHORT_FORM,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.ss.android.ugc.trill",
            displayName = "TikTok",
            category = AppCategory.SHORT_FORM,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.facebook.katana",
            displayName = "Facebook",
            category = AppCategory.SOCIAL,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.twitter.android",
            displayName = "X",
            category = AppCategory.SOCIAL,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.reddit.frontpage",
            displayName = "Reddit",
            category = AppCategory.SOCIAL,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.snapchat.android",
            displayName = "Snapchat",
            category = AppCategory.SHORT_FORM,
            isBudgeted = true,
            surgicalFeedEnabled = true
        ),
        GuardedAppEntity(
            packageName = "com.instagram.barcelona",
            displayName = "Threads",
            category = AppCategory.SOCIAL,
            isBudgeted = true,
            surgicalFeedEnabled = false
        ),
        GuardedAppEntity(
            packageName = "tv.twitch.android.app",
            displayName = "Twitch",
            category = AppCategory.VIDEO,
            isBudgeted = true,
            surgicalFeedEnabled = false
        )
    )
}
