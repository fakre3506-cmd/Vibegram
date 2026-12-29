package com.vibegram.app.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.CreatorStatisticsEntity
import com.example.data.FollowEntity
import com.example.data.PostUiModel
import com.example.data.ReelCategoryEntity
import com.example.data.ReelQualityMode
import com.example.data.ReelUiMetadata
import com.example.data.UserEntity
import com.example.ui.screens.ReelsScreen as LegacyReelsScreen

@Composable
fun ReelsScreen(
    reels: List<PostUiModel>,
    currentUser: UserEntity,
    allUsers: List<UserEntity> = emptyList(),
    allFollows: List<FollowEntity> = emptyList(),
    followingIds: Set<String> = emptySet(),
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
    LegacyReelsScreen(
        reels = reels,
        allUsers = allUsers,
        allFollows = allFollows,
        followingIds = followingIds,
        currentUser = currentUser,
        reelCategories = reelCategories,
        reelMetaById = reelMetaById,
        creatorStatsById = creatorStatsById,
        notInterestedIds = notInterestedIds,
        pagedReelIds = pagedReelIds,
        reelsHasMore = reelsHasMore,
        reelsIsLoadingMore = reelsIsLoadingMore,
        qualityMode = qualityMode,
        isMuted = isMuted,
        onLoadMoreReels = onLoadMoreReels,
        onRefreshRecommendations = onRefreshRecommendations,
        onRecordWatchProgress = onRecordWatchProgress,
        onNotInterested = onNotInterested,
        onSetQualityMode = onSetQualityMode,
        onToggleMute = onToggleMute,
        onBlockCreator = onBlockCreator,
        onCreateReel = onCreateReel,
        onOpenComments = onOpenComments,
        onOpenProfile = onOpenProfile,
        onToggleLike = onToggleLike,
        onToggleSave = onToggleSave,
        onToggleFollow = onToggleFollow,
        onDeleteReel = onDeleteReel,
        onReportReel = onReportReel,
        onReelViewed = onReelViewed,
        onShareToChat = onShareToChat,
    )
}
