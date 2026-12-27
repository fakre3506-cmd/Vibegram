package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.MessageEntity
import com.example.data.MessageUiModel
import com.example.data.PostUiModel
import com.example.data.SecurityUtils
import com.example.data.VoicePlaybackController
import com.example.data.VoiceRecorderController
import com.example.data.VoiceRecordingResult
import com.example.data.formatAudioDuration
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.components.ForwardTargetDialog
import com.example.ui.components.GroupInfoSheet
import com.example.ui.components.MediaRenderer
import com.example.ui.components.MessageActionsSheet
import com.example.ui.components.QuickChatEmojis
import com.example.ui.components.ShareInChatPickerDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.copyTextToClipboard
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    state: VeloUiState,
    viewModel: VeloViewModel,
    otherUserId: String, // either peer userId OR group conversationId ("grp_...")
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (PostUiModel) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser = state.currentUser ?: return

    val isGroup = otherUserId.startsWith("grp_")
    val convId = if (isGroup) otherUserId else viewModel.getConversationIdWith(otherUserId)
    val conversation = (state.conversations + state.archivedConversations).find { it.conversationId == convId }
    val otherUser = if (isGroup) null else state.usersById[otherUserId]
    if (!isGroup && otherUser == null) {
        onBack()
        return
    }

    val isBlocked = !isGroup && (otherUserId in state.blockedUserIds || otherUserId in state.blockedByUserIds)
    val pendingRequest = state.messageRequests.find { it.request.conversationId == convId }
    val allMessages = state.messageUiByConversation[convId].orEmpty()

    var visibleLimit by remember(convId) { mutableIntStateOf(30) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showGroupInfo by remember { mutableStateOf(false) }
    var showSharePicker by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var selectedMsgForActions by remember { mutableStateOf<MessageUiModel?>(null) }
    var replyingTo by remember { mutableStateOf<MessageUiModel?>(null) }
    var editingMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var editText by remember { mutableStateOf("") }
    var forwardingMsg by remember { mutableStateOf<MessageUiModel?>(null) }
    var input by remember { mutableStateOf("") }

    // Voice recording & playback
    val recorder = remember(context) { VoiceRecorderController(context) }
    val player = remember { VoicePlaybackController() }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var pendingVoice by remember { mutableStateOf<VoiceRecordingResult?>(null) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var playbackPosMs by remember { mutableIntStateOf(0) }
    var playbackDurMs by remember { mutableIntStateOf(1) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancelRecording()
            player.stop()
            viewModel.setTyping(convId, false)
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            recordingElapsedMs = recorder.currentElapsedMs()
            delay(250)
        }
    }

    LaunchedEffect(playingMsgId) {
        while (playingMsgId != null) {
            if (player.isPlaying()) {
                playbackPosMs = player.currentPositionMs()
                playbackDurMs = player.durationMs().coerceAtLeast(1)
            }
            delay(200)
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            recorder.startRecording()
                .onSuccess { isRecording = true; voiceError = null }
                .onFailure { voiceError = it.message ?: "Unable to start microphone." }
        } else {
            voiceError = "Microphone permission is needed for voice messages."
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMediaDetailed(uri).onSuccess { stored ->
                    viewModel.sendMessage(
                        receiverId = otherUserId,
                        text = input,
                        mediaUri = stored.uri,
                        mediaType = stored.mediaType,
                        replyToMessageId = replyingTo?.message?.id.orEmpty(),
                        mimeType = stored.mimeType,
                        coverUri = stored.coverUri,
                        fileSizeBytes = stored.fileSizeBytes,
                    )
                    input = ""
                    replyingTo = null
                }.onFailure { voiceError = it.message ?: "Failed to attach media." }
            }
        }
    }

    val displayedMessages = remember(allMessages, searchQuery, visibleLimit) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) allMessages
        else allMessages.filter { !it.message.isDeleted && it.message.text.lowercase().contains(q) }
        if (filtered.size > visibleLimit) filtered.takeLast(visibleLimit) else filtered
    }

    val listState = rememberLazyListState()
    LaunchedEffect(convId, allMessages.size) {
        viewModel.markConversationReadById(convId)
        if (displayedMessages.isNotEmpty() && searchQuery.isBlank()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    val shareableUsers = remember(state.allUsers, currentUser.id, state.blockedUserIds, state.blockedByUserIds) {
        state.allUsers.filter { !it.isSuspended && it.id != currentUser.id && it.id !in state.blockedUserIds && it.id !in state.blockedByUserIds }
    }
    val groupConversations = remember(state.conversations) { state.conversations.filter { it.isGroup } }
    val pinnedMessages = conversation?.pinnedMessages.orEmpty()
    val typingUsers = conversation?.typingUsernames.orEmpty()
    val isRestrictedGroup = isGroup &&
        conversation?.groupSettings?.onlyAdminsCanMessage == true &&
        conversation.members.find { it.second.id == currentUser.id }?.first?.role != "ADMIN"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (isGroup) showGroupInfo = true
                        else otherUser?.let { onOpenProfile(it.id) }
                    },
            ) {
                if (isGroup) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(VeloCoral.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val avatar = conversation?.avatarUri.orEmpty()
                        if (avatar.isNotBlank()) {
                            AsyncImage(model = avatar, contentDescription = conversation?.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = VeloCoral)
                        }
                    }
                } else if (otherUser != null) {
                    UserAvatar(user = otherUser, size = 40.dp, showOnlineBadge = true)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (isGroup) conversation?.title.orEmpty().ifBlank { "Group Chat" } else otherUser?.username.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!isGroup && otherUser?.isVerified == true) VerifiedBadge(size = 14.dp)
                        if (conversation?.isMuted == true) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Muted", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val statusText = when {
                        typingUsers.isNotEmpty() -> "${typingUsers.first()} is typing…"
                        isGroup -> "${conversation?.members?.size ?: 0} members"
                        otherUser != null && otherUser.isOnline && otherUser.showOnlineStatus -> "Online now"
                        otherUser != null && otherUser.showOnlineStatus -> "Active ${SecurityUtils.formatRelativeTime(otherUser.lastActiveAt)}"
                        else -> "Offline"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!isGroup && typingUsers.isEmpty() && otherUser?.isOnline == true && otherUser.showOnlineStatus) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(StatusOnline))
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (typingUsers.isNotEmpty()) VeloCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                Icon(Icons.Rounded.Search, contentDescription = "Search messages")
            }
            if (isGroup) {
                IconButton(onClick = { showGroupInfo = true }, modifier = Modifier.testTag("chat_group_info_button")) {
                    Icon(Icons.Rounded.Info, contentDescription = "Group info")
                }
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (conversation?.isPinned == true) "Unpin chat" else "Pin chat") },
                        onClick = { showMenu = false; viewModel.setConversationPinned(convId, conversation?.isPinned != true) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (conversation?.isMuted == true) "Unmute notifications" else "Mute notifications") },
                        onClick = { showMenu = false; viewModel.setConversationMuted(convId, conversation?.isMuted != true) },
                    )
                    DropdownMenuItem(
                        text = { Text("Clear chat history") },
                        onClick = { showMenu = false; viewModel.clearConversationHistory(convId) },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete conversation", color = MaterialTheme.colorScheme.error) },
                        onClick = { showMenu = false; viewModel.deleteConversationForUser(convId); onBack() },
                    )
                    if (!isGroup && otherUser != null) {
                        DropdownMenuItem(
                            text = { Text("Block @${otherUser.username}", color = MaterialTheme.colorScheme.error) },
                            onClick = { showMenu = false; viewModel.blockUser(otherUser.id); onBack() },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search in conversation…") },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }

        if (pinnedMessages.isNotEmpty()) {
            val latestPin = pinnedMessages.first()
            Surface(color = VeloCoral.copy(alpha = 0.1f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Pinned: ${latestPin.text.ifBlank { latestPin.mediaType }}",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (pendingRequest != null) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "@${pendingRequest.sender.username} wants to send you a message.",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.acceptMessageRequest(convId) },
                            colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Accept") }
                        OutlinedButton(
                            onClick = { viewModel.rejectMessageRequest(convId); onBack() },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Decline") }
                        OutlinedButton(
                            onClick = { viewModel.blockFromMessageRequest(pendingRequest.sender.id, convId); onBack() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.height(48.dp),
                        ) { Text("Block") }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Message List
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (allMessages.size > visibleLimit && searchQuery.isBlank()) {
                item(key = "load_older") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { visibleLimit += 30 }) {
                            Text("Load older messages (${allMessages.size - visibleLimit} more)", color = VeloCoral)
                        }
                    }
                }
            }
            items(displayedMessages, key = { it.message.id }) { msgUi ->
                if (msgUi.message.isSystemMessage) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                            Text(
                                msgUi.message.text,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                } else {
                    RichMessageBubble(
                        msgUi = msgUi,
                        isMine = msgUi.message.senderId == currentUser.id,
                        isGroup = isGroup,
                        isPlaying = playingMsgId == msgUi.message.id,
                        playbackProgress = if (playingMsgId == msgUi.message.id) {
                            (playbackPosMs.toFloat() / playbackDurMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f,
                        onLongPress = { selectedMsgForActions = msgUi },
                        onRetry = { viewModel.retryFailedMessage(msgUi.message.id) },
                        onToggleVoice = {
                            if (playingMsgId == msgUi.message.id) {
                                player.stop()
                                playingMsgId = null
                            } else {
                                player.play(
                                    context = context,
                                    messageId = msgUi.message.id,
                                    mediaUri = msgUi.message.mediaUri,
                                    onPrepared = { dur -> playingMsgId = msgUi.message.id; playbackDurMs = dur.coerceAtLeast(1) },
                                    onComplete = { playingMsgId = null; playbackPosMs = 0 },
                                    onError = { voiceError = it; playingMsgId = null },
                                )
                            }
                        },
                        onOpenPost = onOpenPost,
                        onOpenProfile = onOpenProfile,
                        onReactionTap = { emoji -> viewModel.toggleMessageReaction(msgUi.message.id, emoji) },
                    )
                }
            }
        }

        voiceError?.let { err ->
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { voiceError = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        // Reply Preview Bar
        replyingTo?.let { reply ->
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Replying to @${reply.sender?.username ?: "user"}", style = MaterialTheme.typography.labelSmall, color = VeloCoral, fontWeight = FontWeight.Bold)
                        Text(reply.message.text.ifBlank { reply.message.mediaType }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { replyingTo = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel reply")
                    }
                }
            }
        }

        // Pending Voice Recording Preview
        pendingVoice?.let { voice ->
            Surface(color = VeloCoral.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = VeloCoral)
                    Spacer(Modifier.width(8.dp))
                    Text("Voice note (${formatAudioDuration(voice.durationMs)}) ready", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { voice.file.delete(); pendingVoice = null }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete recording", tint = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            viewModel.sendMessage(
                                receiverId = otherUserId,
                                text = "",
                                mediaUri = voice.uri,
                                mediaType = "VOICE",
                                replyToMessageId = replyingTo?.message?.id.orEmpty(),
                                audioDurationMs = voice.durationMs,
                                mimeType = voice.mimeType,
                                fileSizeBytes = voice.fileSizeBytes,
                            )
                            pendingVoice = null
                            replyingTo = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                        modifier = Modifier.height(48.dp),
                    ) { Text("Send") }
                }
            }
        }

        AnimatedVisibility(visible = showEmojiBar) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface),
            ) {
                items(QuickChatEmojis) { emoji ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp).clickable { input += emoji },
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 20.sp) }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (isBlocked) {
            Text(
                "Messaging is unavailable for blocked accounts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else if (isRestrictedGroup) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Only group admins can send messages right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (isRecording) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                Text("Recording ${formatAudioDuration(recordingElapsedMs)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { recorder.cancelRecording(); isRecording = false; recordingElapsedMs = 0L },
                    modifier = Modifier.height(48.dp),
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        isRecording = false
                        recorder.stopRecording()
                            .onSuccess { pendingVoice = it; recordingElapsedMs = 0L }
                            .onFailure { voiceError = it.message ?: "Recording failed." }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    modifier = Modifier.height(48.dp).testTag("chat_stop_recording_button"),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop recording", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    modifier = Modifier.testTag("chat_attach_media"),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Attach photo or video")
                }
                IconButton(onClick = { showSharePicker = true }) {
                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Share post, reel, or profile")
                }
                IconButton(onClick = { showEmojiBar = !showEmojiBar }) {
                    Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Toggle emojis", tint = if (showEmojiBar) VeloCoral else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { next ->
                        input = next
                        viewModel.setTyping(convId, next.isNotBlank())
                    },
                    placeholder = { Text("Message…") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("chat_message_input"),
                )
                if (input.isBlank()) {
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                recorder.startRecording()
                                    .onSuccess { isRecording = true; voiceError = null }
                                    .onFailure { voiceError = it.message ?: "Unable to start microphone." }
                            } else {
                                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("chat_voice_record_button"),
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Record voice message", tint = VeloCoral)
                    }
                } else {
                    IconButton(
                        onClick = {
                            viewModel.sendMessage(
                                receiverId = otherUserId,
                                text = input,
                                replyToMessageId = replyingTo?.message?.id.orEmpty(),
                            )
                            input = ""
                            replyingTo = null
                            viewModel.setTyping(convId, false)
                        },
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message", tint = VeloCoral)
                    }
                }
            }
        }
    }

    selectedMsgForActions?.let { target ->
        MessageActionsSheet(
            msgUi = target,
            isMine = target.message.senderId == currentUser.id,
            onReact = { emoji -> viewModel.toggleMessageReaction(target.message.id, emoji) },
            onReply = { replyingTo = target },
            onCopy = { copyTextToClipboard(context, "VibeGram Message", target.message.text) },
            onEdit = { editingMsg = target.message; editText = target.message.text },
            onForward = { forwardingMsg = target },
            onPin = { viewModel.togglePinMessage(convId, target.message.id, target.isPinned) },
            onDeleteForMe = { viewModel.deleteMessage(target.message.id, forEveryone = false) },
            onUnsend = { viewModel.deleteMessage(target.message.id, forEveryone = true) },
            onDismiss = { selectedMsgForActions = null },
        )
    }

    editingMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMsg = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().testTag("edit_message_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.editMessage(msg.id, editText) { ok -> if (ok) editingMsg = null }
                    },
                    enabled = editText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMsg = null }) { Text("Cancel") } },
        )
    }

    forwardingMsg?.let { target ->
        ForwardTargetDialog(
            users = shareableUsers,
            groups = groupConversations,
            onSelect = { targetId, isGrp -> viewModel.forwardMessage(target.message.id, targetId, isGrp) },
            onDismiss = { forwardingMsg = null },
        )
    }

    if (showSharePicker) {
        ShareInChatPickerDialog(
            posts = state.allPublicPosts + state.reels,
            profiles = shareableUsers,
            onSharePost = { post -> viewModel.sharePostToChat(otherUserId, post, isGroup) },
            onShareProfile = { profile -> viewModel.shareProfileToChat(otherUserId, profile, isGroup) },
            onDismiss = { showSharePicker = false },
        )
    }

    if (showGroupInfo && isGroup && conversation != null) {
        GroupInfoSheet(
            conversation = conversation,
            currentUser = currentUser,
            allCandidateUsers = shareableUsers,
            viewModel = viewModel,
            onLeftGroup = onBack,
            onOpenProfile = onOpenProfile,
            onDismiss = { showGroupInfo = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RichMessageBubble(
    msgUi: MessageUiModel,
    isMine: Boolean,
    isGroup: Boolean,
    isPlaying: Boolean,
    playbackProgress: Float,
    onLongPress: () -> Unit,
    onRetry: () -> Unit,
    onToggleVoice: () -> Unit,
    onOpenPost: (PostUiModel) -> Unit,
    onOpenProfile: (String) -> Unit,
    onReactionTap: (String) -> Unit,
) {
    val msg = msgUi.message
    val fgColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val bubbleColor = if (isMine) VeloCoral else MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        if (isGroup && !isMine && msgUi.sender != null) {
            Text(
                "@${msgUi.sender.username}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp,
            ),
            color = if (msg.isDeleted) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else bubbleColor,
            modifier = Modifier
                .widthIn(max = 290.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongPress),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (msg.isDeleted) {
                    Text(
                        "Message unsent",
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (msgUi.forwardedFrom != null) {
                        Text(
                            "Forwarded from @${msgUi.forwardedFrom.username}",
                            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                            color = fgColor.copy(alpha = 0.8f),
                        )
                    }
                    if (msgUi.replyTo != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(6.dp)) {
                                Text(
                                    "@${msgUi.replyToSender?.username ?: "Message"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = fgColor,
                                )
                                Text(
                                    msgUi.replyTo.text.ifBlank { msgUi.replyTo.mediaType },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fgColor.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    when (msg.mediaType) {
                        "VOICE" -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = onToggleVoice,
                                    modifier = Modifier.background(Color.Black.copy(alpha = 0.2f), CircleShape),
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                                        tint = fgColor,
                                    )
                                }
                                Column(modifier = Modifier.width(150.dp)) {
                                    LinearProgressIndicator(
                                        progress = { playbackProgress },
                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                        color = fgColor,
                                        trackColor = fgColor.copy(alpha = 0.3f),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        formatAudioDuration(msg.audioDurationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fgColor.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                        "POST_SHARE", "REEL_SHARE" -> {
                            val shared = msgUi.sharedPost
                            if (shared != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.18f),
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenPost(shared) },
                                ) {
                                    Column {
                                        MediaRenderer(
                                            mediaUri = shared.post.coverUri.ifBlank { shared.post.mediaUri },
                                            mediaType = if (shared.post.coverUri.isNotBlank()) "PHOTO" else shared.post.type,
                                            modifier = Modifier.fillMaxWidth().height(150.dp),
                                        )
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text("@${shared.author.username} · ${if (shared.post.type == "REEL") "Reel" else "Post"}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fgColor)
                                            if (shared.post.caption.isNotBlank()) {
                                                Text(shared.post.caption, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = fgColor.copy(alpha = 0.9f))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
                                    Text("Shared content unavailable due to privacy settings.", style = MaterialTheme.typography.bodySmall, color = fgColor.copy(alpha = 0.85f))
                                }
                            }
                        }
                        "PROFILE_SHARE" -> {
                            val prof = msgUi.sharedProfile
                            if (prof != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.16f),
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenProfile(prof.id) },
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(user = prof, size = 36.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text("@${prof.username}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fgColor)
                                            Text(prof.displayName, style = MaterialTheme.typography.labelSmall, color = fgColor.copy(alpha = 0.85f))
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (msg.mediaUri.isNotBlank()) {
                                MediaRenderer(
                                    mediaUri = msg.mediaUri,
                                    mediaType = msg.mediaType,
                                    modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)),
                                )
                            }
                        }
                    }

                    if (msg.text.isNotBlank() && msg.mediaType !in setOf("POST_SHARE", "REEL_SHARE", "PROFILE_SHARE")) {
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = fgColor)
                    }
                }

                // Meta row: time, edited, pin, delivery/seen/failed status
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (msgUi.isPinned) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = fgColor.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                    }
                    if (msg.editedAt > 0L) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = fgColor.copy(alpha = 0.72f))
                    }
                    Text(
                        SecurityUtils.formatRelativeTime(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = fgColor.copy(alpha = 0.78f),
                    )
                    if (isMine && !msg.isDeleted) {
                        when (msg.deliveryStatus) {
                            "SENDING" -> Icon(Icons.Rounded.Schedule, contentDescription = "Sending", tint = fgColor.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
                            "SENT" -> Icon(Icons.Rounded.Check, contentDescription = "Sent", tint = fgColor.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
                            "DELIVERED" -> Icon(Icons.Rounded.DoneAll, contentDescription = "Delivered", tint = fgColor.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
                            "SEEN" -> Icon(Icons.Rounded.DoneAll, contentDescription = "Seen", tint = Color(0xFF7DD3FC), modifier = Modifier.size(13.dp))
                            "FAILED" -> {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(onClick = onRetry)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = "Failed", tint = Color.Yellow, modifier = Modifier.size(13.dp))
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = Color.Yellow, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reactions chips below bubble
        if (msgUi.reactions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
            ) {
                msgUi.reactions.groupBy { it.first.emoji }.forEach { (emoji, list) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { onReactionTap(emoji) },
                    ) {
                        Text(
                            if (list.size > 1) "$emoji ${list.size}" else emoji,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}
