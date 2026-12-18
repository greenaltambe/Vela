package com.greenaltambe.vela.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.sortPlaylists
import com.greenaltambe.vela.ui.designsystem.SideBarLink
import com.greenaltambe.vela.ui.screens.playlistRevision
import com.greenaltambe.vela.ui.theme.AppIcons

/** The library's pages and the active account's playlists as rows of the side bar, in the order the Library page has them. */
@Composable
fun rememberSideLinks(services: AppServices, navigator: Navigator, route: Route): List<SideBarLink> {
    val playlistsChanged = playlistRevision(services)
    val settingsChanged by services.settings.revision.collectAsState()
    val account by services.accounts.active.collectAsState()
    val playlists = remember(playlistsChanged, settingsChanged, account.id) { sortPlaylists(services.playlists.all(), services.settings.resolve(Settings.libraryPlaylistOrder)) }
    // On the page already, a click only puts an open video away.
    fun open(to: Route): () -> Unit = { if (navigator.baseRoute == to) navigator.push(to) else { navigator.selectTab(Route.Library); navigator.push(to) } }
    return buildList {
        add(SideBarLink("history", "History", AppIcons.history, route == Route.History, open(Route.History)))
        if (services.downloads != null) add(SideBarLink("downloads", "Downloads", AppIcons.download, route == Route.Downloads, open(Route.Downloads)))
        playlists.forEach { p -> add(SideBarLink("playlist.${p.id}", p.name, if (p.isWatchLater) AppIcons.watchLater else AppIcons.playlist, (route as? Route.Playlist)?.id == p.id, open(Route.Playlist(p.id)))) }
    }
}
