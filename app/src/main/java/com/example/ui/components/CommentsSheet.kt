package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CommentUiModel
import com.example.data.PostUiModel
import com.example.data.SecurityUtils
import com.example.data.UserEntity
import com.example.ui.theme.VeloCoral

private const val COMMENTS_PAGE_SIZE = 15

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    post: PostUiModel,
    comments: List<CommentUiModel>,
    currentUser: UserEntity,
    onDismiss: () -> Unit,
    onAddComment: (text: String, parentCommentId: String?) -> Unit,
    onEditComment: (commentId: String, newText: String) -> Unit = { _, _ -> },
    onToggleCommentLike: (commentId: String, currentlyLiked: Boolean) -> Unit = { _, _ -> },
    onDeleteComment: (String) -> Unit,
    onReportComment: (commentId: String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<CommentUiModel?>(null) }
    var sortNewest by remember { mutableStateOf(true) }
    var visibleLimit by remember(post.post.id, sortNewest) { mutableIntStateOf(COMMENTS_PAGE_SIZE) }
    var editingTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val sortedComments = remember(comments, sortNewest) {
        if (sortNewest) comments.sortedByDescending { it.comment.createdAt }
        else comments.sortedBy { it.comment.createdAt }
    }
    val pagedComments = remember(sortedComments, visibleLimit) {
        sortedComments.take(visibleLimit)
    }
    val hasMore = pagedComments.size < sortedComments.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Comments (${post.commentsCount})",
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close comments")
                }
            }
            if (comments.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = sortNewest,
                        onClick = { sortNewest = true },
                        label = { Text("Newest") },
                        modifier = Modifier.testTag("comments_sort_newest"),
                    )
                    FilterChip(
                        selected = !sortNewest,
                        onClick = { sortNewest = false },
                        label = { Text("Oldest") },
                        modifier = Modifier.testTag("comments_sort_oldest"),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No comments yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Start the conversation with @mentions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .padding(horizontal = 16.dp),
                ) {
                    items(pagedComments, key = { it.comment.id }) { item ->
                        val isOwner = item.comment.authorId == currentUser.id
                        CommentRow(
                            author = item.author,
                            text = item.comment.text,
                            timestamp = item.comment.createdAt,
                            isEdited = item.comment.updatedAt > 0L,
                            likesCount = item.likesCount,
                            isLiked = item.isLiked,
                            canEdit = isOwner,
                            canDelete = isOwner || post.post.authorId == currentUser.id || currentUser.isAdmin,
                            onAuthorClick = { onUserClick(item.author.id) },
                            onToggleLike = { onToggleCommentLike(item.comment.id, item.isLiked) },
                            onReply = {
                                replyingTo = item
                                if (!input.startsWith("@${item.author.username}")) {
                                    input = "@${item.author.username} "
                                }
                            },
                            onEdit = { editingTarget = item.comment.id to item.comment.text },
                            onDelete = { onDeleteComment(item.comment.id) },
                            onReport = { onReportComment(item.comment.id) },
                        )
                        item.replies.forEach { reply ->
                            val isReplyOwner = reply.comment.authorId == currentUser.id
                            Box(modifier = Modifier.padding(start = 42.dp)) {
                                CommentRow(
                                    author = reply.author,
                                    text = reply.comment.text,
                                    timestamp = reply.comment.createdAt,
                                    isEdited = reply.comment.updatedAt > 0L,
                                    likesCount = reply.likesCount,
                                    isLiked = reply.isLiked,
                                    canEdit = isReplyOwner,
                                    canDelete = isReplyOwner || post.post.authorId == currentUser.id || currentUser.isAdmin,
                                    onAuthorClick = { onUserClick(reply.author.id) },
                                    onToggleLike = { onToggleCommentLike(reply.comment.id, reply.isLiked) },
                                    onReply = {
                                        replyingTo = item
                                        input = "@${reply.author.username} "
                                    },
                                    onEdit = { editingTarget = reply.comment.id to reply.comment.text },
                                    onDelete = { onDeleteComment(reply.comment.id) },
                                    onReport = { onReportComment(reply.comment.id) },
                                )
                            }
                        }
                    }
                    if (hasMore) {
                        item(key = "load_more_comments") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextButton(onClick = { visibleLimit += COMMENTS_PAGE_SIZE }) {
                                    Text("Load more comments (${sortedComments.size - pagedComments.size} left)")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            replyingTo?.let { target ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Replying to @${target.author.username}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(onClick = { replyingTo = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UserAvatar(user = currentUser, size = 36.dp)
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= 400) input = it },
                    placeholder = {
                        Text(
                            if (replyingTo != null) "Write a reply…" else "Add a comment…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input"),
                    maxLines = 3,
                )
                IconButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            onAddComment(input, replyingTo?.comment?.id)
                            input = ""
                            replyingTo = null
                        }
                    },
                    enabled = input.isNotBlank(),
                    modifier = Modifier.testTag("send_comment_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Post comment",
                        tint = if (input.isNotBlank()) VeloCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    editingTarget?.let { (commentId, initialText) ->
        var draft by remember(commentId) { mutableStateOf(initialText) }
        AlertDialog(
            onDismissRequest = { editingTarget = null },
            title = { Text("Edit Comment") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 400) draft = it },
                    label = { Text("Comment (${draft.length}/400)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("edit_comment_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onEditComment(commentId, draft)
                            editingTarget = null
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.testTag("save_edit_comment_button"),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CommentRow(
    author: UserEntity,
    text: String,
    timestamp: Long,
    isEdited: Boolean,
    likesCount: Int,
    isLiked: Boolean,
    canEdit: Boolean,
    canDelete: Boolean,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        UserAvatar(user = author, size = 34.dp, onClick = onAuthorClick)
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = author.username,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.clickable(onClick = onAuthorClick),
                )
                if (author.isVerified) VerifiedBadge(size = 13.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = buildString {
                        append(SecurityUtils.formatRelativeTime(timestamp))
                        if (isEdited) append(" · edited")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(2.dp))
            CaptionWithHashtags(username = null, caption = text)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                TextButton(onClick = onReply) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Reply", style = MaterialTheme.typography.labelMedium)
                }
                if (likesCount > 0) {
                    Text(
                        text = "$likesCount ${if (likesCount == 1) "like" else "likes"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
                if (canEdit) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit comment",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete comment",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    IconButton(onClick = onReport) {
                        Icon(
                            Icons.Rounded.Flag,
                            contentDescription = "Report comment",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        IconButton(onClick = onToggleLike) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike comment" else "Like comment",
                tint = if (isLiked) VeloCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
