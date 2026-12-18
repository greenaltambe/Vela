package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoChannel
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The channels of a collaboration, in the shape YouTube used on 2026-12-19 (rebuilt by hand with invented names). */
class VideoChannelsTest {
    private fun row(id: String, name: String, about: String) = """{"listItemViewModel":{"title":{"content":"$name"},"subtitle":{"content":"$about"},
        "leadingAccessory":{"avatarViewModel":{"image":{"sources":[{"url":"//pics.invalid/$id.jpg"}]}}},
        "rendererContext":{"commandContext":{"onTap":{"innertubeCommand":{"browseEndpoint":{"browseId":"$id"}}}}}}}"""
    private fun dialog(vararg rows: String) = """{"showDialogCommand":{"panelLoadingStrategy":{"inlineContent":{"dialogViewModel":{"customContent":{"listViewModel":{"listItems":[${rows.joinToString()}]}}}}}}}"""
    private val both = dialog(row("UCsail", "Salt & Rope", "\u200E\u2068@saltandrope\u2069 • \u206810.4K subscribers\u2069"), row("UCcook", "Day of Soup", "@dayofsoup"))
    private val expected = listOf(VideoChannel("UCsail", "Salt & Rope", "https://pics.invalid/UCsail.jpg", "10.4K subscribers"), VideoChannel("UCcook", "Day of Soup", "https://pics.invalid/UCcook.jpg"))
    private fun parse(json: String): VideoSummary = InnertubeParsers.videos(lenientJson.parseToJsonElement("""{"contents":[$json]}""")).single()

    @Test fun aClassicEntryListsThemAndBelongsToTheUploader() {
        val v = parse("""{"videoRenderer":{"videoId":"v","title":{"simpleText":"T"},"ownerText":{"runs":[{"text":"Salt & Rope and Day of Soup","navigationEndpoint":$both}]}}}""")
        assertEquals(expected, v.channels); assertEquals("UCsail", v.channelId); assertEquals("Salt & Rope and Day of Soup", v.channelName)
    }

    @Test fun aLockupListsThemAndItsNamesAreNotTakenForADate() {
        val v = parse("""{"lockupViewModel":{"contentType":"LOCKUP_CONTENT_TYPE_VIDEO","contentId":"v","metadata":{"lockupMetadataViewModel":{"title":{"content":"T"},
            "image":{"avatarStackViewModel":{"rendererContext":{"commandContext":{"onTap":{"innertubeCommand":$both}}}}},
            "metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Salt & Rope and Day of Soup"}}]},{"metadataParts":[{"text":{"content":"12K views"}},{"text":{"content":"3 weeks ago"}}]}]}}}}}}""")
        assertEquals(expected, v.channels); assertEquals("UCsail", v.channelId); assertEquals("Salt & Rope and Day of Soup", v.channelName)
        assertEquals("3 weeks ago", v.publishedText); assertEquals("https://pics.invalid/UCsail.jpg", v.channelAvatarUrl)
    }

    @Test fun oneLinkedChannelIsKnownAndNoLinkIsNot() {
        assertEquals(listOf(VideoChannel("UCsail", "Salt & Rope")), parse("""{"videoRenderer":{"videoId":"v","title":{"simpleText":"T"},"ownerText":{"runs":[{"text":"Salt & Rope","navigationEndpoint":{"browseEndpoint":{"browseId":"UCsail"}}}]}}}""").channels)
        assertEquals(emptyList(), parse("""{"videoRenderer":{"videoId":"v","title":{"simpleText":"T"}}}""").channels)
    }

    @Test fun aDialogAboutSomethingElseIsNoCollaboration() {
        assertEquals(emptyList(), VideoChannels.collaboration(lenientJson.parseToJsonElement(dialog(row("UCsail", "Salt & Rope", ""), row("UCsail", "Salt & Rope", ""), """{"listItemViewModel":{"title":{"content":"Not interested"}}}"""))))
    }

    private class Answers(val whole: String, val refuseMask: Boolean) : AuthTransport {
        val masks = mutableListOf<String?>()
        override fun execute(method: String, url: String, headers: Map<String, String>, body: String?): RawResponse {
            val mask = headers.entries.firstOrNull { it.key.equals("X-Goog-FieldMask", ignoreCase = true) }?.value; masks += mask
            assertTrue("/next" in url && headers.keys.none { it.equals("Cookie", true) || it.equals("Authorization", true) }, "asked without an account")
            return if (mask != null && refuseMask) RawResponse(400, "{}", emptyMap(), url) else RawResponse(200, whole, emptyMap(), url)
        }
    }
    private fun watch(owner: String) = """{"contents":{"twoColumnWatchNextResults":{"results":{"results":{"contents":[{},{"videoSecondaryInfoRenderer":{"owner":{"videoOwnerRenderer":$owner}}}]}}}}}"""
    private fun ask(t: AuthTransport) = runBlocking { AltClientExtractor(t, { emptyList() }).videoChannels("v") }

    @Test fun theWatchPageIsAskedForItsOwnerOnlyAndWholeWhenThatIsRefused() {
        val t = Answers(watch("""{"navigationEndpoint":$both,"attributedTitle":{"content":"Salt & Rope and Day of Soup"}}"""), refuseMask = false)
        assertEquals(expected, assertIs<ExtractorResult.Success<List<VideoChannel>>>(ask(t)).value); assertEquals(listOf<String?>(VideoChannels.OWNER_MASK), t.masks)
        val refusing = Answers(t.whole, refuseMask = true)
        assertEquals(expected, assertIs<ExtractorResult.Success<List<VideoChannel>>>(ask(refusing)).value); assertEquals(listOf(VideoChannels.OWNER_MASK, null), refusing.masks)
    }

    @Test fun anOrdinaryVideoHasItsOneChannelAndAnUnknownPageFails() {
        val one = """{"title":{"runs":[{"text":"Salt & Rope","navigationEndpoint":{"browseEndpoint":{"browseId":"UCsail"}}}]},"thumbnail":{"thumbnails":[{"url":"https://pics.invalid/a.jpg"}]},"subscriberCountText":{"simpleText":"9K subscribers"}}"""
        assertEquals(listOf(VideoChannel("UCsail", "Salt & Rope", "https://pics.invalid/a.jpg", "9K subscribers")), assertIs<ExtractorResult.Success<List<VideoChannel>>>(ask(Answers(watch(one), false))).value)
        assertIs<ExtractorResult.Failure>(ask(Answers("{}", false)))
    }
}
