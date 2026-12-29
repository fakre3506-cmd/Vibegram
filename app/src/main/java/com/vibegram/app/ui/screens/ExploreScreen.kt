package com.vibegram.app.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.PostUiModel
import com.example.ui.VeloUiState
import com.example.ui.screens.ExploreScreen as LegacyExploreScreen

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
    LegacyExploreScreen(
        state = state,
        onOpenProfile = onOpenProfile,
        onOpenComments = onOpenComments,
        onToggleLike = onToggleLike,
        onToggleSave = onToggleSave,
        onToggleFollow = onToggleFollow,
        onDeletePost = onDeletePost,
        onReportPost = onReportPost,
        onBlockUser = onBlockUser,
        onSearchQueryRecorded = onSearchQueryRecorded,
    )
}
