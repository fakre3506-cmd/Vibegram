package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ConversationUiModel
import com.example.data.SecurityUtils
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.components.CreateGroupDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MessageRequestsSheet
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.VeloCoral

private enum class InboxFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    GROUPS("Groups"),
    ARCHIVED("Archived"),
}

@Composable
fun MessagesScreen(
    state: VeloUiState,
    viewModel: VeloViewModel? = null,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val currentUser = state.currentUser ?: return
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(InboxFilter.ALL) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showRequestsSheet by remember { mutableStateOf(false) }

    val q = search.trim().lowercase()
    val candidateUsers = remember(state.allUsers, currentUser.id, state.blockedUserIds, state.blockedByUserIds) {
        state.allUsers.filter { u ->
            u.id != currentUser.id &&
                !u.isSuspended &&
                u.id !in state.blockedUserIds &&
                u.id !in state.blockedByUserIds
        }
    }

    val startableUsers = remember(candidateUsers, q) {
        if (q.isEmpty()) candidateUsers
        else candidateUsers.filter { it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
    }

    val sourceConversations = when (filter) {
        InboxFilter.ARCHIVED -> state.archivedConversations
        InboxFilter.GROUPS -> state.conversations.filter { it.isGroup }
        InboxFilter.UNREAD -> state.conversations.filter { it.unreadCount > 0 }
        InboxFilter.ALL -> state.conversations
    }

    val filteredConversations = remember(sourceConversations, state.messagesByConversation, q) {
        if (q.isEmpty()) sourceConversations
        else sourceConversations.filter { conv ->
            val nameMatch = if (conv.isGroup) conv.title.lowercase().contains(q)
            else conv.otherUser.username.lowercase().contains(q) || conv.otherUser.displayName.lowercase().contains(q)
            val msgMatch = state.messagesByConversation[conv.conversationId].orEmpty().any {
                !it.isDeleted && it.text.lowercase().contains(q)
            }
            nameMatch || msgMatch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Messages", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "@${currentUser.username}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (viewModel != null) {
                IconButton(
                    onClick = { showCreateGroup = true },
                    modifier = Modifier.testTag("messages_create_group_button"),
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = "Create group chat", tint = VeloCoral)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search messages, groups, or people…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("messages_search_input"),
        )

        // Filter Chips + Message Requests Shortcut
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(InboxFilter.entries) { f ->
                val countSuffix = when (f) {
                    InboxFilter.UNREAD -> state.conversations.count { it.unreadCount > 0 }.let { if (it > 0) " ($it)" else "" }
                    InboxFilter.ARCHIVED -> if (state.archivedConversations.isNotEmpty()) " (${state.archivedConversations.size})" else ""
                    else -> ""
                }
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text("${f.label}$countSuffix") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VeloCoral.copy(alpha = 0.18f),
                        selectedLabelColor = VeloCoral,
                    ),
                    modifier = Modifier.height(48.dp).testTag("inbox_filter_${f.name.lowercase()}"),
                )
            }
        }

        if (state.pendingMessageRequestsCount > 0) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeloCoral.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clickable { showRequestsSheet = true }
                    .testTag("message_requests_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MarkEmailUnread, contentDescription = null, tint = VeloCoral)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Message Requests", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VeloCoral)
                        Text(
                            "${state.pendingMessageRequestsCount} pending request(s) from people you don't follow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Badge(containerColor = VeloCoral) {
                        Text(state.pendingMessageRequestsCount.toString(), color = Color.White)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (filteredConversations.isNotEmpty()) {
                item {
                    Text(
                        when (filter) {
                            InboxFilter.ARCHIVED -> "Archived Chats"
                            InboxFilter.GROUPS -> "Group Chats"
                            InboxFilter.UNREAD -> "Unread"
                            InboxFilter.ALL -> "Conversations"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                items(filteredConversations, key = { it.conversationId }) { conv ->
                    ConversationRow(
                        conv = conv,
                        viewModel = viewModel,
                        onOpen = {
                            onOpenChat(if (conv.isGroup) conv.conversationId else conv.otherUser.id)
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 78.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            if (filter == InboxFilter.ALL && startableUsers.isNotEmpty()) {
                item {
                    Text(
                        "People on VibeGram",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                items(startableUsers, key = { "u_${it.id}" }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(user.id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(user = user, size = 44.dp, showOnlineBadge = true)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(user.username, style = MaterialTheme.typography.titleSmall)
                                if (user.isVerified) VerifiedBadge(size = 13.dp)
                            }
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("Message", style = MaterialTheme.typography.labelLarge, color = VeloCoral)
                    }
                }
            } else if (filteredConversations.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = when (filter) {
                            InboxFilter.UNREAD -> "All caught up"
                            InboxFilter.GROUPS -> "No group chats yet"
                            InboxFilter.ARCHIVED -> "No archived chats"
                            InboxFilter.ALL -> "No messages yet"
                        },
                        subtitle = when (filter) {
                            InboxFilter.GROUPS -> "Tap the group icon above to start a group conversation."
                            else -> "Connect with someone on VibeGram to start chatting privately."
                        },
                    )
                }
            }
        }
    }

    if (showCreateGroup && viewModel != null) {
        CreateGroupDialog(
            candidates = candidateUsers,
            viewModel = viewModel,
            onCreated = { grpId ->
                showCreateGroup = false
                onOpenChat(grpId)
            },
            onDismiss = { showCreateGroup = false },
        )
    }

    if (showRequestsSheet && viewModel != null) {
        MessageRequestsSheet(
            requests = state.messageRequests,
            onOpenChat = { senderId -> onOpenChat(senderId) },
            onAccept = { convId -> viewModel.acceptMessageRequest(convId) },
            onReject = { convId -> viewModel.rejectMessageRequest(convId) },
            onBlock = { senderId, convId -> viewModel.blockFromMessageRequest(senderId, convId) },
            onDismiss = { showRequestsSheet = false },
        )
    }
}

@Composable
private fun ConversationRow(
    conv: ConversationUiModel,
    viewModel: VeloViewModel?,
    onOpen: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (conv.isGroup) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(VeloCoral.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                if (conv.avatarUri.isNotBlank()) {
                    AsyncImage(
                        model = conv.avatarUri,
                        contentDescription = conv.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.Group, contentDescription = conv.title, tint = VeloCoral, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            UserAvatar(user = conv.otherUser, size = 50.dp, showOnlineBadge = true)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (conv.isGroup) conv.title.ifBlank { "Group Chat" } else conv.otherUser.username,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!conv.isGroup && conv.otherUser.isVerified) VerifiedBadge(size = 14.dp)
                if (conv.isPinned) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = VeloCoral, modifier = Modifier.size(14.dp))
                }
                if (conv.isMuted) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
            }
            val previewText = when {
                conv.typingUsernames.isNotEmpty() -> "${conv.typingUsernames.first()} is typing…"
                conv.lastMessage.isDeleted -> "Message unsent"
                conv.lastMessage.mediaType == "VOICE" -> "🎤 Voice message"
                conv.lastMessage.mediaType == "VIDEO" -> "Sent a video"
                conv.lastMessage.mediaType == "PHOTO" -> "Sent a photo"
                conv.lastMessage.mediaType == "REEL_SHARE" -> "Shared a Reel"
                conv.lastMessage.mediaType == "POST_SHARE" -> "Shared a post"
                conv.lastMessage.mediaType == "PROFILE_SHARE" -> "Shared a profile"
                conv.lastMessage.text.isNotBlank() -> conv.lastMessage.text
                else -> conv.lastMessagePreviewOverride
            }
            Text(
                text = previewText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontStyle = if (conv.lastMessage.isDeleted || conv.typingUsernames.isNotEmpty()) FontStyle.Italic else FontStyle.Normal,
                ),
                color = when {
                    conv.typingUsernames.isNotEmpty() -> VeloCoral
                    conv.unreadCount > 0 -> MaterialTheme.colorScheme.onBackground
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (conv.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                SecurityUtils.formatRelativeTime(conv.lastMessage.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (conv.unreadCount > 0) {
                Spacer(Modifier.height(4.dp))
                Badge(containerColor = if (conv.isMuted) MaterialTheme.colorScheme.outline else VeloCoral) {
                    Text(conv.unreadCount.toString(), color = Color.White)
                }
            }
        }
        if (viewModel != null) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Conversation options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (conv.isPinned) "Unpin" else "Pin") },
                        leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                        onClick = { menuExpanded = false; viewModel.setConversationPinned(conv.conversationId, !conv.isPinned) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (conv.isMuted) "Unmute" else "Mute") },
                        leadingIcon = {
                            Icon(if (conv.isMuted) Icons.Rounded.NotificationsActive else Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null)
                        },
                        onClick = { menuExpanded = false; viewModel.setConversationMuted(conv.conversationId, !conv.isMuted) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (conv.isArchived) "Unarchive" else "Archive") },
                        leadingIcon = {
                            Icon(if (conv.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null)
                        },
                        onClick = { menuExpanded = false; viewModel.setConversationArchived(conv.conversationId, !conv.isArchived) },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; viewModel.deleteConversationForUser(conv.conversationId) },
                    )
                }
            }
        }
    }
}
