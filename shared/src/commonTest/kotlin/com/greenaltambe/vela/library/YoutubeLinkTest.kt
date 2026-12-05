package com.greenaltambe.vela.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YoutubeLinkTest {
    private val id = "dQw4w9WgXcQ"

    @Test fun watchAndShortLinks() {
        assertEquals(YoutubeLink.Video(id), YoutubeLinks.parse("https://www.youtube.com/watch?v=$id"))
        assertEquals(YoutubeLink.Video(id, 83), YoutubeLinks.parse("https://youtu.be/$id?t=83"))
        assertEquals(YoutubeLink.Video(id, 83), YoutubeLinks.parse("https://m.youtube.com/watch?v=$id&t=1m23s"))
        assertEquals(YoutubeLink.Video(id), YoutubeLinks.parse("https://music.youtube.com/watch?v=$id&list=RDAMVM$id"))
    }

    @Test fun otherVideoForms() {
        for (p in listOf("shorts", "live", "embed")) assertEquals(YoutubeLink.Video(id), YoutubeLinks.parse("https://www.youtube.com/$p/$id"))
    }

    @Test fun playlistAndChannel() {
        assertEquals(YoutubeLink.Playlist("PLabcdefghij"), YoutubeLinks.parse("https://www.youtube.com/playlist?list=PLabcdefghij"))
        assertEquals(YoutubeLink.Channel("UCuAXFkgsw1L7xaCfnd5JJOw"), YoutubeLinks.parse("https://www.youtube.com/channel/UCuAXFkgsw1L7xaCfnd5JJOw"))
    }

    @Test fun namedChannels() {
        fun path(url: String) = (YoutubeLinks.parse(url) as? YoutubeLink.NamedChannel)?.path
        assertEquals("/Zerkaa", path("http://www.youtube.com/Zerkaa"))
        assertEquals("/@sidemen", path("https://youtube.com/@sidemen"))
        assertEquals("/@sidemen", path("https://www.youtube.com/@sidemen/videos"))
        assertEquals("/c/SomeName", path("https://www.youtube.com/c/SomeName?sub_confirmation=1"))
        assertEquals("/user/KSIOlajidebtHD", path("https://m.youtube.com/user/KSIOlajidebtHD/featured"))
        listOf(
            "https://www.youtube.com/", "https://www.youtube.com/results?search_query=a", "https://www.youtube.com/feed/subscriptions",
            "https://www.youtube.com/redirect?q=x", "https://www.youtube.com/favicon.ico", "https://www.youtube.com/c/", "https://www.youtube.com/@", "https://www.youtube.com/name/whatever",
            "https://youtube-nocookie.com/Zerkaa", "https://example.com/@sidemen",
        ).forEach { assertNull(YoutubeLinks.parse(it), it) }
        // A hashtag page is no channel: it opens as a search (report 239).
        assertEquals(YoutubeLink.Hashtag("a"), YoutubeLinks.parse("https://www.youtube.com/hashtag/a"))
    }

    @Test fun notYoutube() {
        assertNull(YoutubeLinks.parse("https://example.com/watch?v=$id"))
        assertNull(YoutubeLinks.parse("https://evil.com/youtube.com/watch?v=$id"))
        assertNull(YoutubeLinks.parse("https://www.youtube.com/watch?v=short"))
        assertNull(YoutubeLinks.parse("file:///etc/passwd"))
    }

    @Test fun sharedMessage() {
        assertEquals(YoutubeLink.Video(id), YoutubeLinks.find("Cool song\nhttps://youtu.be/$id"))
        assertNull(YoutubeLinks.find("no link here"))
    }
}
