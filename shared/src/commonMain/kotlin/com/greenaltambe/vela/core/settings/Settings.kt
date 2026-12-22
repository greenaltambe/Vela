package com.greenaltambe.vela.core.settings

enum class AccountFallbackMode { ONLY_ON_FAILURE, ALWAYS, NEVER }

/** What to do when a newer yt-dlp exists: nothing, offer it on Health (default), or install it (and roll back if the yt-dlp source regresses). */
enum class YtDlpAutoUpdate { OFF, ASK, AUTO }

/** When the account's watch history is read into the app. Reading is not affected by `history.localOnly`. */
enum class AccountHistorySync { OFF, MANUAL, ON_START, EVERY_6H }

/** HIDE or SHOW are what the viewer can pick; SEPARATE_TAB is kept only so older saved values and per-channel overrides still read (a database migration turns them into SHOW). */
enum class ShortsMode { HIDE, SHOW, SEPARATE_TAB }

/** Highest resolution to play; [height] is the cap in pixels of video height, null for no cap. */
enum class MaxQuality(val height: Int?) {
    P360(360), P480(480), P720(720), P1080(1080), P1440(1440), P2160(2160), BEST(null)
}

/** In order of how modern the codec is; the selector falls back down this list from the preferred one. */
enum class PreferredCodec { AV1, VP9, AVC }

/** After this many minutes of watching, a gentle reminder to take a break. */
enum class BreakReminder(val minutes: Int, val label: String) { OFF(0, "Off"), M15(15, "15 minutes"), M30(30, "30 minutes"), M60(60, "1 hour"), M90(90, "1.5 hours") }

/** How much Shorts a day before Vela stops and asks. */
enum class ShortsLimit(val minutes: Int, val label: String) { OFF(0, "No limit"), M15(15, "15 minutes"), M30(30, "30 minutes"), M60(60, "1 hour") }

/** Digital wellbeing (W7): how many videos may play back to back by themselves (the queue, autoplay) before Vela stops and asks. */
enum class StopAfter(val videos: Int, val label: String) { OFF(0, "Off"), ONE(1, "After 1 video"), TWO(2, "After 2 videos"), THREE(3, "After 3 videos") }

/** Digital wellbeing (W12): what happens when a limit is reached. Delay and Lock are commitments: loosening them applies only from the next day. */
enum class Strictness(val label: String) {
    REMIND("Remind"),
    DELAY("Delay"),
    LOCK("Lock"),
}

/** Digital wellbeing (W6): when Focus mode applies. */
enum class FocusMode(val label: String) { OFF("Off"), ON("On"), SCHEDULED("On a schedule") }

/** An hour of the day, for the Focus mode and Bedtime schedules. */
enum class DayHour(val hour: Int) {
    H00(0), H01(1), H02(2), H03(3), H04(4), H05(5), H06(6), H07(7), H08(8), H09(9), H10(10), H11(11),
    H12(12), H13(13), H14(14), H15(15), H16(16), H17(17), H18(18), H19(19), H20(20), H21(21), H22(22), H23(23);
    val label: String get() = "${hour.toString().padStart(2, '0')}:00"
}

/** Digital wellbeing (W14): a sleep timer that bedtime starts for what is playing. */
enum class BedtimeTimer(val minutes: Int, val label: String) { OFF(0, "Off"), M15(15, "15 minutes"), M30(30, "30 minutes"), M60(60, "1 hour") }

/** Extra loudness above the video's own level, in decibels, for videos that are too quiet. */
enum class VolumeBoost(val db: Int, val label: String) { OFF(0, "Off"), LOW(3, "+3 dB"), MEDIUM(6, "+6 dB"), HIGH(9, "+9 dB") }

/** How big captions are drawn, as a multiple of the normal size. */
enum class CaptionSize(val scale: Float, val label: String) { SMALL(0.8f, "Small"), NORMAL(1f, "Normal"), LARGE(1.3f, "Large"), HUGE(1.7f, "Huge") }

/** What sits behind caption text: nothing but an outline and shadow, a soft dark box, or a solid black one. */
enum class CaptionBackground(val label: String) { OUTLINE("Outline"), SHADE("Shade"), SOLID("Solid") }

/**
 * How the video looks while minimised: a bar on the navigation (BAR) or a small floating window inside the app that can be dragged and resized (FLOATING).
 * AUTOMATIC is BAR on a phone and FLOATING on a desktop. Stored under `device.`, so it is never synced or backed up: each device keeps its own choice.
 */
enum class MiniPlayerStyle { AUTOMATIC, BAR, FLOATING }

/** What Home shows. RECOMMENDED only applies while a Google account is signed in; signed out (or when the account's feed fails) it is Trending. */

/** The saved appearance to use; both follow nothing but their own palette except [DEFAULT], which follows system light/dark. */

/** How DeArrow titles are cased. DeArrow titles are community-written; many are fine as submitted. */
/** Mirrors the SponsorBlock engine's actions; kept here so the schema does not depend on the module. */
enum class SegmentActionSetting { SKIP, MUTE, PROMPT, IGNORE }

enum class TitleCasing { AS_SUBMITTED, SENTENCE_CASE, TITLE_CASE }

/** Registry of every setting the app knows about. */
object Settings {
    val accountFallbackMode = Setting(
        key = "playback.accountFallbackMode",
        default = AccountFallbackMode.ONLY_ON_FAILURE,
        scope = SettingScope.GLOBAL,
        label = "Use the account for playback",
        keywords = listOf("login", "account", "blocked", "sign in", "fallback"),
        codec = SettingCodecs.enum(AccountFallbackMode.entries),
        section = SettingSection.ACCOUNT,
        choices = listOf(
            SettingChoice(AccountFallbackMode.ONLY_ON_FAILURE.name, "Only on failure"),
            SettingChoice(AccountFallbackMode.ALWAYS.name, "Always use account"),
            SettingChoice(AccountFallbackMode.NEVER.name, "Never"),
        ),
    )

    val shortsMode = Setting(
        key = "feed.shortsMode",
        default = ShortsMode.SHOW,
        scope = SettingScope.CHANNEL,
        label = "Shorts",
        keywords = listOf("shorts", "hide", "feed", "tab"),
        codec = SettingCodecs.enum(ShortsMode.entries),
        section = SettingSection.FEED,
        choices = listOf(
            SettingChoice(ShortsMode.HIDE.name, "Hide"),
            SettingChoice(ShortsMode.SHOW.name, "Show"),
        ),
    )

    val defaultPlaybackSpeed = Setting(
        key = "playback.speed",
        default = 1f,
        scope = SettingScope.VIDEO,
        label = "Playback speed",
        keywords = listOf("speed", "rate", "faster", "slower"),
        codec = SettingCodecs.float,
        section = SettingSection.PLAYBACK,
        range = SettingRange(min = 0.25, max = 4.0, step = 0.25),
    )

    val autoplayNext = Setting(
        key = "playback.autoplayNext", default = false, scope = SettingScope.GLOBAL, label = "Autoplay next video",
        keywords = listOf("autoplay", "next", "continue", "related", "queue"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "When a video ends, play the next one in the queue, or the first related video. Off unless you switch it on (also next to Related on the video page).",
    )

    val seekStepSeconds = Setting(
        key = "playback.seekSeconds", default = 10f, scope = SettingScope.GLOBAL, label = "Double-tap seek",
        keywords = listOf("seek", "skip", "double tap", "forward", "back", "seconds", "jump"),
        codec = SettingCodecs.float, section = SettingSection.PLAYBACK, range = SettingRange(min = 5.0, max = 30.0, step = 5.0),
        info = "How far double-tapping the left or right half of the video jumps, and the skip buttons in the player.",
    )
    val holdSpeed = Setting(
        key = "playback.holdSpeed", default = 2f, scope = SettingScope.GLOBAL, label = "Hold for fast playback",
        keywords = listOf("hold", "long press", "2x", "fast", "speed", "space"),
        codec = SettingCodecs.float, section = SettingSection.PLAYBACK, range = SettingRange(min = 1.25, max = 4.0, step = 0.25),
        info = "The speed while you hold your finger on the video, or the space bar. It goes back when you let go.",
    )
    val swipeBrightness = Setting(
        key = "playback.swipeBrightness", onlyOn = SettingPlatform.ANDROID, default = true, scope = SettingScope.GLOBAL, label = "Swipe for brightness",
        keywords = listOf("swipe", "gesture", "brightness", "screen", "dim", "fullscreen", "left"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "In fullscreen, swiping up or down on the left side of the video changes the screen's brightness. Off, a swipe there acts like one in the middle.",
    )
    val swipeVolume = Setting(
        key = "playback.swipeVolume", onlyOn = SettingPlatform.ANDROID, default = true, scope = SettingScope.GLOBAL, label = "Swipe for volume",
        keywords = listOf("swipe", "gesture", "volume", "sound", "loud", "fullscreen", "right"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "In fullscreen, swiping up or down on the right side of the video changes the volume. Off, a swipe there acts like one in the middle.",
    )

    val maxQualityUnmetered = maxQualitySetting(
        key = "playback.maxQualityWifi", default = MaxQuality.P1080, label = "Maximum quality on Wi-Fi",
        keywords = listOf("quality", "resolution", "wifi", "wi-fi", "unmetered", "1080p", "4k", "cap"),
    )

    val maxQualityMetered = maxQualitySetting(
        key = "playback.maxQualityCellular", onlyOn = SettingPlatform.ANDROID, default = MaxQuality.P720, label = "Maximum quality on mobile data",
        keywords = listOf("quality", "resolution", "cellular", "mobile", "metered", "data", "720p", "cap"),
    )

    val preferredCodec = Setting(
        key = "playback.preferredCodec",
        default = PreferredCodec.VP9,
        scope = SettingScope.CHANNEL,
        label = "Preferred video codec",
        keywords = listOf("codec", "av1", "vp9", "avc", "h264", "decoder", "battery"),
        codec = SettingCodecs.enum(PreferredCodec.entries),
        section = SettingSection.PLAYBACK,
        choices = PreferredCodec.entries.map { SettingChoice(it.name, it.name) },
    )

    val breakReminder = Setting(
        key = "playback.breakReminder", default = BreakReminder.OFF, scope = SettingScope.GLOBAL, label = "Take a break reminder",
        keywords = listOf("break", "reminder", "rest", "watching", "time", "limit", "wellbeing", "screen time"),
        codec = SettingCodecs.enum(BreakReminder.entries), section = SettingSection.PLAYBACK, choices = BreakReminder.entries.map { SettingChoice(it.name, it.label) },
    )

    val miniPlayerStyle = Setting(
        key = "device.miniPlayerStyle", default = MiniPlayerStyle.AUTOMATIC, scope = SettingScope.GLOBAL, label = "Minimised video",
        keywords = listOf("mini", "player", "miniplayer", "floating", "pip", "picture", "window", "bar", "minimise", "minimize"),
        codec = SettingCodecs.enum(MiniPlayerStyle.entries), section = SettingSection.PLAYBACK,
        choices = listOf(SettingChoice("AUTOMATIC", "Automatic"), SettingChoice("BAR", "Mini bar"), SettingChoice("FLOATING", "Floating window")),
    )

    /** The corner and the width of the floating video window, kept on this device (not user-facing, so not in [all]). See `FloatingPip`. */
    val floatingVideoPlace = Setting(
        key = "device.floatingVideoPlace", default = "", scope = SettingScope.GLOBAL, label = "Place of the floating video",
        keywords = emptyList(), codec = SettingCodecs.string, section = SettingSection.ADVANCED,
    )

    val shortsDailyLimit = Setting(
        key = "feed.shortsDailyLimit", default = ShortsLimit.OFF, scope = SettingScope.GLOBAL, label = "Daily Shorts limit",
        keywords = listOf("shorts", "limit", "daily", "time", "break", "scroll", "doomscroll", "wellbeing"),
        codec = SettingCodecs.enum(ShortsLimit.entries), section = SettingSection.FEED, choices = ShortsLimit.entries.map { SettingChoice(it.name, it.label) },
        dependsOn = SettingDependency(shortsMode, "Only while Shorts are shown.") { it != ShortsMode.HIDE },
    )

    // ---- Digital wellbeing (docs/GUIDE.md; the page is "Digital wellbeing") ----
    val hideRelated = Setting(
        key = "wellbeing.hideRelated", default = false, scope = SettingScope.GLOBAL, label = "Hide related videos",
        keywords = listOf("related", "recommended", "recommendations", "up next", "suggestions", "rabbit hole", "wellbeing", "focus", "hide"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "Nothing recommended under or beside the video, and nothing recommended starts when it ends. Your queue still plays.",
    )
    val hideComments = Setting(
        key = "wellbeing.hideComments", default = false, scope = SettingScope.GLOBAL, label = "Hide comments",
        keywords = listOf("comments", "replies", "hide", "wellbeing", "focus"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "No comments on the video page or on Shorts; they are not loaded either.",
    )
    val stopAfter = Setting(
        key = "wellbeing.stopAfter", default = StopAfter.OFF, scope = SettingScope.GLOBAL, label = "Stop after videos in a row",
        keywords = listOf("stop", "after", "videos", "queue", "autoplay", "in a row", "binge", "limit", "wellbeing", "break"),
        codec = SettingCodecs.enum(StopAfter.entries), section = SettingSection.PLAYBACK, choices = StopAfter.entries.map { SettingChoice(it.name, it.label) },
        info = "Counts the videos that play one after another by themselves (the queue, autoplay), starting with the one you chose. When the number is reached, nothing more starts and Vela asks whether to go on. Choosing a video yourself starts the count again.",
    )

    /** W12: how strict the break reminder is. */
    val breakStrictness = Setting(
        key = "wellbeing.breakStrictness", default = Strictness.REMIND, scope = SettingScope.GLOBAL, label = "When it is time for a break",
        keywords = listOf("break", "strict", "strictness", "remind", "delay", "lock", "rest", "wellbeing"),
        codec = SettingCodecs.enum(Strictness.entries), section = SettingSection.PLAYBACK, choices = Strictness.entries.map { SettingChoice(it.name, it.label) },
        info = "Remind asks and lets you carry on. Delay pauses, and \"Keep watching\" comes back after a wait (1 minute, then longer each time that day). Lock pauses for the 5 minute break. With Delay or Lock, making it looser takes effect tomorrow.",
        dependsOn = SettingDependency(breakReminder, "Only with a break reminder.") { it != BreakReminder.OFF },
    )
    /** W12: how strict the daily Shorts limit is. */
    val shortsStrictness = Setting(
        key = "wellbeing.shortsStrictness", default = Strictness.REMIND, scope = SettingScope.GLOBAL, label = "When the Shorts limit is reached",
        keywords = listOf("shorts", "limit", "strict", "strictness", "remind", "delay", "lock", "wellbeing"),
        codec = SettingCodecs.enum(Strictness.entries), section = SettingSection.PLAYBACK, choices = Strictness.entries.map { SettingChoice(it.name, it.label) },
        info = "Remind offers 5 more minutes at once. Delay offers them after a wait, longer each time that day. Lock closes Shorts until tomorrow. With Delay or Lock, making it looser takes effect tomorrow.",
        dependsOn = SettingDependency(shortsDailyLimit, "Only with a daily Shorts limit.") { it != ShortsLimit.OFF },
    )

    /** W4: Home without recommendations. */
    val calmHome = Setting(
        key = "wellbeing.calmHome", default = false, scope = SettingScope.GLOBAL, label = "Calm Home",
        keywords = listOf("home", "calm", "recommendations", "feed", "quiet", "watch later", "subscriptions", "wellbeing", "focus"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "Home shows only Continue watching, Watch later and the newest videos from your subscriptions: no recommendations, shelves or chips.",
    )

    /** W6: one switch (or a schedule) for the options below. */
    val focusMode = Setting(
        key = "wellbeing.focus", default = FocusMode.OFF, scope = SettingScope.GLOBAL, label = "Focus mode",
        keywords = listOf("focus", "mode", "schedule", "work", "study", "distraction", "wellbeing"),
        codec = SettingCodecs.enum(FocusMode.entries), section = SettingSection.PLAYBACK, choices = FocusMode.entries.map { SettingChoice(it.name, it.label) },
        info = "While Focus mode is on, the options chosen below apply as if they were switched on. Turn it off for relaxed viewing.",
    )
    val focusFrom = Setting(
        key = "wellbeing.focusFrom", default = DayHour.H09, scope = SettingScope.GLOBAL, label = "Focus mode from",
        keywords = listOf("focus", "schedule", "from", "start", "hour"),
        codec = SettingCodecs.enum(DayHour.entries), section = SettingSection.PLAYBACK, choices = DayHour.entries.map { SettingChoice(it.name, it.label) },
        dependsOn = SettingDependency(focusMode, "Only while Focus mode follows a schedule.") { it == FocusMode.SCHEDULED },
    )
    val focusUntil = Setting(
        key = "wellbeing.focusUntil", default = DayHour.H17, scope = SettingScope.GLOBAL, label = "Focus mode until",
        keywords = listOf("focus", "schedule", "until", "end", "hour"),
        codec = SettingCodecs.enum(DayHour.entries), section = SettingSection.PLAYBACK, choices = DayHour.entries.map { SettingChoice(it.name, it.label) },
        dependsOn = SettingDependency(focusMode, "Only while Focus mode follows a schedule.") { it == FocusMode.SCHEDULED },
    )
    val focusHidesRelated = Setting(
        key = "wellbeing.focusHidesRelated", default = true, scope = SettingScope.GLOBAL, label = "Focus mode hides related videos",
        keywords = listOf("focus", "related", "recommended"), codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )
    val focusHidesComments = Setting(
        key = "wellbeing.focusHidesComments", default = true, scope = SettingScope.GLOBAL, label = "Focus mode hides comments",
        keywords = listOf("focus", "comments"), codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )
    val focusCalmHome = Setting(
        key = "wellbeing.focusCalmHome", default = true, scope = SettingScope.GLOBAL, label = "Focus mode calms Home",
        keywords = listOf("focus", "home", "calm"), codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )

    /** W14: bedtime. */
    val bedtime = Setting(
        key = "wellbeing.bedtime", default = false, scope = SettingScope.GLOBAL, label = "Bedtime",
        keywords = listOf("bedtime", "sleep", "night", "late", "wind down", "wellbeing"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        info = "In the hours below: a reminder when bedtime starts (with \"Save for tomorrow\"), and nothing plays by itself. Optionally Focus mode and a sleep timer.",
    )
    val bedtimeFrom = Setting(
        key = "wellbeing.bedtimeFrom", default = DayHour.H23, scope = SettingScope.GLOBAL, label = "Bedtime from",
        keywords = listOf("bedtime", "from", "start", "hour"),
        codec = SettingCodecs.enum(DayHour.entries), section = SettingSection.PLAYBACK, choices = DayHour.entries.map { SettingChoice(it.name, it.label) },
        dependsOn = SettingDependency(bedtime, "Only while Bedtime is on.") { it },
    )
    val bedtimeUntil = Setting(
        key = "wellbeing.bedtimeUntil", default = DayHour.H06, scope = SettingScope.GLOBAL, label = "Bedtime until",
        keywords = listOf("bedtime", "until", "end", "morning", "hour"),
        codec = SettingCodecs.enum(DayHour.entries), section = SettingSection.PLAYBACK, choices = DayHour.entries.map { SettingChoice(it.name, it.label) },
        dependsOn = SettingDependency(bedtime, "Only while Bedtime is on.") { it },
    )
    val bedtimeStrictness = Setting(
        key = "wellbeing.bedtimeStrictness", default = Strictness.REMIND, scope = SettingScope.GLOBAL, label = "When bedtime starts",
        keywords = listOf("bedtime", "strict", "strictness", "remind", "delay", "lock"),
        codec = SettingCodecs.enum(Strictness.entries), section = SettingSection.PLAYBACK, choices = Strictness.entries.map { SettingChoice(it.name, it.label) },
        info = "Remind asks again every 30 minutes. Delay pauses, with a wait before carrying on. Lock stops playback until bedtime ends. With Delay or Lock, changing bedtime takes effect after tonight.",
        dependsOn = SettingDependency(bedtime, "Only while Bedtime is on.") { it },
    )
    val bedtimeFocus = Setting(
        key = "wellbeing.bedtimeFocus", default = false, scope = SettingScope.GLOBAL, label = "Focus mode at bedtime",
        keywords = listOf("bedtime", "focus"), codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
        dependsOn = SettingDependency(bedtime, "Only while Bedtime is on.") { it },
    )
    val bedtimeSleepTimer = Setting(
        key = "wellbeing.bedtimeSleepTimer", default = BedtimeTimer.OFF, scope = SettingScope.GLOBAL, label = "Sleep timer at bedtime",
        keywords = listOf("bedtime", "sleep", "timer"),
        codec = SettingCodecs.enum(BedtimeTimer.entries), section = SettingSection.PLAYBACK, choices = BedtimeTimer.entries.map { SettingChoice(it.name, it.label) },
        info = "When bedtime starts while something plays, it stops after this long (unless a sleep timer is already set).",
        dependsOn = SettingDependency(bedtime, "Only while Bedtime is on.") { it },
    )

    val volumeBoost = Setting(
        key = "playback.volumeBoost", onlyOn = SettingPlatform.ANDROID, default = VolumeBoost.OFF, scope = SettingScope.GLOBAL, label = "Volume boost",
        keywords = listOf("volume", "boost", "louder", "quiet", "loudness", "gain", "amplify", "db"),
        codec = SettingCodecs.enum(VolumeBoost.entries), section = SettingSection.PLAYBACK, choices = VolumeBoost.entries.map { SettingChoice(it.name, it.label) },
    )

    val captionSize = Setting(
        key = "playback.captionSize", default = CaptionSize.NORMAL, scope = SettingScope.GLOBAL, label = "Caption size",
        keywords = listOf("caption", "subtitle", "cc", "size", "text", "bigger", "larger", "font"),
        codec = SettingCodecs.enum(CaptionSize.entries), section = SettingSection.PLAYBACK, choices = CaptionSize.entries.map { SettingChoice(it.name, it.label) },
    )

    val captionBackground = Setting(
        key = "playback.captionBackground", default = CaptionBackground.SHADE, scope = SettingScope.GLOBAL, label = "Caption background",
        keywords = listOf("caption", "subtitle", "cc", "background", "outline", "box", "shadow", "contrast"),
        codec = SettingCodecs.enum(CaptionBackground.entries), section = SettingSection.PLAYBACK, choices = CaptionBackground.entries.map { SettingChoice(it.name, it.label) },
    )

    val captionCreatorStyle = Setting(
        key = "playback.captionCreatorStyle", default = true, scope = SettingScope.GLOBAL, label = "Use the creator's caption style",
        keywords = listOf("caption", "subtitle", "cc", "colors", "colours", "position", "chat", "style", "creator"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )

    val audioOnly = Setting(
        key = "playback.audioOnly",
        default = false,
        scope = SettingScope.CHANNEL,
        label = "Audio only",
        keywords = listOf("audio", "music", "background", "data", "video off"),
        codec = SettingCodecs.boolean,
        section = SettingSection.PLAYBACK,
    )

    /** Resolved from PATH when it is a bare name. Desktop only; Android has no yt-dlp tier. */
    val ytDlpPath = Setting(
        key = "ytdlp.path", onlyOn = SettingPlatform.DESKTOP,
        default = "yt-dlp",
        scope = SettingScope.GLOBAL,
        label = "yt-dlp location",
        keywords = listOf("yt-dlp", "youtube-dl", "binary", "path", "extractor", "fallback"),
        codec = SettingCodecs.string,
        section = SettingSection.ADVANCED,
    )

    val updatesCheck = Setting(
        key = "updates.check", default = true, scope = SettingScope.GLOBAL, label = "Check for new versions of Vela",
        keywords = listOf("update", "upgrade", "new version", "release", "github"), codec = SettingCodecs.boolean, section = SettingSection.ADVANCED,
        info = "Asks GitHub at most once a day when the app starts. Nothing is installed without your confirmation.",
    )
    val ytDlpAutoUpdate = Setting(
        key = "ytdlp.autoUpdate", default = YtDlpAutoUpdate.ASK, scope = SettingScope.GLOBAL,
        label = "Update the app's own yt-dlp copy",
        keywords = listOf("yt-dlp", "update", "auto", "upgrade", "extractor"),
        codec = SettingCodecs.enum(YtDlpAutoUpdate.entries), section = SettingSection.ADVANCED,
        choices = listOf(
            SettingChoice(YtDlpAutoUpdate.OFF.name, "Off"),
            SettingChoice(YtDlpAutoUpdate.ASK.name, "Ask me"),
            SettingChoice(YtDlpAutoUpdate.AUTO.name, "Automatically"),
        ),
    )

    val localOnlyHistory = Setting(
        key = "history.localOnly",
        default = false,
        scope = SettingScope.GLOBAL,
        label = "Keep watch history on this device only",
        keywords = listOf("history", "local", "private", "sync", "youtube"),
        codec = SettingCodecs.boolean,
        section = SettingSection.LIBRARY,
    )

    /** No longer a setting anyone sees or that anything reads: what is watched is SENT to the account only with [accountReportActivity] on (the app's own history is kept regardless). Kept so old stored values and tests still resolve. Reading the account's history is [historyAccountSync]. */
    val historyAccountSync = Setting(
        key = "history.accountSync", default = AccountHistorySync.MANUAL, scope = SettingScope.GLOBAL,
        label = "Read my YouTube account's watch history into Vela",
        keywords = listOf("history", "account", "sync", "youtube", "watched", "import", "merge"),
        codec = SettingCodecs.enum(AccountHistorySync.entries), section = SettingSection.LIBRARY,
        choices = listOf(
            SettingChoice(AccountHistorySync.OFF.name, "Off"),
            SettingChoice(AccountHistorySync.MANUAL.name, "Only when I ask"),
            SettingChoice(AccountHistorySync.ON_START.name, "When the app starts"),
            SettingChoice(AccountHistorySync.EVERY_6H.name, "Every 6 hours"),
        ),
    )

    val hideWatched = Setting(
        key = "feed.hideWatched",
        default = false,
        scope = SettingScope.CHANNEL,
        label = "Hide watched videos",
        keywords = listOf("watched", "seen", "feed", "hide", "history"),
        codec = SettingCodecs.boolean,
        section = SettingSection.FEED,
    )

    val hideMembersOnly = Setting(
        key = "feed.hideMembersOnly",
        default = false,
        scope = SettingScope.CHANNEL,
        label = "Hide members-only videos",
        keywords = listOf("members", "membership", "members only", "paid", "feed", "hide"),
        codec = SettingCodecs.boolean,
        section = SettingSection.FEED,
    )

    /** A video counts as watched once its best known progress (this device or the account) reaches this. 1 = played at all. */
    val watchedThresholdPercent = Setting(
        key = "feed.watchedThresholdPercent", default = 90f, scope = SettingScope.GLOBAL,
        label = "Count a video as watched at this percent",
        keywords = listOf("watched", "percent", "threshold", "seen", "feed", "hide", "progress", "finished"),
        codec = SettingCodecs.float, section = SettingSection.FEED,
        range = SettingRange(min = 1.0, max = 100.0, step = 1.0),
    )

    val minLengthSeconds = Setting(
        key = "feed.minLengthSeconds",
        default = 0f,
        scope = SettingScope.CHANNEL,
        label = "Minimum video length (seconds)",
        keywords = listOf("length", "duration", "short", "minimum", "feed", "filter"),
        codec = SettingCodecs.float,
        section = SettingSection.FEED,
        range = SettingRange(min = 0.0, max = 3600.0, step = 30.0),
    )

    val blockKeywords = Setting(
        key = "feed.blockKeywords",
        default = "",
        scope = SettingScope.CHANNEL,
        label = "Hide videos with these words in the title",
        keywords = listOf("keyword", "block", "filter", "mute", "words", "feed", "regex"),
        codec = SettingCodecs.string,
        section = SettingSection.FEED,
    )

    val allowKeywords = Setting(
        key = "feed.allowKeywords",
        default = "",
        scope = SettingScope.CHANNEL,
        label = "Only show videos with these words in the title",
        keywords = listOf("keyword", "allow", "only", "filter", "words", "feed", "regex"),
        codec = SettingCodecs.string,
        section = SettingSection.FEED,
    )

    val keywordsAreRegex = Setting(
        key = "feed.keywordsAreRegex",
        default = false,
        scope = SettingScope.GLOBAL,
        label = "Treat keywords as regular expressions",
        keywords = listOf("regex", "regular expression", "keyword", "pattern", "feed"),
        codec = SettingCodecs.boolean,
        section = SettingSection.FEED,
    )

    val sponsorBlockEnabled = moduleToggle("sponsorblock", "SponsorBlock", "sponsor", "skip", "segments")
    val returnYouTubeDislikeEnabled = moduleToggle("ryd", "Return YouTube Dislike", "dislike", "ryd", "likes")
    // Off by default (owner decision, task 23): replacement titles and thumbnails change what a video looks like, unlike SponsorBlock and RYD, which most people want.
    val deArrowEnabled = moduleToggle("dearrow", "DeArrow", "titles", "thumbnails", "clickbait", default = false)

    // ---- SponsorBlock ----

    val sponsorBlockMinSegmentSeconds = Setting(
        key = "sponsorblock.minSegmentSeconds", default = 1f, scope = SettingScope.GLOBAL,
        label = "Ignore segments shorter than (seconds)",
        keywords = listOf("sponsorblock", "segment", "minimum", "short", "duration"),
        codec = SettingCodecs.float, section = SettingSection.MODULES,
        range = SettingRange(min = 0.0, max = 30.0, step = 0.5),
        dependsOn = SettingDependency(sponsorBlockEnabled, "Only while SponsorBlock is on.") { it },
    )

    val sponsorBlockNotifications = Setting(
        key = "sponsorblock.notifications", default = true, scope = SettingScope.GLOBAL,
        label = "Show a notice with Undo when a segment is skipped",
        keywords = listOf("sponsorblock", "notification", "toast", "undo", "snackbar"),
        codec = SettingCodecs.boolean, section = SettingSection.MODULES,
        dependsOn = SettingDependency(sponsorBlockEnabled, "Only while SponsorBlock is on.") { it },
    )

    val showContribute = Setting(
        key = "modules.showContribute", default = false, scope = SettingScope.GLOBAL,
        label = "Show Contribute under videos",
        keywords = listOf("contribute", "sponsorblock", "dearrow", "submit", "segment", "thumbnail"),
        codec = SettingCodecs.boolean, section = SettingSection.MODULES,
        info = "A card on the video page for sending SponsorBlock segments and DeArrow thumbnails. Off unless you want it.",
    )

    val sponsorBlockServer = Setting(
        key = "sponsorblock.server", default = "https://sponsor.ajay.app", scope = SettingScope.GLOBAL,
        label = "SponsorBlock server",
        keywords = listOf("sponsorblock", "server", "url", "mirror", "dearrow"),
        codec = SettingCodecs.string, section = SettingSection.ADVANCED,
        problem = ::webAddressProblem,
    )

    /** A random id that identifies this install to the SponsorBlock server when submitting; created on first use. */
    val sponsorBlockUserId = Setting(
        key = "sponsorblock.userId", default = "", scope = SettingScope.GLOBAL,
        label = "SponsorBlock user id (private)",
        keywords = listOf("sponsorblock", "user id", "submit", "private"),
        codec = SettingCodecs.string, section = SettingSection.ADVANCED,
    )

    /** One action setting per category, overridable per channel. Keys are `sponsorblock.action.<category id>`. */
    val sponsorBlockActions: Map<String, Setting<SegmentActionSetting>> = com.greenaltambe.vela.modules.sponsorblock.SegmentCategory.entries.associate { c ->
        c.id to Setting(
            key = "sponsorblock.action.${c.id}",
            default = defaultActionFor(c),
            scope = SettingScope.CHANNEL,
            label = "SponsorBlock: ${c.label}",
            keywords = listOf("sponsorblock", "segment", "skip", "mute", "prompt", c.id, c.label.lowercase()),
            codec = SettingCodecs.enum(SegmentActionSetting.entries),
            section = SettingSection.MODULES,
            choices = listOf(
                SettingChoice(SegmentActionSetting.SKIP.name, "Skip"),
                SettingChoice(SegmentActionSetting.MUTE.name, "Mute"),
                SettingChoice(SegmentActionSetting.PROMPT.name, "Ask (show a Skip button)"),
                SettingChoice(SegmentActionSetting.IGNORE.name, "Do nothing"),
            ),
            dependsOn = SettingDependency(sponsorBlockEnabled, "Only while SponsorBlock is on.") { it },
        )
    }

    // ---- Return YouTube Dislike ----

    val rydInFeed = Setting(
        key = "ryd.inFeed", default = false, scope = SettingScope.GLOBAL,
        label = "Show likes and dislikes on video cards",
        keywords = listOf("dislike", "ryd", "likes", "feed", "cards", "rating"),
        codec = SettingCodecs.boolean, section = SettingSection.MODULES,
        dependsOn = SettingDependency(returnYouTubeDislikeEnabled, "Only while Return YouTube Dislike is on.") { it },
    )

    val rydServer = Setting(
        key = "ryd.server", default = "https://returnyoutubedislikeapi.com", scope = SettingScope.GLOBAL,
        label = "Return YouTube Dislike server",
        keywords = listOf("dislike", "ryd", "server", "url"),
        codec = SettingCodecs.string, section = SettingSection.ADVANCED,
        dependsOn = SettingDependency(returnYouTubeDislikeEnabled, "Only while Return YouTube Dislike is on.") { it },
        problem = ::webAddressProblem,
    )

    // ---- DeArrow ----

    val deArrowFeed = deArrowSurface("feed", "the subscription feed and Home")
    val deArrowSearch = deArrowSurface("search", "search results")
    val deArrowVideoPage = deArrowSurface("videoPage", "the video page")
    val deArrowPlayerTitle = deArrowSurface("playerTitle", "the player title (and media notification)")

    val deArrowTitleCasing = Setting(
        key = "dearrow.titleCasing", default = TitleCasing.AS_SUBMITTED, scope = SettingScope.GLOBAL,
        label = "DeArrow title casing",
        keywords = listOf("dearrow", "title", "case", "capital", "sentence"),
        codec = SettingCodecs.enum(TitleCasing.entries), section = SettingSection.MODULES,
        choices = listOf(
            SettingChoice(TitleCasing.AS_SUBMITTED.name, "As submitted"),
            SettingChoice(TitleCasing.SENTENCE_CASE.name, "Sentence case"),
            SettingChoice(TitleCasing.TITLE_CASE.name, "Title Case"),
        ),
        dependsOn = SettingDependency(deArrowEnabled, "Only while DeArrow is on.") { it },
    )

    val deArrowMinVotes = Setting(
        key = "dearrow.minVotes", default = 0f, scope = SettingScope.GLOBAL,
        label = "DeArrow: minimum votes to trust a submission (locked ones always count)",
        keywords = listOf("dearrow", "votes", "confidence", "trust", "threshold"),
        codec = SettingCodecs.float, section = SettingSection.MODULES,
        range = SettingRange(min = -2.0, max = 10.0, step = 1.0),
        dependsOn = SettingDependency(deArrowEnabled, "Only while DeArrow is on.") { it },
    )

    val deArrowGeneratedThumbnails = Setting(
        key = "dearrow.generatedThumbnails", default = false, scope = SettingScope.GLOBAL,
        label = "DeArrow: use a generated frame when there is no submitted thumbnail",
        keywords = listOf("dearrow", "thumbnail", "generated", "frame", "random"),
        codec = SettingCodecs.boolean, section = SettingSection.MODULES,
        dependsOn = SettingDependency(deArrowEnabled, "Only while DeArrow is on.") { it },
    )

    val deArrowThumbnailServer = Setting(
        key = "dearrow.thumbnailServer", default = "https://dearrow-thumb.ajay.app", scope = SettingScope.GLOBAL,
        label = "DeArrow thumbnail server",
        keywords = listOf("dearrow", "thumbnail", "server", "url"),
        codec = SettingCodecs.string, section = SettingSection.ADVANCED,
        dependsOn = SettingDependency(deArrowEnabled, "Only while DeArrow is on.") { it },
        problem = ::webAddressProblem,
    )

    private fun defaultActionFor(c: com.greenaltambe.vela.modules.sponsorblock.SegmentCategory) = when (c) {
        com.greenaltambe.vela.modules.sponsorblock.SegmentCategory.SPONSOR,
        com.greenaltambe.vela.modules.sponsorblock.SegmentCategory.SELFPROMO,
        com.greenaltambe.vela.modules.sponsorblock.SegmentCategory.INTERACTION -> SegmentActionSetting.SKIP
        com.greenaltambe.vela.modules.sponsorblock.SegmentCategory.FILLER -> SegmentActionSetting.IGNORE
        else -> SegmentActionSetting.PROMPT
    }

    private fun deArrowSurface(key: String, where: String) = Setting(
        key = "dearrow.$key", default = true, scope = SettingScope.GLOBAL,
        label = "DeArrow titles and thumbnails in $where",
        keywords = listOf("dearrow", "title", "thumbnail", "clickbait", key.lowercase()),
        codec = SettingCodecs.boolean, section = SettingSection.MODULES,
        dependsOn = SettingDependency(deArrowEnabled, "Only while DeArrow is on.") { it },
    )

    // ---- Downloads ----

    /** Empty means the platform default: the app's own folder on Android, the XDG videos folder on Linux. */
    val downloadsFolder = Setting(
        key = "downloads.folder", default = "", scope = SettingScope.GLOBAL,
        label = "Download folder (empty = default)",
        keywords = listOf("download", "folder", "directory", "sd card", "storage", "location", "path"),
        codec = SettingCodecs.string, section = SettingSection.DOWNLOADS,
    )

    val downloadsDefaultQuality = Setting(
        key = "downloads.defaultQuality", default = MaxQuality.P1080, scope = SettingScope.GLOBAL,
        label = "Default download quality",
        keywords = listOf("download", "quality", "resolution", "1080p", "720p", "default"),
        codec = SettingCodecs.enum(MaxQuality.entries), section = SettingSection.DOWNLOADS,
        choices = MaxQuality.entries.map { SettingChoice(it.name, if (it.height == null) "Best available" else "${it.height}p") },
    )

    val downloadsAudioOnlyDefault = Setting(
        key = "downloads.audioOnlyDefault", default = false, scope = SettingScope.GLOBAL,
        label = "Download audio only by default",
        keywords = listOf("download", "audio", "music", "podcast", "default"),
        codec = SettingCodecs.boolean, section = SettingSection.DOWNLOADS,
    )

    val downloadsSubtitles = Setting(
        key = "downloads.subtitles", default = false, scope = SettingScope.GLOBAL,
        label = "Save subtitles with downloads",
        keywords = listOf("download", "subtitles", "captions", "cc", "offline"),
        codec = SettingCodecs.boolean, section = SettingSection.DOWNLOADS,
    )

    val downloadsPreferAvc = Setting(
        key = "downloads.preferAvc", default = false, scope = SettingScope.GLOBAL,
        label = "Prefer H.264 (plays on every device) over VP9/AV1",
        keywords = listOf("download", "avc", "h264", "codec", "compatibility", "mp4"),
        codec = SettingCodecs.boolean, section = SettingSection.DOWNLOADS,
    )

    val downloadsKeepOriginalAudio = Setting(
        key = "downloads.keepOriginalAudio", default = true, scope = SettingScope.GLOBAL,
        label = "Audio-only: keep the original container (m4a/webm) instead of remuxing Opus to .opus",
        keywords = listOf("download", "audio", "container", "m4a", "webm", "opus", "ogg"),
        codec = SettingCodecs.boolean, section = SettingSection.DOWNLOADS,
    )

    val downloadsWifiOnly = Setting(
        key = "downloads.wifiOnly", onlyOn = SettingPlatform.ANDROID, default = true, scope = SettingScope.GLOBAL,
        label = "Download on Wi-Fi / unmetered connections only",
        keywords = listOf("download", "wifi", "wi-fi", "mobile data", "metered", "cellular"),
        codec = SettingCodecs.boolean, section = SettingSection.DOWNLOADS,
    )

    val downloadsConcurrent = Setting(
        key = "downloads.concurrent", default = 2f, scope = SettingScope.GLOBAL,
        label = "Simultaneous downloads",
        keywords = listOf("download", "concurrent", "parallel", "queue", "simultaneous"),
        codec = SettingCodecs.float, section = SettingSection.DOWNLOADS,
        range = SettingRange(min = 1.0, max = 4.0, step = 1.0),
    )

    val downloadsDeleteAfterWatch = Setting(
        key = "downloads.deleteAfterWatch", default = false, scope = SettingScope.GLOBAL,
        label = "Delete a download after watching it to the end",
        keywords = listOf("download", "delete", "watched", "auto", "cleanup", "space"),
        codec = SettingCodecs.boolean, section = SettingSection.DOWNLOADS,
    )

    /** Display only for now: the storage screen shows usage against it; nothing is deleted when it is exceeded. */
    val downloadsStorageCapGb = Setting(
        key = "downloads.storageCapGb", default = 0f, scope = SettingScope.GLOBAL,
        label = "Storage cap in GB for automatic downloads (0 = none; automatic downloads clean up oldest-watched first to stay under it, manual downloads are never removed)",
        keywords = listOf("download", "storage", "cap", "limit", "gb", "space"),
        codec = SettingCodecs.float, section = SettingSection.DOWNLOADS,
        range = SettingRange(min = 0.0, max = 500.0, step = 5.0),
    )

    val autoDownloadDeleteDays = Setting(
        key = "downloads.auto.deleteAfterDays", default = 3f, scope = SettingScope.GLOBAL,
        label = "Delete automatic downloads this many days after you watched them (0 = keep)",
        keywords = listOf("auto", "download", "delete", "watched", "cleanup", "days"),
        codec = SettingCodecs.float, section = SettingSection.DOWNLOADS,
        range = SettingRange(min = 0.0, max = 30.0, step = 1.0),
    )

    val downloadsCommentPages = Setting(
        key = "downloads.commentPages", default = 2f, scope = SettingScope.GLOBAL,
        label = "Comment pages to save with a download",
        keywords = listOf("download", "comments", "offline", "pages", "save"),
        codec = SettingCodecs.float, section = SettingSection.DOWNLOADS,
        range = SettingRange(min = 0.0, max = 10.0, step = 1.0),
    )

    /** When playlists synced with the YouTube account are read from it (their pending changes are sent whenever the limit allows, whatever this says). */
    val libraryAccountSync = Setting(
        key = "library.accountSync", default = AccountHistorySync.MANUAL, scope = SettingScope.GLOBAL,
        label = "Sync my playlists with YouTube",
        keywords = listOf("playlist", "watch later", "account", "sync", "youtube", "library"),
        codec = SettingCodecs.enum(AccountHistorySync.entries), section = SettingSection.LIBRARY,
        choices = listOf(
            SettingChoice(AccountHistorySync.OFF.name, "Off"),
            SettingChoice(AccountHistorySync.MANUAL.name, "Only when I ask"),
            SettingChoice(AccountHistorySync.ON_START.name, "When the app starts"),
            SettingChoice(AccountHistorySync.EVERY_6H.name, "Every 6 hours"),
        ),
    )

    /** What the "Sync with my YouTube account" box starts as for a new playlist. */
    val libraryNewPlaylistSync = Setting(
        key = "library.newPlaylistSyncDefault", default = false, scope = SettingScope.GLOBAL,
        label = "New playlists sync with YouTube",
        keywords = listOf("playlist", "new", "default", "account", "sync", "youtube", "private"),
        codec = SettingCodecs.boolean, section = SettingSection.LIBRARY,
    )

    /** How the Library lists your playlists; also chosen from the Library page itself. */
    val libraryPlaylistOrder = Setting(
        key = "library.playlistOrder", default = com.greenaltambe.vela.data.PlaylistListSort.CREATED_OLDEST, scope = SettingScope.GLOBAL,
        label = "Order of playlists in the Library",
        keywords = listOf("playlist", "playlists", "sort", "order", "library", "name", "newest", "oldest", "a to z"),
        codec = SettingCodecs.enum(com.greenaltambe.vela.data.PlaylistListSort.entries), section = SettingSection.LIBRARY,
        choices = com.greenaltambe.vela.data.PlaylistListSort.entries.map { SettingChoice(it.name, it.label) },
        info = "Watch later and Liked videos always come first. Each playlist's own videos are sorted from the playlist's page.",
    )

    val accountReportActivity = Setting(
        key = "account.reportActivity", default = false, scope = SettingScope.GLOBAL,
        label = "Tell YouTube what I watch",
        keywords = listOf("account", "history", "activity", "report", "watch", "send", "youtube"),
        codec = SettingCodecs.boolean, section = SettingSection.LIBRARY,
    )

    val accountProfilesExperimental = Setting(
        key = "account.profilesExperimental", default = false, scope = SettingScope.GLOBAL,
        label = "Experimental: choose another channel/profile of the account (unverified with more than one profile; reads only until it confirms the identity)",
        keywords = listOf("profile", "channel", "brand", "account", "experimental"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    val accountUseForChannels = Setting(
        key = "account.useForChannels", default = false, scope = SettingScope.GLOBAL,
        label = "Use the account for channel pages",
        keywords = listOf("account", "channel", "login"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    val accountSyncRemovesChannels = Setting(
        key = "account.syncRemovesChannels", default = false, scope = SettingScope.GLOBAL,
        label = "Sync also removes channels",
        keywords = listOf("account", "subscriptions", "sync", "remove", "unsubscribe"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    /** The mini player's video, kept so it comes back after the OS kills the process (not user-facing, so not in [all]). */
    val restoreNowPlaying = Setting(
        key = "session.nowPlaying", default = "", scope = SettingScope.GLOBAL, label = "Last playing video",
        keywords = emptyList(), codec = SettingCodecs.string, section = SettingSection.ADVANCED,
    )

    /** Debug aid: a small readout of frame times in a corner (and one line per 2 s in the log). Not a Look key. */
    val debugFrameStats = Setting(
        key = "debug.frameStats", default = false, scope = SettingScope.GLOBAL, label = "Show frame times (debug)",
        keywords = listOf("frame", "fps", "jank", "debug", "performance", "overlay"), codec = SettingCodecs.boolean, section = SettingSection.ADVANCED,
        info = "Shows how long frames take, so slow screens can be measured on the phone and on Linux.",
    )

    val homeYoutubeChips = Setting(
        key = "home.youtubeChips", default = true, scope = SettingScope.GLOBAL, label = "YouTube's chips on Home",
        keywords = listOf("home", "chips", "custom feed", "topics", "youtube", "live", "feed"),
        codec = SettingCodecs.boolean, section = SettingSection.FEED,
        info = "When signed in, the row above Home shows YouTube's own chips for your feed (All, your custom feeds, topics, Live, ...). Off: Home is just your feed.",
    )

    val homeYoutubeGroups = Setting(
        key = "home.youtubeGroups", default = true, scope = SettingScope.GLOBAL, label = "YouTube's groups on Home",
        keywords = listOf("home", "groups", "shelves", "rows", "sections", "games", "hype", "suggested", "youtube", "feed", "hide"),
        codec = SettingCodecs.boolean, section = SettingSection.FEED,
        info = "When signed in, YouTube sets titled rows among your videos, such as a row about a game. Off: they are left out of Home and of every chip. Rows of Shorts follow the Shorts setting instead.",
    )

    /** Countries YouTube serves its own trending / recommendations for (ISO 3166-1 alpha-2). */
    private val regions = listOf(
        "US" to "United States", "GB" to "United Kingdom", "CA" to "Canada", "AU" to "Australia", "NZ" to "New Zealand", "IE" to "Ireland", "IN" to "India", "PK" to "Pakistan", "BD" to "Bangladesh", "LK" to "Sri Lanka",
        "DE" to "Germany", "FR" to "France", "ES" to "Spain", "IT" to "Italy", "NL" to "Netherlands", "BE" to "Belgium", "CH" to "Switzerland", "AT" to "Austria", "SE" to "Sweden", "NO" to "Norway",
        "DK" to "Denmark", "FI" to "Finland", "PL" to "Poland", "CZ" to "Czechia", "PT" to "Portugal", "GR" to "Greece", "TR" to "Türkiye", "UA" to "Ukraine", "RU" to "Russia", "IL" to "Israel",
        "AE" to "United Arab Emirates", "SA" to "Saudi Arabia", "EG" to "Egypt", "ZA" to "South Africa", "NG" to "Nigeria", "KE" to "Kenya", "BR" to "Brazil", "MX" to "Mexico", "AR" to "Argentina", "CL" to "Chile",
        "CO" to "Colombia", "PE" to "Peru", "JP" to "Japan", "KR" to "South Korea", "TW" to "Taiwan", "HK" to "Hong Kong", "SG" to "Singapore", "MY" to "Malaysia", "TH" to "Thailand", "VN" to "Vietnam",
        "ID" to "Indonesia", "PH" to "Philippines",
    )

    val contentRegion = Setting(
        key = "content.region", default = "US", scope = SettingScope.GLOBAL, label = "Region for content",
        keywords = listOf("region", "country", "location", "trending", "geo", "content"),
        codec = SettingCodecs.string, section = SettingSection.FEED,
        choices = regions.map { (code, name) -> SettingChoice(code, name) },
        info = "The country YouTube is asked about: your Home recommendations when signed in, and trending and search results. It does not change what a video's owner has blocked in your real location.",
    )

    val allowAgeRestricted = Setting(
        key = "playback.allowAgeRestricted", default = false, scope = SettingScope.GLOBAL,
        label = "Allow age-restricted videos (off by default; when on, they play through yt-dlp, which can take about 20 s to start; if that fails and your account may be used, through the account)",
        keywords = listOf("age", "restricted", "adult", "18", "mature", "sign in"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )

    val allowControversial = Setting(
        key = "playback.allowControversial", default = false, scope = SettingScope.GLOBAL,
        label = "Allow videos behind a content warning (off by default; the alternate client then answers YouTube's \"viewer discretion\" check)",
        keywords = listOf("controversial", "content warning", "viewer discretion", "sensitive", "mature"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )

    val notifyBackground = Setting(
        key = "notify.background", onlyOn = SettingPlatform.ANDROID, default = true, scope = SettingScope.GLOBAL, label = "Check for new videos in the background",
        keywords = listOf("notifications", "new videos", "uploads", "background", "check"), codec = SettingCodecs.boolean, section = SettingSection.FEED,
    )
    val notifySystem = Setting(
        key = "notify.system", onlyOn = SettingPlatform.ANDROID, default = true, scope = SettingScope.GLOBAL, label = "Show system notifications",
        keywords = listOf("notifications", "alerts", "system", "push"), codec = SettingCodecs.boolean, section = SettingSection.FEED,
    )
    val notifyDownloads = Setting(
        key = "notify.downloads", default = true, scope = SettingScope.GLOBAL, label = "Download results in the notification feed",
        keywords = listOf("notifications", "downloads", "finished", "failed"), codec = SettingCodecs.boolean, section = SettingSection.FEED,
    )

    val slowStreamFailover = Setting(
        key = "playback.slowStreamFailover", default = true, scope = SettingScope.GLOBAL,
        label = "Switch source when a stream keeps buffering",
        keywords = listOf("buffering", "slow", "failover", "stall", "source", "tier"),
        codec = SettingCodecs.boolean, section = SettingSection.PLAYBACK,
    )

    val accountUseForDetails = Setting(
        key = "account.useForDetails", default = false, scope = SettingScope.GLOBAL,
        label = "Use the account for video details and comments",
        keywords = listOf("account", "details", "comments", "login"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    /** Related videos as YouTube suggests them to the signed-in account (one read as the account per video page); off: the anonymous list. */
    val accountPersonalizedRelated = Setting(
        key = "account.personalizedRelated", default = true, scope = SettingScope.GLOBAL,
        label = "Personalized related videos (as YouTube suggests them to your account)",
        keywords = listOf("account", "related", "recommended", "suggestions", "personal", "personalized", "login"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    val accountDownloadsMayUse = Setting(
        key = "account.downloadsMayUseAccount", default = false, scope = SettingScope.GLOBAL,
        label = "Downloads may use the account when anonymous fails",
        keywords = listOf("account", "download", "login"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    val accountKillSwitch = Setting(
        key = "account.killSwitch", default = false, scope = SettingScope.GLOBAL,
        label = "Stop ALL traffic that carries account credentials",
        keywords = listOf("account", "kill", "stop", "disable", "emergency"),
        codec = SettingCodecs.boolean, section = SettingSection.ACCOUNT,
    )

    val accountTierOrder = Setting(
        key = "account.tierOrder", default = "ANONYMOUS,ALT_CLIENT,YT_DLP,AUTHENTICATED", scope = SettingScope.GLOBAL,
        label = "Order sources are tried in",
        keywords = listOf("account", "order", "tier", "fallback", "sources"),
        codec = SettingCodecs.string, section = SettingSection.ACCOUNT,
        problem = ::tierOrderProblem,
    )

    /** Empty = bundled configuration only. Must be https; the file is only accepted with a valid Ed25519 signature (docs/GUIDE.md). */
    val remoteConfigUrl = Setting(
        key = "remoteConfig.url", default = "", scope = SettingScope.GLOBAL,
        label = "Remote configuration URL",
        keywords = listOf("remote", "config", "update", "profiles", "kill switch", "signed"),
        codec = SettingCodecs.string, section = SettingSection.ADVANCED,
        problem = { if (it.isBlank() || it.startsWith("https://")) null else "The address has to start with https://, or leave this empty." },
    )

    val accountPlaybackPerHour = Setting(
        key = "account.budget.playbackPerHour", default = 20f, scope = SettingScope.GLOBAL,
        label = "Account playback resolves per hour",
        keywords = listOf("account", "budget", "limit", "playback"),
        codec = SettingCodecs.float, section = SettingSection.ACCOUNT,
        range = SettingRange(min = 1.0, max = 120.0, step = 1.0),
    )

    val accountBrowsePerMinute = Setting(
        key = "account.budget.browsePerMinute", default = 6f, scope = SettingScope.GLOBAL,
        label = "Account browse/sync calls per minute",
        keywords = listOf("account", "budget", "limit", "browse", "sync"),
        codec = SettingCodecs.float, section = SettingSection.ACCOUNT,
        range = SettingRange(min = 1.0, max = 30.0, step = 1.0),
    )

    val accountWritesPerHour = Setting(
        key = "account.budget.writesPerHour", default = 10f, scope = SettingScope.GLOBAL,
        label = "Account writes per hour",
        keywords = listOf("account", "budget", "limit", "write"),
        codec = SettingCodecs.float, section = SettingSection.ACCOUNT,
        range = SettingRange(min = 0.0, max = 60.0, step = 1.0),
    )

    val all: List<Setting<*>> = listOf(
        historyAccountSync, libraryAccountSync, libraryNewPlaylistSync, libraryPlaylistOrder, accountReportActivity, hideWatched, hideMembersOnly, watchedThresholdPercent, minLengthSeconds, blockKeywords, allowKeywords, keywordsAreRegex,
        debugFrameStats, homeYoutubeChips, homeYoutubeGroups, contentRegion, allowAgeRestricted, allowControversial, slowStreamFailover, notifyBackground, notifySystem, notifyDownloads, accountFallbackMode, accountProfilesExperimental, accountUseForChannels, accountSyncRemovesChannels, accountUseForDetails, accountPersonalizedRelated, accountDownloadsMayUse, accountKillSwitch, accountTierOrder, remoteConfigUrl, ytDlpAutoUpdate, updatesCheck,
        accountPlaybackPerHour, accountBrowsePerMinute, accountWritesPerHour, shortsMode, defaultPlaybackSpeed, autoplayNext, seekStepSeconds, holdSpeed, swipeBrightness, swipeVolume, maxQualityUnmetered, maxQualityMetered, preferredCodec, breakReminder, miniPlayerStyle, shortsDailyLimit, hideRelated, hideComments, stopAfter, breakStrictness, shortsStrictness, calmHome, focusMode, focusFrom, focusUntil,
        focusHidesRelated, focusHidesComments, focusCalmHome, bedtime, bedtimeFrom, bedtimeUntil, bedtimeStrictness, bedtimeFocus, bedtimeSleepTimer, volumeBoost, captionSize, captionBackground, captionCreatorStyle, audioOnly, ytDlpPath,
        sponsorBlockEnabled, returnYouTubeDislikeEnabled, deArrowEnabled,
        sponsorBlockMinSegmentSeconds, sponsorBlockNotifications, showContribute, sponsorBlockServer, sponsorBlockUserId, rydInFeed, rydServer,
        deArrowFeed, deArrowSearch, deArrowVideoPage, deArrowPlayerTitle, deArrowTitleCasing, deArrowMinVotes, deArrowGeneratedThumbnails, deArrowThumbnailServer,
        downloadsFolder, downloadsDefaultQuality, downloadsAudioOnlyDefault, downloadsSubtitles, downloadsPreferAvc, downloadsKeepOriginalAudio,
        downloadsWifiOnly, downloadsConcurrent, downloadsDeleteAfterWatch, downloadsStorageCapGb, autoDownloadDeleteDays, downloadsCommentPages,
    ) + sponsorBlockActions.values + LookSettings.all

    /** What the settings screens of [platform] show: a setting that only the other app reads is left out. Sync and backups always use [all]. */
    fun shownOn(platform: SettingPlatform?): List<Setting<*>> = if (platform == null) all else all.filter { it.onlyOn == null || it.onlyOn == platform }

    /**
     * Settings whose title on screen, label or keywords match every word of [query] (case-insensitive substring match),
     * title and label matches first, then registry order. A blank query matches nothing.
     */
    fun search(query: String, settings: List<Setting<*>> = all): List<Setting<*>> {
        val words = query.lowercase().split(' ', '\t').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return settings
            .filter { setting ->
                val haystack = listOf(setting.title, setting.label) + setting.keywords
                words.all { word -> haystack.any { it.contains(word, ignoreCase = true) } }
            }
            .sortedBy { setting -> if (words.all { setting.label.contains(it, ignoreCase = true) } || words.all { setting.title.contains(it, ignoreCase = true) }) 0 else 1 }
    }

    private fun maxQualitySetting(key: String, default: MaxQuality, label: String, keywords: List<String>, onlyOn: SettingPlatform? = null) = Setting(
        key = key,
        onlyOn = onlyOn,
        default = default,
        scope = SettingScope.CHANNEL,
        label = label,
        keywords = keywords,
        codec = SettingCodecs.enum(MaxQuality.entries),
        section = SettingSection.PLAYBACK,
        choices = MaxQuality.entries.map { SettingChoice(it.name, if (it.height == null) "Best available" else "${it.height}p") },
    )

    private fun moduleToggle(id: String, label: String, vararg keywords: String, default: Boolean = true) = Setting(
        key = "modules.$id.enabled",
        default = default,
        scope = SettingScope.GLOBAL,
        label = label,
        keywords = keywords.toList(),
        codec = SettingCodecs.boolean,
        section = SettingSection.MODULES,
    )
}

/** A server somebody typed in: a web address with a host. Plain http is allowed, for a server at home. */
internal fun webAddressProblem(address: String): String? =
    if (Regex("""https?://[^\s/?#]+(/\S*)?""").matches(address)) null else "This has to be a web address, such as https://example.org."

private fun tierOrderProblem(order: String): String? {
    val known = com.greenaltambe.vela.extractor.chain.TierOrder.Default.map { it.name }
    val unknown = order.split(',').map { it.trim() }.filter { it.isNotEmpty() && it.uppercase() !in known }
    return if (unknown.isEmpty()) null else "Vela does not know ${unknown.joinToString()}. Use ${known.joinToString()}."
}

/** Shorts are on unless the (global) Shorts setting says Hide: then no Shorts tab, no Shorts filter in search. */
fun SettingsResolver.shortsEnabled(): Boolean = resolve(Settings.shortsMode) != ShortsMode.HIDE
