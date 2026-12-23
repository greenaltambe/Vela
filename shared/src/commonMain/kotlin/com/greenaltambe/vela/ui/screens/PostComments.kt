package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.ChannelPost
import com.greenaltambe.vela.extractor.Comment
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.ui.components.ClosesFirst
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.designsystem.ErrorRow
import com.greenaltambe.vela.ui.designsystem.PanelForm
import com.greenaltambe.vela.ui.designsystem.PanelPart
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaPanel
import com.greenaltambe.vela.ui.nav.barPadding
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** The comments of a post as they load, and the replies that are opened from them. */
internal class PostComments(val replies: RepliesModel) {
    var list by mutableStateOf<List<Comment>>(emptyList())
    var state by mutableStateOf<ListState>(ListState.Loading)
}

@Composable
internal fun rememberPostComments(services: AppServices, post: ChannelPost): PostComments {
    val scope = rememberCoroutineScope()
    val comments = remember(post.id) { PostComments(RepliesModel(services, scope, "")) }
    var attempt by remember(post.id) { mutableIntStateOf(0) }
    LaunchedEffect(comments, attempt) {
        comments.state = ListState.Loading
        val params = post.detailBrowseParams
        comments.state = if (params == null) ListState.Error("Comments are not available for this post.", null) else when (val r = services.extractor.postDetail(params)) {
            is ExtractorResult.Success -> { comments.list = r.value.second; if (comments.list.isEmpty()) ListState.Empty("No comments on this post.") else ListState.Ready }
            is ExtractorResult.Failure -> ListState.Error("Could not load comments: ${r.error.message}") { attempt++ }
        }
    }
    return comments
}

/** The rows of a post's comments, the same ones as under a video. A replies line opens the thread through [onReplies]; a count without a way to open it is only shown. */
internal fun LazyListScope.postComments(post: ChannelPost, comments: PostComments, avatar: Dp, onReplies: (Comment) -> Unit) {
    when (val state = comments.state) {
        ListState.Loading -> item { Box(Modifier.fillMaxWidth().padding(VelaTheme.spacing.md), contentAlignment = Alignment.Center) { LoadingSpinner(color = MaterialTheme.colorScheme.primary) } }
        is ListState.Error -> item { ErrorRow(state.message, state.onRetry, Modifier.testTag("channel.postCommentsError")) }
        is ListState.Empty -> item { Text(state.message, Modifier.testTag("channel.postNoComments"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ListState.Ready -> items(comments.list, key = { it.id }) { c ->
            CommentRow(
                c, avatar = avatar, onSeek = {}, creatorName = post.authorName, creatorAvatarUrl = post.authorAvatarUrl,
                modifier = Modifier.padding(vertical = VelaTheme.spacing.xs).testTag("channel.postComment"),
                onReplies = if (c.replyCount > 0 && c.repliesContinuation != null) ({ onReplies(c) }) else null, repliesCountOnly = true,
            )
        }
    }
}

/**
 * A post's comments beside the list of posts, in a window that has the room. The post itself stays in view there, so only its first words stand over the comments,
 * to say which one they belong to.
 */
@Composable
internal fun PostCommentsPanel(services: AppServices, post: ChannelPost, form: PanelForm, onClose: () -> Unit, modifier: Modifier = Modifier) = key(post.id) {
    val comments = rememberPostComments(services, post)
    val thread = repliesPage(comments.replies)
    val space = VelaTheme.spacing
    // Not through InAppLinks: this one is meant for the browser.
    val browser = LocalUriHandler.current
    ClosesFirst { if (thread != null) thread.onBack() else onClose() }
    VelaPanel(listOf(PanelPart("comments", "Comments")), "comments", {}, modifier, form, onClose, thread, tag = "channel.postPanel") { _, page, padding ->
        InAppLinks {
            if (page != null) {
                // Kept while the thread fades away, when the model has already let go of it.
                val open = remember { comments.replies.shown }
                if (open != null) ThreadView(open, comments.replies, {}, post.authorName, post.authorAvatarUrl, Modifier.fillMaxSize().testTag("channel.postThread"), barPadding(padding))
            } else LazyColumn(Modifier.fillMaxSize().testTag("channel.postDetail"), contentPadding = barPadding(padding), verticalArrangement = Arrangement.spacedBy(space.sm)) {
                item(key = "post") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.sm)) {
                        Text(
                            post.text.replace(Regex("\\s+"), " ").trim().ifEmpty { listOfNotNull(post.authorName, post.publishedText).joinToString(", ") }.colorEmoji(), Modifier.weight(1f).testTag("channel.postPanel.about"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        VelaIconButton(AppIcons.link, "Open in browser", { browser.openUri(post.link) }, Modifier.testTag("channel.postOpenBrowser"))
                    }
                }
                postComments(post, comments, 40.dp) { comments.replies.show(it) }
            }
        }
    }
}

internal val ChannelPost.link get() = "https://www.youtube.com/post/$id"
