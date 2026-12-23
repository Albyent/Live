package app.live.sanctuary.service

import app.live.sanctuary.domain.SurgicalFeedKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SurgicalFeedDetectorTest {

    @Test
    fun detectsYoutubeShortsByViewIdAndSelectedTab() {
        assertEquals(
            SurgicalFeedKind.YOUTUBE_SHORTS,
            SurgicalFeedDetector.detect(
                packageName = "com.google.android.youtube",
                viewIds = listOf("com.google.android.youtube:id/reel_watch_fragment_root", "com.google.android.youtube:id/reel_recycler")
            )
        )
        assertEquals(
            SurgicalFeedKind.YOUTUBE_SHORTS,
            SurgicalFeedDetector.detect(
                packageName = "com.google.android.youtube",
                viewIds = listOf("com.google.android.youtube:id/bottom_bar"),
                selectedLabels = listOf("Shorts")
            )
        )
    }

    @Test
    fun allowsNormalYoutubeLongFormVideo() {
        assertNull(
            SurgicalFeedDetector.detect(
                packageName = "com.google.android.youtube",
                viewIds = listOf(
                    "com.google.android.youtube:id/watch_player",
                    "com.google.android.youtube:id/player_view",
                    "com.google.android.youtube:id/video_title"
                ),
                contentDescriptions = listOf("Pause video", "Full screen"),
                selectedLabels = listOf("Home")
            )
        )
    }

    @Test
    fun detectsInstagramReels() {
        assertEquals(
            SurgicalFeedKind.INSTAGRAM_REELS,
            SurgicalFeedDetector.detect(
                packageName = "com.instagram.android",
                viewIds = listOf("com.instagram.android:id/clips_viewer", "com.instagram.android:id/clips_video_container")
            )
        )
        assertEquals(
            SurgicalFeedKind.INSTAGRAM_REELS,
            SurgicalFeedDetector.detect(
                packageName = "com.instagram.android",
                viewIds = listOf("com.instagram.android:id/tab_bar"),
                selectedLabels = listOf("Reels")
            )
        )
    }

    @Test
    fun detectsInstagramExploreWhenNotTypingSearch() {
        assertEquals(
            SurgicalFeedKind.INSTAGRAM_EXPLORE,
            SurgicalFeedDetector.detect(
                packageName = "com.instagram.android",
                viewIds = listOf("com.instagram.android:id/explore_grid", "com.instagram.android:id/search_tab")
            )
        )
        assertNull(
            SurgicalFeedDetector.detect(
                packageName = "com.instagram.android",
                viewIds = listOf(
                    "com.instagram.android:id/search_tab",
                    "com.instagram.android:id/action_bar_search_edit_text",
                    "com.instagram.android:id/typeahead_recycler_view"
                )
            )
        )
    }

    @Test
    fun neverFlagsInstagramDmsOrInboxEvenIfBackgroundTabsExist() {
        assertNull(
            SurgicalFeedDetector.detect(
                packageName = "com.instagram.android",
                viewIds = listOf(
                    "com.instagram.android:id/direct_inbox",
                    "com.instagram.android:id/clips_viewer"
                ),
                selectedLabels = listOf("Reels")
            )
        )
        assertNull(
            SurgicalFeedDetector.detect(
                packageName = "com.instagram.android",
                viewIds = listOf(
                    "com.instagram.android:id/thread_fragment",
                    "com.instagram.android:id/message_list",
                    "com.instagram.android:id/row_thread_composer_edittext"
                )
            )
        )
    }

    @Test
    fun detectsFacebookReelsAndSnapchatSpotlight() {
        assertEquals(
            SurgicalFeedKind.FACEBOOK_REELS,
            SurgicalFeedDetector.detect(
                packageName = "com.facebook.katana",
                viewIds = listOf("com.facebook.katana:id/reels_viewer")
            )
        )
        assertEquals(
            SurgicalFeedKind.FACEBOOK_REELS,
            SurgicalFeedDetector.detect(
                packageName = "com.facebook.katana",
                viewIds = emptyList(),
                selectedLabels = listOf("Reels")
            )
        )
        assertEquals(
            SurgicalFeedKind.SNAPCHAT_SPOTLIGHT,
            SurgicalFeedDetector.detect(
                packageName = "com.snapchat.android",
                viewIds = listOf("com.snapchat.android:id/spotlight_view")
            )
        )
        assertNull(
            SurgicalFeedDetector.detect(
                packageName = "com.snapchat.android",
                viewIds = listOf("com.snapchat.android:id/chat_message_list", "com.snapchat.android:id/chat_input_text_field")
            )
        )
    }

    @Test
    fun detectsTikTokRedditAndXFeedsWhileIgnoringUnrelatedApps() {
        assertEquals(
            SurgicalFeedKind.TIKTOK_FEED,
            SurgicalFeedDetector.detect(
                packageName = "com.zhiliaoapp.musically",
                viewIds = listOf("com.zhiliaoapp.musically:id/feed_view_pager")
            )
        )
        assertEquals(
            SurgicalFeedKind.REDDIT_FEED,
            SurgicalFeedDetector.detect(
                packageName = "com.reddit.frontpage",
                viewIds = listOf("com.reddit.frontpage:id/feed_recycler")
            )
        )
        assertEquals(
            SurgicalFeedKind.X_FEED,
            SurgicalFeedDetector.detect(
                packageName = "com.twitter.android",
                viewIds = listOf("com.twitter.android:id/timeline_recycler")
            )
        )
        assertNull(
            SurgicalFeedDetector.detect(
                packageName = "com.sirma.mobile.bible.android",
                viewIds = listOf("reel_recycler", "explore_grid"),
                selectedLabels = listOf("Shorts", "Reels")
            )
        )
    }
}
