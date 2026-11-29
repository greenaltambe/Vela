package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import kotlin.test.*

/** YouTube's custom feeds: what the chips offer, and what is sent to make, rename and delete one. The shapes are those youtube.com answered on 2026-11-29. */
class CustomFeedTest {
    private fun chip(label: String, token: String, unique: String, menu: String = "") =
        """{"chipCloudChipRenderer":{"text":{"runs":[{"text":"$label"}]},"navigationEndpoint":{"continuationCommand":{"token":"$token"}},"uniqueId":"$unique"$menu}}"""

    private fun menu(unique: String, n: Int) = ""","trailingButton":{"buttonViewModel":{"onTap":{"innertubeCommand":{"showSheetCommand":{"items":[
        {"innertubeCommand":{"showDialogCommand":{"content":{"feedFilterChipRenameFormViewModel":{
            "textField":{"onType":{"commandExecutorCommand":{"commands":[{"filterChipUpdateCommand":{"chipUniqueId":"$unique"}},{"submitFormCommand":{"formId":"f$n"}}]}}},
            "customFeedFormSchema":{"id":"f$n","fieldSchemas":{"updatedFeedName":{"validationSchema":{"syncStep":{"rules":[{"lengthValidationRule":{"minLength":1,"maxLength":20}}]}}}},
              "submitConfig":{"params":"params$n","submitFormId":"SFrename_feed_form"}}}}}}},
        {"innertubeCommand":{"showDialogCommand":{"footer":{"onTap":{"innertubeCommand":{"commandExecutorCommand":{"commands":[
            {"filterChipDeletionCommand":{"chipUniqueId":"$unique"}},{"feedbackEndpoint":{"feedbackToken":"delete$n"}},{"dismissDialogEndpoint":{}}]}}}}}}}]}}}}}"""

    private fun home(vararg custom: Pair<String, Int>) = """{"feedFilterChipBarRenderer":{"contents":[
        ${chip("Make a feed", "tok-create", "ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_CREATE_FEED")},
        ${custom.joinToString(",") { (label, n) -> chip(label, "tok$n", "ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_$n", menu("ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_$n", n)) }},
        ${chip("Gaming", "tok-g", "ATTRIBUTE_FILTER_TYPE_TOPIC")}]}}"""

    private val form = """{"feedCustomizationFormViewModel":{"submitButton":{"onTap":{"innertubeCommand":{"talkToRecsNextCommand":{"stepIds":["fmf_step_id"],
        "command":{"continuationCommand":{"token":"tok-form"}}}}}}}}"""

    /** The form on a feed's own page, with the description it was made from. */
    private fun feedForm(n: Int, description: String) = """{"feedCustomizationFormViewModel":{"targetId":"fmf_form_target_id_ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_$n","textInputValue":{"content":"$description"},
        "submitButton":{"onTap":{"innertubeCommand":{"talkToRecsNextCommand":{"stepIds":["fmf_step_id"],"command":{"continuationCommand":{"token":"tok-feed-form"}}}}}}}}"""
    private fun renamed(n: Int, name: String) = """{"a":[{"filterChipUpdateCommand":{"chipUniqueId":"ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_$n","formId":"f"}},
        {"filterChipUpdateCommand":{"chipUniqueId":"ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_$n","updatedTitle":{"runs":[{"text":"$name"}]}}}]}"""

    @Test fun aFeedsDescriptionIsReadFromItsPageAndReplaced() = runBlocking<Unit> {
        val shown = chips("Mine" to 1).single { it.feed != null }
        page = feedForm(1, "chess endgames")
        assertEquals(ActionResult.Ok to "chess endgames", actions.customFeedDescription(shown))
        assertTrue(writes().isEmpty(), "reading changes nothing")
        answers = answers + ("create" to renamed(1, "Pasta"))
        assertEquals(ActionResult.Ok to "Pasta", actions.changeCustomFeed(shown, "pasta instead"))
        writes().single().second.let { body -> for (part in listOf("\"continuation\":\"tok-feed-form\"", "\"userQuery\":\"pasta instead\"")) assertTrue(part in body, "$part in $body") }
        // No new name, but the form comes back holding the new text: changed under the same name.
        answers = answers + ("create" to feedForm(1, "more pasta"))
        assertEquals(ActionResult.Ok to "Mine", actions.changeCustomFeed(shown, "more pasta"))
        // Neither: not taken as done.
        answers = answers + ("create" to renamed(2, "Another feed's"))
        assertTrue(assertIs<ActionResult.Failed>(actions.changeCustomFeed(shown, "x").first).message.contains("did not change"))
    }

    @Test fun aFormThatDoesNotNameTheFeedIsNeverSentTo() = runBlocking<Unit> {
        val shown = chips("Mine" to 1).single { it.feed != null }
        for (wrong in listOf(form, feedForm(2, "other"), feedForm(11, "other"), "{}")) {
            page = wrong; sent.clear()
            assertIs<ActionResult.Failed>(actions.changeCustomFeed(shown, "x").first)
            assertTrue(writes().isEmpty(), "nothing was written to $wrong")
        }
    }

    private fun json(s: String) = lenientJson.parseToJsonElement(s)
    private fun chips(vararg custom: Pair<String, Int>) = InnertubeParsers.homeChips(json(home(*custom)))

    @Test fun eachCustomChipCarriesOnlyItsOwnCommands() {
        val all = chips("Mine" to 1, "Other" to 2)
        assertEquals(listOf(CustomFeedHandle("ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_1", "params1", "SFrename_feed_form", "delete1", 20), CustomFeedHandle("ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_2", "params2", "SFrename_feed_form", "delete2", 20)), all.mapNotNull { it.feed })
        assertNull(all.single { it.label == "Gaming" }.feed); assertNull(all.single { it.label == "Make a feed" }.feed)
        // A menu that names another chip gives this one nothing.
        val crossed = InnertubeParsers.homeChips(json("""{"feedFilterChipBarRenderer":{"contents":[${chip("Mine", "t", "ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_1", menu("ATTRIBUTE_FILTER_TYPE_CUSTOM_FEED_9", 9))}]}}"""))
        assertNull(crossed.single().feed)
    }

    @Test fun theFormAndTheAnswersAreRead() {
        assertEquals(CustomFeedForm("tok-form", listOf("fmf_step_id")), InnertubeParsers.customFeedForm(json(form)))
        assertNull(InnertubeParsers.customFeedForm(json("{}")))
        assertEquals("Chess", InnertubeParsers.createdFeedName(json("""{"filterChipInsertionCommand":{"chip":{"chipCloudChipRenderer":{"text":{"runs":[{"text":"Chess"}]}}}}}""")))
        assertNull(InnertubeParsers.createdFeedName(json("""{"responseContext":{}}""")))
        assertTrue(InnertubeParsers.customFeedRenamed(json("""{"submitResult":{"renameCustomFeedFormResult":{}}}""")))
        assertFalse(InnertubeParsers.customFeedRenamed(json("""{"submitError":{}}""")))
        assertTrue(InnertubeParsers.feedbackProcessed(json("""{"feedbackResponses":[{"isProcessed":true}]}""")))
        assertFalse(InnertubeParsers.feedbackProcessed(json("""{"feedbackResponses":[{"isProcessed":false}]}""")))
    }

    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val accounts = AccountManager(db, CredentialStore(InMemorySecretStore())).also {
        it.addGoogle(GoogleIdentity("T", "t@example.com", null, "UCx"), CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "AbCdEfGhIjKlMnOp/12345", ".youtube.com"))))
    }
    private val sent = mutableListOf<Pair<String, String>>()
    private var current = home("Mine" to 1)
    /** What the open feed's page holds. */
    private var page = "{}"
    private var answers = mapOf("create" to """{"filterChipInsertionCommand":{"chip":{"chipCloudChipRenderer":{"text":{"runs":[{"text":"Chess"}]}}}}}""", "submit_form" to """{"submitResult":{"renameCustomFeedFormResult":{}}}""", "feedback" to """{"feedbackResponses":[{"isProcessed":true}]}""")
    private val transport = FakeTransport { _, url, _, body ->
        val endpoint = url.substringAfter("/youtubei/v1/").substringBefore('?')
        val b = body.orEmpty()
        sent += endpoint to b
        val answer = when {
            "FEwhat_to_watch" in b -> current
            "tok-create" in b -> form
            "\"continuation\":\"tok1\"" in b -> page
            "browseTalk2recsFormData" in b -> answers.getValue("create")
            else -> answers.getValue(endpoint)
        }
        RawResponse(200, answer, emptyMap(), "")
    }
    private val actions = InnertubeAccountActions(accounts, GovernorRegistry(limits = { GovernorLimits(minSpacingMs = 0, browsePerMinute = 100) }, sleeper = {}), transport, WebClient("WEB", "2.0", "en", "US", "UA"))
    private fun writes() = sent.filter { (e, b) -> e != "browse" || "browseTalk2recsFormData" in b }

    @Test fun creatingSendsTheDescriptionAndGivesYouTubesName() = runBlocking<Unit> {
        val (result, name) = actions.createCustomFeed("chess \"endgames\"")
        assertEquals(ActionResult.Ok, result); assertEquals("Chess", name)
        val body = writes().single().second
        for (part in listOf("\"continuation\":\"tok-form\"", "\"userQuery\":\"chess \\\"endgames\\\"\"", "\"submittedStepIds\":[\"fmf_step_id\"]", "\"selectedChipTokens\":[]")) assertTrue(part in body, "$part in $body")
    }

    @Test fun renamingAndDeletingUseTheFeedsHandleAsItIsNow() = runBlocking<Unit> {
        val shown = chips("Mine" to 1).single { it.feed != null }
        assertEquals(ActionResult.Ok, actions.renameCustomFeed(shown, "New name"))
        writes().single().let { (endpoint, body) ->
            assertEquals("submit_form", endpoint)
            for (part in listOf("\"updatedFeedName\":\"New name\"", "\"params\":\"params1\"", "\"submitFormId\":\"SFrename_feed_form\"", "SUBMIT_ACTION_SUBMISSION")) assertTrue(part in body, "$part in $body")
        }
        sent.clear()
        assertEquals(ActionResult.Ok, actions.deleteCustomFeed(shown))
        writes().single().let { (endpoint, body) -> assertEquals("feedback", endpoint); assertTrue("\"feedbackTokens\":[\"delete1\"]" in body, body) }
    }

    @Test fun aFeedThatIsNoLongerTheOneShownIsLeftAlone() = runBlocking<Unit> {
        val shown = chips("Mine" to 1).single { it.feed != null }
        // Another feed has taken its id, or it was renamed elsewhere.
        for (now in listOf(home("Somebody else" to 1), home("Mine" to 2))) {
            current = now; sent.clear()
            val r = actions.deleteCustomFeed(shown)
            assertTrue(assertIs<ActionResult.Failed>(r).message.contains("changed"), r.toString())
            assertIs<ActionResult.Failed>(actions.renameCustomFeed(shown, "x"))
            assertTrue(writes().isEmpty(), "nothing was written")
        }
    }

    @Test fun anAnswerThatDoesNotConfirmIsAFailure() = runBlocking<Unit> {
        answers = mapOf("create" to """{"responseContext":{}}""", "submit_form" to "{}", "feedback" to """{"feedbackResponses":[{"isProcessed":false}]}""")
        val shown = chips("Mine" to 1).single { it.feed != null }
        assertTrue(assertIs<ActionResult.Failed>(actions.createCustomFeed("x").first).message.contains("did not make"))
        assertIs<ActionResult.Failed>(actions.renameCustomFeed(shown, "y"))
        assertIs<ActionResult.Failed>(actions.deleteCustomFeed(shown))
    }
}
