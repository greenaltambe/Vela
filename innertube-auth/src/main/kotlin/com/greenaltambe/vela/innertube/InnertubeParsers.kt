package com.greenaltambe.vela.innertube

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class AccountInfo(val displayName: String, val email: String?, val avatarUrl: String?, val channelId: String?)
/** One profile (the main channel or a brand channel) of the signed-in Google account. [pageId] is what `X-Goog-PageId` carries to act as that channel; null for the main one. ASSUMPTION: read from `datasyncId` as "<pageId>||<userId>"; not verified because the test account has a single profile. */
data class ProfileInfo(val name: String, val selected: Boolean, val pageId: String?)
data class AccountPlaylistInfo(val id: String, val title: String, val videoCount: Int?, val thumbnailUrl: String?)
data class AccountPlaylistVideo(val videoId: String, val title: String, val channelName: String?, val durationSeconds: Long?, val setVideoId: String?, val channelId: String = "", val viewCount: Long? = null)
/** [bell]: the channel's notification level on YouTube, when the listing shows its bell (`FEchannels` does); null when it does not. */
data class SubscribedChannelInfo(val channelId: String, val title: String, val avatarUrl: String?, val bell: com.greenaltambe.vela.data.NotifyLevel? = null)

/** One entry of the account's notification inbox (the bell on youtube.com). [videoId]: the video it opens, null for a post, a comment reply and the like. */
data class InboxItem(val id: String, val videoId: String?, val message: String, val read: Boolean)

/** Path-based extractors over youtubei JSON. Each returns null / empty when the shape is not there. */
object InnertubeParsers {
    /** Null for the signed-out menu (it has no `activeAccountHeaderRenderer`). */
    fun accountInfo(json: JsonElement): AccountInfo? {
        val h = json.findAll("activeAccountHeaderRenderer").firstOrNull() ?: return null
        val name = h["accountName"].text() ?: return null
        val avatar = h["accountPhoto"]["thumbnails"].array.lastOrNull()["url"].string
        val channelId = json.findAll("browseEndpoint").firstNotNullOfOrNull { it["browseId"].string?.takeIf { id -> id.startsWith("UC") } }
        return AccountInfo(name, h["email"].text(), avatar, channelId)
    }

    /** Channels in a browse/continuation response: grid channel cards, channel rows and their link-card cousins. */
    fun channels(json: JsonElement): List<SubscribedChannelInfo> =
        (json.findAll("gridChannelRenderer") + json.findAll("channelRenderer")).mapNotNull { c ->
            val id = c["channelId"].string ?: return@mapNotNull null
            SubscribedChannelInfo(id, c["title"].text() ?: return@mapNotNull null, c["thumbnail"]["thumbnails"].array.lastOrNull()["url"].string?.let { if (it.startsWith("//")) "https:$it" else it }, bell(c))
        }

    /**
     * The bell of one subscribed channel row: the toggle button's current state, told by its icon (measured on `FEchannels` 2026-12-07:
     * NOTIFICATIONS_ACTIVE is All, NOTIFICATIONS_NONE is Personalized, NOTIFICATIONS_OFF is None).
     */
    fun bell(channel: JsonElement?): com.greenaltambe.vela.data.NotifyLevel? {
        val t = channel.findAll("subscriptionNotificationToggleButtonRenderer").firstOrNull() ?: return null
        val current = (t["currentStateId"] as? JsonPrimitive)?.contentOrNull ?: return null
        val icon = t["states"].array.firstOrNull { (it["stateId"] as? JsonPrimitive)?.contentOrNull == current }["state"]["buttonRenderer"]["icon"]["iconType"].string
        return when (icon) {
            "NOTIFICATIONS_ACTIVE" -> com.greenaltambe.vela.data.NotifyLevel.ALL
            "NOTIFICATIONS_NONE" -> com.greenaltambe.vela.data.NotifyLevel.PERSONALIZED
            "NOTIFICATIONS_OFF" -> com.greenaltambe.vela.data.NotifyLevel.NONE
            else -> null
        }
    }

    /** The entries of `notification/get_notification_menu` (the inbox), newest first. */
    fun notificationInbox(json: JsonElement): List<InboxItem> = json.findAll("notificationRenderer").mapNotNull { n ->
        val id = n["notificationId"].string ?: return@mapNotNull null
        val endpoint = n["navigationEndpoint"]
        val videoId = endpoint["watchEndpoint"]["videoId"].string
            ?: endpoint["reelWatchEndpoint"]["videoId"].string
            ?: endpoint["commandMetadata"]["webCommandMetadata"]["url"].string?.let { Regex("[?&]v=([A-Za-z0-9_-]{11})").find(it)?.groupValues?.get(1) }
        InboxItem(id, videoId, n["shortMessage"].text().orEmpty(), (n["read"] as? JsonPrimitive)?.contentOrNull == "true")
    }

    /**
     * The `params` of `notification/modify_channel_preference` for [channelId] at [level]. YouTube hands these out with each channel's bell menu; they
     * are a fixed message (measured on 60 channels, 2026-12-07): field 1 the channel id, field 2 {1: level} with All 2, Personalized 1, None 3, then
     * the constant `18 00 20 04 52 08 0a 02 08 01 12 00 18 00`. Base64url, with its padding written as %3D like YouTube's own.
     */
    fun bellParams(channelId: String, level: com.greenaltambe.vela.data.NotifyLevel): String {
        val code = when (level) { com.greenaltambe.vela.data.NotifyLevel.ALL -> 2; com.greenaltambe.vela.data.NotifyLevel.PERSONALIZED -> 1; com.greenaltambe.vela.data.NotifyLevel.NONE -> 3 }
        val id = channelId.encodeToByteArray()
        require(id.size < 128) { "channel id too long" }
        val bytes = byteArrayOf(0x0a, id.size.toByte()) + id + byteArrayOf(0x12, 0x02, 0x08, code.toByte(), 0x18, 0x00, 0x20, 0x04, 0x52, 0x08, 0x0a, 0x02, 0x08, 0x01, 0x12, 0x00, 0x18, 0x00)
        return java.util.Base64.getUrlEncoder().encodeToString(bytes).replace("=", "%3D")
    }

    fun continuationToken(json: JsonElement): String? =
        json.findAll("continuationCommand").firstNotNullOfOrNull { it["token"].string }

    /**
     * The token that loads the next page of a feed: the one in the list's own continuation item. Not [continuationToken], which returns the first
     * continuation command anywhere and on Home that can be a chip's token (the chip bar comes before the list).
     */
    fun feedContinuation(json: JsonElement): String? =
        json.findAll("continuationItemRenderer").firstNotNullOfOrNull { it["continuationEndpoint"]["continuationCommand"]["token"].string }

    /** The chips of the Home chip bar, in YouTube's order; empty when the response has none (signed out, or a continuation page). */
    fun homeChips(json: JsonElement): List<com.greenaltambe.vela.auth.HomeChip> {
        val bar = json.findAll("feedFilterChipBarRenderer").firstOrNull() ?: return emptyList()
        return bar.findAll("chipCloudChipRenderer").mapNotNull { c ->
            val label = c["text"].text()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val token = c["navigationEndpoint"]["continuationCommand"]["token"].string
            val unique = c["uniqueId"].string.orEmpty()
            val kind = when {
                unique.endsWith("CUSTOM_FEED_CREATE_FEED") -> com.greenaltambe.vela.auth.HomeChipKind.CREATE_CUSTOM_FEED
                Regex("CUSTOM_FEED_\\d+$").containsMatchIn(unique) -> com.greenaltambe.vela.auth.HomeChipKind.CUSTOM_FEED
                token == null && (c["isSelected"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true" -> com.greenaltambe.vela.auth.HomeChipKind.ALL
                else -> com.greenaltambe.vela.auth.HomeChipKind.TOPIC
            }
            com.greenaltambe.vela.auth.HomeChip(label, token, (c["isSelected"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true", kind,
                if (kind == com.greenaltambe.vela.auth.HomeChipKind.CUSTOM_FEED) customFeedHandle(c, unique) else null)
        }
    }

    /** The rename form and the delete command in a custom feed chip's menu; only commands that name this chip. Null when the chip offers neither. */
    private fun customFeedHandle(chip: JsonElement, uniqueId: String): com.greenaltambe.vela.auth.CustomFeedHandle? {
        val rename = chip.findAll("feedFilterChipRenameFormViewModel").firstOrNull { form -> form.findAll("filterChipUpdateCommand").any { it["chipUniqueId"].string == uniqueId } }
        val schema = rename?.findAll("customFeedFormSchema")?.firstOrNull()
        val submit = schema?.get("submitConfig")
        val longest = schema?.findAll("lengthValidationRule")?.firstOrNull()?.get("maxLength")?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() }
        val delete = chip.findAll("commandExecutorCommand").firstNotNullOfOrNull { executor ->
            val commands = executor["commands"].array
            if (commands.none { it["filterChipDeletionCommand"]["chipUniqueId"].string == uniqueId }) null
            else commands.firstNotNullOfOrNull { it["feedbackEndpoint"]["feedbackToken"].string }
        }
        val params = submit["params"].string
        val formId = submit["submitFormId"].string
        return if ((params == null || formId == null) && delete == null) null else com.greenaltambe.vela.auth.CustomFeedHandle(uniqueId, params, formId, delete, longest ?: 20)
    }

    /** The "describe what you want to see" form in the answer to the create chip; null when the page has none. */
    fun customFeedForm(json: JsonElement): com.greenaltambe.vela.auth.CustomFeedForm? {
        val form = json.findAll("feedCustomizationFormViewModel").firstOrNull() ?: return null
        val send = form.findAll("talkToRecsNextCommand").firstOrNull() ?: return null
        val token = send["command"]["continuationCommand"]["token"].string ?: return null
        val steps = send["stepIds"].array.mapNotNull { it.string }
        if (steps.isEmpty()) return null
        return com.greenaltambe.vela.auth.CustomFeedForm(token, steps, form["textInputValue"]["content"].string, form["targetId"].string)
    }

    /** The name of the chip YouTube put in the bar in answer to the create form; null when it made none. */
    fun createdFeedName(json: JsonElement): String? =
        json.findAll("filterChipInsertionCommand").firstNotNullOfOrNull { it["chip"]["chipCloudChipRenderer"]["text"].text()?.takeIf { name -> name.isNotBlank() } }

    /** The name the feed [uniqueId] has after its description was changed, as the answer gives it; null when the answer says nothing of that. */
    fun updatedFeedName(json: JsonElement, uniqueId: String): String? = json.findAll("filterChipUpdateCommand")
        .filter { it["chipUniqueId"].string == uniqueId }.firstNotNullOfOrNull { it["updatedTitle"].text()?.takeIf { name -> name.isNotBlank() } }

    fun customFeedRenamed(json: JsonElement): Boolean = json.findAll("renameCustomFeedFormResult").firstOrNull() != null

    /**
     * The feedback command behind the item of a card's menu whose picture is one of [icons]; null when the menu has none. Known by the picture because
     * the words follow the language.
     */
    fun menuFeedbackToken(card: JsonElement, icons: Set<String>): String? =
        (card.findAll("listItemViewModel").filter { it.at("leadingImage", "sources", 0, "clientResource", "imageName").string in icons } +
            card.findAll("menuServiceItemRenderer").filter { it.at("icon", "iconType").string in icons })
            .firstNotNullOfOrNull { item -> item.findAll("feedbackEndpoint").firstNotNullOfOrNull { it["feedbackToken"].string } }

    /** Whether a feedback command was taken. */
    fun feedbackProcessed(json: JsonElement): Boolean = json["feedbackResponses"].array.any { (it["isProcessed"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true" }

    /** True when a browse response is the "sign in" prompt instead of content. */
    fun isSignedOutPage(json: JsonElement): Boolean = json.findAll("signInEndpoint").isNotEmpty() && json.findAll("activeAccountHeaderRenderer").isEmpty()

    /** Playlists in a browse response: classic grid/playlist renderers and the newer lockup view models (whose content id is the playlist id). */
    fun playlists(json: JsonElement): List<AccountPlaylistInfo> {
        val classic = (json.findAll("gridPlaylistRenderer") + json.findAll("playlistRenderer")).mapNotNull { p ->
            val id = p["playlistId"].string ?: return@mapNotNull null
            AccountPlaylistInfo(id, p["title"].text() ?: return@mapNotNull null, p["videoCountText"].text()?.filter { it.isDigit() }?.toIntOrNull() ?: p["videoCount"].string?.toIntOrNull(),
                p["thumbnail"]["thumbnails"].array.lastOrNull()["url"].string)
        }
        val lockups = json.findAll("lockupViewModel").mapNotNull { l ->
            if (l["contentType"].string?.contains("PLAYLIST") != true) return@mapNotNull null
            val id = l["contentId"].string ?: return@mapNotNull null
            val title = l["metadata"]["lockupMetadataViewModel"]["title"]["content"].string ?: return@mapNotNull null
            AccountPlaylistInfo(id, title, null, null)
        }
        return classic + lockups
    }

    /** The service's own refusal (`{"error":{"code":..,"message":..}}`), or null. */
    fun apiError(json: JsonElement): String? =
        (json as? kotlinx.serialization.json.JsonObject)?.get("error")?.let { e -> "${e["code"].string ?: ""} ${e["message"].string ?: ""}".trim().ifEmpty { "error" } }

    /** `likeStatus` is LIKE, DISLIKE or INDIFFERENT somewhere in the watch-page response. */
    fun rating(json: JsonElement): Rating? = json.findAll("likeStatus").firstNotNullOfOrNull {
        when ((it as? kotlinx.serialization.json.JsonPrimitive)?.content) { "LIKE" -> Rating.LIKE; "DISLIKE" -> Rating.DISLIKE; "INDIFFERENT" -> Rating.NONE; else -> null }
    }

    /** The channel page carries both buttons' templates (subscribed=false and =true); only `subscriptionStateEntity` says which is current. */
    fun subscribed(json: JsonElement): Boolean? = json.findAll("subscriptionStateEntity").firstNotNullOfOrNull { (it["subscribed"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull() }

    /**
     * Videos in a feed response: classic `videoRenderer`s (also inside `richItemRenderer`) and the newer video lockups. Entries without an id or title
     * are skipped. NOTE: written from the documented shapes; the throwaway account's Home feed is empty, so a real recommended feed was not seen.
     */
    /** A "Members only" badge on a renderer: the badge style on classic renderers, the badge text on lockups. */
    internal fun isMembersOnly(renderer: JsonElement): Boolean {
        val s = renderer.toString()
        return s.contains("MEMBERS_ONLY") || s.contains("\"Members only\"") || s.contains("\"Members first\"")
    }

    /**
     * Every video anywhere in a response, whatever it sits in: right for the account's own lists (history). Home uses [HomeFeedParser], which keeps
     * YouTube's groups apart from the feed.
     */
    fun videos(json: JsonElement): List<com.greenaltambe.vela.extractor.VideoSummary> =
        (json.findAll("videoRenderer").mapNotNull(::videoRenderer) + json.findAll("lockupViewModel").mapNotNull(::videoLockup)).distinctBy { it.id }

    /** The videos in a watch page's suggestion column (`next` → `secondaryResults`), in order; its playlists and mixes are left out. */
    fun related(json: JsonElement): List<com.greenaltambe.vela.extractor.VideoSummary> =
        json.at("contents", "twoColumnWatchNextResults", "secondaryResults")?.let(::videos).orEmpty()

    /** One classic `videoRenderer` (or `gridVideoRenderer`); null without an id or a title. */
    internal fun videoRenderer(v: JsonElement): com.greenaltambe.vela.extractor.VideoSummary? {
        val id = v["videoId"].string ?: return null
        val owner = v["ownerText"] ?: v["longBylineText"] ?: v["shortBylineText"]
        val channels = VideoChannels.collaboration(owner)
        val channelId = channels.firstOrNull()?.id ?: owner["runs"][0]["navigationEndpoint"]["browseEndpoint"]["browseId"].string ?: ""
        return com.greenaltambe.vela.extractor.VideoSummary(
            id, v["title"].text() ?: return null,
            channelId, owner.text() ?: "",
            v["thumbnail"]["thumbnails"].array.lastOrNull()["url"].string?.let { if (it.startsWith("//")) "https:$it" else it },
            clock(v["lengthText"].text()), views(v["viewCountText"].text() ?: v["shortViewCountText"].text()),
            isLive = v["badges"].toString().contains("LIVE"),
            publishedText = v["publishedTimeText"].text() ?: v.findAll("publishedTimeText").firstOrNull().text(),
            channelAvatarUrl = v["channelThumbnailSupportedRenderers"]["channelThumbnailWithLinkRenderer"]["thumbnail"]["thumbnails"].array.firstOrNull()["url"].string?.let { if (it.startsWith("//")) "https:$it" else it },
            watchedPercent = v.findAll("thumbnailOverlayResumePlaybackRenderer").firstOrNull()?.get("percentDurationWatched").percent(),
            isMembersOnly = isMembersOnly(v),
            channels = VideoChannels.listed(channels, channelId, owner.text().orEmpty()),
        )
    }

    /** One video lockup; null when it is not a video (a playlist, a mix) or has no id or title. */
    internal fun videoLockup(l: JsonElement): com.greenaltambe.vela.extractor.VideoSummary? {
        val cType = l["contentType"].string ?: ""
        if (!cType.contains("VIDEO")) return null
        val id = l["contentId"].string ?: return null
        val meta = l.at("metadata", "lockupMetadataViewModel") ?: l["metadata"] ?: return null
        val title = meta.at("title", "content").string ?: meta["title"].text() ?: return null
        val thumb = l.at("contentImage", "thumbnailViewModel", "image", "sources").array.lastOrNull().at("url").string
        val avatar = meta.at("image", "decoratedAvatarViewModel", "avatar", "avatarViewModel", "image", "sources").array.firstOrNull().at("url").string

        val durationText = l.findAll("thumbnailBadgeViewModel").firstOrNull().at("text").string
            ?: l.findAll("thumbnailOverlayTimeStatusRenderer").firstOrNull().at("text").text()
        val duration = clock(durationText)
        // A live stream's thumbnail carries a LIVE badge (and no duration).
        val live = l.findAll("thumbnailBadgeViewModel").any { b ->
            b["badgeStyle"].string?.contains("LIVE") == true || b["text"].string.equals("LIVE", ignoreCase = true)
        }

        var viewCount: Long? = null
        var publishedText: String? = null
        val rows = meta.at("metadata", "contentMetadataViewModel", "metadataRows").array
        val channels = VideoChannels.collaboration(meta)
        // The part that links to a channel is its name, whatever words the name holds ("... of the Day" is not a date). A collaboration's part only names them.
        val channelPart = rows.flatMap { it.at("metadataParts").array }.firstOrNull { p ->
            val text = p.at("text", "content").string ?: return@firstOrNull false
            p.findAll("browseEndpoint").any { it["browseId"].string?.startsWith("UC") == true } || channels.isNotEmpty() && text.startsWith(channels[0].name)
        }
        var channel = channelPart.at("text", "content").string.orEmpty()
        for (r in rows) {
            val parts = r.at("metadataParts").array
            for (p in parts) {
                if (p === channelPart) continue
                val text = p.at("text", "content").string ?: p.at("text").text() ?: continue
                val lower = text.lowercase()
                // The watch page's suggestions write the count bare ("119K"); only its label says "119 thousand views".
                if (lower.contains("view") || p["accessibilityLabel"].string?.lowercase()?.contains("view") == true) {
                    viewCount = views(text)
                } else if (lower.contains("ago") || lower.contains("stream") || lower.contains("premier") ||
                    lower.contains("hour") || lower.contains("day") || lower.contains("month") ||
                    lower.contains("year") || lower.contains("minute") || lower.contains("second") ||
                    lower.contains("yesterday")) {
                    publishedText = text
                } else if (channel.isBlank()) {
                    channel = text
                }
            }
        }
        if (channel.isBlank()) {
            // Some entries (seen in Liked videos) have no channel row at all; the channel picture's label names it.
            channel = (meta.at("image", "decoratedAvatarViewModel", "a11yLabel").string
                ?: meta.at("image", "decoratedAvatarViewModel", "avatar", "avatarViewModel", "accessibility", "accessibilityData", "label").string)
                ?.removePrefix("Go to channel ")?.removePrefix("Go to ") ?: ""
        }
        // The avatar and the channel-name part carry a browse endpoint ("UC..."); the video's own link is a watchEndpoint, so only UC ids count.
        val channelId = channels.firstOrNull()?.id ?: meta.findAll("browseEndpoint").firstNotNullOfOrNull { it["browseId"].string?.takeIf { b -> b.startsWith("UC") } } ?: ""
        return com.greenaltambe.vela.extractor.VideoSummary(
            id = id,
            title = title,
            channelId = channelId,
            channelName = channel,
            channels = VideoChannels.listed(channels, channelId, channel, avatar),
            isMembersOnly = isMembersOnly(l),
            isLive = live,
            thumbnailUrl = thumb?.let { if (it.startsWith("//")) "https:$it" else it },
            durationSeconds = duration,
            viewCount = viewCount,
            publishedText = publishedText,
            channelAvatarUrl = avatar?.let { if (it.startsWith("//")) "https:$it" else it } ?: channels.firstOrNull()?.avatarUrl,
            // UNVERIFIED path: the progress bar overlay's `startPercent` (also seen as `percentDurationWatched`) under the thumbnail overlays.
            watchedPercent = (l.findAll("thumbnailOverlayProgressBarViewModel").firstOrNull()?.let { it["startPercent"] ?: it.findAll("startPercent").firstOrNull() }).percent()
                ?: l.findAll("thumbnailOverlayResumePlaybackRenderer").firstOrNull()?.get("percentDurationWatched").percent(),
        )
    }

    /** One Shorts item (`shortsLockupViewModel` or the older `reelItemRenderer`). It names no channel. */
    internal fun shortItem(reel: JsonElement): com.greenaltambe.vela.extractor.VideoSummary? {
        val id = reel["videoId"].string
            ?: reel["contentId"].string
            ?: reel.at("onTap", "innertubeCommand", "reelWatchEndpoint", "videoId").string
            ?: reel.at("onTap", "innertubeCommand", "commandMetadata", "webCommandMetadata", "url").string
                ?.substringAfter("/shorts/")?.substringBefore("?")?.substringBefore("&")
            ?: reel["entityId"].string?.let {
                if (it.startsWith("shorts-shelf-item-")) it.removePrefix("shorts-shelf-item-")
                else if (it.startsWith("shorts-lockup-item-")) it.removePrefix("shorts-lockup-item-")
                else it
            }
            ?: reel.findAll("videoId").firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
            ?: return null

        val title = reel.at("overlayMetadata", "primaryText", "content").string
            ?: reel.at("headline", "simpleText").string
            ?: reel["title"].text()
            ?: reel.at("metadata", "lockupMetadataViewModel", "title", "content").string
            ?: reel["accessibilityText"].string?.substringBefore(",")
            ?: ""

        val thumb = reel.at("thumbnailViewModel", "thumbnailViewModel", "image", "sources").array.lastOrNull().at("url").string
            ?: reel.at("contentImage", "thumbnailViewModel", "image", "sources").array.lastOrNull().at("url").string
            ?: reel.findAll("thumbnails").firstOrNull().array.lastOrNull().at("url").string
            ?: reel.findAll("sources").firstOrNull().array.lastOrNull().at("url").string

        val viewText = reel.at("overlayMetadata", "secondaryText", "content").string
            ?: reel["viewCountText"].text()
            ?: reel["accessibilityText"].string?.let { acc ->
                acc.split(",").getOrNull(1)?.substringBefore("-")?.trim()
            }
        val views = parseCount(viewText)

        return com.greenaltambe.vela.extractor.VideoSummary(
            id = id,
            title = title,
            channelId = "",
            channelName = "",
            thumbnailUrl = thumb,
            durationSeconds = null,
            viewCount = views,
            publishedText = viewText,
            isShort = true,
            shortsSequence = reel.at("onTap", "innertubeCommand", "reelWatchEndpoint", "sequenceParams").string,
        )
    }

    /** A 0..100 number from a JSON number or numeric string; null when absent or not a number. */
    private fun JsonElement?.percent(): Int? =
        (this as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull()?.toInt()?.coerceIn(0, 100)

    private fun clock(text: String?): Long? = text?.split(':')?.mapNotNull { it.trim().toLongOrNull() }?.takeIf { it.size in 2..3 }?.fold(0L) { acc, n -> acc * 60 + n }
    /** "1,234 views", "1.2K views", "3.4M views": the count; null if there is no number. */
    private fun views(text: String?): Long? {
        val m = Regex("""([\d.,]+)\s*([KMB])?""", RegexOption.IGNORE_CASE).find(text ?: return null) ?: return null
        val number = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val scale = when (m.groupValues[2].uppercase()) { "K" -> 1_000.0; "M" -> 1_000_000.0; "B" -> 1_000_000_000.0; else -> 1.0 }
        return (number * scale).toLong()
    }

    fun profiles(json: JsonElement): List<ProfileInfo> = json.findAll("accountItem").mapNotNull { a ->
        val name = a["accountName"].text() ?: return@mapNotNull null
        val sync = a.findAll("datasyncId").firstNotNullOfOrNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
        val page = sync?.substringBefore("||")?.takeIf { it.isNotBlank() && sync.substringAfter("||", "").isNotBlank() }
        ProfileInfo(name, (a["isSelected"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true", page)
    }
}

/** "1.2M views" and the like as a number; null when there is none. */
internal fun parseCount(text: String?): Long? {
    if (text == null) return null
    val m = Regex("""([\d.,]+)\s*([KMBkmb])?""").find(text) ?: return null
    val num = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
    val factor = when (m.groupValues[2].uppercase()) {
        "K" -> 1_000.0
        "M" -> 1_000_000.0
        "B" -> 1_000_000_000.0
        else -> 1.0
    }
    return (num * factor).toLong()
}
