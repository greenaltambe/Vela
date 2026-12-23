package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.extractor.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.*

class ChannelBrowseTest {
    private fun fixture(name: String): String =
        ChannelBrowseTest::class.java.getResource("/fixtures/channel/$name")!!.readText()

    private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun parseLandingExtractsHeaderTabsAndInitialContent() {
        val json = lenientJson.parseToJsonElement(fixture("channel_landing.json"))
        val browse = ChannelBrowse()
        val landing = browse.parseLanding("UCEBb1b_L6zDS3xTUrIALZOw", json)

        assertEquals("UCEBb1b_L6zDS3xTUrIALZOw", landing.header.id)
        assertTrue(landing.header.name.isNotBlank(), "channel title present")
        assertNotNull(landing.header.avatarUrl, "avatar present")
        assertNotNull(landing.header.subscriberCount, "subs count present")
        assertTrue(landing.header.subscriberCount!! > 1_000_000)

        // Tabs parsed by URL segment, never localized title
        assertTrue(landing.tabs.isNotEmpty())
        val kinds = landing.tabs.map { it.kind }
        assertTrue(ChannelTabKind.VIDEOS in kinds, "Videos tab present")
        assertTrue(ChannelTabKind.PLAYLISTS in kinds, "Playlists tab present")
        assertTrue(ChannelTabKind.POSTS in kinds, "Posts tab present")
        assertTrue(ChannelTabKind.SEARCH in kinds, "Search tab present")

        // About token in header
        assertNotNull(landing.aboutToken, "about continuation token found in header")

        // Initial tab content
        assertNotNull(landing.initialPage, "initial tab page parsed")
        assertTrue(landing.initialPage!!.items.isNotEmpty() || landing.initialPage!!.shelves.isNotEmpty())
        val shortsShelf = landing.initialPage!!.shelves.firstOrNull { it.title.contains("Short", ignoreCase = true) }
        assertNotNull(shortsShelf, "shorts shelf present on landing")
        assertTrue(shortsShelf.items.isNotEmpty(), "shorts shelf has items")
        val firstShort = shortsShelf.items.first() as ChannelItem.Video
        assertTrue(firstShort.summary.isShort, "item is marked as short")
        assertEquals("KBfIo9sZbC4", firstShort.summary.id)
        assertEquals("How Does Ketamine Work?", firstShort.summary.title)
        assertNotNull(firstShort.summary.thumbnailUrl)
    }

    @Test
    fun parseShortParsesReelItemRendererAndShortsLockupViewModel() {
        val browse = ChannelBrowse()

        // 1. Classic reelItemRenderer
        val reelJson = lenientJson.parseToJsonElement("""
            {
                "videoId": "abc12345",
                "headline": { "simpleText": "Classic Short Title" },
                "viewCountText": { "simpleText": "1.5M views" },
                "thumbnail": {
                    "thumbnails": [
                        { "url": "https://example.invalid/short.jpg", "width": 720, "height": 1280 }
                    ]
                }
            }
        """.trimIndent())
        val short1 = browse.parseShort(reelJson)
        assertNotNull(short1)
        assertEquals("abc12345", short1.id)
        assertEquals("Classic Short Title", short1.title)
        assertEquals(1_500_000L, short1.viewCount)
        assertEquals("https://example.invalid/short.jpg", short1.thumbnailUrl)
        assertTrue(short1.isShort)

        // 2. Modern shortsLockupViewModel
        val lockupJson = lenientJson.parseToJsonElement("""
            {
                "entityId": "shorts-shelf-item-xyz789",
                "accessibilityText": "Modern Short Title, 500K views - play Short",
                "overlayMetadata": {
                    "primaryText": { "content": "Modern Short Title" },
                    "secondaryText": { "content": "500K views" }
                },
                "thumbnailViewModel": {
                    "thumbnailViewModel": {
                        "image": {
                            "sources": [
                                { "url": "https://example.invalid/modern.jpg", "width": 405, "height": 720 }
                            ]
                        }
                    }
                }
            }
        """.trimIndent())
        val short2 = browse.parseShort(lockupJson)
        assertNotNull(short2)
        assertEquals("xyz789", short2.id)
        assertEquals("Modern Short Title", short2.title)
        assertEquals(500_000L, short2.viewCount)
        assertEquals("https://example.invalid/modern.jpg", short2.thumbnailUrl)
        assertTrue(short2.isShort)
    }

    @Test
    fun parseVideosTabExtractsSortChipsAndItems() {
        val json = lenientJson.parseToJsonElement(fixture("videos_tab.json"))
        val browse = ChannelBrowse()
        val page = browse.parseTabPage(json)

        assertTrue(page.items.isNotEmpty())
        assertTrue(page.items.all { it is ChannelItem.Video })
        assertNotNull(page.nextToken, "paging token inside list extracted")

        // Filter chips (Latest, Popular, Oldest)
        assertTrue(page.filters.isNotEmpty())
        val sortGroup = page.filters.first()
        val labels = sortGroup.options.map { it.label }
        assertTrue(labels.any { it.contains("Latest", true) })
        assertTrue(labels.any { it.contains("Popular", true) })
        assertTrue(labels.any { it.contains("Oldest", true) })

        val latestOption = sortGroup.options.first { it.label.contains("Latest", true) }
        assertTrue(latestOption.selected, "Latest is selected by default")
        assertNotNull(latestOption.token, "token present for sort chip")
    }

    @Test
    fun parseOldestVideosReturnsOldestFirst() {
        val json = lenientJson.parseToJsonElement(fixture("videos_sorted_oldest.json"))
        val browse = ChannelBrowse()
        val page = browse.parseTabPage(json)

        assertTrue(page.items.isNotEmpty())
        val firstVideo = (page.items.first() as ChannelItem.Video).summary
        // Kurzgesagt's first recorded oldest video
        assertEquals("hOfRN0KihOU", firstVideo.id)
        assertTrue(firstVideo.title.contains("Evolution", true) || firstVideo.title.isNotBlank())
        assertNotNull(page.nextToken, "paging continuation token inside list")

        val sortGroup = page.filters.first()
        val oldestOption = sortGroup.options.first { it.label.contains("Oldest", true) }
        assertTrue(oldestOption.selected, "Oldest is marked selected")
    }

    @Test
    fun parseCoursesTabDetectsCoursesAndLessonCounts() {
        val json = lenientJson.parseToJsonElement(fixture("courses_tab.json"))
        val browse = ChannelBrowse()
        val page = browse.parseTabPage(json)

        assertTrue(page.items.isNotEmpty(), "courses parsed")
        val playlists = page.items.filterIsInstance<ChannelItem.Playlist>().map { it.playlist }
        assertTrue(playlists.isNotEmpty())
        val course = playlists.firstOrNull { it.isCourse }
        assertNotNull(course, "at least one playlist recognized as course")
        assertTrue(course.isCourse)
        assertNotNull(course.lessonCountText, "lesson count extracted")
        assertTrue(course.lessonCountText!!.contains("lesson", true))
    }

    @Test
    fun parsePostsTabExtractsBackstagePosts() {
        val json = lenientJson.parseToJsonElement(fixture("posts_tab.json"))
        val browse = ChannelBrowse()
        val page = browse.parseTabPage(json)

        assertTrue(page.items.isNotEmpty())
        val posts = page.items.filterIsInstance<ChannelItem.Post>().map { it.post }
        assertTrue(posts.isNotEmpty(), "posts extracted")
        val first = posts.first()
        assertTrue(first.id.isNotBlank())
        assertTrue(first.text.isNotBlank())
        assertNotNull(first.publishedText)
    }

    @Test
    fun parsePlaylistsTabExtractsDropdownSubmenuWithParams() {
        val json = lenientJson.parseToJsonElement(fixture("playlists_tab.json"))
        val browse = ChannelBrowse()
        val page = browse.parseTabPage(json)

        assertTrue(page.items.isNotEmpty())
        assertTrue(page.items.all { it is ChannelItem.Playlist })

        // Playlists tab uses sortFilterSubMenuRenderer with params
        val filterGroup = page.filters.firstOrNull { it.isDropdown }
        assertNotNull(filterGroup, "dropdown filter group found")
        assertTrue(filterGroup.options.size >= 2)
        assertTrue(filterGroup.options.any { it.params != null }, "options carry fresh browse params")
    }

    @Test
    fun parseAboutPanelExtractsFullChannelDetailsAndLinks() {
        val json = lenientJson.parseToJsonElement(fixture("about_panel.json"))
        val browse = ChannelBrowse()
        val about = browse.parseAbout(json, "UCEBb1b_L6zDS3xTUrIALZOw")

        assertTrue(about.description.isNotBlank())
        assertNotNull(about.joinedDateText)
        assertNotNull(about.viewCountText)
        assertTrue(about.viewCountText!!.contains("views", true))
        assertNotNull(about.country)
        assertTrue(about.links.isNotEmpty(), "external channel links extracted")
        assertTrue(about.links.any { it.url.contains("http") })
    }

    @Test
    fun parsePostDetailExtractsPostAndCommentsContinuation() {
        val json = lenientJson.parseToJsonElement(fixture("post_detail.json"))
        val browse = ChannelBrowse()
        val (post, commentsToken) = browse.parsePostDetail(json)!!

        assertTrue(post.id.isNotBlank())
        assertTrue(post.text.isNotBlank())
        assertNotNull(commentsToken, "comments continuation token present")
    }

    @Test
    fun parsePostCommentsReadsTheViewModelShape() {
        // The shape YouTube sends now (checked live): a thread holds a commentViewModel (a key); the text, author and counts are entities.
        val json = lenientJson.parseToJsonElement("""
            {"onResponseReceivedEndpoints":[{"reloadContinuationItemsCommand":{"continuationItems":[
              {"commentThreadRenderer":{"commentViewModel":{"commentViewModel":{"commentKey":"k1","commentId":"c1"}}}},
              {"commentThreadRenderer":{"commentViewModel":{"commentViewModel":{"commentKey":"k2","commentId":"c2"}}}}
            ]}}],
            "frameworkUpdates":{"entityBatchUpdate":{"mutations":[
              {"payload":{"commentEntityPayload":{"key":"k1","properties":{"commentId":"c1","content":{"content":"First!"},"publishedTime":"5 days ago"},
                "author":{"displayName":"@alice","avatarThumbnailUrl":"https://example.com/a.jpg","isCreator":true},
                "toolbar":{"likeCountNotliked":"65","replyCount":"1"}}}},
              {"payload":{"commentEntityPayload":{"key":"k2","properties":{"commentId":"c2","content":{"content":"Second"},"publishedTime":"1 day ago"},
                "author":{"displayName":"@bob"},"toolbar":{"likeCountNotliked":"","replyCount":"0"}}}}
            ]}}}
        """.trimIndent())
        val comments = ChannelBrowse().parsePostComments(json)
        assertEquals(listOf("c1", "c2"), comments.map { it.id })
        val c1 = comments[0]
        assertEquals("First!", c1.text); assertEquals("@alice", c1.author); assertEquals("5 days ago", c1.publishedText)
        assertEquals(65L, c1.likeCount); assertEquals(1, c1.replyCount); assertTrue(c1.isByCreator); assertEquals("https://example.com/a.jpg", c1.authorAvatarUrl)
        assertEquals(0L, comments[1].likeCount)
    }

    @Test
    fun parsePostCommentsStillReadsTheOldCommentRenderer() {
        val json = lenientJson.parseToJsonElement("""{"x":{"commentRenderer":{"commentId":"o1","authorText":{"simpleText":"Old"},"contentText":{"runs":[{"text":"hello"}]},"publishedTimeText":{"runs":[{"text":"2 days ago"}]}}}}""")
        val comments = ChannelBrowse().parsePostComments(json)
        assertEquals(1, comments.size); assertEquals("hello", comments[0].text); assertEquals("Old", comments[0].author)
    }

    @Test
    fun postDetailPicksTheCommentSectionContinuation() {
        val json = lenientJson.parseToJsonElement("""
            {"contents":[
              {"itemSectionRenderer":{"sectionIdentifier":"backstage-item-section","contents":[{"backstagePostThreadRenderer":{"post":{"backstagePostRenderer":{"postId":"p1","authorText":{"simpleText":"A"},"contentText":{"runs":[{"text":"hi"}]}}}}},
                {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"WRONG"}}}}]}},
              {"itemSectionRenderer":{"sectionIdentifier":"comment-item-section","contents":[{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"RIGHT"}}}}]}}
            ]}
        """.trimIndent())
        val (post, token) = ChannelBrowse().parsePostDetail(json)!!
        assertEquals("p1", post.id); assertEquals("RIGHT", token)
    }

    @Test
    fun threadRepliesTokenIsKeptOnTheComment() {
        val json = lenientJson.parseToJsonElement("""
            {"onResponseReceivedEndpoints":[{"reloadContinuationItemsCommand":{"continuationItems":[
              {"commentThreadRenderer":{"commentViewModel":{"commentViewModel":{"commentKey":"k1","commentId":"c1"}},
                "replies":{"commentRepliesRenderer":{"contents":[{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"REPLIES1"}}}}]}}}}
            ]}}],
            "frameworkUpdates":{"entityBatchUpdate":{"mutations":[
              {"payload":{"commentEntityPayload":{"key":"k1","properties":{"commentId":"c1","content":{"content":"Top"},"publishedTime":"now"},"author":{"displayName":"@a"},"toolbar":{"likeCountNotliked":"1","replyCount":"3"}}}}
            ]}}}
        """.trimIndent())
        val c = ChannelBrowse().parsePostComments(json).single()
        assertEquals(3, c.replyCount)
        assertEquals("n1:REPLIES1", c.repliesContinuation, "wrapped so only the native tier takes it")
    }

    @Test
    fun playlistLockupThumbnailComesFromTheCollectionThumbnail() {
        val json = lenientJson.parseToJsonElement("""
            {"lockupViewModel":{"contentId":"PL1","contentType":"LOCKUP_CONTENT_TYPE_PLAYLIST",
              "contentImage":{"collectionThumbnailViewModel":{"primaryThumbnail":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://i.ytimg.com/vi/x/small.jpg"},{"url":"https://i.ytimg.com/vi/x/big.jpg"}]}}}}},
              "metadata":{"lockupMetadataViewModel":{"title":{"content":"My playlist"}}}}}
        """.trimIndent())
        val ref = ChannelBrowse().parseLockupPlaylist(json["lockupViewModel"]!!)!!
        assertEquals("https://i.ytimg.com/vi/x/big.jpg", ref.thumbnailUrl)
    }

    @Test
    fun parseSearchTabExtractsSearchResults() {
        val json = lenientJson.parseToJsonElement(fixture("search_tab.json"))
        val browse = ChannelBrowse()
        val page = browse.parseTabPage(json)

        assertTrue(page.items.isNotEmpty(), "search results parsed")
        assertTrue(page.items.any { it is ChannelItem.Video })
    }

    @Test
    fun unknownRenderersAreCountedAndDoNotCrash() {
        val unknownRenderers = mutableListOf<String>()
        val browse = ChannelBrowse(onUnknownRenderer = { unknownRenderers += it })

        val dummyJson = lenientJson.parseToJsonElement("""
            {
                "contents": {
                    "twoColumnBrowseResultsRenderer": {
                        "tabs": [
                            {
                                "tabRenderer": {
                                    "endpoint": { "commandMetadata": { "webCommandMetadata": { "url": "/@test/videos" } } },
                                    "title": "Videos",
                                    "content": {
                                        "richGridRenderer": {
                                            "contents": [
                                                { "richItemRenderer": { "content": { "newFuturisticRenderer": { "id": "123" } } } }
                                            ]
                                        }
                                    }
                                }
                            }
                        ]
                    }
                }
            }
        """.trimIndent())

        val page = browse.parseTabPage(dummyJson)
        assertTrue(page.items.isEmpty())
        assertTrue(unknownRenderers.any { it.contains("newFuturisticRenderer") })
    }

    @Test
    fun cachingWorksForLandingAndTabs() = runTest {
        var networkCalls = 0
        val fakeTransport = FakeTransport { method, url, headers, body ->
            networkCalls++
            RawResponse(200, fixture("channel_landing.json"), emptyMap(), "")
        }

        val browse = ChannelBrowse(transport = fakeTransport)
        val res1 = browse.landing("UCEBb1b_L6zDS3xTUrIALZOw")
        assertIs<ExtractorResult.Success<*>>(res1)
        assertEquals(1, networkCalls)

        // Second call within TTL returns cached result without network request
        val res2 = browse.landing("UCEBb1b_L6zDS3xTUrIALZOw")
        assertIs<ExtractorResult.Success<*>>(res2)
        assertEquals(1, networkCalls)
    }

    @Test
    fun continuationWithForeignTokenReturnsTokenNotMine() = runTest {
        var networkCalls = 0
        val fakeTransport = FakeTransport { _, _, _, _ ->
            networkCalls++
            RawResponse(200, fixture("videos_tab.json"), emptyMap(), "")
        }

        val browse = ChannelBrowse(transport = fakeTransport)
        val tab = ChannelTab(ChannelTabKind.VIDEOS, "Videos", "videos_params", true)
        val res = browse.tab("UC123", tab, continuation = "foreign_or_np_token")
        assertIs<ExtractorResult.Failure>(res)
        assertIs<ExtractorError.TokenNotMine>(res.error)
        assertEquals(0, networkCalls, "Foreign token must not trigger network call")
    }

    @Test
    fun http400ContinuationReturnsTokenExpiredWithoutInternalRetry() = runTest {
        var attempts = 0
        val fakeTransport = FakeTransport { _, _, _, _ ->
            attempts++
            RawResponse(400, """{"error":{"code":400,"message":"Precondition check failed."}}""", emptyMap(), "")
        }

        val browse = ChannelBrowse(transport = fakeTransport)
        val tab = ChannelTab(ChannelTabKind.VIDEOS, "Videos", "videos_params", true)
        val res = browse.tab("UC123", tab, continuation = "n1:expired_token_400")
        assertIs<ExtractorResult.Failure>(res)
        assertIs<ExtractorError.TokenExpired>(res.error)
        assertEquals(1, attempts, "Must not retry page 1 on continuation 400")
    }

    @Test
    fun emptyParseWithoutRecognisedEmptyStateReturnsParseFailure() = runTest {
        val fakeTransport = FakeTransport { _, _, _, _ ->
            // JSON with contents but unrecognized renderers, not an empty-state message
            RawResponse(200, """
                {
                    "contents": {
                        "twoColumnBrowseResultsRenderer": {
                            "tabs": [
                                {
                                    "tabRenderer": {
                                        "content": {
                                            "unknownCustomRenderer": { "someField": 123 }
                                        }
                                    }
                                }
                            ]
                        }
                    }
                }
            """.trimIndent(), emptyMap(), "")
        }

        val browse = ChannelBrowse(transport = fakeTransport)
        val tab = ChannelTab(ChannelTabKind.VIDEOS, "Videos", "videos_params", true)
        val res = browse.tab("UC123", tab)
        assertIs<ExtractorResult.Failure>(res)
        val err = res.error
        assertIs<ExtractorError.ParseFailure>(err)
        assertTrue(err.message.contains("Empty tab parse without recognised empty-state"), "Error message: ${err.message}")
        assertTrue(err.message.contains("unknownCustomRenderer"), "Must list renderer keys: ${err.message}")
    }

    @Test
    fun emptyParseWithRecognisedEmptyStateReturnsSuccessEmpty() = runTest {
        val fakeTransport = FakeTransport { _, _, _, _ ->
            RawResponse(200, """
                {
                    "contents": {
                        "twoColumnBrowseResultsRenderer": {
                            "tabs": [
                                {
                                    "tabRenderer": {
                                        "content": {
                                            "messageRenderer": {
                                                "text": { "runs": [{ "text": "This channel has no videos." }] }
                                            }
                                        }
                                    }
                                }
                            ]
                        }
                    }
                }
            """.trimIndent(), emptyMap(), "")
        }

        val browse = ChannelBrowse(transport = fakeTransport)
        val tab = ChannelTab(ChannelTabKind.VIDEOS, "Videos", "videos_params", true)
        val res = browse.tab("UC123", tab)
        assertIs<ExtractorResult.Success<*>>(res)
        val page = (res as ExtractorResult.Success).value
        assertTrue(page.items.isEmpty())
        assertTrue(page.shelves.isEmpty())
    }

    @Test
    fun unknownRendererReportingIsRateLimitedToOnePerHour() {
        val reported = mutableListOf<String>()
        val browse = ChannelBrowse(onUnknownRenderer = { reported += it })

        // Report the same unknown renderer multiple times in quick succession
        browse.reportUnknownRenderer("newShinyRenderer")
        browse.reportUnknownRenderer("newShinyRenderer")
        browse.reportUnknownRenderer("newShinyRenderer")
        browse.reportUnknownRenderer("anotherRenderer")

        assertEquals(2, reported.size, "Duplicate unknown renderer reports within 1 hour must be dropped")
        assertEquals(listOf("newShinyRenderer", "anotherRenderer"), reported)
    }

    @Test
    fun refreshParamBypassesAndClearsTabCache() = runTest {
        var networkCalls = 0
        val fakeTransport = FakeTransport { _, _, _, _ ->
            networkCalls++
            RawResponse(200, fixture("videos_tab.json"), emptyMap(), "")
        }

        val browse = ChannelBrowse(transport = fakeTransport)
        val tab = ChannelTab(ChannelTabKind.VIDEOS, "Videos", "videos_params", true)

        // Call 1: uncached, network call
        val r1 = browse.tab("UC123", tab)
        assertIs<ExtractorResult.Success<*>>(r1)
        assertEquals(1, networkCalls)

        // Call 2: cached, no network call
        val r2 = browse.tab("UC123", tab)
        assertIs<ExtractorResult.Success<*>>(r2)
        assertEquals(1, networkCalls)

        // Call 3: refresh = true, network call
        val r3 = browse.tab("UC123", tab, refresh = true)
        assertIs<ExtractorResult.Success<*>>(r3)
        assertEquals(2, networkCalls)
    }

    @Test
    fun mapsHttpErrorsCorrectly() = runTest {
        val t429 = FakeTransport { _, _, _, _ -> RawResponse(429, "", emptyMap(), "") }
        val b429 = ChannelBrowse(transport = t429)
        assertIs<ExtractorError.RateLimited>((b429.landing("UC123") as ExtractorResult.Failure).error)

        val t403 = FakeTransport { _, _, _, _ -> RawResponse(403, "", emptyMap(), "") }
        val b403 = ChannelBrowse(transport = t403)
        assertIs<ExtractorError.Blocked>((b403.landing("UC123") as ExtractorResult.Failure).error)

        val t500 = FakeTransport { _, _, _, _ -> RawResponse(500, "", emptyMap(), "") }
        val b500 = ChannelBrowse(transport = t500)
        assertIs<ExtractorError.TierUnavailable>((b500.landing("UC123") as ExtractorResult.Failure).error)
    }

    /**
     * A channel with members-only videos (shape of Linus Tech Tips' Videos tab, 2026-12-05, report 242): the first chip is a dropdown whose menu
     * holds the sorts, beside the toggles. The sorts become a group of their own, with YouTube's selection; the toggles stay chips.
     */
    @Test
    fun aDropdownChipsMenuIsTheSortGroupBesideTheMembersToggles() {
        fun cont(t: String) = """{"innertubeCommand":{"continuationCommand":{"token":"$t"}}}"""
        fun item(label: String, t: String, sel: Boolean) = """{"listItemViewModel":{"title":{"content":"$label"},${if (sel) "\"isSelected\":true," else ""}"rendererContext":{"commandContext":{"onTap":${cont(t)}}}}}"""
        val raw = """{"header":{"chipBarViewModel":{"chips":[
            {"chipViewModel":{"text":"Latest","displayType":"CHIP_VIEW_MODEL_DISPLAY_TYPE_DROP_DOWN","tapCommand":{"innertubeCommand":{"showSheetCommand":{"panelLoadingStrategy":{"inlineContent":{"sheetViewModel":{"content":{"listViewModel":{"listItems":[
                ${item("Latest", "mLatest", true)},${item("Popular", "mPopular", false)},${item("Oldest", "mOldest", false)}]}}}}}}}}}},
            {"chipViewModel":{"text":"Members only","selected":true,"tapCommand":${cont("off")}}},
            {"chipViewModel":{"text":"Public","selected":false,"tapCommand":${cont("public")}}}
        ]}}}"""
        val groups = ChannelBrowse().parseFilters(lenientJson.parseToJsonElement(raw))
        assertEquals(2, groups.size, "$groups")
        val (sort, toggles) = groups
        assertEquals(listOf("Latest", "Popular", "Oldest"), sort.options.map { it.label })
        assertEquals(listOf("mLatest", "mPopular", "mOldest"), sort.options.map { it.token })
        assertEquals(listOf(true, false, false), sort.options.map { it.selected })
        assertEquals(listOf("Members only", "Public"), toggles.options.map { it.label })
        assertEquals(listOf(true, false), toggles.options.map { it.selected })
        assertEquals("off", toggles.options[0].token, "the selected toggle's token turns it off")
    }

    /** The About panel in the header of every channel answer: a list with a token of its own. */
    private val aboutPanel = """{"pageHeaderRenderer":{"onTap":{"showEngagementPanelEndpoint":{"engagementPanel":{"engagementPanelSectionListRenderer":{"content":
        {"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[${more("ABOUT")}]}}]}}}}}}}}"""
    private fun more(token: String) = """{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"$token"}}}}"""
    private fun video(id: String) = """{"videoRenderer":{"videoId":"$id","title":{"simpleText":"Video $id"}}}"""
    private fun tabPage(content: String) = ChannelBrowse().parseTabPage(
        lenientJson.parseToJsonElement("""{"contents":{"tabs":[{"tabRenderer":{"content":$content}}]},"header":$aboutPanel}"""),
    )

    @Test
    fun theAboutPanelsTokenIsNotTheNextPage() {
        val grid = tabPage("""{"richGridRenderer":{"contents":[{"richItemRenderer":{"content":${video("a")}}},${more("VIDEOS")}]}}""")
        assertEquals("n1:VIDEOS", grid.nextToken, "a grid of videos, Shorts or live streams")
        val playlists = tabPage("""{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[{"gridRenderer":{"items":[${video("a")},${more("LISTS")}]}}]}}]}}""")
        assertEquals("n1:LISTS", playlists.nextToken, "the grid of playlists")
        val posts = tabPage("""{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[${video("a")},${more("POSTS")}]}}]}}""")
        assertEquals("n1:POSTS", posts.nextToken, "the list of posts")
        val last = tabPage("""{"richGridRenderer":{"contents":[{"richItemRenderer":{"content":${video("a")}}}]}}""")
        assertNull(last.nextToken, "a tab that is complete has no next page")
    }

    @Test
    fun searchInAChannelHasItsNextPageBesideTheSectionsAndLaterPagesInSections() {
        val first = tabPage("""{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[${video("a")}]}},${more("SEARCH")}]}}""")
        assertEquals("n1:SEARCH", first.nextToken)
        val second = ChannelBrowse().parseTabPage(lenientJson.parseToJsonElement(
            """{"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[
                {"itemSectionRenderer":{"contents":[${video("b")}]}},{"itemSectionRenderer":{"contents":[${video("c")}]}},${more("SEARCH3")}]}}]}""",
        ))
        assertEquals(listOf("b", "c"), second.items.map { (it as ChannelItem.Video).summary.id })
        assertEquals("n1:SEARCH3", second.nextToken)
    }
}
