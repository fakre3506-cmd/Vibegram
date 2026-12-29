package com.vibegram.app.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.PostUiModel
import com.example.data.StoryUiModel
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.screens.ProfileScreen as LegacyProfileScreen

@Composable
fun ProfileScreen(
    state: VeloUiState,
    viewModel: VeloViewModel,
    targetUserId: String,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    onOpenProfile: (String) -> Unit,
    onOpenAdmin: () -> Unit = {},
    onOpenComments: (PostUiModel) -> Unit,
    onOpenCreatePost: () -> Unit,
    onOpenHighlight: (List<StoryUiModel>, String) -> Unit = { _, _ -> },
) {
    LegacyProfileScreen(
        state = state,
        viewModel = viewModel,
        targetUserId = targetUserId,
        showBackButton = showBackButton,
        onBack = onBack,
        onOpenChat = onOpenChat,
        onOpenProfile = onOpenProfile,
        onOpenAdmin = onOpenAdmin,
        onOpenComments = onOpenComments,
        onOpenCreatePost = onOpenCreatePost,
        onOpenHighlight = onOpenHighlight,
    )
}
