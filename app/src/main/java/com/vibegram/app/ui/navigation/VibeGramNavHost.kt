package com.vibegram.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.PostUiModel
import com.example.data.StoryUiModel
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.screens.CreateMode
import com.vibegram.app.ui.screens.CreatePostScreen
import com.vibegram.app.ui.screens.ExploreScreen
import com.vibegram.app.ui.screens.HomeScreen
import com.vibegram.app.ui.screens.ProfileScreen
import com.vibegram.app.ui.screens.ReelsScreen

enum class VibeGramRoute(val route: String, val label: String) {
    HOME("home", "Home"),
    EXPLORE("explore", "Explore"),
    CREATE("create", "Create"),
    REELS("reels", "Reels"),
    PROFILE("profile", "Profile"),
}

@Composable
fun VibeGramNavHost(
    state: VeloUiState,
    viewModel: VeloViewModel,
    isBusy: Boolean = false,
    navController: NavHostController = rememberNavController(),
    startDestination: String = VibeGramRoute.HOME.route,
    modifier: Modifier = Modifier,
    onOpenComments: (PostUiModel) -> Unit = {},
    onOpenStories: (List<StoryUiModel>) -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenProfile: (String) -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    onReportPost: (String) -> Unit = {},
    onOpenStoryStudio: (() -> Unit)? = null,
) {
    val currentUser = state.currentUser

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(VibeGramRoute.HOME.route) {
            HomeScreen(
                state = state,
                onOpenCreatePost = { navController.navigate(VibeGramRoute.CREATE.route) },
                onOpenCreateStory = { onOpenStoryStudio?.invoke() },
                onOpenStories = onOpenStories,
                onOpenComments = onOpenComments,
                onOpenSearch = { navController.navigate(VibeGramRoute.EXPLORE.route) },
                onOpenMessages = onOpenMessages,
                onOpenNotifications = onOpenNotifications,
                onOpenProfile = onOpenProfile,
                onToggleLike = viewModel::toggleLike,
                onToggleSave = viewModel::toggleSave,
                onToggleFollow = viewModel::toggleFollow,
                onDeletePost = viewModel::deletePost,
                onReportPost = onReportPost,
                onBlockUser = viewModel::blockUser,
                onShareToChat = { userId, post ->
                    viewModel.sharePostToChat(userId, post)
                },
            )
        }

        composable(VibeGramRoute.EXPLORE.route) {
            ExploreScreen(
                state = state,
                onOpenProfile = onOpenProfile,
                onOpenComments = onOpenComments,
                onToggleLike = viewModel::toggleLike,
                onToggleSave = viewModel::toggleSave,
                onToggleFollow = viewModel::toggleFollow,
                onDeletePost = viewModel::deletePost,
                onReportPost = onReportPost,
                onBlockUser = viewModel::blockUser,
                onSearchQueryRecorded = { viewModel.recordSearchHistory(it) },
            )
        }

        composable(VibeGramRoute.CREATE.route) {
            CreatePostScreen(
                viewModel = viewModel,
                initialMode = CreateMode.POST,
                isBusy = isBusy,
                isPrivateAccount = currentUser?.isPrivate == true,
                availableUsers = state.allUsers,
                trendingHashtags = state.trendingHashtags,
                reelCategories = state.reelCategories,
                onOpenStoryStudio = onOpenStoryStudio,
                onPublished = { mode ->
                    val target = if (mode == CreateMode.REEL) {
                        VibeGramRoute.REELS.route
                    } else {
                        VibeGramRoute.HOME.route
                    }
                    navController.navigate(target) {
                        popUpTo(VibeGramRoute.HOME.route) { saveState = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(VibeGramRoute.REELS.route) {
            if (currentUser != null) {
                ReelsScreen(
                    reels = state.reels,
                    currentUser = currentUser,
                    allUsers = state.allUsers,
                    allFollows = state.allFollows,
                    followingIds = state.followingIds,
                    reelCategories = state.reelCategories,
                    reelMetaById = state.reelMetaById,
                    creatorStatsById = state.creatorStatsById,
                    notInterestedIds = state.notInterestedReelIds,
                    pagedReelIds = state.pagedReelIds,
                    reelsHasMore = state.reelsHasMore,
                    reelsIsLoadingMore = state.reelsIsLoadingMore,
                    qualityMode = state.reelQualityMode,
                    isMuted = state.reelsMuted,
                    onLoadMoreReels = { catId -> viewModel.loadMoreReelsIfNeeded(categoryId = catId) },
                    onRefreshRecommendations = { catId -> viewModel.refreshReelsRecommendations(categoryId = catId) },
                    onRecordWatchProgress = { reelId, watchMs, durMs, source, rewatched ->
                        viewModel.recordReelWatchProgress(reelId, watchMs, durMs, source, rewatched)
                    },
                    onNotInterested = { viewModel.markReelNotInterested(it) },
                    onSetQualityMode = { viewModel.setReelQualityMode(it) },
                    onToggleMute = { viewModel.setReelsMuted(it) },
                    onBlockCreator = { viewModel.blockUser(it) },
                    onCreateReel = { navController.navigate(VibeGramRoute.CREATE.route) },
                    onOpenComments = onOpenComments,
                    onOpenProfile = onOpenProfile,
                    onToggleLike = viewModel::toggleLike,
                    onToggleSave = viewModel::toggleSave,
                    onToggleFollow = viewModel::toggleFollow,
                    onDeleteReel = viewModel::deletePost,
                    onReportReel = onReportPost,
                    onReelViewed = { viewModel.recordReelView(it) },
                    onShareToChat = { userId, post ->
                        viewModel.sharePostToChat(userId, post)
                    },
                )
            }
        }

        composable(VibeGramRoute.PROFILE.route) {
            if (currentUser != null) {
                ProfileScreen(
                    state = state,
                    viewModel = viewModel,
                    targetUserId = currentUser.id,
                    onOpenChat = onOpenChat,
                    onOpenProfile = onOpenProfile,
                    onOpenAdmin = onOpenAdmin,
                    onOpenComments = onOpenComments,
                    onOpenCreatePost = { navController.navigate(VibeGramRoute.CREATE.route) },
                )
            }
        }
    }
}
