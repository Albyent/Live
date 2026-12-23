package app.live.sanctuary.service

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import app.live.sanctuary.domain.SurgicalFeedKind
import java.util.ArrayDeque

/**
 * In-memory, ephemeral UI signals extracted from an AccessibilityNodeInfo tree.
 * Never logged, persisted, or transmitted off-device.
 */
data class ExtractedUiSignals(
    val viewIds: Set<String> = emptySet(),
    val contentDescriptions: Set<String> = emptySet(),
    val selectedLabels: Set<String> = emptySet()
)

/**
 * Surgical short-form and infinite-feed detector.
 *
 * Separates pure, deterministic heuristics ([detect]) from bounded Android
 * [AccessibilityNodeInfo] tree traversal ([extractSignals]) so every heuristic
 * can be unit-tested thoroughly on the JVM.
 */
object SurgicalFeedDetector {

    private const val PKG_YOUTUBE = "com.google.android.youtube"
    private const val PKG_INSTAGRAM = "com.instagram.android"
    private const val PKG_FACEBOOK = "com.facebook.katana"
    private const val PKG_SNAPCHAT = "com.snapchat.android"
    private const val PKG_TIKTOK_GLOBAL = "com.zhiliaoapp.musically"
    private const val PKG_TIKTOK_ALT = "com.ss.android.ugc.trill"
    private const val PKG_REDDIT = "com.reddit.frontpage"
    private const val PKG_X = "com.twitter.android"

    val SUPPORTED_PACKAGES: Set<String> = setOf(
        PKG_YOUTUBE,
        PKG_INSTAGRAM,
        PKG_FACEBOOK,
        PKG_SNAPCHAT,
        PKG_TIKTOK_GLOBAL,
        PKG_TIKTOK_ALT,
        PKG_REDDIT,
        PKG_X
    )

    private val YOUTUBE_SHORTS_VIEW_IDS = setOf(
        "reel_watch_fragment_root",
        "reel_recycler",
        "reel_player_page_container",
        "shorts_player",
        "reel_watch_player",
        "reel_dyn_like",
        "reel_dyn_comment",
        "reel_dyn_share",
        "reel_channel_bar",
        "reel_progress_bar"
    )

    private val YOUTUBE_SHORTS_DESC_MARKERS = setOf(
        "remix this short",
        "like this short",
        "dislike this short",
        "share this short",
        "subscribe to",
        "shorts player"
    )

    // Instagram Direct Messages / Inbox view IDs that must NEVER be blocked.
    private val INSTAGRAM_DM_SAFE_IDS = setOf(
        "direct_inbox",
        "thread_fragment",
        "message_list",
        "direct_thread",
        "direct_inbox_list",
        "direct_thread_content",
        "direct_visual_message",
        "row_thread_composer_edittext",
        "message_thread_recycler_view"
    )

    private val INSTAGRAM_REELS_VIEW_IDS = setOf(
        "clips_viewer",
        "clips_viewer_view_pager",
        "reel_recycler",
        "reel_viewer_container",
        "clips_video_container",
        "clips_media_component",
        "clips_ufi_container",
        "clips_author_username"
    )

    private val INSTAGRAM_EXPLORE_GRID_IDS = setOf(
        "explore_grid",
        "explore_recycler_view",
        "discovery_grid",
        "explore_feed_grid",
        "explore_view_pager"
    )

    private val INSTAGRAM_SEARCH_TYPING_IDS = setOf(
        "action_bar_search_edit_text",
        "search_edit_text",
        "typeahead_recycler_view",
        "search_typeahead_list",
        "search_results_list"
    )

    private val FACEBOOK_REELS_VIEW_IDS = setOf(
        "reels_viewer",
        "fb_shorts",
        "fb_shorts_viewer",
        "fb_shorts_video_player",
        "reels_feed_container",
        "reels_tab_container"
    )

    private val SNAPCHAT_CHAT_SAFE_IDS = setOf(
        "chat_input_text_field",
        "chat_message_list",
        "chat_feed_list"
    )

    private val SNAPCHAT_SPOTLIGHT_VIEW_IDS = setOf(
        "spotlight_view",
        "opera_view",
        "spotlight_feed",
        "spotlight_player",
        "discover_feed_view"
    )

    private val TIKTOK_DM_SAFE_IDS = setOf(
        "im_chat_input",
        "dm_message_list",
        "chat_message_list"
    )

    private val TIKTOK_FEED_VIEW_IDS = setOf(
        "feed_view_pager",
        "vertical_view_pager",
        "fyp_feed",
        "for_you_feed",
        "video_view_pager",
        "digg_icon",
        "feed_tab_viewpager",
        "tiktok_feed_pager"
    )

    private val REDDIT_SAFE_IDS = setOf(
        "chat_message_input",
        "inbox_list",
        "compose_post"
    )

    private val REDDIT_FEED_VIEW_IDS = setOf(
        "feed_recycler",
        "home_feed_recycler",
        "popular_feed",
        "post_list",
        "link_list",
        "feed_list"
    )

    private val X_SAFE_IDS = setOf(
        "dm_inbox",
        "dm_conversation",
        "dm_message_input",
        "tweet_composer"
    )

    private val X_FEED_VIEW_IDS = setOf(
        "timeline_recycler",
        "home_timeline",
        "for_you_timeline",
        "tweet_list",
        "home_timeline_recycler"
    )

    fun isSupportedPackage(packageName: String): Boolean = packageName in SUPPORTED_PACKAGES

    /**
     * Convenience wrapper that extracts bounded UI signals and evaluates feed heuristics
     * only if [packageName] is a supported app.
     */
    fun detect(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
        maxNodes: Int = 180
    ): SurgicalFeedKind? {
        if (!isSupportedPackage(packageName) || rootNode == null) return null
        val signals = extractSignals(rootNode, maxNodes)
        return detect(
            packageName = packageName,
            viewIds = signals.viewIds,
            contentDescriptions = signals.contentDescriptions,
            selectedLabels = signals.selectedLabels
        )
    }

    /**
     * Pure deterministic heuristic detector.
     *
     * @param packageName Active foreground Android package name.
     * @param viewIds Resource IDs visible on screen (with or without `pkg:id/` prefix).
     * @param contentDescriptions Content descriptions on screen.
     * @param selectedLabels Labels/descriptions of nodes currently marked selected (e.g. active tabs).
     */
    fun detect(
        packageName: String,
        viewIds: Collection<String>,
        contentDescriptions: Collection<String> = emptyList(),
        selectedLabels: Collection<String> = emptyList()
    ): SurgicalFeedKind? {
        if (!isSupportedPackage(packageName)) return null

        val normalizedIds = viewIds.mapTo(HashSet(viewIds.size)) { normalizeViewId(it) }
        val normalizedDescs = contentDescriptions.mapNotNull { it.trim().lowercase().takeIf(String::isNotEmpty) }
        val normalizedSelected = selectedLabels.mapNotNullTo(HashSet()) { it.trim().lowercase().takeIf(String::isNotEmpty) }

        return when (packageName) {
            PKG_YOUTUBE -> detectYouTubeShorts(normalizedIds, normalizedDescs, normalizedSelected)
            PKG_INSTAGRAM -> detectInstagramFeed(normalizedIds, normalizedDescs, normalizedSelected)
            PKG_FACEBOOK -> detectFacebookReels(normalizedIds, normalizedDescs, normalizedSelected)
            PKG_SNAPCHAT -> detectSnapchatSpotlight(normalizedIds, normalizedDescs, normalizedSelected)
            PKG_TIKTOK_GLOBAL, PKG_TIKTOK_ALT -> detectTikTokFeed(normalizedIds, normalizedSelected)
            PKG_REDDIT -> detectRedditFeed(normalizedIds, normalizedSelected)
            PKG_X -> detectXFeed(normalizedIds, normalizedSelected)
            else -> null
        }
    }

    private fun detectYouTubeShorts(
        viewIds: Set<String>,
        descs: List<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        if (matchesAnyId(viewIds, YOUTUBE_SHORTS_VIEW_IDS)) {
            return SurgicalFeedKind.YOUTUBE_SHORTS
        }
        if ("shorts" in selected) {
            return SurgicalFeedKind.YOUTUBE_SHORTS
        }
        val hasShortControlDesc = descs.any { desc ->
            YOUTUBE_SHORTS_DESC_MARKERS.any { marker ->
                marker != "subscribe to" && desc.contains(marker)
            }
        }
        if (hasShortControlDesc) {
            return SurgicalFeedKind.YOUTUBE_SHORTS
        }
        return null
    }

    private fun detectInstagramFeed(
        viewIds: Set<String>,
        descs: List<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        // SAFETY INVARIANT: Never block Instagram DMs or message threads.
        if (matchesAnyId(viewIds, INSTAGRAM_DM_SAFE_IDS)) {
            return null
        }
        if (selected.any { it == "messages" || it == "direct" || it == "inbox" }) {
            return null
        }

        // 1. Instagram Reels
        if (matchesAnyId(viewIds, INSTAGRAM_REELS_VIEW_IDS)) {
            return SurgicalFeedKind.INSTAGRAM_REELS
        }
        if ("reels" in selected) {
            return SurgicalFeedKind.INSTAGRAM_REELS
        }
        if (descs.any { it.startsWith("reel by ") || it == "reels video" }) {
            return SurgicalFeedKind.INSTAGRAM_REELS
        }

        // 2. Instagram Explore (only when not actively typing a search query)
        val isSearchTyping = matchesAnyId(viewIds, INSTAGRAM_SEARCH_TYPING_IDS)
        if (matchesAnyId(viewIds, INSTAGRAM_EXPLORE_GRID_IDS) && !isSearchTyping) {
            return SurgicalFeedKind.INSTAGRAM_EXPLORE
        }

        val hasSearchTabSignal = hasIdContaining(viewIds, "search_tab") ||
            selected.any { it == "search and explore" || it == "explore" }
        val hasGridSignal = viewIds.any { id ->
            id.contains("explore") || id.contains("discovery_grid") || id.contains("image_button") || id.contains("grid_card")
        }
        if (hasSearchTabSignal && hasGridSignal && !isSearchTyping) {
            return SurgicalFeedKind.INSTAGRAM_EXPLORE
        }

        return null
    }

    private fun detectFacebookReels(
        viewIds: Set<String>,
        descs: List<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        if (matchesAnyId(viewIds, FACEBOOK_REELS_VIEW_IDS)) {
            return SurgicalFeedKind.FACEBOOK_REELS
        }
        if ("reels" in selected) {
            return SurgicalFeedKind.FACEBOOK_REELS
        }
        if (descs.any { it.contains("facebook reels") || it.startsWith("reel by ") }) {
            return SurgicalFeedKind.FACEBOOK_REELS
        }
        return null
    }

    private fun detectSnapchatSpotlight(
        viewIds: Set<String>,
        descs: List<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        if (matchesAnyId(viewIds, SNAPCHAT_CHAT_SAFE_IDS)) {
            return null
        }
        if (matchesAnyId(viewIds, SNAPCHAT_SPOTLIGHT_VIEW_IDS)) {
            return SurgicalFeedKind.SNAPCHAT_SPOTLIGHT
        }
        if ("spotlight" in selected) {
            return SurgicalFeedKind.SNAPCHAT_SPOTLIGHT
        }
        if (descs.any { it == "spotlight" || it.contains("spotlight snap") }) {
            return SurgicalFeedKind.SNAPCHAT_SPOTLIGHT
        }
        return null
    }

    private fun detectTikTokFeed(
        viewIds: Set<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        if (matchesAnyId(viewIds, TIKTOK_DM_SAFE_IDS)) {
            return null
        }
        if (matchesAnyId(viewIds, TIKTOK_FEED_VIEW_IDS)) {
            return SurgicalFeedKind.TIKTOK_FEED
        }
        if (selected.any { it == "for you" || it == "following" || it == "home" }) {
            return SurgicalFeedKind.TIKTOK_FEED
        }
        return null
    }

    private fun detectRedditFeed(
        viewIds: Set<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        if (matchesAnyId(viewIds, REDDIT_SAFE_IDS)) {
            return null
        }
        if (matchesAnyId(viewIds, REDDIT_FEED_VIEW_IDS)) {
            return SurgicalFeedKind.REDDIT_FEED
        }
        if (selected.any { it == "home" || it == "popular" || it == "watch" }) {
            return SurgicalFeedKind.REDDIT_FEED
        }
        return null
    }

    private fun detectXFeed(
        viewIds: Set<String>,
        selected: Set<String>
    ): SurgicalFeedKind? {
        if (matchesAnyId(viewIds, X_SAFE_IDS)) {
            return null
        }
        if (matchesAnyId(viewIds, X_FEED_VIEW_IDS)) {
            return SurgicalFeedKind.X_FEED
        }
        if (selected.any { it == "for you" || it == "home" }) {
            return SurgicalFeedKind.X_FEED
        }
        return null
    }

    private fun normalizeViewId(rawId: String): String {
        val trimmed = rawId.trim().lowercase()
        val slashIndex = trimmed.lastIndexOf('/')
        return if (slashIndex >= 0 && slashIndex + 1 < trimmed.length) {
            trimmed.substring(slashIndex + 1)
        } else {
            trimmed
        }
    }

    private fun matchesAnyId(viewIds: Set<String>, markers: Set<String>): Boolean {
        if (viewIds.isEmpty()) return false
        return viewIds.any { id ->
            id in markers || markers.any { marker -> id.contains(marker) }
        }
    }

    private fun hasIdContaining(viewIds: Set<String>, fragment: String): Boolean {
        return viewIds.any { it.contains(fragment) }
    }

    /**
     * Bounded iterative BFS traversal over an [AccessibilityNodeInfo] tree.
     *
     * Guarantees:
     * - Visits at most [maxNodes] nodes to bound CPU/battery use.
     * - Safely ignores detached/stale nodes without crashing.
     * - Never recycles the caller-owned [rootNode]; cleans up child node instances on API < 33.
     * - Never logs or persists raw screen text.
     */
    fun extractSignals(
        rootNode: AccessibilityNodeInfo?,
        maxNodes: Int = 180
    ): ExtractedUiSignals {
        if (rootNode == null || maxNodes <= 0) return ExtractedUiSignals()

        val viewIds = HashSet<String>()
        val contentDescriptions = HashSet<String>()
        val selectedLabels = HashSet<String>()

        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Boolean>>()
        queue.addLast(rootNode to false)

        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val (node, shouldRecycle) = queue.removeFirst()
            visited++
            try {
                node.viewIdResourceName?.let { rawId ->
                    val normalized = normalizeViewId(rawId)
                    if (normalized.isNotEmpty()) {
                        viewIds.add(normalized)
                    }
                }

                val desc = node.contentDescription?.toString()?.trim()
                if (!desc.isNullOrEmpty() && desc.length <= 80) {
                    val lower = desc.lowercase()
                    contentDescriptions.add(lower)
                    if (node.isSelected) {
                        selectedLabels.add(lower)
                    }
                }

                if (node.isSelected) {
                    val labelText = node.text?.toString()?.trim()
                    if (!labelText.isNullOrEmpty() && labelText.length <= 40) {
                        selectedLabels.add(labelText.lowercase())
                    }
                }

                if (visited + queue.size < maxNodes) {
                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        if (visited + queue.size >= maxNodes) break
                        val child = try {
                            node.getChild(i)
                        } catch (_: Throwable) {
                            null
                        }
                        if (child != null) {
                            queue.addLast(child to true)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Detached or recycled system node; ignore safely.
            } finally {
                if (shouldRecycle) {
                    safeRecycle(node)
                }
            }
        }

        // Drain any remaining queued child nodes so no native instances leak on older APIs.
        while (queue.isNotEmpty()) {
            val (node, shouldRecycle) = queue.removeFirst()
            if (shouldRecycle) {
                safeRecycle(node)
            }
        }

        return ExtractedUiSignals(
            viewIds = viewIds,
            contentDescriptions = contentDescriptions,
            selectedLabels = selectedLabels
        )
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: Throwable) {
                // Already recycled or detached.
            }
        }
    }
}
