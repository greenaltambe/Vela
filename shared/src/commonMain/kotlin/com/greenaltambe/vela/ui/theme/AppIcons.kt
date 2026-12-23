package com.greenaltambe.vela.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.IconTheme
import com.greenaltambe.vela.core.settings.PhosphorWeight

/**
 * Everything the app has an icon for, named by what it means. A [selectable] one is shown off or on (a tab, like, save), so a theme must have both an
 * ordinary and a filled shape of it; any other icon has one shape. A new icon is added here and to [MaterialShapes] (`tools/icons.py path` turns an SVG file into the path text, and `tools/icons.py generate` rewrites the other themes); other themes may follow.
 */
enum class IconSlot(val selectable: Boolean = false) {
    HOME(selectable = true), SUBSCRIPTIONS(selectable = true), LIBRARY(selectable = true), SETTINGS, SEARCH, BACK, CLOSE, MORE, PLAY, PAUSE, REWIND,
    FORWARD, FULLSCREEN, FULLSCREEN_EXIT, VOLUME, MUTE, DOWNLOAD(selectable = true), DOWNLOADED, SAVE(selectable = true), SHARE, SPEED, TIMER,
    QUALITY, CAPTIONS, LIKE(selectable = true), REFRESH, INFO, CHEVRON_RIGHT, CHEVRON_LEFT, CHEVRON_DOWN, CHEVRON_UP, CHECK, ADD, DELETE, EDIT,
    HISTORY, PLAYLIST, SHUFFLE, NOTIFICATIONS(selectable = true), ACCOUNT, PALETTE, LOCK, SHIELD, FOLDER, TUNE, ARROW_UP, ARROW_DOWN,
    DISLIKE(selectable = true), LINK, CLOUD, INCOGNITO, SHORTS(selectable = true), EXPLORE(selectable = true), SKIP_NEXT, SKIP_PREVIOUS,
    WATCH_LATER(selectable = true), COMMENT(selectable = true), AUDIO_TRACK, MENU, NOTIFICATIONS_ACTIVE, NOTIFICATIONS_OFF, CAST, TOPIC_GAMING,
    TOPIC_PODCASTS, TOPIC_MUSIC, TOPIC_NEWS, TOPIC_SPORTS, TOPIC_MOVIES, TOPIC_LEARNING, TOPIC_COOKING, TOPIC_TECH, TOPIC_LIVE, EXPAND, DRAG_HANDLE, WIDE, PANEL, STAR, SIGN_OUT, DOCUMENT,
}

/**
 * One icon's shape: SVG path data on a square grid [grid] units wide, whose top is [lift] units above zero (a set that draws above the baseline). A
 * [mirrored] one is flipped in right-to-left layouts. Icons take the text's colour.
 */
class IconShape(val grid: Float, val paths: List<String>, val mirrored: Boolean = false, val lift: Float = 0f)

/** A slot's shapes. */
class IconPair(val ordinary: IconShape, val filled: IconShape? = null)

/** The shapes one theme has. It may leave icons out: those come from the fallback. */
class IconPack(val icons: Map<IconSlot, IconPair>) {
    /** Whether this pack can show [slot] by itself: it has it, with both shapes when it is selectable. */
    fun covers(slot: IconSlot): Boolean = icons[slot]?.let { !slot.selectable || it.filled != null } == true
}

/**
 * The icons as the app draws them: [pack]'s, and [fallback]'s for every slot the pack does not cover. A selectable icon is borrowed as a whole, so its two
 * shapes always come from the same theme. Vectors are built when first asked for.
 */
class AppIconSet(private val pack: IconPack, private val fallback: IconPack = pack) {
    /** The slots taken from the fallback. */
    val borrowed: Set<IconSlot> = IconSlot.entries.filterNot(pack::covers).toSet()
    private val ordinary = arrayOfNulls<ImageVector>(IconSlot.entries.size)
    private val solid = arrayOfNulls<ImageVector>(IconSlot.entries.size)

    private fun pair(slot: IconSlot): IconPair = if (pack.covers(slot)) pack.icons.getValue(slot) else fallback.icons.getValue(slot)

    /** The ordinary shape as path data, for what draws outside Compose (the picture-in-picture buttons). */
    fun shape(slot: IconSlot): IconShape = pair(slot).ordinary

    operator fun get(slot: IconSlot): ImageVector = ordinary[slot.ordinal] ?: pair(slot).ordinary.vector(slot.name).also { ordinary[slot.ordinal] = it }

    /** The filled shape of a selectable icon; any other icon has only the one. */
    fun filled(slot: IconSlot): ImageVector {
        if (!slot.selectable) return this[slot]
        return solid[slot.ordinal] ?: checkNotNull(pair(slot).filled) { "no filled shape for $slot" }.vector(slot.name + " filled").also { solid[slot.ordinal] = it }
    }

    /** The filled shape when [active] (selected or switched on), the ordinary one otherwise. */
    operator fun get(slot: IconSlot, active: Boolean): ImageVector = if (active) filled(slot) else this[slot]
}

private fun IconShape.vector(name: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, grid, grid, autoMirror = mirrored).apply {
    if (lift != 0f) addGroup(translationY = lift)
    for (d in paths) addPath(addPathNodes(d), fill = SolidColor(Color.Black))
    if (lift != 0f) clearGroup()
}.build()

/** The set of each icon theme (and, for Phosphor, of each of its weights). Material is the default and what the others fall back to. */
object IconSets {
    val Material: AppIconSet by lazy { AppIconSet(MaterialShapes) }
    private val rounded: AppIconSet by lazy { AppIconSet(MaterialRoundedShapes, MaterialShapes) }
    private val fluent: AppIconSet by lazy { AppIconSet(FluentShapes, MaterialShapes) }
    private val phosphor = PhosphorWeight.entries.associateWith { weight ->
        lazy {
            AppIconSet(when (weight) { PhosphorWeight.THIN -> PhosphorThinShapes; PhosphorWeight.LIGHT -> PhosphorLightShapes; PhosphorWeight.REGULAR -> PhosphorShapes; PhosphorWeight.BOLD -> PhosphorBoldShapes }, MaterialShapes)
        }
    }

    /** Every theme's own shapes as they are, for checking them. */
    val packs: List<IconPack> get() = listOf(MaterialShapes, MaterialRoundedShapes, FluentShapes, PhosphorThinShapes, PhosphorLightShapes, PhosphorShapes, PhosphorBoldShapes)

    fun of(theme: IconTheme, weight: PhosphorWeight = PhosphorWeight.REGULAR): AppIconSet = when (theme) {
        IconTheme.MATERIAL -> Material
        IconTheme.MATERIAL_ROUNDED -> rounded
        IconTheme.FLUENT -> fluent
        IconTheme.PHOSPHOR -> phosphor.getValue(weight).value
    }
}

val LocalIconSet = staticCompositionLocalOf { IconSets.Material }

/** The icons of the chosen theme: `AppIcons.search`, or `AppIcons.of(IconSlot.LIKE, selected = liked)` for one that is shown off or on. */
object AppIcons {
    @Composable @ReadOnlyComposable fun of(slot: IconSlot, selected: Boolean = false): ImageVector = LocalIconSet.current[slot, selected]

    val home: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.HOME)
    val subscriptions: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SUBSCRIPTIONS)
    val library: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.LIBRARY)
    val settings: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SETTINGS)
    val search: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SEARCH)
    val back: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.BACK)
    val close: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CLOSE)
    val more: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.MORE)
    val play: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.PLAY)
    val pause: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.PAUSE)
    val rewind: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.REWIND)
    val forward: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.FORWARD)
    val fullscreen: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.FULLSCREEN)
    val fullscreenExit: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.FULLSCREEN_EXIT)
    val volume: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.VOLUME)
    val mute: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.MUTE)
    val download: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.DOWNLOAD)
    val downloaded: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.DOWNLOADED)
    val save: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SAVE)
    val share: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SHARE)
    val speed: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SPEED)
    val timer: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TIMER)
    val quality: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.QUALITY)
    val captions: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CAPTIONS)
    val like: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.LIKE)
    val refresh: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.REFRESH)
    val info: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.INFO)
    val chevronRight: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CHEVRON_RIGHT)
    val chevronLeft: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CHEVRON_LEFT)
    val chevronDown: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CHEVRON_DOWN)
    val chevronUp: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CHEVRON_UP)
    val check: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CHECK)
    val add: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.ADD)
    val delete: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.DELETE)
    val edit: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.EDIT)
    val history: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.HISTORY)
    val playlist: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.PLAYLIST)
    val shuffle: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SHUFFLE)
    val notifications: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.NOTIFICATIONS)
    val account: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.ACCOUNT)
    val palette: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.PALETTE)
    val lock: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.LOCK)
    val shield: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SHIELD)
    val folder: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.FOLDER)
    val tune: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TUNE)
    val arrowUp: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.ARROW_UP)
    val arrowDown: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.ARROW_DOWN)
    val dislike: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.DISLIKE)
    val signOut: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SIGN_OUT)
    val document: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.DOCUMENT)
    val link: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.LINK)
    val cloud: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CLOUD)
    val incognito: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.INCOGNITO)
    val shorts: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SHORTS)
    val explore: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.EXPLORE)
    /** What only a channel's paying members get. */
    val star: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.STAR)
    /** Grows something small to its full size: the minimised video back to its page. */
    val dragHandle: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.DRAG_HANDLE)
    val wide: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.WIDE)
    val panel: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.PANEL)
    val expand: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.EXPAND)
    val skipNext: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SKIP_NEXT)
    val skipPrevious: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.SKIP_PREVIOUS)
    val watchLater: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.WATCH_LATER)
    val comment: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.COMMENT)
    val audioTrack: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.AUDIO_TRACK)
    val menu: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.MENU)
    val notificationsActive: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.NOTIFICATIONS_ACTIVE)
    val notificationsOff: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.NOTIFICATIONS_OFF)
    val cast: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.CAST)
    val topicGaming: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_GAMING)
    val topicPodcasts: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_PODCASTS)
    val topicMusic: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_MUSIC)
    val topicNews: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_NEWS)
    val topicSports: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_SPORTS)
    val topicMovies: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_MOVIES)
    val topicLearning: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_LEARNING)
    val topicCooking: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_COOKING)
    val topicTech: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_TECH)
    val topicLive: ImageVector @Composable @ReadOnlyComposable get() = of(IconSlot.TOPIC_LIVE)
}
