package com.vibegram.app.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.ReelCategoryEntity
import com.example.data.UserEntity
import com.example.ui.VeloViewModel
import com.example.ui.screens.CreateMode
import com.example.ui.screens.CreateScreen as LegacyCreateScreen

@Composable
fun CreatePostScreen(
    viewModel: VeloViewModel,
    initialMode: CreateMode = CreateMode.POST,
    maxCaptionLength: Int = 500,
    isBusy: Boolean = false,
    isPrivateAccount: Boolean = false,
    availableUsers: List<UserEntity> = emptyList(),
    trendingHashtags: List<Pair<String, Int>> = emptyList(),
    reelCategories: List<ReelCategoryEntity> = emptyList(),
    onOpenStoryStudio: (() -> Unit)? = null,
    onPublished: (CreateMode) -> Unit,
) {
    LegacyCreateScreen(
        viewModel = viewModel,
        initialMode = initialMode,
        maxCaptionLength = maxCaptionLength,
        isBusy = isBusy,
        isPrivateAccount = isPrivateAccount,
        availableUsers = availableUsers,
        trendingHashtags = trendingHashtags,
        reelCategories = reelCategories,
        onOpenStoryStudio = onOpenStoryStudio,
        onPublished = onPublished,
    )
}
