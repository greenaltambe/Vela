package com.greenaltambe.vela.extractor

import com.greenaltambe.vela.library.DescriptionPart
import com.greenaltambe.vela.library.Social
import com.greenaltambe.vela.library.parseDescription
import com.greenaltambe.vela.library.socialHandle
import com.greenaltambe.vela.library.socialOf
import kotlin.test.Test
import kotlin.test.assertEquals

class DescriptionTextTest {
    @Test fun plainTextIsUnchanged() = assertEquals("Hello\nworld https://a.b", plainDescription("Hello\nworld https://a.b"))

    @Test fun aLinkKeepsItsAddressWhenTheTextIsCut() = assertEquals(
        "See https://example.com/page now",
        plainDescription("See <a href=\"https://example.com/page\">https://example.com/pa…</a> now"),
    )

    @Test fun aRedirectLinkGivesTheRealAddress() = assertEquals(
        "https://example.com/a b",
        plainDescription("<a href=\"https://www.youtube.com/redirect?q=https%3A%2F%2Fexample.com%2Fa+b&amp;v=x\">https://example.com/a…</a>"),
    )

    @Test fun breaksAndEntitiesBecomeText() = assertEquals("a\nb & c <d>", plainDescription("a<br>b &amp; c &lt;d&gt;"))

    /** The shape NewPipe gives YouTube's descriptions (a carriage return before each break): handles are links to the real profiles. */
    @Test fun socialHandlesKeepTheirProfiles() {
        val raw = "Donate on Patreon:\r<br><a href=\"https://patreon.com/somebody\">Patreon: somebody</a>\r<br>\r<br>Subreddit:\r<br><a href=\"https://reddit.com/r/somebody\">Reddit: somebody</a>"
        val links = parseDescription(raw).filterIsInstance<DescriptionPart.SocialProfile>()
        assertEquals(listOf("https://patreon.com/somebody", "https://reddit.com/r/somebody"), links.map { it.url })
        assertEquals(listOf("somebody", "somebody"), links.map { it.handle })
        assertEquals(listOf(Social.PATREON, Social.REDDIT), links.map { it.network })
        assertEquals("Donate on Patreon:\nPatreon: somebody\n\nSubreddit:\nReddit: somebody", plainDescription(raw))
        assertEquals("Donate on Patreon:\nsomebody\n\nSubreddit:\nsomebody", parseDescription(raw).joinToString("") { it.shown })
    }

    @Test fun carriageReturnsGoFromPlainTextToo() = assertEquals("a\nb", plainDescription("a\r\nb"))

    @Test fun aCommentPreviewDecodesQuotesAndBreaks() = assertEquals(
        "\"why am i so bad at this?\"\n\nidk man, sounds like a krill issue",
        plainDescription("&quot;why am i so bad at this?&quot;<br><br>idk man, sounds like a krill issue"),
    )

    @Test fun aLabelledLinkKeepsItsLabel() = assertEquals("0:10 Intro", plainDescription("<a href=\"https://www.youtube.com/watch?v=x&t=10\">0:10</a> Intro"))
}
