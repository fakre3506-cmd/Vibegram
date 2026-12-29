package com.vibegram.app.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.PostUiModel
import com.example.data.StoryUiModel
import com.example.ui.VeloUiState
import com.example.ui.screens.HomeScreen as LegacyHomeScreen

@Composable
fun HomeScreen(
    state: VeloUiState,
    onOpenCreatePost: () -> Unit,
    onOpenCreateStory: () -> Unit = {},
    onOpenStories: (List<StoryUiModel>) -> Unit = {},
    onOpenComments: (PostUiModel) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMessages: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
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
    LegacyHomeScreen(
        state = state,
        onOpenCreatePost = onOpenCreatePost,
        onOpenCreateStory = onOpenCreateStory,
        onOpenStories = onOpenStories,
        onOpenComments = onOpenComments,
        onOpenSearch = onOpenSearch,
        onOpenMessages = onOpenMessages,
        onOpenNotifications = onOpenNotifications,
        onOpenProfile = onOpenProfile,
        onToggleLike = onToggleLike,
        onToggleSave = onToggleSave,
        onToggleFollow = onToggleFollow,
        onDeletePost = onDeletePost,
        onEditPost = onEditPost,
        onReportPost = onReportPost,
        onBlockUser = onBlockUser,
        onShareToChat = onShareToChat,
    )
}
