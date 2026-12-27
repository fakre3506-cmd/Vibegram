package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.PostAudience
import com.example.data.PostMediaEntity
import com.example.data.PostUiModel
import com.example.data.SecurityUtils

@Composable
fun PostMediaPager(
    item: PostUiModel,
    onDoubleTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slides: List<PostMediaEntity> = remember(item.post.id, item.mediaItems, item.post.mediaUri) {
        if (item.mediaItems.isNotEmpty()) {
            item.mediaItems
        } else {
            listOf(
                PostMediaEntity(
                    id = "${item.post.id}_fallback",
                    postId = item.post.id,
                    mediaUri = item.post.mediaUri,
                    coverUri = item.post.coverUri,
                    mediaType = if (item.post.type == "REEL") "VIDEO" else item.post.type,
                    altText = item.post.altText,
                )
            )
        }
    }

    val contentDesc = item.post.altText.ifBlank {
        item.post.caption.ifBlank { "Post by @${item.author.username}" }
    }

    if (slides.size == 1) {
        val single = slides.first()
        Box(
            modifier = modifier.pointerInput(item.post.id, item.isLiked) {
                detectTapGestures(onDoubleTap = { onDoubleTap() })
            },
        ) {
            MediaRenderer(
                mediaUri = single.mediaUri,
                mediaType = if (item.post.type == "REEL") "REEL" else single.mediaType,
                contentDescription = contentDesc,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        val pagerState = rememberPagerState(pageCount = { slides.size })
        Box(
            modifier = modifier.pointerInput(item.post.id, item.isLiked) {
                detectTapGestures(onDoubleTap = { onDoubleTap() })
            },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val media = slides[page]
                MediaRenderer(
                    mediaUri = media.mediaUri,
                    mediaType = media.mediaType,
                    contentDescription = "$contentDesc (${page + 1} of ${slides.size})",
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            ) {
                Text(
                    text = "${pagerState.currentPage + 1}/${slides.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(slides.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) Color.White else Color.White.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPostDialog(
    post: PostUiModel,
    maxCaptionLength: Int = 500,
    isPrivateAccount: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (caption: String, location: String, altText: String, audience: PostAudience, onResult: (Boolean, String) -> Unit) -> Unit,
) {
    var caption by remember(post.post.id) { mutableStateOf(post.post.caption) }
    var location by remember(post.post.id) { mutableStateOf(post.post.location) }
    var altText by remember(post.post.id) { mutableStateOf(post.post.altText) }
    var audience by remember(post.post.id) { mutableStateOf(PostAudience.fromKey(post.post.audience)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val tags = remember(caption) { SecurityUtils.extractHashtags(caption) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= maxCaptionLength) caption = it; errorMsg = null },
                    label = { Text("Caption (${caption.length}/$maxCaptionLength)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("edit_post_caption_input"),
                )
                if (tags.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(tags.joinToString(" ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                if (post.post.type != "REEL") {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(60) },
                        label = { Text("Location") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_post_location_input"),
                    )
                }
                OutlinedTextField(
                    value = altText,
                    onValueChange = { altText = it.take(280) },
                    label = { Text("Alt text") },
                    leadingIcon = { Icon(Icons.Rounded.AccessibilityNew, contentDescription = null) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_post_alt_input"),
                )
                Text("Audience", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PostAudience.entries.forEach { aud ->
                        val disabled = isPrivateAccount && aud == PostAudience.PUBLIC
                        val icon = when (aud) {
                            PostAudience.PUBLIC -> Icons.Rounded.Public
                            PostAudience.FOLLOWERS -> Icons.Rounded.Group
                            PostAudience.PRIVATE -> Icons.Rounded.Lock
                        }
                        FilterChip(
                            selected = audience == aud,
                            enabled = !disabled,
                            onClick = { audience = aud },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text(aud.label) },
                        )
                    }
                }
                if (errorMsg != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(caption, location, altText, audience) { ok, msg ->
                        if (ok) onDismiss() else errorMsg = msg
                    }
                },
                modifier = Modifier.testTag("save_edit_post_button"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
