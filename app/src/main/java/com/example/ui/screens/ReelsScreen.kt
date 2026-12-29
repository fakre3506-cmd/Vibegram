package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoAccounts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import com.example.data.CreatorStatisticsEntity
import com.example.data.FollowEntity
import com.example.data.PostUiModel
import com.example.data.ReelCategoryEntity
import com.example.data.ReelQualityMode
import com.example.data.ReelUiMetadata
import com.example.data.SecurityUtils
import com.example.data.UserEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LikedByDialog
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.SharePostSheet
import com.example.ui.components.UnfollowConfirmDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import com.example.ui.theme.VeloTeal

enum class ReelsFeedTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following"),
    TRENDING("Trending"),
    CATEGORIES("Categories"),
    CREATORS("Creators"),
}

/**
 * Pure, testable Reels selector honoring real DB engagement, trending scores,
 * categories, Not Interested filtering, and following state.
 */
fun selectReelsForTab(
    tab: ReelsFeedTab,
    reels: List<PostUiModel>,
    followingIds: Set<String>,
    currentUserId: String,
    nowMs: Long = System.currentTimeMillis(),
    reelMetaById: Map<String, ReelUiMetadata> = emptyMap(),
    notInterestedIds: Set<String> = emptySet(),
    selectedCategoryId: String? = null,
    pagedOrderIds: List<String> = emptyList(),
): List<PostUiModel> {
    val unique = reels
        .distinctBy { it.post.id }
        .filter { it.post.id !in notInterestedIds }

    val byId = unique.associateBy { it.post.id }
    return when (tab) {
        ReelsFeedTab.FOR_YOU -> {
            if (pagedOrderIds.isNotEmpty()) {
                val ordered = pagedOrderIds.mapNotNull { byId[it] }
                val remainder = unique.filter { it.post.id !in pagedOrderIds.toSet() }
                    .sortedByDescending { r ->
                        val ageHours = ((nowMs - r.post.createdAt).coerceAtLeast(0L)) / 3_600_000.0
                        r.likesCount * 2.0 + r.commentsCount * 3.0 + r.post.viewCount * 0.5 + (48.0 / (ageHours + 6.0))
                    }
                (ordered + remainder).distinctBy { it.post.id }
            } else {
                unique.sortedByDescending { r ->
                    val ageHours = ((nowMs - r.post.createdAt).coerceAtLeast(0L)) / 3_600_000.0
                    val metaBoost = (reelMetaById[r.post.id]?.trendingScore ?: 0.0) * 0.2
                    r.likesCount * 2.0 + r.commentsCount * 3.0 + r.post.viewCount * 0.5 + metaBoost + (48.0 / (ageHours + 6.0))
                }
            }
        }
        ReelsFeedTab.FOLLOWING -> unique
            .filter { it.author.id in followingIds || it.author.id == currentUserId }
            .sortedByDescending { it.post.createdAt }
        ReelsFeedTab.TRENDING -> unique.sortedByDescending { r ->
            val meta = reelMetaById[r.post.id]
            val pinBonus = if (meta?.isPinnedTrending == true) 10_000.0 else 0.0
            pinBonus + (meta?.trendingScore ?: 0.0) + r.post.viewCount + r.likesCount * 3 + r.commentsCount * 4
        }
        ReelsFeedTab.CATEGORIES -> {
            val catFiltered = if (!selectedCategoryId.isNullOrBlank()) {
                unique.filter { reelMetaById[it.post.id]?.reel?.categoryId == selectedCategoryId }
            } else unique
            catFiltered.sortedByDescending { r ->
                (reelMetaById[r.post.id]?.trendingScore ?: 0.0) + r.post.createdAt / 1_000_000_000.0
            }
        }
        ReelsFeedTab.CREATORS -> unique
    }
}

@Composable
fun ReelsScreen(
    reels: List<PostUiModel>,
    allUsers: List<UserEntity> = emptyList(),
    allFollows: List<FollowEntity> = emptyList(),
    followingIds: Set<String> = emptySet(),
    currentUser: UserEntity,
    reelCategories: List<ReelCategoryEntity> = emptyList(),
    reelMetaById: Map<String, ReelUiMetadata> = emptyMap(),
    creatorStatsById: Map<String, CreatorStatisticsEntity> = emptyMap(),
    notInterestedIds: Set<String> = emptySet(),
    pagedReelIds: List<String> = emptyList(),
    reelsHasMore: Boolean = false,
    reelsIsLoadingMore: Boolean = false,
    qualityMode: ReelQualityMode = ReelQualityMode.AUTO,
    isMuted: Boolean = false,
    onLoadMoreReels: (String?) -> Unit = {},
    onRefreshRecommendations: (String?) -> Unit = {},
    onRecordWatchProgress: (reelId: String, watchDurationMs: Long, videoDurationMs: Long, source: String, rewatched: Boolean) -> Unit = { _, _, _, _, _ -> },
    onNotInterested: (String) -> Unit = {},
    onSetQualityMode: (ReelQualityMode) -> Unit = {},
    onToggleMute: (Boolean) -> Unit = {},
    onBlockCreator: (String) -> Unit = {},
    onCreateReel: () -> Unit,
    onOpenComments: (PostUiModel) -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleLike: (PostUiModel) -> Unit,
    onToggleSave: (PostUiModel) -> Unit,
    onToggleFollow: (String) -> Unit,
    onDeleteReel: (String) -> Unit,
    onReportReel: (String) -> Unit,
    onReelViewed: (String) -> Unit = {},
    onShareToChat: (String, PostUiModel) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(ReelsFeedTab.FOR_YOU) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var shareTarget by remember { mutableStateOf<PostUiModel?>(null) }
    var likedByTarget by remember { mutableStateOf<List<UserEntity>?>(null) }
    var unfollowTarget by remember { mutableStateOf<UserEntity?>(null) }
    var showQualitySheet by remember { mutableStateOf(false) }

    val activeCategories = remember(reelCategories) {
        reelCategories.filter { it.isActive }
    }
    val shareableUsers = remember(allUsers, currentUser.id) {
        allUsers.filter { !it.isSuspended && it.id != currentUser.id }
    }

    // Trigger initial cursor-based batch load when opening Reels or switching category
    LaunchedEffect(activeTab, selectedCategoryId) {
        if (activeTab == ReelsFeedTab.FOR_YOU || activeTab == ReelsFeedTab.CATEGORIES) {
            onLoadMoreReels(if (activeTab == ReelsFeedTab.CATEGORIES) selectedCategoryId else null)
        }
    }

    val filteredReels = remember(
        activeTab,
        reels,
        followingIds,
        currentUser.id,
        reelMetaById,
        notInterestedIds,
        selectedCategoryId,
        pagedReelIds,
    ) {
        selectReelsForTab(
            tab = activeTab,
            reels = reels,
            followingIds = followingIds,
            currentUserId = currentUser.id,
            reelMetaById = reelMetaById,
            notInterestedIds = notInterestedIds,
            selectedCategoryId = selectedCategoryId,
            pagedOrderIds = pagedReelIds,
        )
    }

    val recommendedCreators = remember(allUsers, allFollows, reels, creatorStatsById, currentUser.id) {
        val reelCountByUser = reels.groupingBy { it.author.id }.eachCount()
        val followerCountByUser = allFollows.groupingBy { it.followingId }.eachCount()
        allUsers
            .filter { !it.isSuspended && it.id != currentUser.id }
            .sortedByDescending { u ->
                val stats = creatorStatsById[u.id]
                val featuredBoost = if (stats?.isFeatured == true) 500 else 0
                featuredBoost + (reelCountByUser[u.id] ?: 0) * 10 + (followerCountByUser[u.id] ?: 0) + (stats?.totalViews ?: 0)
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (activeTab == ReelsFeedTab.CREATORS) {
            RecommendedCreatorsOverlay(
                creators = recommendedCreators,
                allFollows = allFollows,
                followingIds = followingIds,
                reels = reels,
                creatorStatsById = creatorStatsById,
                onOpenProfile = onOpenProfile,
                onToggleFollow = onToggleFollow,
                onCreateReel = onCreateReel,
            )
        } else if (filteredReels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(top = if (activeTab == ReelsFeedTab.CATEGORIES) 128.dp else 72.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (reelsIsLoadingMore) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = VeloCoral)
                        Text("Discovering Reels…", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyStateCard(
                            title = when (activeTab) {
                                ReelsFeedTab.FOLLOWING -> "No reels from followed creators"
                                ReelsFeedTab.CATEGORIES -> "No reels in this category yet"
                                else -> "No more reels available"
                            },
                            subtitle = when (activeTab) {
                                ReelsFeedTab.FOLLOWING -> "Follow creators in the Creators tab or upload your first vertical 9:16 video."
                                ReelsFeedTab.CATEGORIES -> "Be the first to upload a video in this category or explore All categories."
                                else -> "Upload a real 9:16 video to grow VibeGram Reels, or refresh recommendations to check for newly published videos."
                            },
                            actionLabel = "Upload Reel",
                            onAction = onCreateReel,
                        )
                        TextButton(
                            onClick = { onRefreshRecommendations(selectedCategoryId) },
                            modifier = Modifier.testTag("reels_empty_refresh_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh Recommendations")
                        }
                    }
                }
            }
        } else {
            val pagerState = rememberPagerState(
                initialPage = 0,
                pageCount = { filteredReels.size },
            )
            val currentReel = filteredReels.getOrNull(pagerState.currentPage)

            // Record initial impression & automatically fetch next cursor batch before reaching end
            LaunchedEffect(pagerState.currentPage, filteredReels.size, reelsHasMore) {
                currentReel?.post?.id?.let(onReelViewed)
                if ((activeTab == ReelsFeedTab.FOR_YOU || activeTab == ReelsFeedTab.CATEGORIES) &&
                    reelsHasMore &&
                    pagerState.currentPage >= (filteredReels.size - 3).coerceAtLeast(0)
                ) {
                    onLoadMoreReels(if (activeTab == ReelsFeedTab.CATEGORIES) selectedCategoryId else null)
                }
                // Preload thumbnails for the next 2 upcoming Reels for instant smooth swipes
                listOf(pagerState.currentPage + 1, pagerState.currentPage + 2).forEach { nextIdx ->
                    val nextReel = filteredReels.getOrNull(nextIdx)
                    val nextThumb = nextReel?.let {
                        reelMetaById[it.post.id]?.reel?.thumbnailUri?.ifBlank { it.post.coverUri }
                    }
                    if (!nextThumb.isNullOrBlank()) {
                        val req = ImageRequest.Builder(context)
                            .data(nextThumb)
                            .build()
                        context.imageLoader.enqueue(req)
                    }
                }
            }

            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { idx -> filteredReels[idx].post.id },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("reels_vertical_pager"),
            ) { page ->
                val reel = filteredReels[page]
                val meta = reelMetaById[reel.post.id]
                val isCurrentPage = pagerState.currentPage == page
                val isOwn = reel.author.id == currentUser.id
                var menuExpanded by remember { mutableStateOf(false) }

                val discRotation = rememberInfiniteTransition(label = "disc_spin").animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 6000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "disc_angle",
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    ReelVideoPlayer(
                        mediaUri = reel.post.mediaUri,
                        thumbnailUri = meta?.reel?.thumbnailUri?.ifBlank { reel.post.coverUri }.orEmpty(),
                        lowQualityUri = meta?.reel?.lowQualityUri.orEmpty(),
                        qualityMode = qualityMode,
                        isActive = isCurrentPage,
                        isMuted = isMuted,
                        contentDescription = reel.post.caption.ifBlank { "Reel by @${reel.author.username}" },
                        onDoubleTapLike = {
                            if (!reel.isLiked) onToggleLike(reel)
                        },
                        onWatchProgressReport = { watchMs, videoDurMs, rewatched ->
                            onRecordWatchProgress(reel.post.id, watchMs, videoDurMs, activeTab.name, rewatched)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Top subtle scrim
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(if (activeTab == ReelsFeedTab.CATEGORIES) 160.dp else 118.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))
                            )
                    )

                    // Bottom gradient scrim
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(310.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)))
                            )
                    )

                    // Right floating action rail
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = { onToggleLike(reel) },
                                modifier = Modifier.testTag("like_reel_${reel.post.id}"),
                            ) {
                                Icon(
                                    imageVector = if (reel.isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Like reel",
                                    tint = if (reel.isLiked) VeloCoral else Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Text(
                                text = SecurityUtils.formatCompactCount(reel.likesCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.clickable(enabled = reel.likedByUsers.isNotEmpty()) {
                                    likedByTarget = reel.likedByUsers
                                },
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { onOpenComments(reel) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubble,
                                    contentDescription = "Reel comments",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = SecurityUtils.formatCompactCount(reel.commentsCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                        IconButton(onClick = { shareTarget = reel }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share reel", tint = Color.White, modifier = Modifier.size(27.dp))
                        }
                        IconButton(onClick = { onToggleSave(reel) }) {
                            Icon(
                                imageVector = if (reel.isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save reel",
                                tint = if (reel.isSaved) VeloCoral else Color.White,
                                modifier = Modifier.size(27.dp),
                            )
                        }
                        IconButton(onClick = { onToggleMute(!isMuted) }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More reel options", tint = Color.White)
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                if (!isOwn) {
                                    DropdownMenuItem(
                                        text = { Text("Not Interested") },
                                        leadingIcon = { Icon(Icons.Rounded.ThumbDownOffAlt, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onNotInterested(reel.post.id)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Video Quality: ${qualityMode.label}") },
                                    leadingIcon = { Icon(Icons.Rounded.HighQuality, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showQualitySheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh Recommendations") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onRefreshRecommendations(selectedCategoryId)
                                    },
                                )
                                if (isOwn || currentUser.isAdmin) {
                                    DropdownMenuItem(
                                        text = { Text("Delete Reel") },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteReel(reel.post.id)
                                        },
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Report Reel") },
                                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onReportReel(reel.post.id)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Block @${reel.author.username}") },
                                        leadingIcon = { Icon(Icons.Rounded.NoAccounts, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpanded = false
                                            onBlockCreator(reel.author.id)
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        // Spinning audio disc
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .rotate(if (isCurrentPage) discRotation.value else 0f)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(VeloCoral, VeloAmber)))
                                .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Bottom left metadata: Reason | Creator | Category | Region | Caption | Hashtags | Views | Music
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(0.78f)
                            .padding(start = 16.dp, bottom = 22.dp),
                    ) {
                        // Category + Recommendation Source + Quality pill
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            if (meta != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.55f),
                                ) {
                                    Text(
                                        text = "${meta.categoryIcon} ${meta.categoryName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                if (meta.isPinnedTrending || activeTab == ReelsFeedTab.TRENDING) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = VeloCoral.copy(alpha = 0.85f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                            Text("Trending", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        }
                                    }
                                } else if (meta.recommendationReason.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VeloAmber, modifier = Modifier.size(12.dp))
                                            Text(meta.recommendationReason, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        }
                                    }
                                }
                                if (meta.reel.region.isNotBlank() && meta.reel.region != "Global") {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = VeloTeal.copy(alpha = 0.55f),
                                    ) {
                                        Text(
                                            text = meta.reel.region,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            UserAvatar(
                                user = reel.author,
                                size = 38.dp,
                                onClick = { onOpenProfile(reel.author.id) },
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable { onOpenProfile(reel.author.id) },
                            ) {
                                Text(
                                    text = "@${reel.author.username}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                                if (reel.author.isVerified) VerifiedBadge(size = 14.dp)
                            }
                            if (!isOwn) {
                                OutlinedButton(
                                    onClick = {
                                        if (reel.isFollowingAuthor) unfollowTarget = reel.author
                                        else onToggleFollow(reel.author.id)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(
                                        if (reel.isFollowingAuthor) "Following" else "Follow",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                        if (reel.post.caption.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = reel.post.caption,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (reel.hashtags.isNotEmpty()) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = reel.hashtags.joinToString(" ") { "#$it" },
                                style = MaterialTheme.typography.labelMedium,
                                color = VeloAmber,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Visibility,
                                    contentDescription = "Views",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp),
                                )
                                val views = maxOf(reel.post.viewCount, meta?.authenticViewCount ?: 0)
                                Text(
                                    text = "${SecurityUtils.formatCompactCount(views)} views",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f, fill = false),
                            ) {
                                Icon(
                                    Icons.Rounded.MusicNote,
                                    contentDescription = "Audio",
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = reel.post.musicTitle.ifBlank { "Original audio · @${reel.author.username}" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Only show a subtle loading indicator when fetching the next batch
                    if (reelsIsLoadingMore && page == filteredReels.lastIndex) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp),
                        ) {
                            CircularProgressIndicator(
                                color = VeloCoral,
                                strokeWidth = 2.dp,
                                modifier = Modifier.padding(6.dp).size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Top Reels overlay bar: Scrollable tabs + Refresh + Upload
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReelsFeedTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) VeloCoral else Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { activeTab = tab }
                                .testTag("reels_tab_${tab.name.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = { onRefreshRecommendations(selectedCategoryId) },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .testTag("reels_refresh_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh recommendations", tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onCreateReel,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .testTag("reels_create_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Upload reel", tint = Color.White)
                }
            }

            if (activeTab == ReelsFeedTab.CATEGORIES && activeCategories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("All", color = Color.White) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VeloCoral,
                                containerColor = Color.Black.copy(alpha = 0.55f),
                            ),
                        )
                    }
                    items(activeCategories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text("${cat.icon} ${cat.name}", color = Color.White) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VeloCoral,
                                containerColor = Color.Black.copy(alpha = 0.55f),
                            ),
                        )
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showQualitySheet = false },
            title = { Text("Adaptive Video Quality") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReelQualityMode.entries.forEach { mode ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (qualityMode == mode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetQualityMode(mode)
                                    showQualitySheet = false
                                },
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(mode.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showQualitySheet = false }) { Text("Done") }
            },
        )
    }

    shareTarget?.let { target ->
        SharePostSheet(
            post = target,
            shareableUsers = shareableUsers,
            onShareToChat = onShareToChat,
            onDismiss = { shareTarget = null },
        )
    }
    likedByTarget?.let { users ->
        LikedByDialog(
            users = users,
            onUserClick = onOpenProfile,
            onDismiss = { likedByTarget = null },
        )
    }
    unfollowTarget?.let { user ->
        UnfollowConfirmDialog(
            username = user.username,
            onConfirmUnfollow = { onToggleFollow(user.id) },
            onDismiss = { unfollowTarget = null },
        )
    }
}

@Composable
private fun RecommendedCreatorsOverlay(
    creators: List<UserEntity>,
    allFollows: List<FollowEntity>,
    followingIds: Set<String>,
    reels: List<PostUiModel>,
    creatorStatsById: Map<String, CreatorStatisticsEntity>,
    onOpenProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onCreateReel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(top = 68.dp),
    ) {
        Text(
            text = "Recommended Creators",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (creators.isEmpty()) {
            EmptyStateCard(
                title = "No creators to discover yet",
                subtitle = "Upload a Reel or create another account to populate VibeGram's creator directory.",
                actionLabel = "Upload Reel",
                onAction = onCreateReel,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(creators, key = { it.id }) { creator ->
                    val isFollowing = creator.id in followingIds
                    val followerCount = allFollows.count { it.followingId == creator.id }
                    val reelCount = reels.count { it.author.id == creator.id }
                    val stats = creatorStatsById[creator.id]
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenProfile(creator.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(user = creator, size = 48.dp, showOnlineBadge = true)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "@${creator.username}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (creator.isVerified) VerifiedBadge(size = 14.dp)
                                    if (stats?.isFeatured == true) {
                                        Text(
                                            text = "FEATURED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeloCoral,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("$followerCount followers · $reelCount reels")
                                        if ((stats?.totalViews ?: 0) > 0) {
                                            append(" · ${SecurityUtils.formatCompactCount(stats?.totalViews ?: 0)} views")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (stats != null && (stats.totalViews > 0 || stats.totalLikes > 0)) {
                                    Text(
                                        text = "Avg watch ${stats.avgCompletionPercent.toInt()}% · Engagement ${"%.1f".format(stats.engagementRate)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VeloTeal,
                                    )
                                }
                            }
                            Button(
                                onClick = { onToggleFollow(creator.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowing) MaterialTheme.colorScheme.surfaceVariant else VeloCoral,
                                    contentColor = if (isFollowing) MaterialTheme.colorScheme.onSurface else Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(if (isFollowing) "Following" else "Follow", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}
