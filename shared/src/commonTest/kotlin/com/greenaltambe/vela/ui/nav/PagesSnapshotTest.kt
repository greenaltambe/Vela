package com.greenaltambe.vela.ui.nav

import com.greenaltambe.vela.extractor.VideoSummary
import kotlin.test.*

class PagesSnapshotTest {
    private val video = VideoSummary("v1", "A video", "UC1", "Chan")

    @Test fun everyPageComesBackAsItWas() {
        val pages = listOf(
            Route.Home, Route.Subscriptions, Route.Library, Route.Explore, Route.Settings, Route.History, Route.Notifications, Route.ManageSubscriptions, Route.Diagnostics, Route.Accounts,
            Route.AccountActivity, Route.Health, Route.Backup, Route.Sync, Route.DownloadRules, Route.Blocklist, Route.WatchStats, Route.Downloads, Route.Customize,
            Route.Search("a \"quoted\" word, [and] \u0928\u092E\u0938\u094D\u0924\u0947\n", edit = true), Route.ChannelPlaylist("PL1", "List\tone"), Route.Channel("UC1", "Chan", "v1"), Route.ChannelLink("@chan", "https://example.invalid/@chan"),
            Route.Playlist(7), Route.HomeShelf("CONTINUE"), Route.SettingsPage("playback"), Route.CustomizePage("icons"),
        )
        for (p in pages) assertEquals(listOf(Route.Home, p), PagesSnapshot.decode(PagesSnapshot.encode(listOf(Route.Home, p))), "$p")
        assertEquals(listOf<Route>(Route.SettingsPage("playback")), PagesSnapshot.decode(PagesSnapshot.encode(listOf(Route.SettingsPage("playback", highlight = "x")))))
    }

    @Test fun nothingThatWouldStartPlayingIsKeptAndBackStillLeadsHome() {
        assertEquals(listOf(Route.Library, Route.History), PagesSnapshot.decode(PagesSnapshot.encode(listOf(Route.Library, Route.History, Route.Video(video), Route.ShortsPlayer(video)))))
        assertEquals(listOf<Route>(Route.Home), PagesSnapshot.decode(PagesSnapshot.encode(listOf(Route.Shorts))))
        assertEquals(listOf(Route.Home, Route.Channel("UC1", "Chan")), PagesSnapshot.decode(PagesSnapshot.encode(listOf(Route.Shorts, Route.Channel("UC1", "Chan")))))
    }

    @Test fun aNewStartGoesBackToThePagesOnceAndPlaysNothing() {
        val before = Navigator().apply { selectTab(Route.Library); push(Route.Playlist(7)); push(Route.Channel("UC1", "Chan")); push(Route.Video(video)) }
        val after = Navigator().apply { restorePages(assertNotNull(before.savePages())) }
        assertEquals(Route.Channel("UC1", "Chan"), after.current); assertNull(after.nowPlaying)
        assertTrue(after.back()); assertEquals(Route.Playlist(7), after.current)
        after.restorePages(PagesSnapshot.encode(listOf(Route.Settings, Route.Backup)))
        assertEquals(Route.Playlist(7), after.current, "a page stack in use is left alone")
        // Home was hidden meanwhile.
        val hidden = Navigator().apply { homeStandIn = Route.Subscriptions; restorePages(PagesSnapshot.encode(listOf(Route.Home, Route.History))) }
        assertTrue(hidden.back()); assertEquals(Route.Subscriptions, hidden.current)
    }

    @Test fun pagesVisitedInIncognitoAreNeverSaved() {
        val n = Navigator().apply { push(Route.Search("secret")); touchedIncognito = true }
        assertNull(n.savePages())
        n.leaveIncognito()
        assertFalse("secret" in assertNotNull(n.savePages()))
    }

    @Test fun brokenOrUnknownTextIsHarmlessAndALongStackIsCut() {
        for (raw in listOf("", "x", "{}", "[1]", "[[]]", """[["playlist","x"]]""", """[["search"]]""", """[["fromTheFuture","1"]]""")) assertEquals(emptyList(), PagesSnapshot.decode(raw), raw)
        assertEquals(Route.Home, Navigator().apply { restorePages("x") }.current)
        val long = PagesSnapshot.decode(PagesSnapshot.encode(listOf(Route.Library) + (1L..50L).map { Route.Playlist(it) }))
        assertEquals(20, long.size); assertEquals(Route.Library, long.first()); assertEquals(Route.Playlist(50), long.last())
    }

    @Test fun aVideoIsNeverAPageOfTheStack() {
        val other = video.copy(id = "other")
        val n = Navigator().apply { push(Route.History); push(Route.Video(video)); push(Route.Video(other)) }
        assertEquals(Route.History, n.current)
        assertEquals(video, n.playPrevious())
        assertEquals(Route.History, n.current); assertEquals(video, n.nowPlaying)
        n.replace(Route.Video(other)); n.expandNowPlaying()
        assertEquals(Route.History, n.current); assertEquals(Route.Home, n.previous)
    }
}
