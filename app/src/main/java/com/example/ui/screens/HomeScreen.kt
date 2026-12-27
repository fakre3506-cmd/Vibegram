package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoAccounts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.CommentUiModel
import com.example.data.PostAudience
import com.example.data.PostUiModel
import com.example.data.SecurityUtils
import com.example.data.StoryUiModel
import com.example.data.UserEntity
import com.example.ui.VeloUiState
import com.example.ui.components.CaptionWithHashtags
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LikedByDialog
import com.example.ui.components.PostMediaPager
import com.example.ui.components.SharePostSheet
import com.example.ui.components.UnfollowConfirmDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VeloWordmark
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.delay

enum class HomeFeedMode(val label: String) {
    FOLLOWING("Following"),
    RECOMMENDED("Recommended"),
    LATEST("Latest"),
}

private const val FEED_PAGE_SIZE = 10

/**
 * Pure, testable feed ranking & deduplication helper used by HomeScreen.
 */
fun selectHomeFeedPosts(
    mode: HomeFeedMode,
    feedPosts: List<PostUiModel>,
    allPublicPosts: List<PostUiModel>,
    nowMs: Long = System.currentTimeMillis(),
): List<PostUiModel> {
    val nonReelsPublic = allPublicPosts.filter { it.post.type != "REEL" }.distinctBy { it.post.id }
    return when (mode) {
        HomeFeedMode.FOLLOWING -> feedPosts.filter { it.post.type != "REEL" }
            .distinctBy { it.post.id }
            .sortedByDescending { it.post.createdAt }
        HomeFeedMode.LATEST -> nonReelsPublic.sortedByDescending { it.post.createdAt }
        HomeFeedMode.RECOMMENDED -> nonReelsPublic.sortedByDescending { p ->
            val ageHours = ((nowMs - p.post.createdAt).coerceAtLeast(0L)) / 3_600_000.0
            val engagement = p.likesCount * 2.0 + p.commentsCount * 3.0 + (if (p.isFollowingAuthor) 4.0 else 0.0)
            val recencyBoost = (48.0 / (ageHours + 6.0))
            engagement + recencyBoost
        }
    }
}

@Composable
fun HomeScreen(
    state: VeloUiState,
    onOpenCreatePost: () -> Unit,
    onOpenCreateStory: () -> Unit,
    onOpenStories: (List<StoryUiModel>) -> Unit,
    onOpenComments: (PostUiModel) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleLike: (PostUiModel) -> Unit,
    onToggleSave: (PostUiModel) -> Unit,
    onToggleFollow: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    onEditPost: ((PostUiModel) -> Unit)? = null,
    onReportPost: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onShareToChat: (String, PostUiModel) -> Unit = { _, _ -> },
) {
    val currentUser = state.currentUser ?: return
    val shareableUsers = remember(state.allUsers, currentUser.id, state.blockedUserIds, state.blockedByUserIds) {
        state.allUsers.filter { !it.isSuspended && it.id != currentUser.id && it.id !in state.blockedUserIds && it.id !in state.blockedByUserIds }
    }
    var feedMode by remember { mutableStateOf(HomeFeedMode.FOLLOWING) }
    var visibleLimit by remember(feedMode) { mutableIntStateOf(FEED_PAGE_SIZE) }
    var isLoadingMore by remember { mutableStateOf(false) }

    val allFeedPosts = remember(feedMode, state.feedPosts, state.allPublicPosts) {
        selectHomeFeedPosts(
            mode = feedMode,
            feedPosts = state.feedPosts,
            allPublicPosts = state.allPublicPosts,
        )
    }
    val pagedPosts = remember(allFeedPosts, visibleLimit) {
        allFeedPosts.take(visibleLimit)
    }
    val hasMore = pagedPosts.size < allFeedPosts.size

    val storyByAuthorId = remember(state.storyGroups) {
        state.storyGroups.associateBy { it.author.id }
    }

    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore, hasMore) {
        if (shouldLoadMore && hasMore && !isLoadingMore) {
            isLoadingMore = true
            delay(180)
            visibleLimit += FEED_PAGE_SIZE
            isLoadingMore = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // VibeGram Top Header: Logo | Search | Messages | Notifications
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            VeloWordmark(fontSizeSp = 23f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier.testTag("home_search_button"),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search users and hashtags")
                }
                IconButton(
                    onClick = onOpenMessages,
                    modifier = Modifier.testTag("home_messages_button"),
                ) {
                    BadgedBox(
                        badge = {
                            val totalMsgBadge = state.unreadMessagesCount + state.pendingMessageRequestsCount
                            if (totalMsgBadge > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                    Text(totalMsgBadge.coerceAtMost(99).toString())
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Messages")
                    }
                }
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("home_notifications_button"),
                ) {
                    BadgedBox(
                        badge = {
                            if (state.unreadNotificationsCount > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                    Text(state.unreadNotificationsCount.coerceAtMost(99).toString())
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            // Horizontal Stories Tray
            item(key = "stories_tray") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "my_story") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clickable {
                                    if (state.myStories.isNotEmpty()) onOpenStories(state.myStories)
                                    else onOpenCreateStory()
                                }
                                .testTag("my_story_item"),
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                UserAvatar(
                                    user = currentUser,
                                    size = 58.dp,
                                    showStoryRing = state.myStories.isNotEmpty(),
                                    storySeen = false,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = VeloCoral,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable { onOpenCreateStory() },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Add story",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = "Your Story",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    items(state.storyGroups, key = { it.author.id }) { group ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clickable { onOpenStories(group.stories) },
                        ) {
                            UserAvatar(
                                user = group.author,
                                size = 58.dp,
                                showStoryRing = true,
                                storySeen = !group.hasUnseen,
                                isCloseFriends = group.hasCloseFriends,
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = group.author.username,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            // Feed Mode Chips: Following | Recommended | Latest
            item(key = "feed_filter_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeFeedMode.entries.forEach { mode ->
                        FilterChip(
                            selected = feedMode == mode,
                            onClick = { feedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("feed_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            if (pagedPosts.isEmpty()) {
                item(key = "empty_feed") {
                    EmptyStateCard(
                        title = if (feedMode == HomeFeedMode.FOLLOWING) "Your feed is quiet" else "No posts yet",
                        subtitle = if (feedMode == HomeFeedMode.FOLLOWING) {
                            "Share your first photo or video, or switch to Recommended to discover creators on VibeGram."
                        } else {
                            "Create the first post on VibeGram to start connecting."
                        },
                        actionLabel = "Create Post",
                        onAction = onOpenCreatePost,
                    )
                }
            } else {
                items(pagedPosts, key = { it.post.id }) { item ->
                    val authorStory = storyByAuthorId[item.author.id]
                    val previewComment = state.commentsByPost[item.post.id]?.lastOrNull()
                    PostCard(
                        item = item,
                        currentUser = currentUser,
                        previewComment = previewComment,
                        hasUnseenStory = authorStory?.hasUnseen == true,
                        onOpenAuthorStory = authorStory?.let { grp -> { onOpenStories(grp.stories) } },
                        onOpenProfile = onOpenProfile,
                        onOpenComments = { onOpenComments(item) },
                        onToggleLike = { onToggleLike(item) },
                        onToggleSave = { onToggleSave(item) },
                        onToggleFollow = { onToggleFollow(item.author.id) },
                        onDelete = { onDeletePost(item.post.id) },
                        onEdit = onEditPost?.let { cb -> { cb(item) } },
                        onReport = { onReportPost(item.post.id) },
                        onBlock = { onBlockUser(item.author.id) },
                        shareableUsers = shareableUsers,
                        onShareToChat = onShareToChat,
                    )
                }

                if (hasMore || isLoadingMore) {
                    item(key = "feed_loading_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = VeloCoral,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PostCard(
    item: PostUiModel,
    currentUser: UserEntity,
    previewComment: CommentUiModel? = null,
    hasUnseenStory: Boolean = false,
    onOpenAuthorStory: (() -> Unit)? = null,
    onOpenProfile: (String) -> Unit,
    onOpenComments: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleFollow: () -> Unit,
    onDelete: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    shareableUsers: List<UserEntity> = emptyList(),
    onShareToChat: (String, PostUiModel) -> Unit = { _, _ -> },
) {
    val isOwner = item.author.id == currentUser.id
    var menuExpanded by remember { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var showUnfollowConfirm by remember { mutableStateOf(false) }
    var showLikedBy by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(750)
            showHeartBurst = false
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 7.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UserAvatar(
                    user = item.author,
                    size = 38.dp,
                    showStoryRing = onOpenAuthorStory != null,
                    storySeen = !hasUnseenStory,
                    showOnlineBadge = onOpenAuthorStory == null,
                    onClick = { onOpenAuthorStory?.invoke() ?: onOpenProfile(item.author.id) },
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenProfile(item.author.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.author.username,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.author.isVerified) VerifiedBadge(size = 14.dp)
                    }
                    val audience = PostAudience.fromKey(item.post.audience)
                    val meta = buildString {
                        if (item.post.location.isNotBlank()) {
                            append(item.post.location)
                            append(" · ")
                        }
                        append(SecurityUtils.formatRelativeTime(item.post.createdAt))
                        if (audience != PostAudience.PUBLIC) {
                            append(" · ")
                            append(audience.label)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (audience == PostAudience.PRIVATE) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Private post", modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (audience == PostAudience.FOLLOWERS) {
                            Icon(Icons.Rounded.Group, contentDescription = "Followers only", modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!isOwner) {
                    TextButton(
                        onClick = {
                            if (item.isFollowingAuthor) showUnfollowConfirm = true
                            else onToggleFollow()
                        },
                    ) {
                        Text(
                            text = if (item.isFollowingAuthor) "Following" else "Follow",
                            color = if (item.isFollowingAuthor) MaterialTheme.colorScheme.onSurfaceVariant else VeloCoral,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Post options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (isOwner && onEdit != null) {
                            DropdownMenuItem(
                                text = { Text("Edit post") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = { menuExpanded = false; onEdit() },
                            )
                        }
                        if (isOwner || currentUser.isAdmin) {
                            DropdownMenuItem(
                                text = { Text("Delete post") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onDelete() },
                            )
                        }
                        if (!isOwner) {
                            DropdownMenuItem(
                                text = { Text("Report post") },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                onClick = { menuExpanded = false; onReport() },
                            )
                            DropdownMenuItem(
                                text = { Text("Block @${item.author.username}") },
                                leadingIcon = { Icon(Icons.Rounded.NoAccounts, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onBlock() },
                            )
                        }
                    }
                }
            }

            // Media Carousel / Video with Double-Tap Heart Burst
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (item.post.type == "REEL") 0.8f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                PostMediaPager(
                    item = item,
                    onDoubleTap = {
                        if (!item.isLiked) onToggleLike()
                        showHeartBurst = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = showHeartBurst,
                    enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = VeloCoral,
                        modifier = Modifier.size(92.dp),
                    )
                }
            }

            // Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("like_post_${item.post.id}"),
                ) {
                    Icon(
                        imageVector = if (item.isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (item.isLiked) "Unlike post" else "Like post",
                        tint = if (item.isLiked) VeloCoral else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onOpenComments,
                    modifier = Modifier.testTag("comment_post_${item.post.id}"),
                ) {
                    Icon(Icons.Rounded.ChatBubble, contentDescription = "Comments")
                }
                IconButton(
                    onClick = { showShareSheet = true },
                    modifier = Modifier.testTag("share_post_${item.post.id}"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share post")
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("save_post_${item.post.id}"),
                ) {
                    Icon(
                        imageVector = if (item.isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (item.isSaved) "Remove bookmark" else "Save post",
                        tint = if (item.isSaved) VeloCoral else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Counts + Caption + Comments Preview
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                Text(
                    text = "${SecurityUtils.formatCompactCount(item.likesCount)} ${if (item.likesCount == 1) "like" else "likes"}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = item.likedByUsers.isNotEmpty()) { showLikedBy = true }
                        .padding(vertical = 2.dp),
                )
                if (item.post.caption.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    CaptionWithHashtags(
                        username = item.author.username,
                        caption = item.post.caption,
                    )
                }
                if (previewComment != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                append(previewComment.author.username)
                                append("  ")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(previewComment.comment.text)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(onClick = onOpenComments),
                    )
                }
                if (item.commentsCount > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (item.commentsCount == 1) "View 1 comment" else "View all ${item.commentsCount} comments",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable(onClick = onOpenComments)
                            .padding(vertical = 2.dp),
                    )
                }
            }
        }
    }

    if (showUnfollowConfirm) {
        UnfollowConfirmDialog(
            username = item.author.username,
            onConfirmUnfollow = onToggleFollow,
            onDismiss = { showUnfollowConfirm = false },
        )
    }
    if (showLikedBy) {
        LikedByDialog(
            users = item.likedByUsers,
            onUserClick = onOpenProfile,
            onDismiss = { showLikedBy = false },
        )
    }
    if (showShareSheet) {
        SharePostSheet(
            post = item,
            shareableUsers = shareableUsers,
            onShareToChat = onShareToChat,
            onDismiss = { showShareSheet = false },
        )
    }
}
