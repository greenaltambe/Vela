package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.indication
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.Accent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.saveable.rememberSaveable
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.PanelPage
import com.greenaltambe.vela.ui.designsystem.PanelPart
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaPanel
import com.greenaltambe.vela.ui.theme.VelaTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.library.DescriptionPart
import com.greenaltambe.vela.library.parseDescription
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.Comment
import com.greenaltambe.vela.extractor.CommentSort
import com.greenaltambe.vela.extractor.ExtractorResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.ErrorRow
import com.greenaltambe.vela.ui.components.CommentSkeleton
import com.greenaltambe.vela.ui.components.formatCount

/** One comment's replies as loaded so far (they come in pages; [next] is the token of the following page). */
@Immutable
data class ReplyThread(val replies: List<Comment> = emptyList(), val next: String? = null, val loading: Boolean = false, val failed: Boolean = false)

/** Loads the replies of a video's comments, a page at a time, and keeps them so a thread opens at once the second time. */
class RepliesModel(private val services: AppServices, private val scope: CoroutineScope, private val videoId: String) {
    var threads by mutableStateOf<Map<String, ReplyThread>>(emptyMap()); private set

    /** The comment whose replies are on screen, or null for the list. */
    var shown by mutableStateOf<Comment?>(null); private set
    fun show(c: Comment) { shown = c; open(c) }
    fun close() { shown = null }

    /** Opening a thread loads its first page (once; a failed load is tried again). */
    fun open(c: Comment) { val t = threads[c.id]; if (t == null || (t.failed && !t.loading)) fetch(c, first = true) }
    /** Appends the next page of the thread's replies. */
    fun more(c: Comment) { val t = threads[c.id] ?: return; if (!t.loading && t.next != null) fetch(c, first = false) }

    private fun fetch(c: Comment, first: Boolean) {
        val before = threads[c.id] ?: ReplyThread()
        threads = threads + (c.id to before.copy(loading = true, failed = false))
        scope.launch {
            val token = if (first) c.repliesContinuation else before.next
            threads = threads + (c.id to when (val r = services.extractor.replies(videoId, c.id, token)) {
                is ExtractorResult.Success -> ReplyThread((if (first) emptyList() else before.replies).plus(r.value.comments).distinctBy { it.id }, r.value.continuation)
                is ExtractorResult.Failure -> before.copy(loading = false, failed = true)
            })
        }
    }
}

/** A reply and how deep it sits in the thread (0: answers the comment itself). */
internal data class ThreadRow(val comment: Comment, val depth: Int)

/**
 * YouTube replies are one flat list, but people answer each other with "@name ...". A reply that starts with the name of someone who spoke
 * earlier in the thread hangs under that person's latest reply; anything else answers the comment itself. The result is the tree, flattened
 * depth-first (the order a reader follows), at most [maxDepth] levels deep.
 */
internal fun threadRows(replies: List<Comment>, maxDepth: Int = 4): List<ThreadRow> {
    val parent = IntArray(replies.size) { -1 }
    val depth = IntArray(replies.size)
    replies.forEachIndexed { i, r ->
        // The text may open with blanks or zero-width marks before the name.
        val mention = Regex("^[\\s\\u00A0\\u200B-\\u200D\\u2060\\uFEFF]*@([^\\s,:.!?]+)").find(r.text)?.groupValues?.get(1)
        val p = if (mention == null) -1 else replies.subList(0, i).indexOfLast { it.author.removePrefix("@").equals(mention, ignoreCase = true) }
        parent[i] = p
        depth[i] = if (p < 0) 0 else minOf(depth[p] + 1, maxDepth)
    }
    val children = HashMap<Int, MutableList<Int>>()
    parent.forEachIndexed { i, p -> children.getOrPut(p) { ArrayList() }.add(i) }
    val out = ArrayList<ThreadRow>(replies.size)
    fun visit(i: Int) { out += ThreadRow(replies[i], depth[i]); children[i]?.forEach(::visit) }
    children[-1]?.forEach(::visit)
    return out
}

/** The first timestamp ("3:42") the comment mentions, in seconds; null when it has none. */
internal fun firstTimestamp(text: String): Long? = parseDescription(text).filterIsInstance<DescriptionPart.Time>().firstOrNull()?.seconds

/**
 * The comments of a video: the order they are in, then a flat list. "14 replies" opens a comment as a thread (like Reddit): the replies below it, answers to a name
 * set in under the reply they answer. Which one is open is kept in [replies], and the panel around this shows the way back ([repliesPage]).
 * Order: Top and Newest come from YouTube (when the extractor can); "With a time" lists the loaded comments that mention a moment, in video order.
 */
@Composable
fun CommentsPart(
    comments: List<Comment>, state: ListState, hasMore: Boolean, loadingMore: Boolean,
    canSort: Boolean, sort: CommentSort, onSort: (CommentSort) -> Unit,
    replies: RepliesModel,
    onLoadMore: () -> Unit, padding: PaddingValues, /** Shows the open comment's replies instead of the list. */ inThread: Boolean, modifier: Modifier = Modifier, onSeek: (Long) -> Unit = {},
    /** The video's channel (its picture marks a comment the creator hearted, as in YouTube). */
    creatorName: String = "", creatorAvatarUrl: String? = null,
    /** Said under the order chips when the order shown is not the one asked for (or could not be loaded). */
    sortNote: String? = null,
    /** The last "load more" failed: the button says so and tries again. */
    loadMoreFailed: Boolean = false,
) {
    if (inThread) {
        // Kept while the thread fades away, when the model has already let go of it.
        val open = remember { replies.shown }
        PlatformBackHandler(enabled = replies.shown != null) { replies.close() }
        if (open != null) ThreadView(open, replies, onSeek, creatorName, creatorAvatarUrl, modifier.fillMaxSize(), padding)
        return
    }
    var timed by rememberSaveable { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var listed by rememberSaveable { mutableStateOf("$sort$timed") }
    androidx.compose.runtime.LaunchedEffect(sort, timed) { if (listed != "$sort$timed") { listed = "$sort$timed"; listState.scrollToItem(0) } }
    val hasTimed = remember(comments) { comments.any { firstTimestamp(it.text) != null } }
    val shown = remember(comments, timed) { if (timed) comments.filter { firstTimestamp(it.text) != null }.sortedBy { firstTimestamp(it.text) } else comments }
    val space = VelaTheme.spacing
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val start = padding.calculateStartPadding(androidx.compose.ui.platform.LocalLayoutDirection.current)
    LazyColumn(modifier.fillMaxSize().testTag("comments.sheet"), state = listState, contentPadding = PaddingValues(start = start, end = start, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())) {
        if (canSort || hasTimed) item(key = "order") {
            FlowRow(Modifier.padding(bottom = space.xs), horizontalArrangement = Arrangement.spacedBy(space.sm)) {
                VelaChip("Top", !timed && sort == CommentSort.TOP, { timed = false; if (sort != CommentSort.TOP) onSort(CommentSort.TOP) }, Modifier.testTag("comments.sort"))
                if (canSort) VelaChip("Newest", !timed && sort == CommentSort.NEWEST, { timed = false; if (sort != CommentSort.NEWEST) onSort(CommentSort.NEWEST) }, Modifier.testTag("comments.sort.newest"))
                if (hasTimed) VelaChip("With a time", timed, { timed = true }, Modifier.testTag("comments.sort.timed"))
            }
        }
        if (sortNote != null) item(key = "note") { Text(sortNote, Modifier.padding(bottom = space.sm).testTag("comments.sortNote"), style = MaterialTheme.typography.bodySmall, color = quiet) }
        when (state) {
            ListState.Loading -> items(5, key = { "sk-$it" }) { i -> Box(Modifier.padding(vertical = space.sm)) { CommentSkeleton(avatar = COMMENT_AVATAR, lastLineWidth = if (i % 2 == 0) 0.6f else 0.8f) } }
            is ListState.Empty -> item { Text(state.message, Modifier.padding(vertical = space.sm).testTag("video.commentsStatus"), style = MaterialTheme.typography.bodyMedium, color = quiet) }
            is ListState.Error -> item { ErrorRow(state.message, state.onRetry) }
            ListState.Ready -> {}
        }
        if (timed && shown.isEmpty() && state == ListState.Ready) item { Text("No loaded comment mentions a moment of the video yet.", Modifier.padding(vertical = space.sm), style = MaterialTheme.typography.bodyMedium, color = quiet) }
        // While another order loads, the old comments would sit under the placeholders (scrolled out of sight, so nothing seemed to happen): show only the placeholders.
        items(if (state == ListState.Loading) emptyList() else shown, key = { "c-${it.id}" }) { c ->
            CommentRow(
                c, avatar = COMMENT_AVATAR, onSeek = onSeek, creatorName = creatorName, creatorAvatarUrl = creatorAvatarUrl, modifier = Modifier.padding(top = space.sm).testTag("comment.item"),
                onReplies = if (c.replyCount > 0 && c.repliesContinuation != null) ({ replies.show(c) }) else null,
            )
        }
        if (hasMore && state != ListState.Loading) item(key = "more") { MoreButton("Show more comments", loadingMore, loadMoreFailed, onLoadMore, "video.moreComments") }
    }
}

private val COMMENT_AVATAR = 28.dp

/** The end of a list that goes on: one button as wide as the list. While more is on its way it keeps its size and says so. */
@Composable
private fun MoreButton(label: String, loading: Boolean, failed: Boolean, onClick: () -> Unit, tag: String) =
    VelaButton(if (loading) "Loading…" else if (failed) "Could not load more. Try again" else label, onClick, Modifier.padding(top = VelaTheme.spacing.md).fillMaxWidth().testTag(tag), ButtonKind.SECONDARY, enabled = !loading)

/**
 * The replies of a comment, as a pill as high as a chip: its highlight keeps the same room around the words on every side. What can be pressed is as high as any target and
 * reaches past the line, so the line is no higher with replies than without.
 */
@Composable
private fun RepliesPill(text: String, onClick: () -> Unit) {
    val s = VelaTheme.styles.chip
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        Modifier.layout { measurable, constraints ->
            val target = measurable.measure(constraints.copy(minHeight = s.target.roundToPx(), maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
            val line = minOf(target.height, LIKES_LINE.roundToPx())
            layout(target.width, line) { target.place(0, (line - target.height) / 2) }
        }.clickable(source, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).testTag("comment.repliesToggle"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.testTag("comment.repliesPill").clip(s.shape).indication(source, androidx.compose.foundation.LocalIndication.current).heightIn(min = s.height).padding(horizontal = s.padding), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** What the panel's heading says while a comment's replies are open. */
fun repliesPage(replies: RepliesModel): PanelPage? = replies.shown?.let { c -> PanelPage(listOfNotNull("Replies", formatCount(c.replyCount.toLong().takeIf { it > 0 })).joinToString("  ")) { replies.close() } }

/** A comment opened as a thread: the comment, then its replies with answers set in under the reply they answer, then "Show more replies". */
@Composable
internal fun ThreadView(root: Comment, replies: RepliesModel, onSeek: (Long) -> Unit, creatorName: String, creatorAvatarUrl: String?, modifier: Modifier, padding: PaddingValues = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.sm, bottom = Spacing.lg)) {
    val t = replies.threads[root.id] ?: ReplyThread(loading = true)
    val rows = remember(t.replies) { threadRows(t.replies) }
    val lines = remember(rows) { threadLines(rows) }
    val wake = Accent.colors
    LazyColumn(modifier.testTag("comment.thread"), contentPadding = padding) {
        item(key = "root") {
            // The comment the thread belongs to. A line leaves the foot of its picture and runs down to the replies.
            CommentRow(
                root, avatar = ThreadGeometry.RootAvatar, onSeek = onSeek, onReplies = null, expanded = true, creatorName = creatorName, creatorAvatarUrl = creatorAvatarUrl,
                modifier = Modifier.threadLines(null, wake, rootHasReplies = rows.isNotEmpty() || t.loading).padding(bottom = Spacing.xs).testTag("comment.threadRoot"),
            )
        }
        itemsIndexed(rows, key = { _, r -> "r-${r.comment.id}" }) { i, row ->
            Row(Modifier.fillMaxWidth().threadLines(lines[i], wake).padding(top = ThreadGeometry.RowTop, bottom = Spacing.xs).testTag("comment.reply")) {
                androidx.compose.foundation.layout.Spacer(Modifier.width((ThreadGeometry.ReplyLeft + ThreadGeometry.Step * row.depth).dp))
                CommentRow(row.comment, avatar = ThreadGeometry.ReplyAvatar, onSeek = onSeek, onReplies = null, creatorName = creatorName, creatorAvatarUrl = creatorAvatarUrl, modifier = Modifier.weight(1f))
            }
        }
        // Placeholders shaped like the replies that are coming: indented like a reply, with the smaller picture.
        if (t.loading && rows.isEmpty()) items(3, key = { "sk-$it" }) { i ->
            Row(Modifier.fillMaxWidth().padding(top = ThreadGeometry.RowTop, bottom = Spacing.xs)) {
                androidx.compose.foundation.layout.Spacer(Modifier.width(ThreadGeometry.ReplyLeft.dp))
                CommentSkeleton(Modifier.weight(1f), avatar = ThreadGeometry.ReplyAvatar, lastLineWidth = if (i % 2 == 0) 0.7f else 0.5f)
            }
        }
        if (t.failed) item { ErrorRow("Could not load the replies.", onRetry = { replies.open(root) }) }
        if (t.next != null) item { MoreButton("Show more replies", t.loading, failed = false, { replies.more(root) }, "comment.moreReplies") }
    }
}

/** The measures of a thread, in dp: where the pictures sit and where the lines run. */
private object ThreadGeometry {
    val RootAvatar = 40.dp
    val ReplyAvatar = 30.dp
    val RowTop = 12.dp
    const val ReplyLeft = 34f   // the left edge of a reply picture at depth 0
    const val Step = 30f        // how far each level of depth moves in
    /** The x of the line that runs down from the picture of the comment at level [level] - 1 (level 0: the thread's own comment). */
    fun trunk(level: Int): Float = if (level == 0) 20f else 19f + Step * level
}

/** What a reply's row has to draw: the lines of the levels above it that go on past it, its own elbow, and the line down to its own answers. */
private class RowLines(val depth: Int, val continues: BooleanArray, val isLast: Boolean, val hasAnswers: Boolean)

private fun threadLines(rows: List<ThreadRow>): List<RowLines> = rows.mapIndexed { i, row ->
    val d = row.depth
    // A line at level k goes on past this row when a later row at level k follows before the thread climbs above level k.
    fun goesOn(level: Int): Boolean {
        var j = i + 1
        while (j < rows.size && rows[j].depth >= level) { if (rows[j].depth == level) return true; j++ }
        return false
    }
    RowLines(d, BooleanArray(d) { k -> goesOn(k) }, isLast = !goesOn(d), hasAnswers = i + 1 < rows.size && rows[i + 1].depth > d)
}

/**
 * Draws the thread's lines behind a row, in the palette (one colour per level): a line down from the foot of a picture to its answers, and
 * for a reply a rounded elbow from the line of its level into its own picture (the line goes on when more replies follow at that level).
 */
private fun Modifier.threadLines(info: RowLines?, wake: List<androidx.compose.ui.graphics.Color>, rootHasReplies: Boolean = false): Modifier = drawBehind {
    val width = 2.dp.toPx()
    fun colour(level: Int) = wake[level % wake.size].copy(alpha = 0.75f)
    fun stroke(path: androidx.compose.ui.graphics.Path, c: androidx.compose.ui.graphics.Color) = drawPath(path, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    fun vertical(x: Float, from: Float, to: Float, c: androidx.compose.ui.graphics.Color) {
        if (to <= from) return
        stroke(androidx.compose.ui.graphics.Path().apply { moveTo(x.dp.toPx(), from); lineTo(x.dp.toPx(), to) }, c)
    }
    if (info == null) {
        // The thread's own comment: from the foot of its picture to the bottom of the row.
        if (rootHasReplies) vertical(ThreadGeometry.trunk(0), ThreadGeometry.RootAvatar.toPx() + 4.dp.toPx(), size.height, colour(0))
        return@drawBehind
    }
    val avatar = ThreadGeometry.ReplyAvatar.toPx()
    val top = ThreadGeometry.RowTop.toPx()
    val cy = top + avatar / 2f
    val radius = 12.dp.toPx()
    // The lines of the levels above, where they go on past this row.
    for (k in 0 until info.depth) if (info.continues[k]) vertical(ThreadGeometry.trunk(k), 0f, size.height, colour(k))
    // This reply's own elbow: down the line of its level, round the corner, into its picture.
    val x = ThreadGeometry.trunk(info.depth).dp.toPx()
    val left = (ThreadGeometry.ReplyLeft + ThreadGeometry.Step * info.depth).dp.toPx() - 3.dp.toPx()
    stroke(androidx.compose.ui.graphics.Path().apply { moveTo(x, 0f); lineTo(x, cy - radius); quadraticTo(x, cy, x + radius, cy); lineTo(left, cy) }, colour(info.depth))
    if (!info.isLast) vertical(ThreadGeometry.trunk(info.depth), cy - radius, size.height, colour(info.depth))
    // From the foot of its picture, down to the replies that answer it.
    if (info.hasAnswers) vertical(ThreadGeometry.trunk(info.depth + 1), top + avatar + 3.dp.toPx(), size.height, colour(info.depth + 1))
}

/**
 * One comment: [avatar]-sized picture, the name (a filled pill when it is the video's creator), age, the text (links open, timestamps seek), then
 * likes, the creator's heart and, when [onReplies] is given, a replies button.
 */
@Composable
internal fun CommentRow(c: Comment, avatar: Dp, onSeek: (Long) -> Unit, onReplies: (() -> Unit)?, modifier: Modifier = Modifier, expanded: Boolean = false, creatorName: String = "", creatorAvatarUrl: String? = null, repliesCountOnly: Boolean = false) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val type = MaterialTheme.typography
    val space = VelaTheme.spacing
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(space.smd)) {
        Avatar(c.author.removePrefix("@"), size = avatar, url = c.authorAvatarUrl)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(space.xs), verticalAlignment = Alignment.CenterVertically) {
                val name = c.author.removePrefix("@").colorEmoji()
                if (c.isByCreator) Text(name, Modifier.weight(1f, fill = false).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = space.sm).testTag("comment.creator"), style = type.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onPrimary)
                else Text(name, Modifier.weight(1f, fill = false), style = type.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val about = listOfNotNull(c.publishedText.takeIf { it.isNotEmpty() }, "edited".takeIf { c.isEdited }, "pinned".takeIf { c.isPinned }).joinToString(", ")
                if (about.isNotEmpty()) Text(about, style = type.bodySmall, maxLines = 1, softWrap = false, color = quiet)
            }
            // Links open and timestamps seek the video, as in the description.
            val look = rememberLinkLook()
            // Long comments are cut after a few lines, with "Read more" (as in YouTube).
            var open by rememberSaveable(c.id) { mutableStateOf(expanded) }
            var cut by remember(c.id) { mutableStateOf(false) }
            InAppLinks {
                // As on YouTube, a comment's mentions and links are coloured text, not chips.
                LinkedText(
                    remember(c.text, look) { richText(c.text, look, videoId = null, onSeek = onSeek, chips = false) }, look, style = type.bodyMedium,
                    maxLines = if (open) Int.MAX_VALUE else 5, overflow = TextOverflow.Ellipsis, onTextLayout = { if (it.hasVisualOverflow) cut = true },
                )
            }
            if (cut && !open) Text("Read more", Modifier.clickable { open = true }.padding(vertical = space.xs).testTag("comment.readMore"), style = type.labelLarge, color = quiet)
            val likes = formatCount(c.likeCount.takeIf { it > 0 })
            val answers = if (c.replyCount > 0 && (onReplies != null || repliesCountOnly)) "${formatCount(c.replyCount.toLong())} ${if (c.replyCount == 1) "reply" else "replies"}" else null
            // A flow, so a narrow screen puts the replies on a second line instead of squeezing them.
            @OptIn(ExperimentalLayoutApi::class)
            if (likes != null || answers != null || c.isHearted) FlowRow(horizontalArrangement = Arrangement.spacedBy(space.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                if (likes != null) Row(Modifier.heightIn(min = LIKES_LINE).semantics(mergeDescendants = true) { contentDescription = "$likes likes" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.xs)) {
                    Icon(AppIcons.like, null, Modifier.size(16.dp), tint = quiet)
                    Text(likes, style = type.bodySmall, color = quiet, maxLines = 1)
                }
                if (c.isHearted) Box(Modifier.padding(start = space.sm)) { HeartedByCreator(creatorName, creatorAvatarUrl) }
                if (answers != null && onReplies != null) RepliesPill(answers, onReplies)
                // A count the source gave no way to open (a post's comment without a replies token): shown, not tappable.
                else if (answers != null) Text(answers, style = type.bodySmall, color = quiet)
            } else Spacer(Modifier.height(space.sm))
        }
    }
}

private val LIKES_LINE = 36.dp

/** Loads and holds one video's comments for a [CommentsSheet] that is not part of the video page (the Shorts player). */
class CommentsController(private val services: AppServices, private val scope: CoroutineScope, val videoId: String) {
    var comments by mutableStateOf<List<Comment>>(emptyList()); private set
    var next by mutableStateOf<String?>(null); private set
    var total by mutableStateOf<Long?>(null); private set
    var state by mutableStateOf<ListState>(ListState.Loading); private set
    var loading by mutableStateOf(false); private set
    var sort by mutableStateOf(CommentSort.TOP); private set
    var note by mutableStateOf<String?>(null); private set
    var moreFailed by mutableStateOf(false); private set
    val replies = RepliesModel(services, scope, videoId)

    private var previousSort = CommentSort.TOP

    fun load(more: Boolean) {
        if (loading) return
        loading = true
        if (!more) { state = ListState.Loading }
        scope.launch {
            when (val r = services.extractor.comments(videoId, sort, next.takeIf { more })) {
                is ExtractorResult.Success -> {
                    comments = if (more) (comments + r.value.comments).distinctBy { it.id } else r.value.comments
                    next = r.value.continuation
                    if (!more) r.value.totalCount?.let { total = it }
                    if (!more) {
                        val applied = r.value.appliedSort ?: sort
                        note = if (applied != sort) "Newest first is not available right now. Showing top comments." else null
                        sort = applied
                    }
                    moreFailed = false
                    state = if (comments.isEmpty()) ListState.Empty("No comments yet.") else ListState.Ready
                }
                is ExtractorResult.Failure -> when {
                    more -> moreFailed = true
                    comments.isEmpty() -> state = ListState.Error("Comments unavailable: ${r.error.message}") { load(false) }
                    else -> { state = ListState.Ready; note = "Could not load that order. Showing ${if (previousSort == CommentSort.NEWEST) "newest" else "top"} comments."; sort = previousSort }
                }
            }
            loading = false
        }
    }

    fun select(order: CommentSort) { if (order == sort) return; previousSort = sort; note = null; sort = order; load(false) }
}

/** The comments on their own, as a panel under the picture (the Shorts player). */
@Composable
fun CommentsPanel(controller: CommentsController, canSort: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier, onSeek: (Long) -> Unit = {}) =
    VelaPanel(listOf(PanelPart("comments", "Comments")), "comments", {}, modifier, onClose = onDismiss, page = repliesPage(controller.replies), tag = "comments") { _, page, padding ->
        CommentsPart(
            controller.comments, controller.state, hasMore = controller.next != null, loadingMore = controller.loading,
            canSort = canSort, sort = controller.sort, onSort = controller::select, replies = controller.replies,
            onLoadMore = { controller.load(true) }, padding = padding, inThread = page != null, onSeek = onSeek, sortNote = controller.note, loadMoreFailed = controller.moreFailed,
        )
    }

/** The creator's picture with a small red heart on its corner: what YouTube shows under a comment the creator hearted. */
@Composable
private fun HeartedByCreator(name: String, avatarUrl: String?) {
    val heart = MaterialTheme.colorScheme.error
    val ring = MaterialTheme.colorScheme.background
    Box(Modifier.size(30.dp).testTag("comment.hearted").semantics { contentDescription = "Hearted by the creator" }) {
        Box(Modifier.align(Alignment.TopStart)) { Avatar(name.removePrefix("@"), size = 24.dp, url = avatarUrl) }
        Box(Modifier.align(Alignment.BottomEnd).size(16.dp).clip(CircleShape).background(ring), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(11.dp)) {
                val w = size.width; val h = size.height
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w / 2f, h * 0.92f)
                    cubicTo(-w * 0.25f, h * 0.45f, w * 0.15f, -h * 0.12f, w / 2f, h * 0.28f)
                    cubicTo(w * 0.85f, -h * 0.12f, w * 1.25f, h * 0.45f, w / 2f, h * 0.92f)
                    close()
                }
                drawPath(path, heart)
            }
        }
    }
}
