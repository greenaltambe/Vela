package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.core.settings.title
import com.greenaltambe.vela.ui.components.DesktopTopBar
import com.greenaltambe.vela.ui.components.VelaTopBar
import com.greenaltambe.vela.ui.components.navEntries
import com.greenaltambe.vela.ui.designsystem.PlayedLine
import com.greenaltambe.vela.ui.designsystem.SideBarLink
import com.greenaltambe.vela.ui.designsystem.VelaBottomBar
import com.greenaltambe.vela.ui.designsystem.VelaMiniPlayerContent
import com.greenaltambe.vela.ui.designsystem.VelaSideBar
import com.greenaltambe.vela.ui.designsystem.rememberMiniPlayerSize
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.look.LocalAnimationsActive
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.frostedArea
import com.greenaltambe.vela.ui.nav.holdsClicks
import com.greenaltambe.vela.ui.nav.recordsBackdrop
import com.greenaltambe.vela.ui.nav.rememberBarBackdrop
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.backdropBlurSupported
import com.greenaltambe.vela.ui.player.rememberFloatingMini
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.floatingShadow
import kotlinx.coroutines.delay

/**
 * The navigation as the settings have it now, made of the real parts over an empty page: the top bar, the bottom bar or, on a wide window, the side bar, and
 * the minimised video. While the icons are animated the chosen button changes by itself, which is what the animation is about. Only to look at: nothing in
 * it can be pressed, and a screen reader hears one sentence.
 */
@Composable
fun NavigationPreview(nav: NavConfig, services: AppServices, modifier: Modifier = Modifier) {
    val wide = LocalWindowSize.current != WindowSizeClass.COMPACT
    val computer = LocalVelaPlatform.current.pointer
    val shape = VelaTheme.styles.card.shape
    val space = VelaTheme.spacing
    // The first two pages take turns, the one Vela opens on first.
    val pages = remember(nav.bottom, nav.opening) { (listOf(nav.opening) + nav.bottom).distinct().filter { it in nav.bottom && it != NavTab.SEARCH && it != NavTab.NOTIFICATIONS }.take(2) }
    var turn by remember(pages) { mutableStateOf(0) }
    val moving = nav.animateIcons && pages.size > 1 && !LocalMotion.current.reduced && LocalAnimationsActive.current
    LaunchedEffect(pages, moving) { turn = 0; while (moving) { delay(TURN_MS); turn = 1 - turn } }
    val chosen = pages.getOrNull(turn)
    val blurOk = remember { backdropBlurSupported() }
    val backdrop = rememberBarBackdrop()
    val behind = if (blurOk && nav.translucentBar) backdrop else null
    // The page starts below a solid top bar and runs under a see-through one.
    val page: @Composable (Modifier) -> Unit = { m -> Box(Modifier.fillMaxSize().then(if (behind != null) Modifier.recordsBackdrop(behind) else Modifier)) { EmptyPage(m) } }
    val avatar: @Composable () -> Unit = { Box(Modifier.size(VelaTheme.styles.target), contentAlignment = Alignment.Center) { Box(Modifier.size(VelaTheme.styles.topBar.avatar).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)) } }
    val underTop = Modifier.padding(top = VelaTheme.styles.topBar.height)
    val topLook = @Composable { if (nav.translucentBar) Modifier.frostedArea(behind, MaterialTheme.colorScheme.surface, edge = VelaTheme.surfaces.cardOutline, edgeAtBottom = true) else Modifier }
    val top: @Composable () -> Unit = {
        if (wide && computer) Box(topLook()) {
            DesktopTopBar({}, {}, null, showSearch = true, onSearch = {}, buttons = navEntries(nav.top), chosen = null, onButton = {}, profile = avatar, translucent = nav.translucentBar)
        } else Box(topLook()) { VelaTopBar(chosen?.title ?: "Vela", buttons = navEntries(nav.top), profile = avatar, translucent = nav.translucentBar) }
    }
    Box(
        modifier.fillMaxWidth().padding(vertical = space.sm).height(if (wide) 400.dp else 300.dp).clip(shape).background(VelaTheme.surfaces.page).border(VelaTheme.cardBorder, shape)
            .focusProperties { canFocus = false }.consumeWindowInsets(WindowInsets.safeDrawing)
            .clearAndSetSemantics { testTag = "customize.nav.preview"; contentDescription = "Preview of the navigation" },
    ) {
        val window = rememberFloatingMini(services)
        // A blur must not be added to a bar that is on screen already: see VelaBottomBar.
        key(nav.translucentBar) {
            if (wide) Column(Modifier.fillMaxSize()) {
                if (computer) top()
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    VelaSideBar(
                        navEntries(nav.bottom), chosen, nav.railCollapsed, {}, showLabels = nav.showLabels, animateIcons = nav.animateIcons,
                        library = if (nav.sideLibrary) listOf(SideBarLink("history", "History", AppIcons.history) {}, SideBarLink("later", "Watch later", AppIcons.watchLater) {}) else emptyList(),
                        footer = SideBarLink("settings", "Settings", AppIcons.settings) {},
                    )
                    Box(Modifier.weight(1f)) {
                        page(if (computer) Modifier else underTop)
                        if (!computer) top()
                        if (window) PreviewWindow() else PreviewCard(Modifier.align(Alignment.BottomCenter).padding(bottom = VelaTheme.styles.miniBar.margin))
                    }
                }
            } else {
                page(underTop)
                top()
                Column(Modifier.align(Alignment.BottomCenter)) {
                    if (!window) PreviewCard(Modifier.padding(bottom = VelaTheme.styles.miniBar.gap))
                    VelaBottomBar(
                        navEntries(nav.barTabs), chosen, {}, showLabels = nav.showLabels, animateIcons = nav.animateIcons, floating = nav.floatingBar,
                        detached = nav.detached?.let { navEntries(listOf<NavTab>(it)).single() }, translucent = nav.translucentBar, backdrop = behind,
                    )
                }
                if (window) PreviewWindow(Modifier.padding(bottom = VelaTheme.styles.bottomBar.height + if (nav.floatingBar) VelaTheme.styles.bottomBar.margin else 0.dp))
            }
        }
        Box(Modifier.matchParentSize().holdsClicks())
    }
}

/** How long the preview stays on one button. */
private const val TURN_MS = 2_000L

/** Rows of videos that have not loaded. */
@Composable
private fun EmptyPage(modifier: Modifier = Modifier) {
    val space = VelaTheme.spacing
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier.fillMaxWidth().padding(com.greenaltambe.vela.ui.theme.Spacing.gutter), verticalArrangement = Arrangement.spacedBy(space.md)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(space.smd)) {
                Box(Modifier.width(144.dp).aspectRatio(16f / 9f).clip(VelaTheme.styles.video.shape).background(fill))
                Column(Modifier.weight(1f).padding(top = space.xs), verticalArrangement = Arrangement.spacedBy(space.sm)) {
                    Box(Modifier.fillMaxWidth().height(12.dp).clip(MaterialTheme.shapes.extraSmall).background(fill))
                    Box(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(MaterialTheme.shapes.extraSmall).background(fill))
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(modifier: Modifier) {
    val s = VelaTheme.styles.miniBar
    val size = rememberMiniPlayerSize()
    Box(modifier.padding(horizontal = s.margin).fillMaxWidth().floatingShadow(s.shadow, s.shape).clip(s.shape).background(VelaTheme.surfaces.floating)) {
        Box(Modifier.matchParentSize().border(VelaTheme.cardBorder, s.shape))
        Box(Modifier.align(Alignment.CenterStart).padding(start = s.padding).size(size.picture).clip(RoundedCornerShape(s.pictureRadius)).background(MaterialTheme.colorScheme.primaryContainer))
        VelaMiniPlayerContent("Minimised video", "Channel", playing = true, progress = { 0.4f }, {}, {}, {}, size = size)
    }
}

@Composable
private fun BoxScope.PreviewWindow(modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.floatingVideo
    Box(modifier.align(Alignment.BottomEnd).padding(s.margin).width(144.dp).aspectRatio(16f / 9f).floatingShadow(s.shadow, s.shape).background(MaterialTheme.colorScheme.primaryContainer)) {
        PlayedLine({ 0.4f }, MaterialTheme.colorScheme.outlineVariant, Modifier.align(Alignment.BottomStart))
    }
}
