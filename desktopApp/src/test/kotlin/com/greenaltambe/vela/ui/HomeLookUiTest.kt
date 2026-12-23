@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoChannel
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/** Home as docs/DESIGN_BRIEF.md draws it, with invented videos and drawn pictures: phone and desktop, light, dark, large text, and every state. */
class HomeLookUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))

    private fun picture(i: Int) = DrawnPictures.video(i)

    private val titles = listOf(
        "Learning to sail in a week" to "Salt & Rope", "One pot tomato soup" to "Small Kitchen", "Why cities hum at night" to "Field Notes", "Crossing the red desert on foot" to "Far Trails",
        "Knots every sailor needs" to "Salt & Rope", "Bread without a scale" to "Small Kitchen", "The last night train" to "Field Notes", "A map made by walking" to "Far Trails",
    )
    private val art = listOf(1, 2, 3, 0)
    private fun video(prefix: String, i: Int, short: Boolean = false): VideoSummary {
        val (title, channel) = titles[i % titles.size]
        return VideoSummary(
            "$prefix$i", title, "UC${i % 4}", channel, picture(art[i % 4]), listOf(1082L, 581L, 1880L, 2530L)[i % 4], 12_400L * (i + 1) * (i + 3),
            uploadedAt = Clock.System.now() - (2 + i * 17).hours, isShort = short,
        )
    }

    private inner class Reads(val home: HomePage?) : AccountReads {
        override suspend fun home(chip: String?, continuation: String?) = home
        override suspend fun recommended(): List<VideoSummary>? = null
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
    }
    private val chips = listOf("All" to HomeChipKind.ALL, "Sailing" to HomeChipKind.TOPIC, "Cooking" to HomeChipKind.TOPIC, "Cities" to HomeChipKind.TOPIC, "Live" to HomeChipKind.TOPIC).map { (l, k) -> HomeChip(l, l.lowercase(), k == HomeChipKind.ALL, k) }
    private val feed = HomePage(
        List(24) { video("f", it) }, null, chips,
        groups = listOf(FeedGroup(FeedGroupKind.SHORTS, "Shorts", null, List(8) { video("s", it, short = true) }, "f4"), FeedGroup(FeedGroupKind.SUGGESTED, "More about the sea", null, List(8) { video("g", it) }, "f11")),
    )

    private class Look(val name: String, val width: Int, val height: Int, val platform: VelaPlatform, val dark: Boolean = false, val font: Float = 1f, val density: LayoutDensity = LayoutDensity.COMFORTABLE)
    private val phone = Look("phone-light", 360, 760, VelaPlatform.ANDROID)
    private val desktop = Look("desktop-light", 1200, 760, VelaPlatform.DESKTOP)

    private fun home(look: Look, reads: AccountReads, signedIn: Boolean = true, downloads: Boolean = false, extractor: com.greenaltambe.vela.extractor.Extractor? = null, prepare: (Fixture) -> Unit = {}, then: DesktopComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(look.width, look.height) {
        val f = buildFixture(withDownloads = downloads, reads = reads, extractorOverride = extractor)
        if (signedIn) f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
        f.settings.set(LookSettings.theme, if (look.dark) ThemeMode.DARK else ThemeMode.LIGHT); f.settings.set(LookSettings.layoutDensity, look.density)
        prepare(f)
        setContent {
            CompositionLocalProvider(LocalVelaPlatform provides look.platform, LocalDensity provides Density(LocalDensity.current.density, look.font)) { AppUnderTest(f) }
        }
        waitForIdle(); then(f)
    }
    /** Two half-watched videos, so Home has its Continue watching. */
    private fun watched(f: Fixture) {
        val history = com.greenaltambe.vela.data.SqlDelightWatchHistoryRepository(f.services.database)
        for ((id, part) in listOf(2 to 0.6f, 3 to 0.35f)) video("w", id).let { v ->
            history.begin(f.services.accounts.active.value.id, v.id, v.channelId, v.title, Clock.System.now() - id.hours * -1 - 9.hours, (v.durationSeconds!! * 1000 * part).toLong(), v.durationSeconds!! * 1000, 60_000)
        }
    }
    private fun DesktopComposeUiTest.settle() { repeat(6) { Thread.sleep(60); mainClock.advanceTimeBy(400); waitForIdle() } }

    /** The watch history keeps no picture address, so its cards ask YouTube by video id: here that gets the drawn ones. */
    private fun drawnPictures() = coil3.SingletonImageLoader.setUnsafe { context ->
        coil3.ImageLoader.Builder(context).components {
            add(coil3.map.Mapper<String, coil3.Uri> { address, _ -> Regex("vi/w(\\d+)/").find(address)?.let { picture(art[it.groupValues[1].toInt() % 4]) }?.let { coil3.Uri(scheme = "file", path = it.removePrefix("file:")) } })
        }.build()
    }

    @Test fun screenshots() {
        picturesOnly()
        drawnPictures()
        val looks = listOf(
            phone, Look("phone-dark", 360, 760, VelaPlatform.ANDROID, dark = true), Look("phone-large-text", 360, 760, VelaPlatform.ANDROID, font = 2f), Look("phone-compact", 360, 760, VelaPlatform.ANDROID, density = LayoutDensity.COMPACT),
            desktop, Look("desktop-dark", 1200, 760, VelaPlatform.DESKTOP, dark = true), Look("tablet-light", 800, 1000, VelaPlatform.ANDROID),
        )
        for (l in looks) home(l, Reads(feed), prepare = ::watched) {
            settle(); screenshot("home/${l.name}")
            onNodeWithTag("home.list").performScrollToIndex(6); settle(); screenshot("home/${l.name}-scrolled")
        }
        for (l in listOf(phone, desktop)) {
            home(l, Reads(null)) { settle(); screenshot("home/${l.name}-error") }
            home(l, Reads(HomePage(emptyList(), null))) { settle(); screenshot("home/${l.name}-empty") }
            home(l, Reads(null), signedIn = false, prepare = ::watched) { settle(); screenshot("home/${l.name}-signed-out") }
            home(l, object : AccountReads by Reads(feed) { override suspend fun home(chip: String?, continuation: String?): HomePage? = kotlinx.coroutines.awaitCancellation() }, prepare = ::watched) { mainClock.advanceTimeBy(300); screenshot("home/${l.name}-loading") }
        }
    }

    private fun DesktopComposeUiTest.box(tag: String, i: Int = 0) = onAllNodesWithTag(tag, useUnmergedTree = true)[i].fetchSemanticsNode().boundsInRoot
    private fun DesktopComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun aPhoneListsTheFeedAsRowsUnderItsNameAndContinueWatchingAsLargeCards() = home(phone, Reads(feed), prepare = ::watched) {
        settle()
        val large = onAllNodes(hasTestTag("card.thumbnail") and hasAnyAncestor(hasTestTag("home.continueWatching")), useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        assertTrue(large.width > 250, "a large picture: $large")
        val title = box("home.feedTitle")
        val row = onAllNodes(hasTestTag("component.video_card") and hasText("Learning to sail in a week"), useUnmergedTree = false).fetchSemanticsNodes().first { it.boundsInRoot.top > title.top }.boundsInRoot
        assertTrue(large.bottom < title.top && title.bottom <= row.top + 1 && row.height < 130, "continue, name, rows: $large $title $row")
        onNodeWithText("For you").assert(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        onNodeWithText("Continue watching").assert(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Heading))
    }

    @Test fun theFeedHasNoNameOfItsOwnWhereNothingStandsAboveItOrAChipIsOpen() {
        home(phone, Reads(feed)) { settle(); assertFalse(has("home.feedTitle")) }
        home(phone, Reads(feed), prepare = ::watched) {
            settle(); assertTrue(has("home.feedTitle"))
            onNodeWithTag("home.filter").performClick(); onNodeWithTag("home.filter.UNWATCHED").performClick(); settle()
            assertFalse(has("home.feedTitle")); assertFalse(has("home.continueWatching"))
        }
    }

    /** M11 of docs/UI_AUDIT.md: YouTube puts its Shorts after the fifth video, which would leave two alone in a row of three. */
    @Test fun onADesktopARowOfVideosIsFullBeforeABlockStarts() = home(desktop, Reads(feed)) {
        settle(); onNodeWithTag("home.list").performScrollToIndex(6); settle()
        val shorts = onNodeWithText("Shorts", useUnmergedTree = true).let { onAllNodesWithTag("home.group.s0", useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot }
        val above = onAllNodes(hasTestTag("component.video_card"), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.filter { it.bottom <= shorts.top + 1 }
        assertEquals(3, above.count { it.top == above.maxOf { b -> b.top } }, "the row before the Shorts: $above")
    }

    @Test fun theDesktopPageNamesItselfAndThePhoneLeavesThatToTheBar() {
        home(desktop, Reads(feed)) { assertTrue(has("home.title")) }
        home(phone, Reads(feed)) { assertFalse(has("home.title")) }
    }

    @Test fun aFailedFeedOffersRetryAndExploreTogether() = home(phone, Reads(null)) { f ->
        settle(); onNodeWithTag("error").assertIsDisplayed(); onNodeWithTag("error.retry").assertIsDisplayed()
        onNodeWithTag("home.explore").performClick(); waitForIdle()
        assertEquals(Route.Explore, f.navigator.current)
    }

    @Test fun theChannelIsALinkWithAMouseAndInTheMenuWithAFinger() {
        home(desktop, Reads(feed)) { f ->
            settle(); onAllNodesWithTag("card.channel", useUnmergedTree = true)[0].performClick(); waitForIdle()
            assertTrue(f.navigator.current is Route.Channel, "${f.navigator.current}")
        }
        home(phone, Reads(feed)) { f ->
            settle(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); waitForIdle()
            onNodeWithTag("video.menu.channel").performScrollTo().performClick(); waitForIdle()
            assertEquals("UC0", (f.navigator.current as? Route.Channel)?.id)
        }
    }

    @Test fun atTwiceTheTextSizeTheTitlesKeepTheirRoomAndNothingLeavesTheScreen() = home(Look("large", 320, 900, VelaPlatform.ANDROID, font = 2f), Reads(feed), prepare = ::watched) {
        settle(); onNodeWithTag("home.list").performScrollToIndex(3); settle()
        for (n in onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().filter { it.boundsInRoot.left < 320 && it.boundsInRoot.width > 0 }) assertTrue(n.size.width <= 320)
        val row = onAllNodes(hasTestTag("card.title") and !hasAnyAncestor(hasTestTag("home.continueWatching")), useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        assertTrue(row.right <= 320, "$row")
    }

    /** The highlight of a held row is the card's own box: the picture has the same room above and below it, whatever the text's height. */
    @Test fun theHighlightIsEvenAroundARowsPicture() {
        for (font in listOf(1f, 1.3f, 2f)) for (width in listOf(320, 360, 412)) home(Look("row", width, 900, VelaPlatform.ANDROID, font = font), Reads(feed)) {
            settle()
            val cards = onAllNodesWithTag("component.video_card", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.filter { it.bottom < 800 }
            val pictures = onAllNodesWithTag("card.thumbnail", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
            assertTrue(cards.size >= 2)
            for ((card, picture) in cards.zip(pictures)) {
                val above = picture.top - card.top; val below = card.bottom - picture.bottom
                assertTrue(kotlin.math.abs(above - below) <= 1.5f, "$width dp, text x$font: $above above, $below below")
                if (font == 1f && width >= 360) assertTrue(above <= 8f, "$width dp: as tall as the text, $above above")
            }
        }
    }

    /** With touch the dots end as far from the right edge as the picture starts from the left, in a row and in a shelf's card, and their highlight stays on the screen. */
    @Test fun theThreeDotsStandInLineWithThePicture() {
        for (platform in VelaPlatform.entries.filter { !it.pointer }) for (font in listOf(1f, 2f)) home(Look("dots", 360, 900, platform, font = font), Reads(feed), prepare = ::watched) {
            settle()
            fun check(where: String) {
                fun all(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
                // Whole cards only: one that is cut by the window has no right edge to measure.
                val whole = all("component.video_card").filter { it.right < 359f && it.bottom < 800f }
                var seen = 0
                for (card in whole) {
                    val picture = all("card.thumbnail").firstOrNull { card.contains(it.center) } ?: continue; val menu = all("video.menu").firstOrNull { card.contains(it.centerLeft + Offset(4f, 0f)) } ?: continue
                    val dots = menu.right - 16f + 20f * 4f / 24f / 2f // a 32 dp circle at the target's end, a 20 dp icon
                    assertEquals(picture.left - card.left, card.right - dots, 1f, "$where, $platform, text x$font")
                    assertTrue(menu.right <= 360f, "the highlight ends at ${menu.right}"); seen++
                }
                assertTrue(seen > 0, where)
            }
            check("shelf and rows")
            onNodeWithTag("home.list").performScrollToIndex(6); settle()
            check("rows")
        }
    }

    /** With a mouse both highlights show at once, so the round one of the dots is inside the card's: in the grid, in a shelf, in rows and with large pictures. */
    @Test fun withAMouseTheHighlightOfTheDotsStaysInsideTheCard() {
        for (density in LayoutDensity.entries) for (width in listOf(360, 1200)) for (large in listOf(false, true)) home(Look("hover", width, 900, VelaPlatform.DESKTOP, density = density), Reads(feed), prepare = { watched(it); if (large) it.settings.set(LookSettings.videoLists, com.greenaltambe.vela.core.settings.VideoListSize.LARGE) }) {
            settle()
            val circle = if (density == LayoutDensity.COMPACT) 13f else 16f
            fun all(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
            fun check(where: String) {
                var seen = 0
                for (card in all("component.video_card").filter { it.right < width - 1f && it.bottom < 800f }) {
                    val menu = all("video.menu").firstOrNull { card.contains(it.center) } ?: continue
                    val place = "$where, $density, $width wide, large $large: $menu in $card"
                    assertTrue(card.right - menu.right >= 1.5f, "past the end: $place"); assertTrue(menu.center.y - circle - card.top >= 1.5f, "past the top: $place"); assertTrue(card.bottom - menu.center.y - circle >= 1.5f, "past the foot: $place"); seen++
                }
                assertTrue(seen > 0, where)
            }
            check("top")
            onNodeWithTag("home.list").performScrollToIndex(6); settle(); check("scrolled")
            if (density == LayoutDensity.COMFORTABLE && !large) {
                val dots = all("video.menu").first { it.top > 200f && it.bottom < 800f }
                onRoot().performMouseInput { moveTo(dots.center) }; mainClock.advanceTimeBy(300); screenshot("home/hovered-dots-$width")
            }
        }
    }

    /** For looking at: the highlight of a held row, and of its three dots. */
    @Test fun heldRowScreenshots() {
        picturesOnly()
        for (font in listOf(1f, 2f)) for (name in listOf("row", "dots")) home(Look("held", 360, 900, VelaPlatform.ANDROID, font = font), Reads(feed), prepare = ::watched) {
            settle(); onNodeWithTag("home.list").performScrollToIndex(6); settle()
            fun all(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
            val row = all("component.video_card").first { it.top > 150f }
            val menu = all("video.menu").first { row.contains(it.centerLeft + Offset(4f, 0f)) }
            val list = onNodeWithTag("home.list"); val origin = list.fetchSemanticsNode().boundsInRoot.topLeft
            list.performTouchInput { down((if (name == "row") row.center else menu.center) - origin) }
            mainClock.advanceTimeBy(300); screenshot("home/held-$name-${font.toInt()}")
        }
    }

    private fun DesktopComposeUiTest.shot(name: String) { System.getProperty("vela.screens.dir")?.let { dir ->
        val png = org.jetbrains.skia.Image.makeFromBitmap(captureToImage().asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
        File(dir, "menu/$name.png").also { it.parentFile.mkdirs(); it.writeBytes(png) }
    } }
    private fun DesktopComposeUiTest.all(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { androidx.compose.ui.geometry.Rect(it.positionInWindow, it.size.let { z -> androidx.compose.ui.geometry.Size(z.width.toFloat(), z.height.toFloat()) }) }
    private fun DesktopComposeUiTest.press(tag: String) { onNodeWithTag(tag, useUnmergedTree = true).performScrollTo().performClick(); settle() }
    /** The first video of the feed, so that its menu has a selected tile. */
    private fun downloaded(f: Fixture) {
        val repo = com.greenaltambe.vela.downloads.DownloadRepository(f.services.database)
        val id = repo.insert(com.greenaltambe.vela.downloads.DownloadRequest(video("f", 0)), com.greenaltambe.vela.downloads.StoredPlan(), "1080p")
        repo.setPaths(id, null, null, "a.mp4"); repo.setState(id, com.greenaltambe.vela.data.DownloadState.COMPLETED, null)
    }
    /** The narrowest phone with large text, and the usual one in the dark: between them every line break and colour of the menus. */
    private val menuLooks = listOf(Look("menu", 320, 900, VelaPlatform.ANDROID, font = 2f), Look("menu", 360, 900, VelaPlatform.ANDROID, dark = true))
    private val tiles = listOf("playNext", "addToQueue", "watchLater", "download").map { "video.menu.$it" }

    /** The sheet floats the same 8 dp from three edges; what is in it is 12 dp from the sides, the top and the bottom, and 8 dp apart both ways. */
    @Test fun theMenusSheetHasTheSameRoomOnEverySide() {
        for (look in menuLooks) home(look, Reads(feed), downloads = true, prepare = ::downloaded) {
            val width = look.width; val font = look.font; val dark = look.dark
            settle(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            val at = "$width dp, text x$font"
            fun same(expected: Float, what: String, vararg values: Float) = values.forEach { assertEquals(expected, it, 1f, "$at: $what ${values.toList()}") }
            val sheet = all("video.menu.sheet").single(); val groups = all("menu.group"); val quick = tiles.flatMap { all(it) }
            same(8f, "around the sheet", sheet.left, width - sheet.right, 900 - sheet.bottom)
            same(12f, "inside the sheet", quick.first().left - sheet.left, sheet.right - quick.last().right, groups[0].left - sheet.left, sheet.right - groups[0].right, groups[1].left - sheet.left, sheet.right - groups[1].right, sheet.bottom - groups[1].bottom)
            val bar = all("sheet.handle").single()
            same(12f, "above and below the pull bar", bar.top - sheet.top, all("menu.subject").single().top - bar.bottom); same(width / 2f, "the pull bar in the middle", bar.center.x)
            assertEquals(4, quick.size, at); onNodeWithTag("video.menu.download", useUnmergedTree = true).assertIsSelected()
            for (n in onAllNodes(hasAnyAncestor(hasTestTag("menu.tiles")) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()) {
                val t = mutableListOf<androidx.compose.ui.text.TextLayoutResult>().also { n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(it) }.single()
                val text = t.layoutInput.text.text
                for (l in 0 until t.lineCount - 1) assertTrue(text[t.getLineEnd(l) - 1] == ' ', "$at: \"$text\" is broken inside a word")
                assertTrue(t.multiParagraph.height <= t.size.height + 1, "$at: \"$text\" is cut off")
            }
            val lines = quick.groupBy { it.top }.values.toList()
            assertEquals(if (font == 2f) 2 else 1, lines.size, at)
            for (line in lines) { for ((a, b) in line.zipWithNext()) same(8f, "between tiles", b.left - a.right); assertEquals(1, line.map { it.height }.toSet().size, "tiles of one height"); assertTrue(line.maxOf { it.width } - line.minOf { it.width } <= 1f) }
            for ((a, b) in lines.zipWithNext()) same(8f, "between lines of tiles", b[0].top - a[0].bottom)
            same(8f, "between blocks", groups[0].top - quick.last().bottom, groups[1].top - groups[0].bottom)
            // In a group's corner the icon is as far from the side as from the top; the chevron's own shape ends as far from the other side.
            if (font == 1f) {
                val icon = all("menu.icon").first { groups[0].contains(it.center) }; val chevron = all("menu.chevron").first { groups[0].contains(it.center) }
                same(13f, "in the corner", icon.left - groups[0].left, icon.top - groups[0].top)
                same(icon.left - groups[0].left + 22 * 3 / 24f, "chevron", groups[0].right - (chevron.right - 22 * 8 / 24f))
                assertTrue(sheet.top > 900 * 0.33f, "in the lower two thirds: $sheet")
            }
            shot("phone-$width-${if (dark) "dark" else "light"}-${font.toInt()}")
            run {
                press("video.menu.save"); shot("phone-save-${if (dark) "dark" else "light"}-${font.toInt()}")
                val step = all("video.menu.sheet").single(); val lists = all("menu.group"); val back = all("menu.back").single()
                same(12f, "the second list", back.left - step.left, step.right - back.right, back.top - all("sheet.handle").single().bottom, all("sheet.handle").single().top - step.top, lists[0].left - step.left, step.right - lists[0].right, step.bottom - lists.last().bottom)
                press("menu.back"); press("video.menu.less"); shot("phone-less-${if (dark) "dark" else "light"}-${font.toInt()}")
            }
        }
    }

    @Test fun theMenusListsOpenInPlaceAndDoTheirWork() {
        home(phone, Reads(feed)) { f ->
            settle(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            press("video.menu.watchLater"); assertFalse(has("video.menu.sheet"))
            val later = f.services.playlists.all().first { it.isWatchLater }
            waitUntil(timeoutMillis = 5_000) { f.services.playlists.contains(later.id, "f0") }
            onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            onNodeWithTag("video.menu.watchLater").assertIsSelected()
            press("video.menu.less"); assertFalse(has("video.menu.share")); press("video.menu.block")
            waitUntil(timeoutMillis = 5_000) { f.services.blocklist.rules().let { onAllNodesWithText("Salt & Rope is blocked").fetchSemanticsNodes().isNotEmpty() } }
        }
        home(phone, Reads(feed)) {
            settle(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            press("video.menu.save"); press("video.menu.newPlaylist"); onNodeWithTag("library.nameField").assertExists()
        }
    }

    private val crew = listOf(
        VideoChannel("UC0", "Salt & Rope", picture(1), "1.2M subscribers"), VideoChannel("UC1", "Small Kitchen", picture(2), "640K subscribers"), VideoChannel("UC7", "Night Harbour Radio and Friends", null, "9.8K subscribers"),
    )
    private fun withCrew() = feed.copy(videos = feed.videos.mapIndexed { i, v -> if (i == 0) v.copy(channelName = "Salt & Rope and 2 more", channels = crew) else v })

    /** A collaboration's "Go to channel" lists its channels, the uploader first, each picture as far from the side as from the top of its row. */
    @Test fun aCollaborationListsItsChannels() {
        for (look in menuLooks) home(look, Reads(withCrew()), downloads = true, prepare = ::downloaded) { f ->
            val width = look.width; val font = look.font; val dark = look.dark
            settle(); drawnPictures(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            press("video.menu.channel"); shot("phone-channels-$width-${if (dark) "dark" else "light"}-${font.toInt()}")
            val rows = crew.flatMap { all("video.menu.channel.${it.id}") }
            assertEquals(rows.sortedBy { it.top }, rows, "the uploader first"); assertEquals(3, rows.size)
            if (font == 1f) for (r in rows) assertEquals(52f, r.height, 1f)
            press("video.menu.channel.UC1"); assertFalse(has("video.menu.sheet"))
            assertEquals("UC1", (f.navigator.current as? Route.Channel)?.id)
        }
        home(Look("menu", 1200, 800, VelaPlatform.DESKTOP), Reads(withCrew())) { f ->
            settle(); drawnPictures(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            press("video.menu.channel"); shot("desktop-channels")
            assertTrue(all("video.menu.channel.UC0").single().left > all("video.menu.channel").single().right, "beside the menu")
            press("video.menu.channel.UC0"); assertEquals("UC0", (f.navigator.current as? Route.Channel)?.id)
        }
    }

    /** "Go to channel" has the channel's own picture where the icon would be, two of them for a collaboration, and its words stay in line with the other rows. */
    @Test fun goToChannelShowsWhoItIs() {
        val one = feed.copy(videos = feed.videos.mapIndexed { i, v -> if (i == 0) v.copy(channels = crew.take(1)) else v })
        for (platform in listOf(VelaPlatform.ANDROID, VelaPlatform.DESKTOP)) for (dark in listOf(false, true)) for ((name, page) in listOf("one" to one, "several" to withCrew())) {
            val wide = platform == VelaPlatform.DESKTOP
            home(Look("menu", if (wide) 1200 else 360, 900, platform, dark), Reads(page)) {
                settle(); drawnPictures(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
                val pictures = all("menu.pictures").single(); val row = all("video.menu.channel").single()
                assertTrue(pictures.top >= row.top + 4 && pictures.bottom <= row.bottom - 4, "room above and below: $pictures in $row")
                val icon = onAllNodes(hasTestTag("menu.icon") and hasAnyAncestor(hasTestTag("video.menu.share")), useUnmergedTree = true).fetchSemanticsNodes().single().boundsInRoot
                assertEquals(icon.center.x, pictures.center.x, 1f, "in line with the icons")
                assertEquals(all("video.menu.share").single().height, row.height, 1f, "as high as the other rows")
                shot("${if (wide) "desktop" else "phone"}-who-$name-${if (dark) "dark" else "light"}")
            }
        }
    }

    /** The Shorts among the videos take about as much height as a video's card, not most of the screen. */
    @Test fun aShortsShelfIsNoTallerThanItNeedsToBe() {
        for (width in listOf(320, 360, 412)) home(Look("shorts", width, 793, VelaPlatform.ANDROID), Reads(feed)) {
            settle(); drawnPictures(); onNodeWithTag("home.list").performScrollToNode(hasAnyDescendant(hasText("Shorts"))); settle(); shot("shelf-$width")
            val card = all("home.group.shorts.item").ifEmpty { onAllNodes(SemanticsMatcher("a Short") { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }.orEmpty().let { it.startsWith("home") && it.endsWith(".item") } } and hasAnyAncestor(hasTestTag("home.list")), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot } }
            assertTrue(card.any { it.height in 200f..280f && it.width < 140f }, "$card at $width")
        }
    }

    /** A page that still has the older cards, here the search results, has the same row and list. */
    @Test fun theOlderCardsMenuListsThemToo() {
        val source = object : com.greenaltambe.vela.extractor.Extractor by FakeExtractor() {
            override suspend fun search(query: String, continuation: String?) = ExtractorResult.Success(com.greenaltambe.vela.extractor.Page(withCrew().videos.take(3), null))
        }
        home(phone, Reads(feed), extractor = source) { f ->
            settle(); f.navigator.push(Route.Search("sailing")); settle()
            onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            press("video.menu.channel"); press("video.menu.channel.UC7"); assertEquals("UC7", (f.navigator.current as? Route.Channel)?.id)
        }
    }

    /** A list that does not say who a video is by has it looked up when the menu opens; until then, or if that fails, the row goes to the channel it knows. */
    @Test fun theChannelsAreLookedUpWhereTheListDoesNotSay() {
        val asked = mutableListOf<String>()
        fun source(answer: ExtractorResult<List<VideoChannel>>) = object : com.greenaltambe.vela.extractor.Extractor by FakeExtractor() {
            override suspend fun videoChannels(videoId: String): ExtractorResult<List<VideoChannel>> { asked += videoId; return answer }
        }
        home(phone, Reads(feed), extractor = source(ExtractorResult.Success(crew))) {
            settle(); assertEquals(emptyList(), asked.toList(), "nothing is asked before a menu opens")
            onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle()
            assertEquals(listOf("f0"), asked.toList()); press("video.menu.channel"); onNodeWithTag("video.menu.channel.UC7").assertExists()
        }
        home(phone, Reads(feed), extractor = source(com.greenaltambe.vela.extractor.notSupported())) { f ->
            settle(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle(); press("video.menu.channel")
            assertEquals("UC0", (f.navigator.current as? Route.Channel)?.id)
        }
        asked.clear()
        home(phone, Reads(withCrew()), extractor = source(ExtractorResult.Success(crew))) { settle(); onAllNodesWithTag("video.menu", useUnmergedTree = true)[0].performClick(); settle(); assertEquals(emptyList(), asked.toList(), "known already") }
    }

    /** With a mouse: a menu beside the dots, whose rows keep one distance from its edges, a list that opens to the side, and the same menu on a right click. */
    @Test fun theMenuOnADesktop() {
        for ((dark, font) in listOf(false to 1f, true to 2f)) home(Look("menu", 1200, 800, VelaPlatform.DESKTOP, dark, font), Reads(feed), downloads = true, prepare = ::downloaded) {
            settle(); val dots = all("video.menu")[1]
            onAllNodesWithTag("video.menu", useUnmergedTree = true)[1].performClick(); settle()
            val card = all("video.menu.sheet").single(); val first = all("video.menu.playNext").single(); val last = all("video.menu.less").single()
            assertEquals(dots.right + 4, card.left, 1f, "beside the dots")
            for (v in listOf(first.left - card.left, card.right - first.right, first.top - card.top, card.bottom - last.bottom)) if (font == 1f) assertEquals(6f, v, 1f, "around the rows, $card $first $last")
            assertTrue(card.top >= 0 && card.bottom <= 800f)
            press("video.menu.save"); shot("desktop-${if (dark) "dark" else "light"}-${font.toInt()}")
            val side = all("menu.side").single(); val row = all("video.menu.save").single(); val item = all("video.menu.newPlaylist").single()
            assertEquals(if (card.right + 4 + side.width + 4 <= 1200) card.right + 4 else card.left - 4 - side.width, side.left, 1f, "beside the menu"); assertEquals(6f, item.left - side.left, 1f); assertEquals(6f, side.right - item.right, 1f); assertEquals(6f, side.bottom - item.bottom, 1f)
            if (font == 1f) assertEquals(row.top - 6, side.top, 1f, "level with its row")
        }
        home(desktop, Reads(feed)) {
            settle(); val card = box("component.video_card")
            onRoot().performMouseInput { moveTo(card.center); press(MouseButton.Secondary); release(MouseButton.Secondary) }; settle()
            val menu = all("video.menu.sheet").single()
            assertEquals(card.center.x + 4, menu.left, 2f, "at the pointer"); shot("desktop-right-click")
            onAllNodes(isRoot())[1].performMouseInput { moveTo(Offset(5f, 5f)); press(); release() }; settle()
            assertFalse(has("video.menu.sheet"), "a press elsewhere closes it")
            onNodeWithTag("home.title").assertExists()
        }
    }

    /** Scrolled away, the chips go and come back at once when motion is reduced: no frame in between. */
    @Test fun reducedMotionLeavesNothingMovingOnHome() = home(phone, object : AccountReads by Reads(feed) { override suspend fun home(chip: String?, continuation: String?): HomePage? = kotlinx.coroutines.awaitCancellation() }, prepare = { it.settings.set(LookSettings.reduceMotion, true) }) {
        assertTrue(has("skeleton")); assertEquals(0, com.greenaltambe.vela.ui.look.ActiveLoops.count, "placeholders stay still")
    }

    @Test fun thePartsOfHomeFitTogetherInThePreviews() {
        for (dark in listOf(false, true)) for (font in listOf(1f, 2f)) runDesktopComposeUiTest(360, 720) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f, font)) { com.greenaltambe.vela.ui.screens.HomeSample(com.greenaltambe.vela.ui.screens.ListState.Ready, dark = dark) } }
            waitForIdle(); onNodeWithText("For you").assertExists(); screenshot("home/preview-${if (dark) "dark" else "light"}-${font.toInt()}")
        }
    }
}
