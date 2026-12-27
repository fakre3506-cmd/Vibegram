package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PostUiModel
import com.example.data.StoryReplyPermission
import com.example.data.StoryUiModel
import com.example.data.ThemeMode
import com.example.data.VibeGramNotifier
import com.example.ui.SessionState
import com.example.ui.VeloViewModel
import com.example.ui.components.CommentsSheet
import com.example.ui.components.EditPostDialog
import com.example.ui.components.ReportDialog
import com.example.ui.components.StoryViewerDialog
import com.example.ui.components.VeloWordmark
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreateMode
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.StoryEditorScreen
import com.example.ui.theme.VeloTheme

enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE("explore", "Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    CREATE("create", "Create", Icons.Rounded.AddBox, Icons.Outlined.AddBox),
    REELS("reels", "Reels", Icons.Rounded.Movie, Icons.Outlined.Movie),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person),
}

sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Messages : OverlayRoute
    data class Chat(val userId: String) : OverlayRoute
    data object Notifications : OverlayRoute
    data class UserProfile(val userId: String) : OverlayRoute
    data object Admin : OverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: VeloViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
            val useDarkTheme = when (state.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            VeloTheme(darkTheme = useDarkTheme) {
                val snackbarHostState = remember { SnackbarHostState() }
                LaunchedEffect(viewModel) {
                    viewModel.toastEvents.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                when (state.sessionState) {
                    SessionState.RESTORING -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF0A0D12)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    painter = painterResource(id = R.drawable.vibegram_launcher_fg),
                                    contentDescription = "VibeGram logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(96.dp)
                                        .clip(RoundedCornerShape(24.dp)),
                                )
                                Spacer(Modifier.height(18.dp))
                                VeloWordmark(fontSizeSp = 34f)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Moments That Connect.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFB5BDCB),
                                )
                                Spacer(Modifier.height(24.dp))
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp,
                                )
                            }
                        }
                    }

                    SessionState.UNAUTHENTICATED -> {
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        ) { inner ->
                            Box(modifier = Modifier.padding(inner)) {
                                AuthScreen(
                                    viewModel = viewModel,
                                    themeMode = state.themeMode,
                                    isBusy = isBusy,
                                    initialIdentifier = state.lastIdentifier,
                                    initialRememberMe = true,
                                )
                            }
                        }
                    }

                    SessionState.AUTHENTICATED -> {
                        VeloMainShell(
                            viewModel = viewModel,
                            isBusy = isBusy,
                            snackbarHostState = snackbarHostState,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VeloMainShell(
    viewModel: VeloViewModel,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser = state.currentUser ?: return
    val context = LocalContext.current
    var askedNotifPermission by rememberSaveable(currentUser.id) { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Respect user decision gracefully without blocking app usage */ }

    LaunchedEffect(currentUser.id) {
        VibeGramNotifier.ensureChannels(context)
        if (!askedNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotifPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val restoredTab = remember(state.lastActiveTab) {
        MainTab.entries.firstOrNull { it.name == state.lastActiveTab } ?: MainTab.HOME
    }
    var activeTabName by rememberSaveable(currentUser.id) { mutableStateOf(restoredTab.name) }
    val activeTab = MainTab.entries.firstOrNull { it.name == activeTabName } ?: MainTab.HOME
    val setActiveTab: (MainTab) -> Unit = { tab ->
        activeTabName = tab.name
        viewModel.setLastActiveTab(tab.name)
    }
    var createMode by remember { mutableStateOf(CreateMode.POST) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var commentsTarget by remember { mutableStateOf<PostUiModel?>(null) }
    var activeStories by remember { mutableStateOf<List<StoryUiModel>?>(null) }
    var activeStoriesTitle by remember { mutableStateOf<String?>(null) }
    var showStoryEditor by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var editPostTarget by remember { mutableStateOf<PostUiModel?>(null) }

    val openProfile: (String) -> Unit = { userId ->
        if (userId == currentUser.id) {
            overlay = OverlayRoute.None
            setActiveTab(MainTab.PROFILE)
        } else {
            overlay = OverlayRoute.UserProfile(userId)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && overlay == OverlayRoute.None) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == MainTab.CREATE) createMode = CreateMode.POST
                                    setActiveTab(tab)
                                },
                                icon = {
                                    if (tab == MainTab.CREATE) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = "Create post",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    }
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && overlay == OverlayRoute.None) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(16.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == MainTab.CREATE) createMode = CreateMode.POST
                                    setActiveTab(tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (state.platformConfig.maintenanceMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "  Maintenance mode is active",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }

                    val isFullBleedReels = overlay == OverlayRoute.None && activeTab == MainTab.REELS
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .widthIn(max = if (useRail && !isFullBleedReels) 720.dp else Dp.Unspecified),
                        ) {
                        when (val route = overlay) {
                            OverlayRoute.Messages -> MessagesScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = { overlay = OverlayRoute.None },
                                onOpenChat = { uid -> overlay = OverlayRoute.Chat(uid) },
                            )

                            is OverlayRoute.Chat -> ChatScreen(
                                state = state,
                                viewModel = viewModel,
                                otherUserId = route.userId,
                                onBack = { overlay = OverlayRoute.Messages },
                                onOpenProfile = openProfile,
                                onOpenPost = { post ->
                                    overlay = OverlayRoute.None
                                    commentsTarget = post
                                },
                            )

                            OverlayRoute.Notifications -> NotificationsScreen(
                                state = state,
                                onBack = { overlay = OverlayRoute.None },
                                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                onAcceptFollowRequest = { viewModel.acceptFollowRequest(it) },
                                onRejectFollowRequest = { viewModel.rejectFollowRequest(it) },
                                onOpenProfile = openProfile,
                                onNotificationClick = { item ->
                                    viewModel.markNotificationRead(item.notification.id)
                                    when (item.notification.type) {
                                        "MESSAGE", "STORY_REPLY" -> overlay = OverlayRoute.Chat(item.notification.actorId)
                                        "MESSAGE_REQUEST" -> overlay = OverlayRoute.Messages
                                        "GROUP_INVITE", "GROUP_MESSAGE", "MESSAGE_REACTION" -> {
                                            val ref = item.notification.referenceId
                                            if (ref.startsWith("grp_")) {
                                                overlay = OverlayRoute.Chat(ref)
                                            } else if (ref.isNotBlank() && ref.startsWith("dm_")) {
                                                overlay = OverlayRoute.Chat(item.notification.actorId)
                                            } else {
                                                overlay = OverlayRoute.Chat(item.notification.actorId)
                                            }
                                        }
                                        "FOLLOW", "FOLLOW_REQUEST", "FOLLOW_ACCEPTED" -> openProfile(item.notification.actorId)
                                        "STORY_REACTION", "STORY_LIKE" -> {
                                            val allKnownStories = state.myStories +
                                                state.myArchivedStories +
                                                state.storyGroups.flatMap { it.stories }
                                            val match = allKnownStories.find { it.story.id == item.notification.referenceId }
                                            if (match != null) {
                                                overlay = OverlayRoute.None
                                                activeStoriesTitle = null
                                                activeStories = listOf(match)
                                            } else {
                                                openProfile(item.notification.actorId)
                                            }
                                        }
                                        "LIKE", "COMMENT", "COMMENT_LIKE", "MENTION" -> {
                                            val post = state.allPublicPosts.find { it.post.id == item.notification.referenceId }
                                                ?: state.allAdminPosts.find { it.post.id == item.notification.referenceId }
                                            if (post != null) {
                                                overlay = OverlayRoute.None
                                                commentsTarget = post
                                            } else {
                                                val storyMatch = (state.myStories + state.myArchivedStories + state.storyGroups.flatMap { it.stories })
                                                    .find { it.story.id == item.notification.referenceId }
                                                if (storyMatch != null) {
                                                    overlay = OverlayRoute.None
                                                    activeStoriesTitle = null
                                                    activeStories = listOf(storyMatch)
                                                }
                                            }
                                        }
                                        else -> {}
                                    }
                                },
                            )

                            is OverlayRoute.UserProfile -> ProfileScreen(
                                state = state,
                                viewModel = viewModel,
                                targetUserId = route.userId,
                                showBackButton = true,
                                onBack = { overlay = OverlayRoute.None },
                                onOpenChat = { uid -> overlay = OverlayRoute.Chat(uid) },
                                onOpenProfile = openProfile,
                                onOpenAdmin = { overlay = OverlayRoute.Admin },
                                onOpenComments = { commentsTarget = it },
                                onOpenCreatePost = {
                                    overlay = OverlayRoute.None
                                    createMode = CreateMode.POST
                                    setActiveTab(MainTab.CREATE)
                                },
                                onOpenHighlight = { list, title ->
                                    activeStoriesTitle = title
                                    activeStories = list
                                },
                            )

                            OverlayRoute.Admin -> AdminDashboardScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = { overlay = OverlayRoute.None },
                            )

                            OverlayRoute.None -> {
                                when (activeTab) {
                                    MainTab.HOME -> HomeScreen(
                                        state = state,
                                        onOpenCreatePost = {
                                            createMode = CreateMode.POST
                                            setActiveTab(MainTab.CREATE)
                                        },
                                        onOpenCreateStory = {
                                            showStoryEditor = true
                                        },
                                        onOpenStories = { list ->
                                            activeStoriesTitle = null
                                            activeStories = list
                                        },
                                        onOpenComments = { commentsTarget = it },
                                        onOpenSearch = { setActiveTab(MainTab.EXPLORE) },
                                        onOpenMessages = { overlay = OverlayRoute.Messages },
                                        onOpenNotifications = { overlay = OverlayRoute.Notifications },
                                        onOpenProfile = openProfile,
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onToggleSave = { viewModel.toggleSave(it) },
                                        onToggleFollow = { viewModel.toggleFollow(it) },
                                        onDeletePost = { viewModel.deletePost(it) },
                                        onEditPost = { editPostTarget = it },
                                        onReportPost = { postId -> reportTarget = Triple("POST", postId, "Report Post") },
                                        onBlockUser = { viewModel.blockUser(it) },
                                        onShareToChat = { receiverId, post -> viewModel.sharePostToChat(receiverId, post) },
                                    )

                                    MainTab.REELS -> ReelsScreen(
                                        reels = state.reels,
                                        allUsers = state.allUsers,
                                        allFollows = state.allFollows,
                                        followingIds = state.followingIds,
                                        currentUser = currentUser,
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
                                        onCreateReel = {
                                            createMode = CreateMode.REEL
                                            setActiveTab(MainTab.CREATE)
                                        },
                                        onOpenComments = { commentsTarget = it },
                                        onOpenProfile = openProfile,
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onToggleSave = { viewModel.toggleSave(it) },
                                        onToggleFollow = { viewModel.toggleFollow(it) },
                                        onDeleteReel = { viewModel.deletePost(it) },
                                        onReportReel = { id -> reportTarget = Triple("POST", id, "Report Reel") },
                                        onReelViewed = { viewModel.recordReelView(it) },
                                        onShareToChat = { receiverId, post -> viewModel.sharePostToChat(receiverId, post) },
                                    )

                                    MainTab.CREATE -> CreateScreen(
                                        viewModel = viewModel,
                                        initialMode = createMode,
                                        maxCaptionLength = state.platformConfig.maxCaptionLength,
                                        isBusy = isBusy,
                                        isPrivateAccount = currentUser.isPrivate,
                                        availableUsers = state.allUsers.filter { !it.isSuspended },
                                        trendingHashtags = state.trendingHashtags,
                                        reelCategories = state.reelCategories,
                                        onOpenStoryStudio = { showStoryEditor = true },
                                        onPublished = { publishedMode ->
                                            setActiveTab(if (publishedMode == CreateMode.REEL) MainTab.REELS else MainTab.HOME)
                                        },
                                    )

                                    MainTab.EXPLORE -> ExploreScreen(
                                        state = state,
                                        onOpenProfile = openProfile,
                                        onOpenComments = { commentsTarget = it },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onToggleSave = { viewModel.toggleSave(it) },
                                        onToggleFollow = { viewModel.toggleFollow(it) },
                                        onDeletePost = { viewModel.deletePost(it) },
                                        onReportPost = { id -> reportTarget = Triple("POST", id, "Report Post") },
                                        onBlockUser = { viewModel.blockUser(it) },
                                        onSearchQueryRecorded = { viewModel.recordSearchHistory(it) },
                                    )

                                    MainTab.PROFILE -> ProfileScreen(
                                        state = state,
                                        viewModel = viewModel,
                                        targetUserId = currentUser.id,
                                        showBackButton = false,
                                        onOpenChat = { uid -> overlay = OverlayRoute.Chat(uid) },
                                        onOpenProfile = openProfile,
                                        onOpenAdmin = { overlay = OverlayRoute.Admin },
                                        onOpenComments = { commentsTarget = it },
                                        onOpenCreatePost = {
                                            createMode = CreateMode.POST
                                            setActiveTab(MainTab.CREATE)
                                        },
                                        onOpenHighlight = { list, title ->
                                            activeStoriesTitle = title
                                            activeStories = list
                                        },
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    commentsTarget?.let { target ->
        val freshPost = state.allAdminPosts.find { it.post.id == target.post.id } ?: target
        CommentsSheet(
            post = freshPost,
            comments = state.commentsByPost[freshPost.post.id].orEmpty(),
            currentUser = currentUser,
            onDismiss = { commentsTarget = null },
            onAddComment = { text, parentId -> viewModel.addComment(freshPost.post, text, parentId) },
            onEditComment = { commentId, newText -> viewModel.editComment(commentId, newText) },
            onToggleCommentLike = { commentId, currentlyLiked -> viewModel.toggleCommentLike(commentId, currentlyLiked) },
            onDeleteComment = { viewModel.deleteComment(it) },
            onReportComment = { id -> reportTarget = Triple("COMMENT", id, "Report Comment") },
            onUserClick = { uid ->
                commentsTarget = null
                openProfile(uid)
            },
        )
    }

    if (showStoryEditor) {
        StoryEditorScreen(
            viewModel = viewModel,
            isPrivateAccount = currentUser.isPrivate,
            defaultReplyPermission = StoryReplyPermission.fromKey(state.accountSettings?.storyReplyPermission ?: "EVERYONE"),
            onPublished = {
                showStoryEditor = false
                setActiveTab(MainTab.HOME)
            },
            onDismiss = { showStoryEditor = false },
        )
    }

    activeStories?.let { list ->
        val allKnown = state.myStories +
            state.myArchivedStories +
            state.storyGroups.flatMap { it.stories } +
            state.highlightsByOwnerId.values.flatten().flatMap { it.stories }
        val freshStories = list.mapNotNull { s ->
            allKnown.find { it.story.id == s.story.id }
        }
        val shareableUsers = remember(state.allUsers, currentUser.id, state.blockedUserIds, state.blockedByUserIds) {
            state.allUsers.filter { !it.isSuspended && it.id != currentUser.id && it.id !in state.blockedUserIds && it.id !in state.blockedByUserIds }
        }
        if (freshStories.isEmpty()) {
            activeStories = null
            activeStoriesTitle = null
        } else {
            StoryViewerDialog(
                stories = freshStories,
                currentUser = currentUser,
                highlightTitle = activeStoriesTitle,
                myHighlights = state.highlightsByOwnerId[currentUser.id].orEmpty(),
                shareableUsers = shareableUsers,
                onDismiss = {
                    activeStories = null
                    activeStoriesTitle = null
                },
                onStoryViewed = { viewModel.markStoryViewed(it) },
                onToggleLike = { viewModel.toggleStoryLike(it) },
                onReactOrReply = { story, reaction, reply -> viewModel.reactToStory(story, reaction, reply) },
                onShareToChat = { receiverId, sUi -> viewModel.shareStoryToChat(receiverId, sUi) },
                onAddToHighlight = { hlId, sId -> viewModel.addStoryToHighlight(hlId, sId) },
                onDeleteStory = { viewModel.deleteStory(it) },
                onReportStory = { id -> reportTarget = Triple("STORY", id, "Report Story") },
                onOpenChat = { uid ->
                    activeStories = null
                    activeStoriesTitle = null
                    overlay = OverlayRoute.Chat(uid)
                },
                onUserClick = openProfile,
            )
        }
    }

    reportTarget?.let { (type, id, title) ->
        ReportDialog(
            title = title,
            onDismiss = { reportTarget = null },
            onSubmit = { reason -> viewModel.submitReport(type, id, reason) },
        )
    }

    editPostTarget?.let { target ->
        EditPostDialog(
            post = target,
            maxCaptionLength = state.platformConfig.maxCaptionLength,
            isPrivateAccount = currentUser.isPrivate,
            onDismiss = { editPostTarget = null },
            onSave = { caption, location, altText, audience, cb ->
                viewModel.updatePostDetails(target.post.id, caption, location, altText, audience, cb)
            },
        )
    }
}
