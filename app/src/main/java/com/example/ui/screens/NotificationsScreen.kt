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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NotificationUiModel
import com.example.data.SecurityUtils
import com.example.ui.VeloUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import com.example.ui.theme.VeloTeal

@Composable
fun NotificationsScreen(
    state: VeloUiState,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onNotificationClick: (NotificationUiModel) -> Unit,
    onAcceptFollowRequest: (String) -> Unit = {},
    onRejectFollowRequest: (String) -> Unit = {},
    onOpenProfile: (String) -> Unit = {},
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Notifications", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            if (state.unreadNotificationsCount > 0) {
                TextButton(
                    onClick = onMarkAllRead,
                    modifier = Modifier.testTag("notifications_mark_all_read"),
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Mark read")
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (state.notifications.isEmpty() && state.pendingIncomingRequests.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "All caught up",
                    subtitle = "Likes, comments, follow requests, @mentions, story replies, and messages will show up here.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (state.pendingIncomingRequests.isNotEmpty()) {
                    item(key = "follow_requests_header") {
                        Text(
                            text = "Follow Requests (${state.pendingIncomingRequests.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = VeloCoral,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                    items(state.pendingIncomingRequests, key = { "req_${it.request.requesterId}" }) { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(
                                    user = item.requester,
                                    size = 44.dp,
                                    onClick = { onOpenProfile(item.requester.id) },
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onOpenProfile(item.requester.id) },
                                ) {
                                    Text(
                                        text = "@${item.requester.username}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.requester.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Button(
                                    onClick = { onAcceptFollowRequest(item.requester.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp).testTag("accept_request_${item.requester.id}"),
                                ) { Text("Accept") }
                                Spacer(Modifier.width(6.dp))
                                OutlinedButton(
                                    onClick = { onRejectFollowRequest(item.requester.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp).testTag("reject_request_${item.requester.id}"),
                                ) { Text("Reject") }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                items(state.notifications, key = { it.notification.id }) { item ->
                    val n = item.notification
                    val (icon, tint) = when (n.type) {
                        "LIKE", "COMMENT_LIKE" -> Icons.Rounded.Favorite to VeloCoral
                        "COMMENT" -> Icons.Rounded.ChatBubble to VeloTeal
                        "FOLLOW", "FOLLOW_REQUEST" -> Icons.Rounded.PersonAdd to MaterialTheme.colorScheme.primary
                        "FOLLOW_ACCEPTED" -> Icons.Rounded.CheckCircle to StatusOnline
                        "MENTION" -> Icons.Rounded.AlternateEmail to VeloAmber
                        "MESSAGE" -> Icons.Rounded.Mail to VeloTeal
                        "MESSAGE_REQUEST" -> Icons.Rounded.MarkEmailUnread to VeloAmber
                        "GROUP_INVITE" -> Icons.Rounded.GroupAdd to VeloCoral
                        "GROUP_MESSAGE" -> Icons.Rounded.Group to VeloTeal
                        "MESSAGE_REACTION" -> Icons.Rounded.ThumbUp to VeloCoral
                        "STORY_REPLY", "STORY_REACTION" -> Icons.Rounded.AutoAwesome to VeloAmber
                        "STORY_LIKE" -> Icons.Rounded.Favorite to MaterialTheme.colorScheme.primary
                        else -> Icons.Rounded.Shield to MaterialTheme.colorScheme.error
                    }
                    Surface(
                        color = if (!n.isRead) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNotificationClick(item) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                UserAvatar(user = item.actor, size = 44.dp)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(tint),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        if (item.actor != null) {
                                            append("@${item.actor.username} ")
                                        }
                                        append(n.previewText)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (!n.isRead) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Text(
                                    text = SecurityUtils.formatRelativeTime(n.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!n.isRead) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}
