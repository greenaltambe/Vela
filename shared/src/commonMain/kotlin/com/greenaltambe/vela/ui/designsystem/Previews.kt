package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.ui.components.SheetHandle
import com.greenaltambe.vela.ui.components.VelaSearchField
import com.greenaltambe.vela.ui.components.VelaTopBar
import com.greenaltambe.vela.ui.components.navEntries
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.AppTheme
import com.greenaltambe.vela.ui.theme.Appearance
import com.greenaltambe.vela.ui.theme.VelaTheme

/** `Configuration.UI_MODE_NIGHT_YES`, which common code cannot name. */
private const val NIGHT = 0x20

/** What scrolls inside a dialog or a sheet needs an end: in the app the window is one. */
private val SAMPLE_MAX = 1000.dp

/** Every component is previewed light, dark and at twice the text size. */
@Preview(name = "Light", widthDp = 380)
@Preview(name = "Dark", widthDp = 380, uiMode = NIGHT)
@Preview(name = "Large text", widthDp = 380, fontScale = 2f)
annotation class VelaPreviews

@Composable
internal fun Sample(platform: VelaPlatform = VelaPlatform.ANDROID, content: @Composable () -> Unit) = CompositionLocalProvider(LocalVelaPlatform provides platform) {
    AppTheme(Appearance(), androidx.compose.foundation.isSystemInDarkTheme()) { Surface(color = VelaTheme.surfaces.page) { Box(Modifier.padding(VelaTheme.spacing.md)) { content() } } }
}

@VelaPreviews @Composable private fun ButtonPreview() = Sample { ButtonSamples() }
@VelaPreviews @Composable private fun IconButtonPreview() = Sample { IconButtonSamples() }
@VelaPreviews @Composable private fun ChipPreview() = Sample { ChipSamples() }
@VelaPreviews @Composable private fun TextFieldPreview() = Sample { TextFieldSamples() }
@VelaPreviews @Composable private fun TopBarPreview() = Sample { TopBarSamples() }
@VelaPreviews @Composable private fun CardPreview() = Sample { CardSamples() }
@VelaPreviews @Composable private fun ListItemPreview() = Sample { ListItemSamples() }
@VelaPreviews @Composable private fun FacesPreview() = Sample { FacesSamples() }
@VelaPreviews @Composable private fun PageTitlePreview() = Sample { PageTitleSamples() }
@VelaPreviews @Composable private fun FormSheetPreview() = Sample { FormSheetSamples() }
@VelaPreviews @Composable private fun NoticePreview() = Sample { NoticeSamples() }
@VelaPreviews @Composable private fun SwitchRowPreview() = Sample { SwitchRowSamples() }
@VelaPreviews @Composable private fun ChoiceRowsPreview() = Sample { ChoiceRowSamples() }
@VelaPreviews @Composable private fun DialogPreview() = Sample { DialogSamples() }
@VelaPreviews @Composable private fun InfoSheetPreview() = Sample { InfoSheetSamples() }
@VelaPreviews @Composable private fun ActionSheetPreview() = Sample { ActionSheetSamples() }
@VelaPreviews @Composable private fun ActionGroupPreview() = Sample { ActionGroupSamples() }
@VelaPreviews @Composable private fun ItemMenuPreview() = Sample { ItemMenuSamples() }
@VelaPreviews @Composable private fun MenuPreview() = Sample { MenuSamples() }
@VelaPreviews @Composable private fun ToastPreview() = Sample { ToastSamples() }
@VelaPreviews @Composable private fun TooltipPreview() = Sample { TooltipSamples() }
@VelaPreviews @Composable private fun EmptyStatePreview() = Sample { EmptySamples() }
@VelaPreviews @Composable private fun ErrorStatePreview() = Sample { ErrorSamples() }
@VelaPreviews @Composable private fun LoadingStatePreview() = Sample { LoadingSamples() }
@VelaPreviews @Composable private fun VideoPreview() = Sample { VideoSamples() }
@VelaPreviews @Composable private fun VideoShelfPreview() = Sample { VideoShelfSamples() }
@VelaPreviews @Composable private fun VideoLoadingPreview() = Sample { VideoLoadingSamples() }
@VelaPreviews @Composable private fun GalleryPreview() = Sample { Gallery() }

@Preview(name = "Desktop", widthDp = 900)
@Preview(name = "Desktop, dark", widthDp = 900, uiMode = NIGHT)
@Composable private fun DesktopGalleryPreview() = Sample(VelaPlatform.DESKTOP) { Gallery() }

/** All the shared components on one page, in [AppTheme]. Not part of the app: previews and the gallery test draw it. */
@Composable
fun PreviewsScreen(modifier: Modifier = Modifier) = Surface(modifier, color = VelaTheme.surfaces.page) {
    Box(Modifier.testTag("gallery.scroll").verticalScroll(rememberScrollState()).padding(VelaTheme.spacing.md)) { Gallery() }
}

@Composable
private fun Gallery() = Column(Modifier.testTag("gallery"), verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.lg)) {
    Section("Buttons") { ButtonSamples(); IconButtonSamples() }
    Section("Chips") { ChipSamples() }
    Section("Text fields") { TextFieldSamples() }
    Section("Top bar") { TopBarSamples() }
    Section("Bottom bar") { BottomBarSamples() }
    Section("Side bar") { SideBarSamples() }
    Section("Mini player") { MiniPlayerSample() }
    Section("Cards") { CardSamples() }
    Section("List items") { ListItemSamples() }
    Section("Channels in a row") { FacesSamples() }
    Section("Title of a page") { PageTitleSamples() }
    Section("Switch rows") { SwitchRowSamples() }
    Section("Choices and sliders") { ChoiceRowSamples() }
    Section("Dialogs") { DialogSamples() }
    Section("Info sheet") { InfoSheetSamples() }
    Section("Sheet to fill in") { FormSheetSamples() }
    Section("Action sheet") { ActionSheetSamples() }
    Section("Sheet with rows") { ActionGroupSamples() }
    Section("An item's menu") { ItemMenuSamples() }
    Section("Menu") { MenuSamples() }
    Section("Toasts") { ToastSamples() }
    Section("Tooltips") { TooltipSamples() }
    Section("Action tiles and bar") { ActionSamples() }
    Section("Card of links") { LinkCardSample() }
    Section("Panel with a switch") { PanelSample() }
    Section("Videos") { VideoSamples(); VideoShelfSamples(); VideoLoadingSamples() }
    Section("States") { EmptySamples(); ErrorSamples(); LoadingSamples(); NoticeSamples() }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd)) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    content()
}

@Composable
private fun Stack(content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) { content() }

@Composable
private fun Wrap(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) { content() }

@Composable
private fun ButtonSamples() = Stack {
    Wrap { VelaButton("Subscribe", {}); VelaButton("Share", {}, kind = ButtonKind.SECONDARY, icon = AppIcons.share); VelaButton("Cancel", {}, kind = ButtonKind.TEXT) }
    Wrap { VelaButton("Delete", {}, icon = AppIcons.delete, destructive = true); VelaButton("Save", {}, enabled = false); VelaButton("Later", {}, kind = ButtonKind.SECONDARY, enabled = false) }
}

@Composable
private fun IconButtonSamples() = Wrap {
    VelaRoundButton(AppIcons.back, "Back", {}, floating = true); VelaRoundButton(AppIcons.share, "Share", {}); VelaRoundButton(AppIcons.like, "Like", {}, selected = true)
    VelaIconButton(AppIcons.search, "Search", {}); VelaIconButton(AppIcons.like, "Like", {}, selected = true); VelaIconButton(AppIcons.download, "Download", {}, enabled = false)
}

@Composable
private fun ChipSamples() = Wrap {
    var all by remember { mutableStateOf(true) }
    VelaChip("All", all, { all = true }); VelaChip("Unwatched", !all, { all = false }); VelaChip("Newest first", false, {}, opensMenu = true)
    VelaChip("Downloaded", false, {}, icon = AppIcons.downloaded); VelaChip("Live", false, {}, enabled = false); VelaChip("Members only", true, {}, icon = AppIcons.star, quiet = true)
}

@Composable
private fun ActionSamples() = Stack {
    val like = VelaAction("Like", AppIcons.like, short = "48K", selected = true) {}
    val dislike = VelaAction("Dislike", AppIcons.dislike, short = "1.2K") {}
    val save = VelaAction("Save", AppIcons.save) {}
    val share = VelaAction("Share", AppIcons.share) {}
    VelaActionTiles(listOf(like, dislike, save, share, VelaAction("Downloading", AppIcons.download, short = "42%", progress = 0.42f) {}))
    VelaChoiceTiles(listOf("0.5×", "1×", "1.5×", "2×").map { VelaAction(it, selected = it == "1×") }, columns = 4)
    VelaActionBar(listOf(like, dislike), listOf(VelaAction("Download", AppIcons.download) {}), listOf(save, share))
}

@Composable
private fun LinkCardSample() = VelaLinkCard(
    listOf(
        VelaLink("Comments", AppIcons.comment, "1.2K", "\u201CA quiet, lovely film\u201D") {},
        VelaLink("Chapters", AppIcons.playlist, "3 of 8", "Now: Raising the sail") {},
    ),
)

@Composable
private fun PanelSample() {
    var shown by remember { mutableStateOf("comments") }
    val parts = listOf(PanelPart("about", "About"), PanelPart("comments", "Comments"), PanelPart("chapters", "Chapters"))
    VelaPanel(parts, shown, { shown = it }, Modifier.height(VelaTheme.styles.panel.width / 2), PanelForm.CARD, onClose = {}) { part, _, padding -> Text("What is in $part", Modifier.padding(padding)) }
}

/** Invented videos. They have no pictures here: previews load nothing. */
internal val sampleVideos = listOf(
    com.greenaltambe.vela.extractor.VideoSummary("", "Learning to sail in a week", "UC1", "Salt & Rope", durationSeconds = 1082, viewCount = 37_200, publishedText = "2 hours ago"),
    com.greenaltambe.vela.extractor.VideoSummary("", "Crossing the red desert on foot, alone, with two litres of water a day", "UC2", "Far Trails", durationSeconds = 2530, viewCount = 297_600, publishedText = "2 days ago"),
    com.greenaltambe.vela.extractor.VideoSummary("", "The harbour at night", "UC3", "Field Notes", viewCount = 412, isLive = true),
    com.greenaltambe.vela.extractor.VideoSummary("", "One pot tomato soup", "UC4", "Small Kitchen", durationSeconds = 581, viewCount = 99_200, publishedText = "19 hours ago", isMembersOnly = true),
).mapIndexed { i, v -> v.copy(id = "sample$i") }

@Composable
internal fun SampleMenu() = VelaMoreButton("More options", {})

@Composable
private fun VideoSamples() = Stack {
    VelaVideoRow(sampleVideos[0], {}) { SampleMenu() }
    VelaVideoRow(sampleVideos[1], {}, extras = com.greenaltambe.vela.ui.components.CardExtras(watched = 0.4f, downloaded = true)) { SampleMenu() }
    VelaVideoRow(sampleVideos[2], {}) { SampleMenu() }
    VelaVideoCard(sampleVideos[3], {}, Modifier.width(VelaTheme.styles.tooltip.maxWidth)) { SampleMenu() }
}

@Composable
private fun VideoShelfSamples() = Stack {
    VelaVideoShelf("Continue watching", sampleVideos.take(2), {}, onSeeAll = {}, tag = "sample.shelf", extras = { com.greenaltambe.vela.ui.components.CardExtras(watched = 0.4f) }, left = { "11 min left" }, menu = { SampleMenu() })
    VelaShortsShelf("Shorts", sampleVideos, {}, subtitle = "From the channels you follow", tag = "sample.shorts")
}

@Composable
private fun VideoLoadingSamples() = Stack { VelaVideoSkeleton(row = true); VelaShelfSkeleton() }

@Composable
private fun TextFieldSamples() = Stack {
    var name by remember { mutableStateOf("Evening talks") }
    VelaTextField(name, { name = it }, "Playlist name", supporting = "Only you can see it.")
    VelaTextField("", {}, "Server address", placeholder = "https://example.org/dav", icon = AppIcons.lock)
    VelaTextField("sail boat", {}, "Port", error = "Enter a number from 1 to 65535.")
    VelaSearchField("", {}, {}, Modifier.fillMaxWidth())
    VelaSearchField("harbour", {}, {}, Modifier.fillMaxWidth())
    VelaSearchButton({})
}

@Composable
private fun TopBarSamples() = Stack {
    VelaTopBar("Subscriptions", buttons = navEntries(listOf(NavTab.SEARCH, NavTab.NOTIFICATIONS), unread = true))
    VelaTopBar("Playback", onBack = {}, actions = { VelaIconButton(AppIcons.more, "More", {}) })
}

private val sampleTabs = navEntries(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY))

@Composable
private fun BottomBarSamples() = Stack {
    VelaBottomBar(sampleTabs, NavTab.HOME, {})
    VelaBottomBar(navEntries(listOf(NavTab.HOME, NavTab.LIBRARY, NavTab.DOWNLOADS, NavTab.NOTIFICATIONS, NavTab.SEARCH), unread = true), NavTab.DOWNLOADS, {}, floating = true)
    VelaBottomBar(sampleTabs.filter { it.tab != NavTab.EXPLORE }, NavTab.HOME, {}, showLabels = false, floating = true, detached = navEntries(listOf(NavTab.SEARCH)).single())
}

@Composable
private fun SideBarSamples() = Wrap {
    val history = listOf(SideBarLink("history", "History", AppIcons.history) {})
    val settings = SideBarLink("settings", "Settings", AppIcons.settings) {}
    VelaSideBar(sampleTabs, NavTab.HOME, collapsed = false, {}, Modifier.height(480.dp), library = history, footer = settings)
    VelaSideBar(sampleTabs, NavTab.HOME, collapsed = true, {}, Modifier.height(480.dp), library = history, footer = settings)
}

@Composable
private fun MiniPlayerSample() = Surface(shape = VelaTheme.styles.miniBar.shape, color = VelaTheme.surfaces.floating, border = VelaTheme.cardBorder, shadowElevation = VelaTheme.styles.miniBar.shadow) {
    VelaMiniPlayerContent("Harbour at dawn", "Slow mornings", playing = true, progress = { 0.4f }, {}, {}, {})
}

@Composable
private fun CardSamples() = Stack {
    VelaCard { Text("Watched today", style = MaterialTheme.typography.titleSmall); Text("1 hour 20 minutes, 35 minutes less than yesterday.", style = MaterialTheme.typography.bodyMedium) }
    VelaCardGroup(title = "Quality") {
        VelaListItem("On Wi-Fi", supporting = "1080p", onClick = {}); VelaListItem("On mobile data", supporting = "480p", onClick = {})
    }
}

@Composable
private fun ListItemSamples() = Column {
    VelaListItem("Downloads", icon = AppIcons.download, onClick = {}, trailing = { Icon(AppIcons.chevronRight, null, Modifier.size(VelaTheme.styles.row.icon)) })
    VelaListItem("Evening talks", supporting = "12 videos, updated yesterday", icon = AppIcons.playlist, onClick = {})
    VelaListItem("Remove from history", icon = AppIcons.delete, destructive = true, onClick = {})
    VelaListItem("Not available offline", icon = AppIcons.info, enabled = false, onClick = {})
}

@Composable
private fun SwitchRowSamples() = VelaCardGroup {
    var on by remember { mutableStateOf(true) }
    VelaSwitchRow("Play in the background", on, { on = it }, supporting = "Keep the sound when you leave the app.")
    VelaSwitchRow("Autoplay", !on, { on = !it })
    VelaSwitchRow("Pure black", false, {}, supporting = "Only in the dark theme.", enabled = false)
}

@Composable
private fun ChoiceRowSamples() = VelaCardGroup {
    var theme by remember { mutableStateOf(0) }
    var speed by remember { mutableStateOf(1.25f) }
    VelaSegmentsRow("Theme", listOf("System", "Light", "Dark"), theme, { theme = it }, supporting = "Follow the system, or choose light or dark.")
    VelaSliderRow("Playback speed", speed, 0.25f..4f, { speed = it }, { "${it}x" }, step = 0.25f, onReset = if (speed != 1f) ({ speed = 1f }) else null)
    VelaListItem("Region", supporting = "The country YouTube is asked about.", value = "Norway", onClick = {})
}

@Composable
private fun DialogSamples() = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = VelaTheme.surfaces.sideBar) { Box {
    DialogCard("Delete this playlist?", {}, VelaAction("Delete", destructive = true) {}, Modifier.padding(VelaTheme.spacing.md).heightIn(max = SAMPLE_MAX), text = "The 12 videos in it are not deleted. This cannot be undone.")
} }

/** A sheet's content on the sheet's own colour: the sheet itself opens over the window and has no place on a page. */
@Composable
private fun SheetSample(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) = Surface(
    Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, border = VelaTheme.cardBorder,
) { Column(Modifier.heightIn(max = SAMPLE_MAX)) { SheetHandle(); content() } }

@Composable
private fun InfoSheetSamples() = SheetSample {
    InfoSheetBody("About this download", listOf(VelaAction("Play", AppIcons.play) {}, VelaAction("Delete the file", destructive = true) {})) {
        Text("1080p with Opus sound, 214 MB. Saved on this phone, so it plays without a connection.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun sampleActions() = listOf(
    VelaAction("Play next", AppIcons.playlist) {}, VelaAction("Save to playlist", AppIcons.save, "Last used: Evening talks") {}, VelaAction("Download", AppIcons.download, selected = true) {},
    VelaAction("Not interested", AppIcons.close, destructive = true) {},
)

@Composable
private fun ActionSheetSamples() = SheetSample { ActionSheetBody(sampleActions(), {}, "Harbour at dawn", null) }

/** A sheet that stays open: rows on a card, some of them switches. */
@Composable
private fun ActionGroupSamples() = SheetSample {
    var subtitles by remember { mutableStateOf(true) }
    InfoSheetBody("Download", listOf(VelaAction("Download", AppIcons.download) {}), "Harbour at dawn") {
        VelaActionGroup(listOf(VelaAction("Subtitles", AppIcons.captions, "Kept for watching offline", checked = subtitles) { subtitles = !subtitles }, VelaAction("Watch later", AppIcons.watchLater, selected = true) {}))
    }
}

@Composable
private fun sampleGroups() = listOf(
    listOf(VelaAction("Save to playlist", AppIcons.save, page = VelaActionPage("Save to playlist", emptyList())), VelaAction("Share", AppIcons.share), VelaAction("Mark as watched", AppIcons.check)),
    listOf(VelaAction("Salt & Rope", supporting = "1.2M subscribers", avatar = VelaAvatar(null)), VelaAction("Not interested", AppIcons.close), VelaAction("Block channel", AppIcons.shield, "Left out of lists and search too", destructive = true)),
)

/** The sheet on a phone, the menu on a desktop. */
@Composable
private fun ItemMenuSamples() {
    val quick = listOf(VelaAction("Play next", AppIcons.skipNext), VelaAction("Add to queue", AppIcons.playlist, short = "Queue"), VelaAction("In Watch later", AppIcons.watchLater, short = "Watch later", selected = true), VelaAction("Download", AppIcons.download))
    if (com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer) Surface(Modifier.width(VelaTheme.styles.menu.width).heightIn(max = SAMPLE_MAX), VelaTheme.styles.menu.shape, VelaTheme.surfaces.floating, border = VelaTheme.cardBorder, shadowElevation = VelaTheme.styles.menu.shadow) {
        MenuCardBody(listOf(quick) + sampleGroups(), {}, null, null)
    } else Surface(Modifier.heightIn(max = SAMPLE_MAX), shape = VelaTheme.styles.sheet.shape, color = VelaTheme.surfaces.floating, border = VelaTheme.cardBorder) {
        Column { SheetHandle(); ItemSheetBody(emptyList(), {}, {}, quick, sampleGroups(), VelaTheme.styles.sheet.padding) { VelaVideoSubject(sampleVideos[0]) } }
    }
}

@Composable
private fun MenuSamples() = Surface(shape = VelaTheme.styles.menu.shape, color = VelaTheme.surfaces.floating, border = VelaTheme.cardBorder, shadowElevation = VelaTheme.styles.menu.shadow) {
    Column(Modifier.widthIn(max = 260.dp).padding(vertical = VelaTheme.spacing.sm)) { MenuBody(listOf(VelaAction("Newest first", selected = true) {}, VelaAction("Oldest first") {}, VelaAction("Most watched", enabled = false) {}), {}) }
}

@Composable
private fun ToastSamples() = Stack {
    VelaToast("Saved to Evening talks", icon = AppIcons.check)
    VelaToast("Removed from history", action = VelaAction("Undo") {}, onDismiss = {})
}

@Composable
private fun TooltipSamples() = Surface(shape = VelaTheme.styles.tooltip.shape, color = VelaTheme.surfaces.floating, border = VelaTheme.cardBorder, shadowElevation = VelaTheme.styles.tooltip.shadow) {
    Box(Modifier.padding(horizontal = VelaTheme.spacing.smd)) { TooltipBody("Skips the parts that other viewers marked as sponsored.", "SponsorBlock") }
}

@Composable
private fun EmptySamples() = EmptyState("Videos you save appear here, on this device only.", title = "Nothing saved yet", icon = AppIcons.save, actionLabel = "Find videos", onAction = {})

@Composable
private fun ErrorSamples() = ErrorState("The video list could not be loaded. Check your connection.", {}, title = "No connection")

@Composable
private fun LoadingSamples() = LoadingState(message = "Looking for new videos")

@Composable
private fun FacesSamples() = VelaFaces(
    listOf("Salt & Rope", "Small Kitchen", "Field Notes", "Far Trails", "Bakehouse", "Clay & Fire").mapIndexed { i, n -> VelaFace("$i", n, null, marked = i < 2) }, {}, end = VelaAction("All", AppIcons.subscriptions) {}, tag = "sample.faces", // names are cut: they are whole in the menu
)

@Composable
private fun PageTitleSamples() = VelaPageTitle("Subscriptions") { VelaRoundButton(AppIcons.refresh, "Refresh", {}, size = VelaTheme.styles.target) }

/** A sheet that is filled in: the main button is on the right, under the thumb. */
@Composable
private fun FormSheetSamples() = SheetSample {
    InfoSheetBody("Edit group", listOf(VelaAction("Save") {}, VelaAction("Delete group", destructive = true) {}), form = true) {
        VelaTextField("On the water", {}, "Name")
        VelaCheckRow("Salt & Rope", true, {}); VelaCheckRow("Harbour Radio", false, {})
    }
}

@Composable
private fun NoticeSamples() = Stack {
    VelaNotice("3 channels could not be checked", action = VelaAction("Try again") {})
    VelaNotice("Getting your channels from YouTube", busy = true)
    VelaDividerLabel("You are up to date", icon = AppIcons.check)
}
