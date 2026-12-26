package com.greenaltambe.vela.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.nav.Navigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What "previous" and "next" are for the playing video. The video page says so, also while it is minimised; see [PlayerSheetState.skips]. */
@Stable
class PlayerSkips {
    var previous: () -> Unit = {}
        private set
    var next: () -> Unit = {}
        private set
    var hasNext by mutableStateOf(false)
        private set

    fun set(previous: () -> Unit, next: (() -> Unit)?) { this.previous = previous; this.next = next ?: {}; hasNext = next != null }
}

/**
 * Single source of truth for the persistent video player sheet.
 * [progress]: 0f = fully collapsed (miniplayer), 1f = fully expanded (video page).
 */
@Stable
class PlayerSheetState(
    private val scope: CoroutineScope,
    private val services: AppServices,
    private val navigator: Navigator,
    /** The desktop tab's own player (created on first use); null where the app has one player, `services.player`. */
    private val tabPlayer: com.greenaltambe.vela.ui.nav.TabPlayer? = null,
) {
    val animatable = Animatable(0f)

    /** Where the minimised video floats, when the viewer chose the floating window over the bar. */
    val pip = FloatingPip(scope, services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.floatingVideoPlace)) { services.settings.set(com.greenaltambe.vela.core.settings.Settings.floatingVideoPlace, it) }

    /** Previous and next, for the minimised player's own buttons. They change the video where it is instead of opening its page. */
    val skips = PlayerSkips()
    private var staysMinimised = false

    fun skipPrevious() = minimised { skips.previous() }
    fun skipNext() = minimised { skips.next() }
    private fun minimised(change: () -> Unit) { staysMinimised = isCollapsed; try { change() } finally { staysMinimised = false } }

    val slideAnimatable = Animatable(0f)

    var windowHeightPx: Float = 2000f
    var windowWidthPx: Float = 1000f

    /** Where the picture is on the open page, in the sheet's pixels: the page is pulled down there. The video page says so. */
    var openPicture: androidx.compose.ui.unit.IntRect = androidx.compose.ui.unit.IntRect.Zero

    /** While the mini player is swiped away: how far it has been moved sideways and down (px). Both are 0 at rest. */
    val swipeX = Animatable(0f)
    val swipeY = Animatable(0f)

    /** The mini player fades as it leaves: 1 at rest, 0 once it is a third of the way out sideways or a little way down. Always 1 when the page is open. */
    fun swipeAlpha(): Float {
        if (progress > 0.15f) return 1f
        val out = maxOf(kotlin.math.abs(swipeX.value) / (windowWidthPx * 0.5f), swipeY.value / (windowHeightPx * 0.08f))
        return (1f - out).coerceIn(0f, 1f)
    }

    /** Follows a finger swiping the mini player away. Never moves it up (that is the swipe that opens it). */
    suspend fun dragSwipe(dx: Float, dy: Float) { swipeX.snapTo(dx); swipeY.snapTo(dy.coerceAtLeast(0f)) }

    /**
     * The finger lifted after a swipe on the mini player: it leaves the screen (and the video stops, exactly as the close button) when the swipe went
     * far enough or was a flick, else it springs back. [thresholdX] and [thresholdY] are the distances (px) that count as "far enough".
     * Returns whether it is leaving, so the caller can give feedback.
     */
    fun releaseSwipe(dx: Float, dy: Float, vx: Float, vy: Float, thresholdX: Float, thresholdY: Float, onClosed: (VideoSummary) -> Unit = {}): Boolean {
        val goesSide = kotlin.math.abs(dx) > thresholdX || kotlin.math.abs(vx) > 1100f && kotlin.math.abs(dx) > thresholdX * 0.25f
        val goesDown = dy > thresholdY || (vy > 900f && dy > thresholdY * 0.4f)
        val leaving = goesSide || goesDown
        scope.launch {
            if (leaving) {
                val video = currentVideo
                if (goesSide && kotlin.math.abs(dx) >= dy) swipeX.animateTo(if (dx > 0) windowWidthPx else -windowWidthPx, tween(160, easing = FastOutSlowInEasing))
                else swipeY.animateTo(windowHeightPx * 0.2f, tween(160, easing = FastOutSlowInEasing))
                finishClose()
                swipeX.snapTo(0f); swipeY.snapTo(0f)
                video?.let(onClosed)
            } else {
                kotlinx.coroutines.coroutineScope {
                    launch { swipeX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
                    launch { swipeY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
                }
            }
        }
        return leaving
    }

    /** Brings a closed video back into the mini player and plays it from where it stopped (the Undo of a swipe-away). */
    fun reopen(video: VideoSummary) {
        if (currentVideo != null) return
        restoredId = null
        scope.launch { slideAnimatable.snapTo(0f); animatable.snapTo(0f) }
        currentVideo = video
        navigator.setNowPlayingDirect(video)
        (tabPlayer?.ensure() ?: services.player)?.session?.start(video.id, video)
    }

    /** Takes the sheet away at once, with no animation to wait for and no Undo (incognito is going off). The player is stopped by its session. */
    fun discard() {
        currentVideo = null
        startSeconds = null
        restoredId = null
        scope.launch { slideAnimatable.snapTo(0f); animatable.snapTo(0f); swipeX.snapTo(0f); swipeY.snapTo(0f) }
    }

    private fun finishClose() {
        (tabPlayer?.host ?: services.player)?.session?.stop()
        currentVideo = null
        startSeconds = null
        navigator.clearNowPlaying()
    }

    /** 0f (collapsed / miniplayer) to 1f (expanded / full video page). */
    val progress: Float get() = animatable.value

    /** A finger is dragging the page (or let go of it low, and it is still on its way down). Captions are hidden meanwhile, wherever the page is. */
    var dragged by mutableStateOf(false)

    /** Vertical slide-in translation (px) for fresh video launch: windowHeightPx -> 0f. */
    val slideY: Float get() = slideAnimatable.value

    var currentVideo by mutableStateOf<VideoSummary?>(null)
        private set

    var startSeconds by mutableStateOf<Long?>(null)
        private set

    // Derived, so composition that reads them is invalidated only when the answer flips, not on every frame of a drag or an animation.
    private val expandedState = androidx.compose.runtime.derivedStateOf { progress > 0.85f && currentVideo != null && slideY < 100f }
    private val collapsedState = androidx.compose.runtime.derivedStateOf { progress < 0.15f && currentVideo != null }
    val isExpanded: Boolean get() = expandedState.value
    val isCollapsed: Boolean get() = collapsedState.value
    val isVisible: Boolean get() = currentVideo != null

    /** A video opened from a link starts with only its id; once the player has looked the details up, the mini player and the page get them too. */
    fun fillDetails(id: String, title: String, channelId: String, channelName: String, thumbnailUrl: String?) {
        val v = currentVideo?.takeIf { it.id == id && (it.title.isBlank() || it.channelName.isBlank()) } ?: return
        val filled = v.copy(title = v.title.ifBlank { title }, channelId = v.channelId.ifBlank { channelId }, channelName = v.channelName.ifBlank { channelName }, thumbnailUrl = v.thumbnailUrl ?: thumbnailUrl)
        currentVideo = filled
        navigator.setNowPlayingDirect(filled)
    }

    /** Restores a video into the collapsed miniplayer without auto-playing. */
    fun restore(video: VideoSummary) {
        if (currentVideo == null) {
            tabPlayer?.ensure()
            restoredId = video.id
            currentVideo = video
            navigator.setNowPlayingDirect(video)
        }
    }

    /**
     * A tab that comes back to the front shows what its own player is still playing: the mini player of [video] (or the video page, when [expanded]: the
     * tab's page stack is on it), with no restart. The player already has the video.
     */
    fun adopt(video: VideoSummary, expanded: Boolean = false) {
        if (currentVideo?.id != video.id) {
            tabPlayer?.ensure()
            currentVideo = video
            navigator.setNowPlayingDirect(video)
        }
        if (expanded && progress < 0.99f) scope.launch { slideAnimatable.snapTo(0f); animatable.snapTo(1f) }
    }

    private var restoredId: String? = null

    /** True once for the video [restore] brought back after a restart: its page loads it paused, so the app never starts playing by itself. */
    fun takeRestored(id: String): Boolean = (restoredId == id).also { if (it) restoredId = null }

    /** Open a video and expand the sheet to full screen. */
    fun open(video: VideoSummary, start: Long? = null) {
        tabPlayer?.ensure()
        restoredId = null
        val sameVideo = currentVideo?.id == video.id
        val wasAlreadyExpanded = isExpanded
        currentVideo = video
        startSeconds = start
        navigator.setNowPlayingDirect(video)
        if (staysMinimised) return
        scope.launch {
            if (wasAlreadyExpanded) {
                // If already open in full screen, stay expanded without slide
                slideAnimatable.snapTo(0f)
                animatable.snapTo(1f)
            } else {
                // Fresh launch from a card or miniplayer:
                // Pre-set progress to 1f so layout is measured once at full-size (no 60-frame resize loop!)
                animatable.snapTo(1f)
                // Smoothly slide the sheet up from the bottom of the screen on the GPU
                slideAnimatable.snapTo(windowHeightPx)
                slideAnimatable.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            }
        }
    }

    /** Expand the currently active video to full screen. */
    fun expand() {
        if (currentVideo == null) return
        scope.launch {
            slideAnimatable.snapTo(0f)
            animatable.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }

    /** Collapse the currently active video down to miniplayer. */
    fun collapse() {
        if (currentVideo == null) return
        scope.launch {
            slideAnimatable.snapTo(0f)
            animatable.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    /** Directly snap progress during gesture dragging. */
    suspend fun snapProgress(p: Float) {
        slideAnimatable.snapTo(0f)
        animatable.snapTo(p.coerceIn(0f, 1f))
    }

    /** Finish a drag gesture based on release progress and velocity. */
    fun settle(velocityY: Float) {
        scope.launch {
            slideAnimatable.snapTo(0f)
            val target = when {
                velocityY > 350f -> 0f   // Flick down -> collapse immediately
                velocityY < -350f -> 1f  // Flick up -> expand immediately
                progress > 0.60f -> 1f   // Spring back to expanded if released in upper 40%
                else -> 0f               // Pulled down past 40% -> collapse!
            }
            val spec: AnimationSpec<Float> = if (target == 1f) {
                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            } else {
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
            }
            // On its way down it still counts as dragged, so that nothing comes back for a moment.
            if (target == 1f) dragged = false
            try { animatable.animateTo(target, spec) } finally { dragged = false }
        }
    }

    /**
     * The Shorts player takes over the one playback session, so the mini player has nothing left to show: it goes away at once, without stopping
     * the session (that now belongs to the Short). Not resumed afterwards.
     */
    fun releaseForShorts() {
        scope.launch { slideAnimatable.snapTo(0f); animatable.snapTo(0f) }
        currentVideo = null
        startSeconds = null
        navigator.clearNowPlaying()
    }

    /** Dismiss the miniplayer (or close the open video page), stopping playback. [onClosed] gets the video once it is gone (for an Undo). */
    fun dismiss(onClosed: (VideoSummary) -> Unit = {}) {
        val video = currentVideo
        scope.launch {
            slideAnimatable.snapTo(0f)
            animatable.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            finishClose()
            video?.let(onClosed)
        }
    }
}

@Composable
fun rememberPlayerSheetState(
    services: AppServices,
    navigator: Navigator,
    scope: CoroutineScope = rememberCoroutineScope(),
): PlayerSheetState {
    val tabPlayer = com.greenaltambe.vela.ui.nav.LocalTabPlayer.current
    val state = remember(services, navigator, tabPlayer) { PlayerSheetState(scope, services, navigator, tabPlayer) }
    return state
}
