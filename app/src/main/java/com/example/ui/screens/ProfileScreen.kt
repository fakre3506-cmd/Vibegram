package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NoAccounts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.AccountSettingsEntity
import com.example.data.PostUiModel
import com.example.data.SavedCollectionEntity
import com.example.data.SecurityUtils
import com.example.data.StoryHighlightUiModel
import com.example.data.StoryUiModel
import com.example.data.UserEntity
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.components.CreateHighlightDialog
import com.example.ui.components.EditPostDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManageHighlightSheet
import com.example.ui.components.MediaRenderer
import com.example.ui.components.ReportDialog
import com.example.ui.components.SaveToCollectionDialog
import com.example.ui.components.StoryArchiveSheet
import com.example.ui.components.StoryBackdrop
import com.example.ui.components.StoryPrivacyManagerSheet
import com.example.ui.components.UnfollowConfirmDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.shareContentIntent
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import com.example.ui.theme.VeloTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ProfileTab(val label: String) {
    POSTS("Posts"),
    REELS("Reels"),
    SAVED("Saved"),
}

@Composable
fun ProfileScreen(
    state: VeloUiState,
    viewModel: VeloViewModel,
    targetUserId: String,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenChat: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenComments: (PostUiModel) -> Unit,
    onOpenCreatePost: () -> Unit,
    onOpenHighlight: (List<StoryUiModel>, String) -> Unit = { _, _ -> },
) {
    if (showBackButton) BackHandler(onBack = onBack)

    val context = LocalContext.current
    val currentUser = state.currentUser ?: return
    val profileUser = state.usersById[targetUserId] ?: currentUser
    val profileDetails = state.profilesByUserId[profileUser.id]
    val isOwn = profileUser.id == currentUser.id
    val isFollowing = profileUser.id in state.followingIds
    val isRequested = profileUser.id in state.outgoingPendingRequestIds
    val isBlockedByMe = profileUser.id in state.blockedUserIds
    val canViewContent = isOwn || !profileUser.isPrivate || isFollowing || currentUser.isAdmin
    val shareableUsers = remember(state.allUsers, currentUser.id, state.blockedUserIds, state.blockedByUserIds) {
        state.allUsers.filter { !it.isSuspended && it.id != currentUser.id && it.id !in state.blockedUserIds && it.id !in state.blockedByUserIds }
    }

    val userPosts = remember(state.allAdminPosts, profileUser.id) {
        state.allAdminPosts.filter { it.author.id == profileUser.id && it.post.type != "REEL" && (!it.post.isHidden || isOwn || currentUser.isAdmin) }
    }
    val userReels = remember(state.allAdminPosts, profileUser.id) {
        state.allAdminPosts.filter { it.author.id == profileUser.id && it.post.type == "REEL" && (!it.post.isHidden || isOwn || currentUser.isAdmin) }
    }
    val followers = remember(state.allFollows, state.usersById, profileUser.id) {
        state.allFollows.filter { it.followingId == profileUser.id }.mapNotNull { state.usersById[it.followerId] }
    }
    val following = remember(state.allFollows, state.usersById, profileUser.id) {
        state.allFollows.filter { it.followerId == profileUser.id }.mapNotNull { state.usersById[it.followingId] }
    }
    val mutualFollowers = remember(state.followingIds, followers, currentUser.id, isOwn) {
        if (isOwn) emptyList()
        else followers.filter { it.id in state.followingIds && it.id != currentUser.id }
    }

    val safeWebsiteUrl = remember(profileDetails?.website) {
        val raw = profileDetails?.website.orEmpty()
        if (raw.isBlank()) null else SecurityUtils.normalizeWebsiteUrl(raw)?.takeIf { it.isNotBlank() }
    }

    var activeTab by remember { mutableStateOf(ProfileTab.POSTS) }
    var selectedCollectionId by remember { mutableStateOf("") }
    var showEditSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showUnfollowConfirm by remember { mutableStateOf(false) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var collectionToDelete by remember { mutableStateOf<SavedCollectionEntity?>(null) }
    var organizePostTarget by remember { mutableStateOf<PostUiModel?>(null) }
    var followListDialog by remember { mutableStateOf<Pair<String, List<UserEntity>>?>(null) }
    var followSearchQuery by remember { mutableStateOf("") }
    var selectedPost by remember { mutableStateOf<PostUiModel?>(null) }
    var editingPost by remember { mutableStateOf<PostUiModel?>(null) }
    var showArchiveSheet by remember { mutableStateOf(false) }
    var showStoryPrivacySheet by remember { mutableStateOf(false) }
    var showCreateHighlightDialog by remember { mutableStateOf(false) }
    var managingHighlight by remember { mutableStateOf<StoryHighlightUiModel?>(null) }
    val profileHighlights = state.highlightsByOwnerId[profileUser.id].orEmpty()

    val availableTabs = if (isOwn) ProfileTab.entries else listOf(ProfileTab.POSTS, ProfileTab.REELS)
    val filteredSavedPosts = remember(state.savedPosts, selectedCollectionId, state.savedCollectionByPostId) {
        if (selectedCollectionId.isBlank()) state.savedPosts
        else state.savedPosts.filter { state.savedCollectionByPostId[it.post.id] == selectedCollectionId }
    }
    val displayedItems = when (activeTab) {
        ProfileTab.POSTS -> userPosts
        ProfileTab.REELS -> userReels
        ProfileTab.SAVED -> if (isOwn) filteredSavedPosts else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.width(10.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (profileUser.isPrivate) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Private account", modifier = Modifier.size(16.dp))
                }
                Text(
                    profileUser.username,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (profileUser.isVerified) VerifiedBadge(size = 16.dp)
            }
            IconButton(
                onClick = {
                    val profileUrl = "https://vibegram.app/@${profileUser.username}"
                    copyTextToClipboard(context, "VibeGram Profile Link", profileUrl)
                    shareContentIntent(context, "Check out @${profileUser.username} on VibeGram!\n$profileUrl")
                },
                modifier = Modifier.testTag("profile_share_button"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share profile")
            }
            if (isOwn && currentUser.isAdmin) {
                IconButton(
                    onClick = onOpenAdmin,
                    modifier = Modifier.testTag("profile_admin_button"),
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "Admin dashboard", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (isOwn) {
                IconButton(
                    onClick = { showArchiveSheet = true },
                    modifier = Modifier.testTag("profile_story_archive_button"),
                ) {
                    Icon(Icons.Rounded.Archive, contentDescription = "Story archive")
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.testTag("profile_settings_icon_button"),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Account settings")
                }
            } else {
                IconButton(onClick = { showReportDialog = true }) {
                    Icon(Icons.Rounded.Flag, contentDescription = "Report user")
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item(key = "profile_info") {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(
                            user = profileUser,
                            size = 82.dp,
                            showOnlineBadge = true,
                            onClick = if (isOwn) { { showEditSheet = true } } else null,
                        )
                        Spacer(Modifier.width(18.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            StatColumn(
                                count = userPosts.size + userReels.size,
                                label = "Posts",
                                onClick = {},
                            )
                            StatColumn(
                                count = followers.size,
                                label = "Followers",
                                onClick = {
                                    if (canViewContent) {
                                        followSearchQuery = ""
                                        followListDialog = "Followers" to followers
                                    }
                                },
                            )
                            StatColumn(
                                count = following.size,
                                label = "Following",
                                onClick = {
                                    if (canViewContent) {
                                        followSearchQuery = ""
                                        followListDialog = "Following" to following
                                    }
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(profileUser.displayName, style = MaterialTheme.typography.titleMedium)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = profileUser.userHandleId,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        if (profileUser.isAdmin) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "ADMIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    if (profileUser.bio.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(profileUser.bio, style = MaterialTheme.typography.bodyMedium)
                    }

                    // Public website link only (email, phone, DOB, gender stay private to owner inside Edit Profile)
                    if (safeWebsiteUrl != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeWebsiteUrl))
                                        context.startActivity(intent)
                                    }
                                }
                                .padding(vertical = 4.dp)
                                .testTag("profile_website_link"),
                        ) {
                            Icon(
                                Icons.Rounded.Link,
                                contentDescription = "Website link",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = safeWebsiteUrl.removePrefix("https://").removePrefix("http://"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (mutualFollowers.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        val preview = mutualFollowers.take(2).joinToString(", ") { "@${it.username}" }
                        val extra = mutualFollowers.size - 2
                        Text(
                            text = if (extra > 0) "Followed by $preview + $extra more" else "Followed by $preview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("profile_mutual_followers"),
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    if (isOwn) {
                        if (state.pendingIncomingRequests.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VeloCoral.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .testTag("pending_requests_banner"),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${state.pendingIncomingRequests.size} pending follow ${if (state.pendingIncomingRequests.size == 1) "request" else "requests"}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = VeloCoral,
                                    )
                                    state.pendingIncomingRequests.take(3).forEach { req ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            UserAvatar(
                                                user = req.requester,
                                                size = 34.dp,
                                                onClick = { onOpenProfile(req.requester.id) },
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable { onOpenProfile(req.requester.id) },
                                            ) {
                                                Text("@${req.requester.username}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(req.requester.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                            }
                                            Button(
                                                onClick = { viewModel.acceptFollowRequest(req.requester.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                modifier = Modifier.height(48.dp),
                                            ) { Text("Accept", style = MaterialTheme.typography.labelMedium) }
                                            OutlinedButton(
                                                onClick = { viewModel.rejectFollowRequest(req.requester.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                modifier = Modifier.height(48.dp),
                                            ) { Text("Reject", style = MaterialTheme.typography.labelMedium) }
                                        }
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showEditSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("edit_profile_button"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Profile", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showSettingsSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_settings_button"),
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Settings", maxLines = 1)
                            }
                        }
                        if (currentUser.isAdmin) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = onOpenAdmin,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_admin_dashboard_button"),
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Admin Dashboard")
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when {
                                isFollowing -> {
                                    Button(
                                        onClick = { showUnfollowConfirm = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("profile_following_button"),
                                    ) {
                                        Text("Following")
                                    }
                                }
                                isRequested -> {
                                    OutlinedButton(
                                        onClick = { viewModel.cancelFollowRequest(profileUser.id) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("profile_requested_button"),
                                    ) {
                                        Text("Requested")
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { viewModel.toggleFollow(profileUser.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("profile_follow_button"),
                                    ) {
                                        Text("Follow")
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { onOpenChat(profileUser.id) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Mail, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Message")
                            }
                            IconButton(
                                onClick = {
                                    if (isBlockedByMe) viewModel.unblockUser(profileUser.id)
                                    else viewModel.blockUser(profileUser.id)
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NoAccounts,
                                    contentDescription = if (isBlockedByMe) "Unblock user" else "Block user",
                                    tint = if (isBlockedByMe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (!canViewContent) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Text("This account is private", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Follow @${profileUser.username} to see their posts and reels.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                if (isOwn || profileHighlights.isNotEmpty()) {
                    item(key = "story_highlights_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.testTag("profile_highlights_row"),
                        ) {
                            if (isOwn) {
                                item(key = "new_highlight_bubble") {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(68.dp)
                                            .clickable { showCreateHighlightDialog = true }
                                            .testTag("new_highlight_button"),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "New highlight", modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "New",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            items(profileHighlights, key = { it.highlight.id }) { hl ->
                                val firstStory = hl.stories.firstOrNull()
                                val coverUri = hl.highlight.coverUri.ifBlank { firstStory?.story?.mediaUri.orEmpty() }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable {
                                            if (hl.stories.isNotEmpty()) {
                                                onOpenHighlight(hl.stories, hl.highlight.title)
                                            } else if (isOwn) {
                                                managingHighlight = hl
                                            }
                                        }
                                        .testTag("highlight_item_${hl.highlight.id}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .border(1.8.dp, VeloCoral.copy(alpha = 0.85f), CircleShape)
                                            .padding(3.dp)
                                            .clip(CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        StoryBackdrop(
                                            backgroundColorHex = firstStory?.story?.backgroundColorHex ?: "#161B26",
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (coverUri.isNotBlank()) {
                                            AsyncImage(
                                                model = coverUri,
                                                contentDescription = hl.highlight.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(
                                                text = hl.highlight.title.take(2).uppercase(),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = hl.highlight.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isOwn) {
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = VeloCoral,
                                            modifier = Modifier
                                                .clickable { managingHighlight = hl }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                val creatorStats = state.creatorStatsById[profileUser.id]
                if (creatorStats != null && (creatorStats.totalReels > 0 || creatorStats.isFeatured) && (isOwn || creatorStats.isFeatured || currentUser.isAdmin)) {
                    item(key = "creator_reels_analytics") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("creator_reels_analytics_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Creator Reels Analytics",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (creatorStats.isFeatured) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = VeloAmber.copy(alpha = 0.2f),
                                        ) {
                                            Text(
                                                text = "FEATURED",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = VeloAmber,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    AnalyticsPill("Views", creatorStats.totalViews.toString(), VeloTeal, Modifier.weight(1f))
                                    AnalyticsPill("Avg Watch", "${creatorStats.avgCompletionPercent.toInt()}%", VeloCoral, Modifier.weight(1f))
                                    AnalyticsPill("Engage", "${"%.1f".format(creatorStats.engagementRate)}%", VeloAmber, Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    AnalyticsPill("Likes", creatorStats.totalLikes.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                    AnalyticsPill("Comments", creatorStats.totalComments.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                    AnalyticsPill("Shares", creatorStats.totalShares.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                    AnalyticsPill("Saves", creatorStats.totalSaves.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                }
                                val watchMins = creatorStats.totalWatchTimeMs / 60_000.0
                                Text(
                                    text = "${creatorStats.totalReels} ${if (creatorStats.totalReels == 1) "reel" else "reels"} · ${"%.1f".format(watchMins)} min total watch time",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item(key = "profile_tabs") {
                    TabRow(
                        selectedTabIndex = availableTabs.indexOf(activeTab).coerceAtLeast(0),
                        containerColor = MaterialTheme.colorScheme.background,
                    ) {
                        availableTabs.forEach { tab ->
                            val icon = when (tab) {
                                ProfileTab.POSTS -> Icons.Rounded.GridOn
                                ProfileTab.REELS -> Icons.Rounded.Movie
                                ProfileTab.SAVED -> Icons.Rounded.Bookmark
                            }
                            Tab(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(20.dp)) },
                                text = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                if (isOwn && activeTab == ProfileTab.SAVED) {
                    item(key = "saved_collections_bar") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedCollectionId.isBlank(),
                                    onClick = { selectedCollectionId = "" },
                                    label = { Text("All Saved (${state.savedPosts.size})") },
                                    leadingIcon = if (selectedCollectionId.isBlank()) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VeloCoral.copy(alpha = 0.18f),
                                        selectedLabelColor = VeloCoral,
                                    ),
                                    modifier = Modifier.height(48.dp),
                                )
                            }
                            items(state.savedCollections, key = { it.id }) { col ->
                                val count = state.savedCollectionByPostId.values.count { it == col.id }
                                FilterChip(
                                    selected = selectedCollectionId == col.id,
                                    onClick = { selectedCollectionId = col.id },
                                    label = { Text("${col.name} ($count)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { collectionToDelete = col },
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Delete collection ${col.name}", modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VeloCoral.copy(alpha = 0.18f),
                                        selectedLabelColor = VeloCoral,
                                    ),
                                    modifier = Modifier.height(48.dp),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { showCreateCollectionDialog = true },
                                    label = { Text("New") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.height(48.dp).testTag("new_collection_chip"),
                                )
                            }
                        }
                    }
                }

                if (displayedItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No ${activeTab.label.lowercase()} yet",
                            subtitle = if (isOwn) "Share something new to build your profile grid." else "Nothing shared here yet.",
                            actionLabel = if (isOwn && activeTab == ProfileTab.POSTS) "Create Post" else null,
                            onAction = if (isOwn) onOpenCreatePost else null,
                        )
                    }
                } else {
                    items(displayedItems.chunked(3)) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rowItems.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedPost = item },
                                ) {
                                    val thumbUri = item.post.coverUri.ifBlank { item.post.mediaUri }
                                    val thumbType = if (item.post.coverUri.isNotBlank()) "PHOTO" else item.post.type
                                    MediaRenderer(
                                        mediaUri = thumbUri,
                                        mediaType = thumbType,
                                        contentDescription = item.post.altText.ifBlank { "Post by @${item.author.username}" },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (item.mediaItems.size > 1) {
                                        Icon(
                                            Icons.Rounded.Collections,
                                            contentDescription = "Multiple photos",
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(18.dp),
                                        )
                                    } else if (item.post.type == "VIDEO" || item.post.type == "REEL") {
                                        Icon(
                                            Icons.Rounded.Videocam,
                                            contentDescription = "Video",
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(18.dp),
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    if (showEditSheet) {
        EditProfileSheet(
            user = currentUser,
            profile = state.currentUserProfile,
            viewModel = viewModel,
            onDismiss = { showEditSheet = false },
        )
    }

    if (showSettingsSheet) {
        AccountSettingsSheet(
            state = state,
            viewModel = viewModel,
            onOpenAdmin = onOpenAdmin,
            onOpenBlocked = { showBlockedDialog = true },
            onOpenChangePassword = { showPasswordDialog = true },
            onOpenDeleteAccount = { showDeleteDialog = true },
            onOpenStoryArchive = { showSettingsSheet = false; showArchiveSheet = true },
            onOpenStoryPrivacy = { showSettingsSheet = false; showStoryPrivacySheet = true },
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSave = { current, next, confirm, cb -> viewModel.changePassword(current, next, confirm, cb) },
        )
    }

    if (showDeleteDialog) {
        DeleteAccountDialog(
            username = currentUser.username,
            onDismiss = { showDeleteDialog = false },
            onConfirmDelete = { password, cb -> viewModel.deleteAccount(password, cb) },
        )
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text("Blocked Users") },
            text = {
                if (state.myBlockedUsers.isEmpty()) {
                    Text("You haven't blocked anyone.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(state.myBlockedUsers, key = { it.id }) { blocked ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = blocked, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("@${blocked.username}", modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.unblockUser(blocked.id) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) { Text("Done") }
            },
        )
    }

    if (showReportDialog) {
        ReportDialog(
            title = "Report @${profileUser.username}",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason -> viewModel.submitReport("USER", profileUser.id, reason) },
        )
    }

    if (showUnfollowConfirm) {
        UnfollowConfirmDialog(
            username = profileUser.username,
            onConfirmUnfollow = { viewModel.toggleFollow(profileUser.id) },
            onDismiss = { showUnfollowConfirm = false },
        )
    }

    if (showCreateCollectionDialog) {
        var colName by remember { mutableStateOf("") }
        var colErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreateCollectionDialog = false },
            title = { Text("New Collection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = colName,
                        onValueChange = { colName = it.take(40); colErr = null },
                        label = { Text("Collection name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_new_collection_input"),
                    )
                    colErr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createSavedCollection(colName) { ok, res ->
                            if (ok) {
                                selectedCollectionId = res
                                showCreateCollectionDialog = false
                            } else colErr = res
                        }
                    },
                    enabled = colName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCollectionDialog = false }) { Text("Cancel") }
            },
        )
    }

    collectionToDelete?.let { col ->
        AlertDialog(
            onDismissRequest = { collectionToDelete = null },
            title = { Text("Delete \"${col.name}\"?") },
            text = { Text("Saved items will stay in All Saved.") },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedCollectionId == col.id) selectedCollectionId = ""
                        viewModel.deleteSavedCollection(col.id)
                        collectionToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { collectionToDelete = null }) { Text("Cancel") } },
        )
    }

    organizePostTarget?.let { target ->
        SaveToCollectionDialog(
            collections = state.savedCollections,
            currentCollectionId = state.savedCollectionByPostId[target.post.id].orEmpty(),
            onSelectCollection = { colId -> viewModel.assignPostToCollection(target.post.id, colId) },
            onCreateCollection = { name, cb -> viewModel.createSavedCollection(name, cb) },
            onDismiss = { organizePostTarget = null },
        )
    }

    followListDialog?.let { (title, list) ->
        val filteredList = remember(list, followSearchQuery) {
            val q = followSearchQuery.trim().lowercase()
            if (q.isEmpty()) list
            else list.filter { it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
        }
        AlertDialog(
            onDismissRequest = { followListDialog = null },
            title = { Text("$title (${list.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = followSearchQuery,
                        onValueChange = { followSearchQuery = it },
                        placeholder = { Text("Search username...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("follow_list_search_input"),
                    )
                    if (filteredList.isEmpty()) {
                        Text(
                            if (list.isEmpty()) "No users in this list yet." else "No matching users found.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                            items(filteredList, key = { it.id }) { u ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            followListDialog = null
                                            onOpenProfile(u.id)
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    UserAvatar(user = u, size = 38.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("@${u.username}", style = MaterialTheme.typography.titleSmall)
                                            if (u.isVerified) VerifiedBadge(size = 13.dp)
                                        }
                                        Text(u.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { followListDialog = null }) { Text("Close") } },
        )
    }

    selectedPost?.let { p ->
        val fresh = state.allAdminPosts.find { it.post.id == p.post.id } ?: p
        Dialog(onDismissRequest = { selectedPost = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { selectedPost = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (fresh.post.type == "REEL") "Reel" else "Post", style = MaterialTheme.typography.titleLarge)
                        val dateStr = remember(fresh.post.createdAt) {
                            SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(fresh.post.createdAt))
                        }
                        Text(
                            "@${fresh.author.username} · $dateStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (fresh.isSaved) {
                        IconButton(
                            onClick = { organizePostTarget = fresh },
                            modifier = Modifier.testTag("organize_saved_post_button"),
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Organize in collection", tint = VeloCoral)
                        }
                    }
                    if (fresh.author.id == currentUser.id) {
                        TextButton(onClick = { editingPost = fresh }) {
                            Text("Edit")
                        }
                    }
                }
                LazyColumn {
                    item {
                        PostCard(
                            item = fresh,
                            currentUser = currentUser,
                            onOpenProfile = { selectedPost = null; onOpenProfile(it) },
                            onOpenComments = { onOpenComments(fresh) },
                            onToggleLike = { viewModel.toggleLike(fresh) },
                            onToggleSave = { viewModel.toggleSave(fresh) },
                            onToggleFollow = { viewModel.toggleFollow(fresh.author.id) },
                            onDelete = { viewModel.deletePost(fresh.post.id); selectedPost = null },
                            onEdit = if (fresh.author.id == currentUser.id) { { editingPost = fresh } } else null,
                            onReport = { viewModel.submitReport("POST", fresh.post.id, "Reported from profile") },
                            onBlock = { viewModel.blockUser(fresh.author.id); selectedPost = null },
                            shareableUsers = shareableUsers,
                            onShareToChat = { receiverId, post -> viewModel.sharePostToChat(receiverId, post) },
                        )
                    }
                }
            }
        }
    }

    editingPost?.let { target ->
        EditPostDialog(
            post = target,
            maxCaptionLength = state.platformConfig.maxCaptionLength,
            isPrivateAccount = currentUser.isPrivate,
            onDismiss = { editingPost = null },
            onSave = { caption, location, altText, audience, cb ->
                viewModel.updatePostDetails(target.post.id, caption, location, altText, audience, cb)
            },
        )
    }

    if (showCreateHighlightDialog) {
        CreateHighlightDialog(
            archivedStories = state.myArchivedStories,
            viewModel = viewModel,
            onDismiss = { showCreateHighlightDialog = false },
        )
    }

    managingHighlight?.let { hl ->
        val freshHl = state.highlightsByOwnerId[currentUser.id].orEmpty()
            .find { it.highlight.id == hl.highlight.id } ?: hl
        ManageHighlightSheet(
            highlight = freshHl,
            archivedStories = state.myArchivedStories,
            viewModel = viewModel,
            onViewHighlight = {
                if (freshHl.stories.isNotEmpty()) {
                    onOpenHighlight(freshHl.stories, freshHl.highlight.title)
                }
            },
            onDismiss = { managingHighlight = null },
        )
    }

    if (showArchiveSheet) {
        val currentSettings = state.accountSettings ?: AccountSettingsEntity(
            userId = currentUser.id,
            isPrivate = currentUser.isPrivate,
            showOnlineStatus = currentUser.showOnlineStatus,
        )
        StoryArchiveSheet(
            archivedStories = state.myArchivedStories,
            archiveEnabled = currentSettings.storyArchiveEnabled,
            myHighlights = state.highlightsByOwnerId[currentUser.id].orEmpty(),
            onToggleArchive = { enabled -> viewModel.setStoryArchiveEnabled(enabled) },
            onOpenStories = { list ->
                showArchiveSheet = false
                onOpenHighlight(list, "Story Archive")
            },
            onCreateHighlight = { showCreateHighlightDialog = true },
            onAddToHighlight = { hlId, sId -> viewModel.addStoryToHighlight(hlId, sId) },
            onDeleteStory = { sId -> viewModel.deleteStory(sId) },
            onDismiss = { showArchiveSheet = false },
        )
    }

    if (showStoryPrivacySheet) {
        val currentSettings = state.accountSettings ?: AccountSettingsEntity(
            userId = currentUser.id,
            isPrivate = currentUser.isPrivate,
            showOnlineStatus = currentUser.showOnlineStatus,
        )
        StoryPrivacyManagerSheet(
            currentUser = currentUser,
            allUsers = state.allUsers,
            settings = currentSettings,
            closeFriendIds = state.closeFriendIds,
            hiddenStoryUserIds = state.hiddenStoryUserIds,
            onSetCloseFriend = { uid, add -> viewModel.setCloseFriend(uid, add) },
            onSetHiddenFrom = { uid, hide -> viewModel.setStoryHiddenFrom(uid, hide) },
            onUpdateSettings = { updated -> viewModel.updateAccountSettings(updated) },
            onDismiss = { showStoryPrivacySheet = false },
        )
    }
}

@Composable
private fun StatColumn(count: Int, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AnalyticsPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(vertical = 2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

