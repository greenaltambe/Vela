package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.look.shimmer

/**
 * A placeholder shaped like a comment: the round picture, a short name line, two lines of text and the likes line. [avatar] is the picture's size
 * (a reply's is smaller than a comment's); the blocks shimmer like the video placeholders.
 */
@Composable
fun CommentSkeleton(modifier: Modifier = Modifier, avatar: androidx.compose.ui.unit.Dp = 40.dp, lastLineWidth: Float = 0.6f) {
    Row(modifier.fillMaxWidth().testTag("skeleton.comment"), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Box(Modifier.size(avatar).clip(CircleShape).shimmer())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.fillMaxWidth(0.35f).height(12.dp).clip(MaterialTheme.shapes.small).shimmer())
            Box(Modifier.fillMaxWidth().height(14.dp).clip(MaterialTheme.shapes.small).shimmer())
            Box(Modifier.fillMaxWidth(lastLineWidth).height(14.dp).clip(MaterialTheme.shapes.small).shimmer())
            Box(Modifier.padding(top = Spacing.xs).width(72.dp).height(12.dp).clip(MaterialTheme.shapes.small).shimmer())
        }
    }
}

/** The wait indicator: Material's expressive loading indicator (a morphing shape), for places where something is being fetched with nothing else to show. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingSpinner(modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    androidx.compose.material3.LoadingIndicator(modifier, color = color)
}
