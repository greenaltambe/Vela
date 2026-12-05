package com.greenaltambe.vela.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The kinds of link YouTube's descriptions hold, in the HTML NewPipe makes of them. Each case is shaped like one measured on a real video (report 239):
 * the chips' labels as NewPipe cleans them, the `t=0` on video chips, the "0:00" that comes without a time.
 */
class DescriptionLinksTest {
    private val here = "dQw4w9WgXcQ"

    @Test fun aLinkToThisVideoSeeksItAlsoAtZeroWithoutATime() {
        val parts = parseDescription("""<a href="https://www.youtube.com/watch?v=$here">0:00</a> Intro<br><a href="https://www.youtube.com/watch?v=$here&amp;t=100">1:40</a> Next""", here)
        assertEquals(listOf(DescriptionPart.Time("0:00", 0), DescriptionPart.Time("1:40", 100)), parts.filterIsInstance<DescriptionPart.Time>())
    }

    @Test fun aVideoChipWithTZeroOpensThatVideoAndDoesNotSeek() {
        val p = parseDescription("""See <a href="https://www.youtube.com/watch?v=NIk_0AW5hFU&amp;t=0">There Is Something Faster Than Light</a>""", here)
        val v = assertIs<DescriptionPart.Video>(p.last())
        assertEquals("NIk_0AW5hFU", v.id); assertEquals(0L, v.startSeconds); assertEquals("There Is Something Faster Than Light", v.text)
        assertTrue(p.none { it is DescriptionPart.Time })
    }

    @Test fun anotherVideoAtATimeOpensThatVideoThere() {
        val v = assertIs<DescriptionPart.Video>(parseDescription("""<a href="https://www.youtube.com/watch?v=5Icj5TNmBUI&amp;t=83">1:23</a>""", here).single())
        assertEquals(83L, v.startSeconds)
    }

    @Test fun withoutKnowingTheVideoATimestampLinkStillSeeks() {
        assertIs<DescriptionPart.Time>(parseDescription("""<a href="https://www.youtube.com/watch?v=abcdefghijk&amp;t=83">1:23</a>""").single())
        assertIs<DescriptionPart.Video>(parseDescription("""<a href="https://www.youtube.com/watch?v=abcdefghijk&amp;t=0">A title</a>""").single())
    }

    @Test fun hashtagsChannelsAndPlaylists() {
        val p = parseDescription(
            """<a href="https://www.youtube.com/hashtag/rickastleynever">#RickAstleyNever</a> <a href="https://www.youtube.com/channel/UCuAXFkgsw1L7xaCfnd5JJOw">@RickAstleyYT</a> """ +
                """<a href="https://www.youtube.com/@statisticscrystallized">@statisticscrystallized</a> <a href="https://www.youtube.com/playlist?list=PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI">My list</a>""", here,
        )
        assertEquals(DescriptionPart.Hashtag("rickastleynever", "https://www.youtube.com/hashtag/rickastleynever"), p[0])
        assertEquals(listOf("@RickAstleyYT", "@statisticscrystallized"), p.filterIsInstance<DescriptionPart.Channel>().map { it.text })
        assertEquals("My list", p.filterIsInstance<DescriptionPart.Playlist>().single().text)
    }

    @Test fun socialChipsAndExternalLinksKeepYoutubesText() {
        val p = parseDescription(
            """<a href="https://twitter.com/mrwhosetheboss">Twitter: Mrwhosetheboss</a> <a href="https://gleam.io/t569e/the-boss-smartphone-giveaway">https://gleam.io/t569e/the-boss-smart...</a>""", here,
        )
        assertEquals(DescriptionPart.SocialProfile(Social.X, "Mrwhosetheboss", "https://twitter.com/mrwhosetheboss"), p[0])
        assertEquals(DescriptionPart.Link("https://gleam.io/t569e/the-boss-smart...", "https://gleam.io/t569e/the-boss-smartphone-giveaway"), p.last())
    }

    @Test fun aYoutubeLinkIsNeverASocialChip() {
        assertIs<DescriptionPart.Link>(parseDescription("""<a href="https://www.youtube.com/feed/trending">Trending</a>""").single())
    }

    @Test fun boldItalicAndStrikethroughAreKept() {
        val p = parseDescription("a <b>bold <i>both</i></b> <s>gone</s>")
        assertEquals(
            listOf(
                DescriptionPart.Text("a "), DescriptionPart.Text("bold ", bold = true), DescriptionPart.Text("both", bold = true, italic = true),
                DescriptionPart.Text(" "), DescriptionPart.Text("gone", strike = true),
            ),
            p,
        )
    }

    @Test fun plainTextFindsHashtagsAndHandlesButNotEmailsOrNumbers() {
        val p = parseDescription("Thanks @someone_cool! #Rust #2024 mail me@example.com or see https://youtu.be/NIk_0AW5hFU", here)
        assertEquals(listOf("someone_cool"), p.filterIsInstance<DescriptionPart.Channel>().map { it.url.substringAfter("@") })
        assertEquals(listOf("Rust"), p.filterIsInstance<DescriptionPart.Hashtag>().map { it.tag })
        assertEquals("NIk_0AW5hFU", p.filterIsInstance<DescriptionPart.Video>().single().id)
        assertTrue(p.joinToString("") { it.shown }.contains("me@example.com"))
    }

    @Test fun withoutAPlayerATimestampIsText() {
        assertEquals(listOf(DescriptionPart.Text("At 1:23 it starts")), parseDescription("At 1:23 it starts", seekable = false))
    }

    @Test fun hashtagLinksOpenInTheApp() {
        assertEquals(YoutubeLink.Hashtag("rust"), YoutubeLinks.parse("https://www.youtube.com/hashtag/rust"))
        assertEquals(YoutubeLink.Hashtag("café"), YoutubeLinks.parse("https://www.youtube.com/hashtag/caf%C3%A9"))
    }
}
