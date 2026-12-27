package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PostUiModel
import com.example.data.UserEntity
import com.example.ui.VeloUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaRenderer
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge

private enum class ExploreFilter(val label: String) {
    ALL("All"),
    USERS("Users"),
    HASHTAGS("Hashtags"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
}

@Composable
fun ExploreScreen(
    state: VeloUiState,
    onOpenProfile: (String) -> Unit,
    onOpenComments: (PostUiModel) -> Unit,
    onToggleLike: (PostUiModel) -> Unit,
    onToggleSave: (PostUiModel) -> Unit,
    onToggleFollow: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    onReportPost: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onSearchQueryRecorded: (String) -> Unit = {},
) {
    val currentUser = state.currentUser ?: return
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ExploreFilter.ALL) }
    var selectedPost by remember { mutableStateOf<PostUiModel?>(null) }

    LaunchedEffect(query) {
        val cleaned = query.trim()
        if (cleaned.length >= 3) {
            delay(700L)
            onSearchQueryRecorded(cleaned)
        }
    }

    val q = query.trim().lowercase().removePrefix("#").removePrefix("@")

    val matchedUsers = remember(state.allUsers, state.blockedUserIds, state.blockedByUserIds, q) {
        state.allUsers.filter { u ->
            !u.isSuspended &&
                u.id !in state.blockedUserIds &&
                u.id !in state.blockedByUserIds &&
                (q.isEmpty() || u.username.lowercase().contains(q) || u.displayName.lowercase().contains(q) || u.userHandleId.lowercase().contains(q))
        }.sortedByDescending { u ->
            state.allFollows.count { it.followingId == u.id }
        }
    }

    val matchedPosts = remember(state.allPublicPosts, q, filter) {
        state.allPublicPosts.filter { p ->
            val typeOk = when (filter) {
                ExploreFilter.PHOTOS -> p.post.type == "PHOTO"
                ExploreFilter.VIDEOS -> p.post.type == "VIDEO" || p.post.type == "REEL"
                else -> true
            }
            val textOk = if (q.isEmpty()) true else when (filter) {
                ExploreFilter.HASHTAGS -> p.hashtags.any { it.contains(q) }
                else -> p.post.caption.lowercase().contains(q) ||
                    p.hashtags.any { it.contains(q) } ||
                    p.author.username.lowercase().contains(q)
            }
            typeOk && textOk
        }.sortedByDescending { it.likesCount + it.commentsCount * 2 }
    }

    val matchedTags = remember(state.trendingHashtags, q) {
        state.trendingHashtags.filter { (tag, _) -> q.isEmpty() || tag.contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Explore", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search users, #hashtags, photos, videos…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input"),
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ExploreFilter.entries) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("explore_filter_${f.name.lowercase()}"),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if ((filter == ExploreFilter.ALL || filter == ExploreFilter.HASHTAGS) && matchedTags.isNotEmpty()) {
                item(key = "trending_tags") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("Trending Hashtags", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(matchedTags, key = { it.first }) { (tag, count) ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.clickable {
                                        query = "#$tag"
                                        filter = ExploreFilter.HASHTAGS
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                        Text(tag, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        Text("($count)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if ((filter == ExploreFilter.ALL || filter == ExploreFilter.USERS) && matchedUsers.isNotEmpty()) {
                item(key = "popular_creators") {
                    Column {
                        Text(
                            "Popular Creators",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        if (filter == ExploreFilter.USERS) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                matchedUsers.forEach { user ->
                                    CreatorRow(
                                        user = user,
                                        isSelf = user.id == currentUser.id,
                                        isFollowing = user.id in state.followingIds,
                                        followersCount = state.allFollows.count { it.followingId == user.id },
                                        onClick = { onOpenProfile(user.id) },
                                        onToggleFollow = { onToggleFollow(user.id) },
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(matchedUsers.take(12), key = { it.id }) { user ->
                                    CreatorCard(
                                        user = user,
                                        isSelf = user.id == currentUser.id,
                                        isFollowing = user.id in state.followingIds,
                                        onClick = { onOpenProfile(user.id) },
                                        onToggleFollow = { onToggleFollow(user.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filter != ExploreFilter.USERS) {
                item(key = "grid_header") {
                    Text(
                        text = if (q.isNotBlank()) "Results (${matchedPosts.size})" else "Trending Posts",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (matchedPosts.isEmpty()) {
                    item(key = "empty_explore") {
                        EmptyStateCard(
                            title = "Nothing matched",
                            subtitle = "Try a different keyword or upload a post with #hashtags.",
                        )
                    }
                } else {
                    items(matchedPosts.chunked(3)) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rowItems.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedPost = item },
                                ) {
                                    MediaRenderer(
                                        mediaUri = item.post.mediaUri,
                                        mediaType = item.post.type,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (item.post.type == "VIDEO" || item.post.type == "REEL") {
                                        Icon(
                                            imageVector = if (item.post.type == "REEL") Icons.Rounded.Movie else Icons.Rounded.Videocam,
                                            contentDescription = item.post.type,
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(18.dp),
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    selectedPost?.let { post ->
        val fresh = state.allPublicPosts.find { it.post.id == post.post.id } ?: post
        Dialog(
            onDismissRequest = { selectedPost = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { selectedPost = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close post")
                        }
                        Text("Post", style = MaterialTheme.typography.titleLarge)
                    }
                    LazyColumn {
                        item {
                            PostCard(
                                item = fresh,
                                currentUser = currentUser,
                                onOpenProfile = {
                                    selectedPost = null
                                    onOpenProfile(it)
                                },
                                onOpenComments = { onOpenComments(fresh) },
                                onToggleLike = { onToggleLike(fresh) },
                                onToggleSave = { onToggleSave(fresh) },
                                onToggleFollow = { onToggleFollow(fresh.author.id) },
                                onDelete = {
                                    onDeletePost(fresh.post.id)
                                    selectedPost = null
                                },
                                onReport = { onReportPost(fresh.post.id) },
                                onBlock = {
                                    onBlockUser(fresh.author.id)
                                    selectedPost = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorCard(
    user: UserEntity,
    isSelf: Boolean,
    isFollowing: Boolean,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    Card(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UserAvatar(user = user, size = 56.dp, showOnlineBadge = true)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = user.username,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (user.isVerified) VerifiedBadge(size = 13.dp)
            }
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            if (!isSelf) {
                if (isFollowing) {
                    OutlinedButton(onClick = onToggleFollow, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Following", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                } else {
                    Button(onClick = onToggleFollow, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Follow", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            } else {
                Text("You", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CreatorRow(
    user: UserEntity,
    isSelf: Boolean,
    isFollowing: Boolean,
    followersCount: Int,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(user = user, size = 46.dp, showOnlineBadge = true)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(user.username, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    if (user.isVerified) VerifiedBadge(size = 14.dp)
                }
                Text(
                    "${user.displayName} · $followersCount followers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!isSelf) {
                if (isFollowing) {
                    OutlinedButton(onClick = onToggleFollow, modifier = Modifier.height(48.dp)) { Text("Following") }
                } else {
                    Button(onClick = onToggleFollow, modifier = Modifier.height(48.dp)) { Text("Follow") }
                }
            }
        }
    }
}
