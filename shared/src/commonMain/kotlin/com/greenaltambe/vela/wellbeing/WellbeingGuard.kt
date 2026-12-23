package com.greenaltambe.vela.wellbeing

import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.SettingsStore
import com.greenaltambe.vela.core.settings.Strictness
import com.greenaltambe.vela.core.settings.FocusMode
import com.greenaltambe.vela.viewing.BreakTimer
import com.greenaltambe.vela.viewing.DailyUsage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The limits that can stop playback (docs/GUIDE.md W12, W14). */
enum class LimitKind { BREAK, SHORTS, BEDTIME }

/**
 * A limit that has been reached and not yet answered. [waitUntil] (Delay): "carry on" is offered from then. [lockedUntil] (Lock): nothing more
 * until then. [shown]: whether the question is on screen; a Lock that was acknowledged is hidden until playback is tried again.
 */
data class Hold(
    val kind: LimitKind, val strictness: Strictness, val minutes: Int,
    val waitUntil: Long? = null, val lockedUntil: Long? = null, val shown: Boolean = true,
) {
    internal fun encode() = listOf(kind.name, strictness.name, minutes, waitUntil ?: "", lockedUntil ?: "", shown).joinToString(",")

    internal companion object {
        fun decode(raw: String?): Hold? = runCatching {
            val p = raw!!.split(',')
            Hold(LimitKind.valueOf(p[0]), Strictness.valueOf(p[1]), p[2].toInt(), p[3].toLongOrNull(), p[4].toLongOrNull(), p[5].toBoolean())
        }.getOrNull()
    }
}

/** What is in effect right now: Focus mode (by the switch, its schedule or bedtime) and bedtime. */
data class WellbeingNow(val focus: Boolean = false, val bedtime: Boolean = false)

/** What one player reports: whether it plays, and where. [pause] stops it and [resume] plays on; [startSleepTimer] sets its sleep timer (minutes), if it has one. */
class PlayState(
    val playing: Boolean,
    val inShorts: Boolean = false,
    val private: Boolean = false,
    val pause: () -> Unit = {},
    val startSleepTimer: ((Int) -> Unit)? = null,
    val resume: (() -> Unit)? = null,
)

/** A limit's time and strictness, as they apply today. */
internal data class LimitConf(val minutes: Int, val strictness: Strictness) {
    val binding: Boolean get() = minutes > 0 && strictness >= Strictness.DELAY
    fun encode() = "$minutes;${strictness.name}"
    companion object {
        fun decode(raw: String): LimitConf? = runCatching { raw.split(';').let { LimitConf(it[0].toInt(), Strictness.valueOf(it[1])) } }.getOrNull()
        /** Each part at its stricter value: the shorter time (off is the loosest) and the higher strictness. */
        fun stricter(a: LimitConf, b: LimitConf) = LimitConf(listOf(a.minutes, b.minutes).filter { it > 0 }.minOrNull() ?: 0, maxOf(a.strictness, b.strictness))
    }
}

/** Bedtime as it applies tonight. */
internal data class BedConf(val on: Boolean, val from: Int, val until: Int, val strictness: Strictness, val focus: Boolean, val timerMinutes: Int) {
    val binding: Boolean get() = on && from != until && strictness >= Strictness.DELAY
    fun encode() = listOf(on, from, until, strictness.name, focus, timerMinutes).joinToString(";")
    companion object {
        fun decode(raw: String): BedConf? = runCatching {
            raw.split(';').let { BedConf(it[0].toBoolean(), it[1].toInt(), it[2].toInt(), Strictness.valueOf(it[3]), it[4].toBoolean(), it[5].toInt()) }
        }.getOrNull()

        /** [kept] is tonight's binding bedtime: its hours stay; only a stricter level (or more of the extras) is taken from [now]. */
        fun stricter(kept: BedConf, now: BedConf): BedConf {
            if (!kept.on) return now
            val strictness = maxOf(kept.strictness, if (now.on) now.strictness else Strictness.REMIND)
            val sameHours = now.on && now.from == kept.from && now.until == kept.until
            return kept.copy(
                strictness = strictness,
                focus = kept.focus || (sameHours && now.focus),
                timerMinutes = if (sameHours) listOf(kept.timerMinutes, now.timerMinutes).filter { it > 0 }.minOrNull() ?: 0 else kept.timerMinutes,
            )
        }
    }
}

/** The viewer's local time of day and day number, from epoch milliseconds and the offset from UTC. */
object LocalClock {
    private const val DAY = 86_400_000L
    fun day(nowMs: Long, offsetMinutes: Int): Long = Math2.floorDiv(nowMs + offsetMinutes * 60_000L, DAY)
    fun minuteOfDay(nowMs: Long, offsetMinutes: Int): Int = (Math2.floorMod(nowMs + offsetMinutes * 60_000L, DAY) / 60_000L).toInt()
    fun nextMidnight(nowMs: Long, offsetMinutes: Int): Long = (day(nowMs, offsetMinutes) + 1) * DAY - offsetMinutes * 60_000L

    /** Whether [minute] of the day is in the hours [from]..[until] (which may run past midnight); equal hours are an empty window. */
    fun inWindow(minute: Int, from: Int, until: Int): Boolean = when {
        from == until -> false
        from < until -> minute >= from * 60 && minute < until * 60
        else -> minute >= from * 60 || minute < until * 60
    }

    /** When the window [from]..[until] that contains [nowMs] ends, or else the next one's end. */
    fun windowEnd(nowMs: Long, offsetMinutes: Int, from: Int, until: Int): Long {
        if (from == until) return nowMs
        val m = minuteOfDay(nowMs, offsetMinutes)
        val untilToday = nextMidnight(nowMs, offsetMinutes) - DAY + until * 3_600_000L
        val tomorrow = untilToday + DAY
        return if (from < until) { if (m < until * 60) untilToday else tomorrow }
        else { if (m < until * 60) untilToday else tomorrow }
    }
}

/** floorDiv/floorMod without java.lang.Math (common code). */
internal object Math2 {
    fun floorDiv(a: Long, b: Long): Long { val q = a / b; return if ((a % b != 0L) && ((a < 0) != (b < 0))) q - 1 else q }
    fun floorMod(a: Long, b: Long): Long = a - floorDiv(a, b) * b
}

/**
 * Keeps a binding limit (Delay or Lock) as it was until it expires: loosening or switching it off takes effect only afterwards; tightening applies
 * at once. Stored in [store] so a restart changes nothing; under "session." so neither backups nor the sync between devices carry it.
 */
internal class Commitments(private val store: SettingsStore, private val nowMs: () -> Long) {
    fun <C> effective(name: String, current: C, encode: (C) -> String, decode: (String) -> C?, binding: (C) -> Boolean, stricter: (C, C) -> C, expiresAt: (C) -> Long): C {
        val key = "session.wellbeing.commit.$name"
        val now = nowMs()
        val raw = store.get(key, SettingLayer.Global)
        val expires = raw?.substringBefore('|')?.toLongOrNull()
        val kept = if (expires != null && now < expires) raw.substringAfter('|').let(decode) else null
        if (kept == null || !binding(kept)) {
            if (binding(current)) store.put(key, SettingLayer.Global, "${expiresAt(current)}|${encode(current)}") else if (raw != null) store.remove(key, SettingLayer.Global)
            return current
        }
        val combined = stricter(kept, current)
        if (combined != kept) store.put(key, SettingLayer.Global, "${maxOf(expires!!, expiresAt(combined))}|${encode(combined)}")
        return combined
    }
}

/**
 * Digital wellbeing's limits, counted where the video plays: every player (each screen, a desktop tab, Android's playback service) [register]s, and
 * [tick] about once a second (several callers are fine: time is measured, not counted per call). Background listening and incognito count too
 * (owner's decisions of 2026-11-30). A reached limit becomes a [Hold]; with Delay or Lock the players are paused until it is answered or over.
 */
class WellbeingGuard(
    private val settings: SettingsResolver,
    private val store: SettingsStore,
    private val nowMs: () -> Long,
    private val offsetMinutes: () -> Int,
    val shortsUsage: DailyUsage = DailyUsage(store, "viewing.shortsToday", nowMs, offsetMinutes),
) {
    private val sources = MutableStateFlow<List<() -> PlayState>>(emptyList())
    private val _hold = MutableStateFlow(Hold.decode(store.get(HOLD_KEY, SettingLayer.Global)))
    val hold: StateFlow<Hold?> = _hold.asStateFlow()
    private val _now = MutableStateFlow(WellbeingNow())
    val now: StateFlow<WellbeingNow> = _now.asStateFlow()
    private val commitments = Commitments(store, nowMs)
    private val breakTimer = BreakTimer()
    private var breakDue = false
    private var lastShortsTick: Long? = null
    private var lastTick: Long? = null
    /** The players a limit paused last, for [resumePaused]. */
    private var pausedLast: List<() -> PlayState> = emptyList()
    /** Told each time a limit paused something, whichever caller's [tick] did it (Android says so in a notification when Vela is not on screen). */
    var onPaused: ((Hold) -> Unit)? = null
    /** Time watched in incognito per day (no video, channel or title): statistics add it to the day's total. */
    val incognitoDays = DayTotals(store, "session.wellbeing.incognitoDays")

    /** Adds a player; call the returned function when it goes away. */
    fun register(source: () -> PlayState): () -> Unit {
        sources.update { it + source }
        return { sources.update { list -> list - source } }
    }

    private fun minute() = LocalClock.minuteOfDay(nowMs(), offsetMinutes())

    internal fun breakConf(): LimitConf = commitments.effective("break", LimitConf(settings.resolve(Settings.breakReminder).minutes, settings.resolve(Settings.breakStrictness)),
        { it.encode() }, { LimitConf.decode(it) }, { it.binding }, { a, b -> LimitConf.stricter(a, b) }) { LocalClock.nextMidnight(nowMs(), offsetMinutes()) }

    internal fun shortsConf(): LimitConf = commitments.effective("shorts", LimitConf(settings.resolve(Settings.shortsDailyLimit).minutes, settings.resolve(Settings.shortsStrictness)),
        { it.encode() }, { LimitConf.decode(it) }, { it.binding }, { a, b -> LimitConf.stricter(a, b) }) { LocalClock.nextMidnight(nowMs(), offsetMinutes()) }

    internal fun bedConf(): BedConf = commitments.effective(
        "bedtime",
        BedConf(settings.resolve(Settings.bedtime), settings.resolve(Settings.bedtimeFrom).hour, settings.resolve(Settings.bedtimeUntil).hour,
            settings.resolve(Settings.bedtimeStrictness), settings.resolve(Settings.bedtimeFocus), settings.resolve(Settings.bedtimeSleepTimer).minutes),
        { it.encode() }, { BedConf.decode(it) }, { it.binding }, { a, b -> BedConf.stricter(a, b) },
    ) { LocalClock.windowEnd(nowMs(), offsetMinutes(), it.from, it.until) }

    /** Whether it is bedtime now. */
    fun bedtimeNow(): Boolean = bedConf().let { it.on && LocalClock.inWindow(minute(), it.from, it.until) }

    /** Whether Focus mode applies now: switched on, in its hours, or at bedtime when bedtime brings it. */
    fun focusNow(): Boolean = when (settings.resolve(Settings.focusMode)) {
        FocusMode.ON -> true
        FocusMode.SCHEDULED -> LocalClock.inWindow(minute(), settings.resolve(Settings.focusFrom).hour, settings.resolve(Settings.focusUntil).hour)
        FocusMode.OFF -> false
    } || bedConf().let { it.on && it.focus && LocalClock.inWindow(minute(), it.from, it.until) }

    fun hideRelated(): Boolean = settings.resolve(Settings.hideRelated) || (focusNow() && settings.resolve(Settings.focusHidesRelated))
    fun hideComments(): Boolean = settings.resolve(Settings.hideComments) || (focusNow() && settings.resolve(Settings.focusHidesComments))
    fun calmHome(): Boolean = settings.resolve(Settings.calmHome) || (focusNow() && settings.resolve(Settings.focusCalmHome))
    /** How many videos may play in a row by themselves: at bedtime nothing starts by itself. */
    fun inARowLimit(): Int = if (bedtimeNow()) 1 else settings.resolve(Settings.stopAfter).videos

    /** Which binding limits are stricter today than the settings now say (what was loosened applies from tomorrow, or after tonight). */
    fun keptUntilLater(): List<String> = buildList {
        val b = breakConf(); if (b.binding && b != LimitConf(settings.resolve(Settings.breakReminder).minutes, settings.resolve(Settings.breakStrictness))) add("the break reminder (${b.strictness.label.lowercase()}, every ${b.minutes} min) until tomorrow")
        val s = shortsConf(); if (s.binding && s != LimitConf(settings.resolve(Settings.shortsDailyLimit).minutes, settings.resolve(Settings.shortsStrictness))) add("the Shorts limit (${s.strictness.label.lowercase()}, ${s.minutes} min) until tomorrow")
        val n = bedConf(); if (n.binding && (!settings.resolve(Settings.bedtime) || n.from != settings.resolve(Settings.bedtimeFrom).hour || n.until != settings.resolve(Settings.bedtimeUntil).hour || n.strictness != settings.resolve(Settings.bedtimeStrictness)))
            add("bedtime (${n.strictness.label.lowercase()}, ${hh(n.from)} to ${hh(n.until)}) until it ends tonight")
    }
    private fun hh(h: Int) = "${h.toString().padStart(2, '0')}:00"

    /** Counts the last second and applies the limits. Returns whether something was paused. */
    fun tick(): Boolean {
        val now = nowMs(); val off = offsetMinutes()
        val players = sources.value.map { it to it() }
        val states = players.map { it.second }
        val playing = states.any { it.playing }
        val shortsPlaying = states.any { it.playing && it.inShorts }
        val delta = lastTick?.let { (now - it).coerceIn(0L, MAX_STEP_MS) } ?: 0L
        lastTick = now
        if (delta > 0 && states.any { it.playing && it.private }) incognitoDays.add(LocalClock.day(now, off), delta)
        if (shortsPlaying) { lastShortsTick?.let { shortsUsage.add((now - it).coerceIn(0L, MAX_STEP_MS)) }; lastShortsTick = now } else lastShortsTick = null

        val brk = breakConf(); val shorts = shortsConf(); val bed = bedConf()
        val bedActive = bed.on && LocalClock.inWindow(LocalClock.minuteOfDay(now, off), bed.from, bed.until)
        _now.value = WellbeingNow(focusNow(), bedActive)
        if (breakTimer.tick(now, playing, brk.minutes * 60_000L)) breakDue = true

        var h = _hold.value
        // Over by itself: a lock's time ran out, bedtime ended, a new day gave the Shorts their time back, a limit was switched off.
        if (h != null) {
            val lockOver = h.lockedUntil?.let { now >= it } == true
            val gone = when (h.kind) {
                LimitKind.BEDTIME -> !bedActive
                LimitKind.SHORTS -> h.lockedUntil == null && (shorts.minutes == 0 || shortsUsage.usedMs() < shorts.minutes * 60_000L)
                LimitKind.BREAK -> h.lockedUntil == null && brk.minutes == 0
            }
            if (lockOver || gone) { if (h.kind == LimitKind.BREAK) { breakTimer.startOver(); breakDue = false }; h = null }
        }
        // Shorts locked for the day still leave the break and bedtime their say; more Shorts raise that lock again, as their time stays used up.
        val shortsLock = h?.takeIf { it.kind == LimitKind.SHORTS && it.lockedUntil != null }
        if (h == null || shortsLock != null) {
            val night = LocalClock.windowEnd(now, off, bed.from, bed.until)
            val nextAt = bedNextRemind(night)
            h = when {
                bedActive && playing && now >= nextAt -> {
                    if (nextAt == 0L && bed.timerMinutes > 0) states.firstOrNull { it.playing }?.startSleepTimer?.invoke(bed.timerMinutes)
                    store.put(BED_KEY, SettingLayer.Global, "$night:${Long.MAX_VALUE}")
                    raise(LimitKind.BEDTIME, bed.strictness, 0, now, night)
                }
                shortsLock == null && shorts.minutes > 0 && shortsPlaying && shortsUsage.usedMs() >= shorts.minutes * 60_000L -> raise(LimitKind.SHORTS, shorts.strictness, shorts.minutes, now, LocalClock.nextMidnight(now, off))
                breakDue && brk.minutes > 0 && playing -> raise(LimitKind.BREAK, brk.strictness, brk.minutes, now, now + BREAK_LOCK_MS)
                else -> shortsLock
            }
        }
        // What has to stop: the Shorts while their limit stands; everything during a Delay's wait or a Lock (or a bedtime Delay or Lock).
        var paused = false
        if (h != null) {
            val stops = h.strictness >= Strictness.DELAY
            val targets = players.filter { (_, it) -> it.playing && (if (h.kind == LimitKind.SHORTS) it.inShorts else stops) }
            if (targets.isNotEmpty()) { targets.forEach { (_, it) -> it.pause() }; pausedLast = targets.map { it.first }; paused = true; if (!h.shown) h = h.copy(shown = true) }
        }
        setHold(h)
        if (paused) h?.let { onPaused?.invoke(it) }
        return paused
    }

    /** After [carryOn]: the players the limit paused play on (perhaps one in a tab behind the one in front). False if none of them is known any more, as after a restart. */
    fun resumePaused(): Boolean {
        val there = sources.value
        val again = pausedLast.filter { it in there }.mapNotNull { it().resume }
        pausedLast = emptyList()
        again.forEach { it() }
        return again.isNotEmpty()
    }

    private fun bedNextRemind(night: Long): Long {
        val raw = store.get(BED_KEY, SettingLayer.Global) ?: return 0L
        val (n, at) = raw.split(':').let { (it.getOrNull(0)?.toLongOrNull() ?: return 0L) to (it.getOrNull(1)?.toLongOrNull() ?: 0L) }
        return if (n == night) at else 0L
    }

    private fun raise(kind: LimitKind, strictness: Strictness, minutes: Int, now: Long, lockEnd: Long): Hold = when (strictness) {
        Strictness.REMIND -> Hold(kind, strictness, minutes)
        Strictness.DELAY -> Hold(kind, strictness, minutes, waitUntil = now + delayFor(kind, now))
        Strictness.LOCK -> Hold(kind, strictness, minutes, lockedUntil = lockEnd)
    }

    /** A minute the first time today, then twice as long each time, at most 16 minutes. */
    private fun delayFor(kind: LimitKind, now: Long): Long {
        val day = LocalClock.day(now, offsetMinutes())
        val key = "$DELAYS_KEY.${kind.name}"
        val (d, n) = store.get(key, SettingLayer.Global)?.split(':')?.let { (it.getOrNull(0)?.toLongOrNull() ?: -1L) to (it.getOrNull(1)?.toIntOrNull() ?: 0) } ?: (-1L to 0)
        val count = if (d == day) n else 0
        store.put(key, SettingLayer.Global, "$day:${count + 1}")
        return 60_000L shl count.coerceAtMost(4)
    }

    private fun setHold(h: Hold?) {
        if (_hold.value == h) return
        _hold.value = h
        if (h == null) store.remove(HOLD_KEY, SettingLayer.Global) else store.put(HOLD_KEY, SettingLayer.Global, h.encode())
    }

    /** Whether "carry on" is possible now (never during a Lock; with Delay, once the wait is over). */
    fun canCarryOn(): Boolean = _hold.value?.let { it.lockedUntil == null && (it.waitUntil?.let { w -> nowMs() >= w } ?: true) } == true

    /** "Keep watching" / "5 more minutes" / "Keep watching" at bedtime. False if not allowed (yet). */
    fun carryOn(): Boolean {
        val h = _hold.value ?: return false
        if (!canCarryOn()) return false
        when (h.kind) {
            LimitKind.BREAK -> { breakTimer.snooze(SNOOZE_MS); breakDue = false }
            LimitKind.SHORTS -> shortsUsage.forgive(SHORTS_MORE_MS)
            LimitKind.BEDTIME -> bedConf().let { b -> store.put(BED_KEY, SettingLayer.Global, "${LocalClock.windowEnd(nowMs(), offsetMinutes(), b.from, b.until)}:${nowMs() + SNOOZE_BEDTIME_MS}") }
        }
        setHold(null)
        return true
    }

    /**
     * "Pause and rest" / "Leave Shorts" / "Stop for tonight": everything playing pauses. A Lock stays (only its question goes away until playback is
     * tried again); otherwise the question is answered.
     */
    fun stop() {
        val h = _hold.value ?: return
        sources.value.map { it() }.filter { it.playing }.forEach { it.pause() }
        if (h.lockedUntil != null) { setHold(h.copy(shown = false)); return }
        when (h.kind) {
            LimitKind.BREAK -> { breakTimer.startOver(); breakDue = false }
            LimitKind.SHORTS -> {}
            // Asked again only if something plays later tonight.
            LimitKind.BEDTIME -> bedConf().let { b -> store.put(BED_KEY, SettingLayer.Global, "${LocalClock.windowEnd(nowMs(), offsetMinutes(), b.from, b.until)}:${nowMs()}") }
        }
        setHold(null)
    }

    internal companion object {
        const val MAX_STEP_MS = 5_000L
        const val SNOOZE_MS = 15 * 60_000L
        const val SNOOZE_BEDTIME_MS = 30 * 60_000L
        const val SHORTS_MORE_MS = 5 * 60_000L
        const val BREAK_LOCK_MS = 5 * 60_000L
        const val HOLD_KEY = "session.wellbeing.hold"
        const val BED_KEY = "session.wellbeing.bedtimeNight"
        const val DELAYS_KEY = "session.wellbeing.delays"
    }
}

/** Milliseconds per local day for the last 15 days, in one settings row ("day:ms,day:ms"). */
class DayTotals(private val store: SettingsStore, private val key: String) {
    fun all(): Map<Long, Long> = store.get(key, SettingLayer.Global).orEmpty().split(',').mapNotNull { p ->
        p.split(':').takeIf { it.size == 2 }?.let { (d, ms) -> d.toLongOrNull()?.let { dd -> ms.toLongOrNull()?.let { dd to it } } }
    }.toMap()

    fun add(day: Long, ms: Long) {
        val m = all().toMutableMap()
        m[day] = (m[day] ?: 0L) + ms
        store.put(key, SettingLayer.Global, m.filterKeys { it > day - 15 }.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" })
    }
}
