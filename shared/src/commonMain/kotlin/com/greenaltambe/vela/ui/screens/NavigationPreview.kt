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
import androidx.compose.runtime.Composable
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
import com.greenaltambe.vela.ui.components.navEntries
import com.greenaltambe.vela.ui.designsystem.PlayedLine
import com.greenaltambe.vela.ui.designsystem.SideBarLink
import com.greenaltambe.vela.ui.designsystem.VelaBottomBar
import com.greenaltambe.vela.ui.designsystem.VelaMiniPlayerContent
import com.greenaltambe.vela.ui.designsystem.VelaSideBar
import com.greenaltambe.vela.ui.designsystem.rememberMiniPlayerSize
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.holdsClicks
import com.greenaltambe.vela.ui.player.rememberFloatingMini
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.floatingShadow

/**
 * The navigation as the settings have it now, made of the real parts over an empty page: the bottom bar, or the side bar on a wide window, and the
 * minimised video. Only to look at: nothing in it can be pressed, and a screen reader hears one sentence.
 */
@Composable
fun NavigationPreview(nav: NavConfig, services: AppServices, modifier: Modifier = Modifier) {
    val wide = LocalWindowSize.current != WindowSizeClass.COMPACT
    val shape = VelaTheme.styles.card.shape
    val space = VelaTheme.spacing
    Box(
        modifier.fillMaxWidth().padding(vertical = space.sm).height(if (wide) 320.dp else 236.dp).clip(shape).background(VelaTheme.surfaces.page).border(VelaTheme.cardBorder, shape)
            .focusProperties { canFocus = false }.consumeWindowInsets(WindowInsets.safeDrawing)
            .clearAndSetSemantics { testTag = "customize.nav.preview"; contentDescription = "Preview of the navigation" },
    ) {
        val window = rememberFloatingMini(services)
        if (wide) Row(Modifier.fillMaxSize()) {
            VelaSideBar(
                navEntries(nav.tabs), nav.tabs.first(), nav.railCollapsed, {}, showLabels = nav.showLabels, animateIcons = false,
                library = if (nav.sideLibrary) listOf(SideBarLink("history", "History", AppIcons.history) {}, SideBarLink("later", "Watch later", AppIcons.watchLater) {}) else emptyList(),
                footer = SideBarLink("settings", "Settings", AppIcons.settings) {},
            )
            Box(Modifier.weight(1f)) {
                EmptyPage()
                if (window) PreviewWindow() else PreviewCard(Modifier.align(Alignment.BottomCenter).padding(bottom = VelaTheme.styles.miniBar.margin))
            }
        } else {
            EmptyPage()
            Column(Modifier.align(Alignment.BottomCenter)) {
                if (!window) PreviewCard(Modifier.padding(bottom = VelaTheme.styles.miniBar.gap))
                VelaBottomBar(
                    navEntries(nav.barTabs), nav.barTabs.first(), {}, showLabels = nav.showLabels, animateIcons = false, floating = nav.floatingBar,
                    detached = nav.detached?.let { navEntries(listOf<NavTab>(it)).single() }, translucent = nav.translucentBar,
                )
            }
            if (window) PreviewWindow(Modifier.padding(bottom = VelaTheme.styles.bottomBar.height + if (nav.floatingBar) VelaTheme.styles.bottomBar.margin else 0.dp))
        }
        Box(Modifier.matchParentSize().holdsClicks())
    }
}

/** Two rows of videos that have not loaded. */
@Composable
private fun EmptyPage() {
    val space = VelaTheme.spacing
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(Modifier.fillMaxWidth().padding(com.greenaltambe.vela.ui.theme.Spacing.gutter), verticalArrangement = Arrangement.spacedBy(space.md)) {
        repeat(2) {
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
