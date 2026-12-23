package com.greenaltambe.vela.ui.theme

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.LayoutDensity
import com.greenaltambe.vela.ui.platform.VelaPlatform

/**
 * The corners of the app (docs/DESIGN_BRIEF.md): 14 dp pictures (`small`), 18 dp cards (`large`), 24 dp sheets and dialogs (`extraLarge`). What you press
 * is a pill, which Material's buttons already are.
 */
val VelaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(18.dp), extraLarge = RoundedCornerShape(24.dp),
)

/**
 * What each layer of the window is painted with. Every colour is a Material role, so each palette, pure black and Material You bring their own; this only
 * settles which role does which job, and that a card never has the shade of the page. The side bar lies on the page itself.
 */
@Immutable
data class VelaSurfaces(
    val page: Color,
    /** The chosen row of the side bar, which has the page's own colour. */
    val sideBarSelected: Color,
    /** The full-width bottom bar. */
    val bottomBar: Color,
    /** A settings group or any other card lying on the page, with [cardOutline] around it. */
    val card: Color,
    val cardOutline: Color,
    /** Where the side bar, the top bar or the chips under it end and the page begins ([edgeLine]). See-through, so that it stands out as softly on every ground. */
    val line: Color,
    /** Sheets, menus, dialogs, tooltips and bars that float over the page. */
    val floating: Color,
    /** Text fields and chips that are not selected. */
    val field: Color,
    /** A group of rows or a tile inside a floating sheet. */
    val sheetGroup: Color,
    /** Behind the chosen tab of the floating bar: a soft tint of whatever the bar lies on. */
    val chosen: Color,
    /** A secondary button. */
    val button: Color,
) {
    companion object {
        /** [seeThrough]: see [Palettes.seeThrough]. */
        fun of(c: ColorScheme, seeThrough: Boolean = false): VelaSurfaces {
            val light = c.background.luminance() > 0.5f
            val own = VelaSurfaces(
                page = c.background, sideBarSelected = if (light) c.surfaceContainerHigh else c.surfaceContainerHighest,
                card = c.surfaceContainerLow, cardOutline = c.outlineVariant, line = c.outlineVariant.copy(alpha = 0.6f), bottomBar = if (light) c.surfaceContainerHigh else c.surfaceContainer, floating = if (light) c.surfaceContainerLowest else c.surfaceContainerHigh, field = if (light) c.surfaceContainerHigh else c.surfaceContainerHighest,
                sheetGroup = if (light) c.surfaceContainer else c.surfaceContainerHighest, chosen = c.onSurface.copy(alpha = if (light) 0.08f else 0.14f), button = c.secondaryContainer,
            )
            if (!seeThrough) return own
            val shade = YoutubeColorSchemes.additive(light)
            return own.copy(sideBarSelected = shade, field = shade, sheetGroup = shade, chosen = shade, button = shade)
        }
    }
}

/** A button's or an icon button's look. [minHeight] is also its smallest width. */
@Immutable data class ButtonStyle(val minHeight: Dp, val padding: Dp, val shape: Shape, val icon: Dp)
/** A row of a list, a settings group or a sheet. The height grows with the text. */
@Immutable data class RowStyle(val minHeight: Dp, val padding: Dp, val verticalPadding: Dp, val icon: Dp)
/** [height] is what is drawn, [target] what can be pressed. */
@Immutable data class ChipStyle(val height: Dp, val target: Dp, val padding: Dp, val shape: Shape, val icon: Dp)
/** A row of people or channels: round pictures of [picture] with a name under each, [width] apart. A [ring] marks one with something new, [ringGap] away from its picture. The row fades over [fade] before the button at its end. */
@Immutable data class FacesStyle(val picture: Dp, val width: Dp, val ring: Dp, val ringGap: Dp, val fade: Dp)
@Immutable data class CardStyle(val shape: Shape, val padding: Dp, val outline: Dp)
/** A text field is a low card of [minHeight] with its label inside. A field to search in is a pill of [searchHeight], like the chips and buttons it stands among. Both get an [outline] while they are typed in. */
@Immutable data class FieldStyle(val minHeight: Dp, val verticalPadding: Dp, val shape: Shape, val searchHeight: Dp, val outline: Dp)
/** A menu beside the pointer. Its rows ([itemShape]) keep [padding] on every side, and their corners follow the menu's. One with a head, such as the account's, is [headedWidth] wide. */
@Immutable data class MenuStyle(val rowHeight: Dp, val shape: Shape, val shadow: Dp, val padding: Dp, val itemShape: Shape, val width: Dp, val headedWidth: Dp, val avatar: Dp, val rowAvatar: Dp)
/**
 * The sheet of an item's actions. It floats [margin] away from the screen's edges and keeps [padding] inside, the same on every side; tiles and groups are [gap]
 * apart both ways, and their corners ([groupShape]) follow the sheet's.
 */
@Immutable data class SheetStyle(
    val margin: Dp, val padding: Dp, val gap: Dp, val shape: Shape, val groupShape: Shape, val rowHeight: Dp, val icon: Dp, val tileHeight: Dp, val picture: Dp, val handle: DpSize, val maxWidth: Dp, val avatar: Dp, val rowAvatar: Dp,
)
@Immutable data class DialogStyle(val shape: Shape, val maxWidth: Dp)
@Immutable data class ToastStyle(val shape: Shape, val maxWidth: Dp, val shadow: Dp)
@Immutable data class TooltipStyle(val shape: Shape, val maxWidth: Dp, val shadow: Dp)

/**
 * A video: its picture's [shape], the room between picture and text, and how far the highlight of a press reaches past both ([pressPadding], with corners that
 * follow the picture's). [shortRatio] is the width of a Short's picture in a shelf to its height. [progress] is the height of the watched line. [menu] is the round highlight of the three dots, [menuDots] the size of their icon.
 * [large]: lists show their videos as cards with the picture on top, not as rows.
 */
@Immutable data class VideoStyle(val shape: Shape, val textGap: Dp, val pressPadding: Dp, val pressShape: Shape, val progress: Dp, val badgeMargin: Dp, val badgeIcon: Dp, val menu: Dp, val menuDots: Dp, val shortRatio: Float, val large: Boolean)

/** The bar at the top of a page, or of the whole window on a desktop. The profile picture ([avatar]) ends [endMargin] from the edge, in line with the page. */
@Immutable data class TopBarStyle(val height: Dp, val avatar: Dp, val endMargin: Dp)

/**
 * The bottom bar. [height] is the full-width bar's, [pillHeight] the floating one's and [namedPillHeight] with names under its icons. The floating bar keeps
 * [margin] to the edges of the screen and [gap] to its detached button; on a screen under [narrow] wide those at its sides are [narrowMargin] and [narrowGap], so that
 * every tab keeps its [target]. In the full bar [marker] is the pill behind the chosen icon; in the floating one the marker fills the bar but for [inset], two
 * places for it are [apart], and a name under an icon keeps [nameRoom] of it free. A floating tab is at most [maxTab] wide. [namedIcon] is the icon above a name there, [largeIcon] the icon of a bar that shows no names because the text is too large.
 */
@Immutable data class BottomBarSizes(
    val height: Dp, val sidePadding: Dp, val pillHeight: Dp, val namedPillHeight: Dp, val inset: Dp, val apart: Dp, val nameRoom: Dp, val maxTab: Dp, val margin: Dp, val gap: Dp, val narrow: Dp, val narrowMargin: Dp, val narrowGap: Dp,
    val target: Dp, val marker: DpSize, val icon: Dp, val namedIcon: Dp, val largeIcon: Dp, val shape: Shape, val shadow: Dp, val outline: Dp,
)
/** The side bar of a wide window: [width] open, [foldedWidth] as icons. */
@Immutable data class SideBarStyle(val width: Dp, val maxWidth: Dp, val foldedWidth: Dp, val rowHeight: Dp, val foldedRowHeight: Dp, val padding: Dp, val rowPadding: Dp, val gap: Dp, val shape: Shape, val icon: Dp)
/**
 * The mini player as a card over the page. Its picture keeps [padding] on three sides, and [pictureRadius] follows the card's corners. It stands [gap] above the
 * bottom bar, or [margin] above the edge where there is none. From [roomy] wide it also has previous, next and the time.
 */
@Immutable data class MiniBarStyle(
    val height: Dp, val margin: Dp, val gap: Dp, val padding: Dp, val shape: RoundedCornerShape, val pictureRadius: Dp, val shadow: Dp, val progress: Dp, val roomy: Dp,
)
/**
 * The floating video window (the minimised video on a desktop). Buttons are drawn [button] wide, [inset] from the edge; with touch they can be pressed on
 * [target]. It rests [margin] from the edges of the page. Previous and next need a window [roomy] wide.
 */
@Immutable data class FloatingVideoStyle(
    val button: Dp, val target: Dp, val play: Dp, val inset: Dp, val gap: Dp, val margin: Dp, val shape: RoundedCornerShape, val shadow: Dp,
    val minWidth: Dp, val width: Dp, val maxWidth: Dp, val roomy: Dp, val edge: Dp, val corner: Dp,
)

/**
 * A line of actions as tiles with a word under each icon. [side] is the least room beside a word. With [even] all are of one width; otherwise a long word may take
 * a little from the others before the tiles go on to a second line.
 */
@Immutable data class TileStyle(val height: Dp, val gap: Dp, val shape: Shape, val icon: Dp, val side: Dp, val even: Boolean)
/**
 * The panel that shows one part of the video page at a time, such as the comments. Its switch is drawn [switchHeight] high with the chosen part [inset] inside it.
 * Over a full-screen picture it is a card with [shape], [margin] from the edges and [width] wide ([wideWidth] in a large window).
 */
@Immutable data class PanelStyle(val switchHeight: Dp, val inset: Dp, val segmentPadding: Dp, val shape: Shape, val margin: Dp, val width: Dp, val wideWidth: Dp, val picture: Dp)
/**
 * The video page. [top] is the room between the picture and the title, [gap] the one between its blocks. In two columns the page keeps [margin] to its edges, the
 * second column is [sideColumn] wide, [columnGap] away, and the picture has [corner]s; [underPicture] is what stays free below the picture for the title and the buttons.
 * On a phone held sideways the picture takes at most [sidewaysShare] of the width, and in one column at most [uprightShare] of the height.
 */
@Immutable data class VideoPageStyle(
    val top: Dp, val gap: Dp, val avatar: Dp, /** The height of the Subscribe button. */ val control: Dp, val margin: Dp, val sideColumn: Dp, val columnGap: Dp, val corner: Dp, val underPicture: Dp, val sidewaysTop: Dp, val sidewaysUnder: Dp, val sidewaysShare: Float, val uprightShare: Float,
)

/**
 * The player's controls. Icons, time and progress line all begin [edge] from the side of the picture, [fullEdge] in full screen. The middle of the line is [line] above
 * the lower edge ([fullLine] in full screen) and the row of buttons begins [row] above it ([fullRow]). Buttons are [button] wide, [play] is the one with a circle and
 * [between] the room beside it. While the line is dragged a picture of [preview] size stands over it. [hiddenLine] is what is left when the controls are hidden. The
 * settings are a card [menuWidth] wide in full screen and beside a mouse.
 */
@Immutable data class PlayerStyle(
    val edge: Dp, val fullEdge: Dp, val line: Dp, val fullLine: Dp, val row: Dp, val fullRow: Dp, val top: Dp, val button: Dp, val icon: Dp, val play: Dp, val fullPlay: Dp, val playIcon: Dp, val between: Dp, val fullBetween: Dp,
    val lineTarget: Dp, val volume: Dp, val preview: DpSize, val previewShape: Shape, val previewEdge: Dp, val hiddenLine: Dp, val topShade: Dp, val bottomShade: Dp, val menuWidth: Dp,
) {
    fun edge(full: Boolean) = if (full) fullEdge else edge
    fun line(full: Boolean) = if (full) fullLine else line
    fun row(full: Boolean) = if (full) fullRow else row
}

/**
 * Shorts. On a phone held upright the picture has [corner]s at its foot and everything on it keeps [edge]; its [button]s stand [railEdge] from the side with [icon]s, and they
 * and the words begin [railFoot] and [wordsFoot] above the picture's lower edge, the words ending [railRoom] before the side. Elsewhere the icons are [smallIcon] and the round
 * buttons [round]. The line at the foot is [line] thin and [heldLine] while it is held, [heldFoot] above the edge, and can be taken hold of within [lineTarget]. With the comments
 * open the picture is [small] high. [back] is the button that takes the bar's place. In a wide window the picture is a card with [cardCorner]s, [margin] from the top and the
 * bottom, with the comments in a [column] beside it.
 */
@Immutable data class ShortsStyle(
    val corner: Dp, val edge: Dp, val railEdge: Dp, val railFoot: Dp, val railGap: Dp, val railRoom: Dp, val wordsFoot: Dp, val button: DpSize, val icon: Dp, val smallIcon: Dp, val avatar: Dp, val subscribe: Dp, val shade: Dp, val line: Dp,
    val heldLine: Dp, val knob: Dp, val heldFoot: Dp, val lineTarget: Dp, val small: Dp, val back: Dp, val round: Dp, val sideEdge: Dp, val cardCorner: Dp, val margin: Dp, val column: Dp,
)

/**
 * How every shared component looks, as one value: worked out from the appearance (the user's settings) and the platform, read by the components in
 * `ui/designsystem`, and never passed by a screen. A new choice for the user is one typed setting and one line in [of]; no component changes.
 *
 * Floors that no choice may go under: with touch, 48 dp for anything tappable; text at 12 sp.
 */
@Immutable
data class VelaStyles(
    val button: ButtonStyle,
    val row: RowStyle,
    val chip: ChipStyle,
    val faces: FacesStyle,
    val card: CardStyle,
    val field: FieldStyle,
    val menu: MenuStyle,
    val sheet: SheetStyle,
    val dialog: DialogStyle,
    val toast: ToastStyle,
    val tooltip: TooltipStyle,
    val video: VideoStyle,
    val topBar: TopBarStyle,
    val bottomBar: BottomBarSizes,
    val sideBar: SideBarStyle,
    val miniBar: MiniBarStyle,
    val floatingVideo: FloatingVideoStyle,
    val tile: TileStyle,
    val panel: PanelStyle,
    val videoPage: VideoPageStyle,
    val player: PlayerStyle,
    val shorts: ShortsStyle,
    /** The smallest side of anything that can be pressed. */
    val target: Dp,
) {
    companion object {
        fun of(platform: VelaPlatform, shapes: Shapes = VelaShapes, density: LayoutDensity = LayoutDensity.COMFORTABLE, largeVideos: Boolean = false): VelaStyles {
            val mouse = platform.pointer
            val compact = density == LayoutDensity.COMPACT
            /** The size for touch and for a mouse, each comfortable and compact. */
            fun pick(touch: Dp, touchCompact: Dp, mouseSize: Dp, mouseCompact: Dp) = if (mouse) (if (compact) mouseCompact else mouseSize) else (if (compact) touchCompact else touch)
            val target = if (mouse) 36.dp else Spacing.minTouch
            return VelaStyles(
                button = ButtonStyle(minHeight = pick(48.dp, 48.dp, 40.dp, 36.dp), padding = pick(22.dp, 18.dp, 18.dp, 14.dp), shape = CircleShape, icon = if (mouse) 18.dp else 20.dp),
                row = RowStyle(minHeight = pick(56.dp, 48.dp, 44.dp, 36.dp), padding = if (compact) 12.dp else 16.dp, verticalPadding = pick(10.dp, 6.dp, 6.dp, 4.dp), icon = if (mouse) 20.dp else 24.dp),
                chip = ChipStyle(height = 32.dp, target = target, padding = 12.dp, shape = CircleShape, icon = 16.dp),
                faces = FacesStyle(picture = 48.dp, width = 64.dp, ring = 2.dp, ringGap = 2.dp, fade = 20.dp),
                card = CardStyle(shape = shapes.large, padding = if (compact) 12.dp else 16.dp, outline = 1.dp),
                field = FieldStyle(minHeight = pick(60.dp, 56.dp, 52.dp, 48.dp), verticalPadding = pick(10.dp, 8.dp, 6.dp, 4.dp), shape = shapes.medium, searchHeight = pick(48.dp, 48.dp, 40.dp, 36.dp), outline = 2.dp),
                menu = MenuStyle(rowHeight = if (mouse) 36.dp else 48.dp, shape = shapes.small, shadow = 8.dp, padding = 6.dp, itemShape = shapes.extraSmall, width = 264.dp, headedWidth = 300.dp, avatar = 28.dp, rowAvatar = 24.dp),
                sheet = SheetStyle(margin = 8.dp, padding = 12.dp, gap = 8.dp, shape = shapes.extraLarge, groupShape = shapes.small, rowHeight = 48.dp, icon = 22.dp, tileHeight = 64.dp, picture = 80.dp, handle = DpSize(40.dp, 4.dp), maxWidth = 480.dp, avatar = 36.dp, rowAvatar = 30.dp),
                dialog = DialogStyle(shape = shapes.extraLarge, maxWidth = 440.dp),
                toast = ToastStyle(shape = shapes.medium, maxWidth = 520.dp, shadow = 6.dp),
                tooltip = TooltipStyle(shape = shapes.extraSmall, maxWidth = 320.dp, shadow = 4.dp),
                video = VideoStyle(shape = shapes.small, textGap = 8.dp, pressPadding = 6.dp, pressShape = shapes.large, progress = 4.dp, badgeMargin = 6.dp, badgeIcon = 16.dp, menu = if (compact) 26.dp else 32.dp, menuDots = 20.dp, shortRatio = 2f / 3f, large = largeVideos),
                topBar = TopBarStyle(height = if (mouse) 56.dp else 64.dp, avatar = 32.dp, endMargin = 16.dp),
                bottomBar = BottomBarSizes(
                    height = 64.dp, sidePadding = 8.dp, pillHeight = 56.dp, namedPillHeight = 60.dp, inset = 4.dp, apart = 4.dp, nameRoom = 8.dp, maxTab = 88.dp, margin = 16.dp, gap = 8.dp, narrow = 340.dp, narrowMargin = 8.dp, narrowGap = 4.dp,
                    target = Spacing.minTouch, marker = DpSize(48.dp, 30.dp), icon = 24.dp, namedIcon = 22.dp, largeIcon = 28.dp, shape = CircleShape, shadow = 8.dp, outline = 0.5.dp,
                ),
                sideBar = SideBarStyle(width = 232.dp, maxWidth = 320.dp, foldedWidth = 76.dp, rowHeight = pick(56.dp, 48.dp, 40.dp, 36.dp), foldedRowHeight = 56.dp, padding = 8.dp, rowPadding = 12.dp, gap = 2.dp, shape = shapes.small, icon = if (mouse) 20.dp else 24.dp),
                miniBar = MiniBarStyle(height = if (mouse) 64.dp else 56.dp, margin = 16.dp, gap = 8.dp, padding = 8.dp, shape = RoundedCornerShape(24.dp), pictureRadius = 16.dp, shadow = 8.dp, progress = 3.dp, roomy = 640.dp),
                floatingVideo = FloatingVideoStyle(
                    button = 36.dp, target = target, play = 52.dp, inset = 8.dp, gap = 16.dp, margin = 16.dp, shape = RoundedCornerShape(14.dp), shadow = 8.dp,
                    minWidth = 240.dp, width = 360.dp, maxWidth = 720.dp, roomy = 300.dp, edge = if (mouse) 8.dp else 16.dp, corner = if (mouse) 24.dp else 40.dp,
                ),
                tile = TileStyle(height = if (compact) 52.dp else 60.dp, gap = 6.dp, shape = shapes.large, icon = 20.dp, side = 8.dp, even = false),
                panel = PanelStyle(switchHeight = if (mouse) 36.dp else 40.dp, inset = 4.dp, segmentPadding = 11.dp, shape = shapes.extraLarge, margin = 8.dp, width = 344.dp, wideWidth = 400.dp, picture = 96.dp),
                videoPage = VideoPageStyle(top = 14.dp, gap = if (compact) 8.dp else 12.dp, avatar = 36.dp, control = if (mouse) 36.dp else 40.dp, margin = 24.dp, sideColumn = 372.dp, columnGap = 24.dp, corner = 14.dp, underPicture = 176.dp, sidewaysTop = 12.dp, sidewaysUnder = 84.dp, sidewaysShare = 0.56f, uprightShare = 0.62f),
                player = PlayerStyle(
                    edge = if (mouse) 20.dp else 16.dp, fullEdge = if (mouse) 28.dp else 32.dp, line = if (mouse) 56.dp else 14.dp, fullLine = if (mouse) 56.dp else 24.dp, row = if (mouse) 8.dp else 20.dp, fullRow = if (mouse) 8.dp else 30.dp,
                    top = if (mouse) 8.dp else 4.dp, button = if (mouse) 40.dp else 48.dp, icon = if (mouse) 22.dp else 24.dp, play = 60.dp, fullPlay = 68.dp, playIcon = 34.dp, between = 24.dp, fullBetween = 40.dp,
                    lineTarget = if (mouse) 28.dp else Spacing.minTouch, volume = 72.dp, preview = DpSize(150.dp, 84.dp), previewShape = RoundedCornerShape(12.dp), previewEdge = 2.dp, hiddenLine = 3.dp, topShade = 88.dp, bottomShade = 120.dp,
                    menuWidth = if (mouse) 268.dp else 320.dp,
                ),
                shorts = ShortsStyle(
                    corner = 24.dp, edge = 16.dp, railEdge = 4.dp, railFoot = 20.dp, railGap = 6.dp, railRoom = 76.dp, wordsFoot = 28.dp, button = DpSize(56.dp, 48.dp), icon = 28.dp, smallIcon = 24.dp, avatar = 32.dp, subscribe = 32.dp,
                    shade = 260.dp, line = 3.dp, heldLine = 6.dp, knob = 20.dp, heldFoot = 22.dp, lineTarget = 32.dp, small = 280.dp, back = 60.dp, round = 44.dp, sideEdge = 36.dp, cardCorner = 20.dp, margin = 16.dp, column = 396.dp,
                ),
                target = target,
            )
        }
    }
}

val LocalVelaSurfaces = staticCompositionLocalOf { VelaSurfaces.of(OpenWaterColorSchemes.Light) }

val LocalVelaStyles = staticCompositionLocalOf { VelaStyles.of(VelaPlatform.ANDROID) }

/** What Material has no name for, read like `MaterialTheme`: `VelaTheme.surfaces.card`, `VelaTheme.spacing.md`, `VelaTheme.styles.button`. */
object VelaTheme {
    val styles: VelaStyles @Composable @ReadOnlyComposable get() = LocalVelaStyles.current
    val spacing: SpacingTokens @Composable @ReadOnlyComposable get() = LocalSpacing.current
    val surfaces: VelaSurfaces @Composable @ReadOnlyComposable get() = LocalVelaSurfaces.current
    val cardBorder: BorderStroke @Composable @ReadOnlyComposable get() = BorderStroke(styles.card.outline, surfaces.cardOutline)
}

/** The soft shadow of a bar or card over the page. The system's own is twice as dark, and the mini player's would then dull the bar under it. */
val FloatingShadowColor = Color.Black.copy(alpha = 0.5f)

fun Modifier.floatingShadow(elevation: Dp, shape: Shape): Modifier = shadow(elevation, shape, ambientColor = FloatingShadowColor, spotColor = FloatingShadowColor)
