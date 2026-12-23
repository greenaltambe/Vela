package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.greenaltambe.vela.auth.HomeChip
import com.greenaltambe.vela.auth.HomeChipKind
import com.greenaltambe.vela.home.HomeFilter
import com.greenaltambe.vela.ui.components.CardExtras
import com.greenaltambe.vela.ui.designsystem.SampleMenu
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaSectionHeader
import com.greenaltambe.vela.ui.designsystem.VelaVideoCard
import com.greenaltambe.vela.ui.designsystem.VelaVideoListItem
import com.greenaltambe.vela.ui.designsystem.VelaVideoShelf
import com.greenaltambe.vela.ui.designsystem.sampleVideos
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.theme.AppTheme
import com.greenaltambe.vela.ui.theme.Appearance
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme

private const val NIGHT = 0x20

@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = NIGHT)
@Preview(name = "Large text", widthDp = 360, heightDp = 720, fontScale = 2f)
private annotation class HomePreviewSizes

@HomePreviewSizes @Composable private fun HomeReadyPreview() = HomeSample(ListState.Ready)
@HomePreviewSizes @Composable private fun HomeLoadingPreview() = HomeSample(ListState.Loading)
@HomePreviewSizes @Composable private fun HomeEmptyPreview() = HomeSample(ListState.Empty("Your account has no recommendations yet.", "Browse Explore") {})
@HomePreviewSizes @Composable private fun HomeErrorPreview() = HomeSample(ListState.Error("Your feed could not be loaded right now.") {})
@HomePreviewSizes @Composable private fun HomeSignedOutPreview() = HomeSample(ListState.Ready, signedIn = false)

@Preview(name = "Desktop", widthDp = 1000, heightDp = 720)
@Preview(name = "Desktop, dark", widthDp = 1000, heightDp = 720, uiMode = NIGHT)
@Composable private fun HomeDesktopPreview() = HomeSample(ListState.Ready, desktop = true)

/** Home as it is put together in [HomeScreen], from its own parts and invented videos, without the app behind it. Not part of the app: previews and a test draw it. */
@Composable
fun HomeSample(state: ListState, signedIn: Boolean = true, desktop: Boolean = false, dark: Boolean = isSystemInDarkTheme()) = CompositionLocalProvider(
    LocalVelaPlatform provides if (desktop) VelaPlatform.DESKTOP else VelaPlatform.ANDROID, LocalWindowSize provides if (desktop) WindowSizeClass.EXPANDED else WindowSizeClass.COMPACT,
) {
    AppTheme(Appearance(), dark) {
        Column(Modifier.fillMaxSize()) {
            Text("Home", Modifier.padding(horizontal = Spacing.gutter, vertical = VelaTheme.spacing.sm).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            val chips = listOf("All" to HomeChipKind.ALL, "Sailing" to HomeChipKind.TOPIC, "Cooking" to HomeChipKind.TOPIC, "Live" to HomeChipKind.TOPIC).map { (label, kind) -> HomeChip(label, label, kind == HomeChipKind.ALL, kind) }
            HomeChips(chips, null, {}, signedIn, HomeFilter.ALL, {}, emptySet(), own = OwnFeedChips(emptyList(), null, {}, {}, {}))
            val started = Injection(0, "continue") { VelaVideoShelf("Continue watching", sampleVideos.take(2), {}, onSeeAll = {}, extras = { CardExtras(watched = 0.4f) }, left = { "11 min left" }, menu = { SampleMenu() }) }
            val next = if (signedIn) Injection(0, "title") { VelaSectionHeader("For you") } else Injection(0, "signin") { SignInCard({}, {}) }
            val problem = state is ListState.Error || state is ListState.Empty
            VideoList(
                if (signedIn && state == ListState.Ready) (0..2).flatMap { n -> sampleVideos.map { it.copy(id = it.id + n) } } else emptyList(), state, if (problem) listOf(started) else listOf(started, next),
                useGrid = desktop, rememberLazyGridState(), rememberLazyListState(), Modifier, "home.sample", null, null, 3, VelaAction("Browse Explore") {}, null, null,
            ) { v, m -> if (desktop) VelaVideoCard(v, {}, m) { SampleMenu() } else VelaVideoListItem(v, {}, m) { SampleMenu() } }
        }
    }
}
