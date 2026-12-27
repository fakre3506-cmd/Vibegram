package com.example.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.LicensedMusicCatalog
import com.example.data.SecurityUtils
import com.example.data.StoryEntity
import com.example.data.StoryHighlightUiModel
import com.example.data.StoryMusicPreviewPlayer
import com.example.data.StoryOverlays
import com.example.data.StoryUiModel
import com.example.data.UserEntity
import com.example.ui.theme.VeloCoral
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerDialog(
    stories: List<StoryUiModel>,
    currentUser: UserEntity,
    highlightTitle: String? = null,
    myHighlights: List<StoryHighlightUiModel> = emptyList(),
    shareableUsers: List<UserEntity> = emptyList(),
    onDismiss: () -> Unit,
    onStoryViewed: (String) -> Unit,
    onToggleLike: (StoryEntity) -> Unit = {},
    onReactOrReply: (StoryEntity, String, String) -> Unit,
    onShareToChat: (String, StoryUiModel) -> Unit = { _, _ -> },
    onAddToHighlight: (String, String) -> Unit = { _, _ -> },
    onDeleteStory: (String) -> Unit,
    onReportStory: (String) -> Unit,
    onOpenChat: (String) -> Unit = {},
    onUserClick: (String) -> Unit,
) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val musicPlayer = remember { StoryMusicPreviewPlayer() }

    var currentIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val current = stories[safeIndex]
    val isOwn = current.author.id == currentUser.id
    val overlays = remember(current.story.overlaysJson) { StoryOverlays.fromJson(current.story.overlaysJson) }
    val durationMs = remember(current.story.id, current.mediaItems) {
        current.mediaItems.firstOrNull()?.durationMs?.coerceIn(4500L, 15_000L) ?: 6500L
    }

    var showViewersSheet by remember { mutableStateOf(false) }
    var showHighlightPicker by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isPressPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val progress = remember(safeIndex) { Animatable(0f) }
    val isPaused = showViewersSheet || showHighlightPicker || showShareSheet || showDeleteConfirm || isPressPaused

    DisposableEffect(Unit) {
        onDispose { musicPlayer.stop() }
    }

    LaunchedEffect(current.story.id) {
        onStoryViewed(current.story.id)
    }

    // Play/stop licensed music synced to pause & mute
    LaunchedEffect(current.story.id, current.story.musicTrackId, isPaused, isMuted) {
        val track = LicensedMusicCatalog.findById(current.story.musicTrackId)
        if (track != null && !isPaused && !isMuted) {
            musicPlayer.start(scope, track, current.story.musicStartMs, current.story.musicVolume)
        } else {
            musicPlayer.stop()
        }
    }

    LaunchedEffect(safeIndex, isPaused, durationMs) {
        if (!isPaused) {
            val remaining = (1f - progress.value).coerceIn(0f, 1f)
            val remainingMs = (durationMs * remaining).toInt().coerceAtLeast(100)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
            )
            if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1 else onDismiss()
        } else {
            progress.stop()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffsetY > 220f) onDismiss()
                            else dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0 || dragOffsetY > 0) {
                                dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                            }
                        },
                    )
                },
        ) {
            // Media Background
            StoryBackdrop(
                backgroundColorHex = current.story.backgroundColorHex,
                modifier = Modifier.fillMaxSize(),
            )

            when (current.story.mediaType) {
                "VIDEO" -> if (current.story.mediaUri.isNotBlank()) {
                    var videoViewRef by remember(current.story.id) { mutableStateOf<VideoView?>(null) }
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.parse(current.story.mediaUri))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    if (!isPaused) start()
                                }
                                videoViewRef = this
                            }
                        },
                        update = { vv ->
                            if (isPaused) {
                                if (vv.isPlaying) vv.pause()
                            } else {
                                if (!vv.isPlaying) vv.start()
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    DisposableEffect(current.story.id) {
                        onDispose {
                            runCatching { videoViewRef?.stopPlayback() }
                        }
                    }
                }
                "PHOTO" -> if (current.story.mediaUri.isNotBlank()) {
                    AsyncImage(
                        model = current.story.mediaUri,
                        contentDescription = "Story by ${current.author.username}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> { /* TEXT story uses StoryBackdrop + StoryOverlaysLayer */ }
            }

            // Text, Sticker, Emoji & Drawing Overlays
            StoryOverlaysLayer(overlays = overlays, editable = false)

            // Tap zones: left = previous, right = next, press-and-hold = pause
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(safeIndex, stories.size) {
                        detectTapGestures(
                            onPress = {
                                isPressPaused = true
                                tryAwaitRelease()
                                isPressPaused = false
                            },
                            onTap = { offset ->
                                if (offset.x < size.width * 0.33f) {
                                    if (safeIndex > 0) currentIndex = safeIndex - 1
                                } else {
                                    if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1 else onDismiss()
                                }
                            },
                        )
                    },
            )

            // Top gradient + Progress Bars + Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val p = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> progress.value
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { p },
                            modifier = Modifier.weight(1f).height(3.dp).clip(CircleShape),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.35f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(
                        user = current.author,
                        size = 38.dp,
                        onClick = { onDismiss(); onUserClick(current.author.id) },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = highlightTitle?.takeIf { it.isNotBlank() } ?: current.author.username,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (current.author.isVerified) VerifiedBadge(size = 14.dp)
                            if (current.isCloseFriendStory) {
                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFF00C896)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                        Text(" CF", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        val metaLine = if (!highlightTitle.isNullOrBlank()) {
                            "@${current.author.username} · ${SecurityUtils.formatRelativeTime(current.story.createdAt)}"
                        } else {
                            "${SecurityUtils.formatRelativeTime(current.story.createdAt)} · ${SecurityUtils.remainingStoryHours(current.story.expiresAt)}"
                        }
                        Text(metaLine, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }

                    if (current.story.mediaType == "VIDEO" || current.story.musicTrackId.isNotBlank()) {
                        IconButton(onClick = { isMuted = !isMuted }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Unmute story audio" else "Mute story audio",
                                tint = Color.White,
                            )
                        }
                    }

                    if (isOwn || currentUser.isAdmin) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete story", tint = Color.White)
                        }
                    } else {
                        IconButton(onClick = { onReportStory(current.story.id) }) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Report story", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close story", tint = Color.White)
                    }
                }

                if (current.story.musicTitle.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(14.dp))
                            Text(
                                "${current.story.musicTitle} · ${current.story.musicArtist.ifBlank { "VibeGram" }}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Bottom Caption & Interactions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))))
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (current.story.caption.isNotBlank()) {
                    Text(
                        text = current.story.caption,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (isOwn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { showViewersSheet = true }
                                .testTag("story_viewers_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${current.viewers.size} views · ${current.likesCount} likes",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (myHighlights.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showHighlightPicker = true },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(48.dp).testTag("story_add_to_highlight_button"),
                            ) {
                                Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Highlight", color = Color.White)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("🔥", "👏", "😂", "😍", "😮").forEach { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { onReactOrReply(current.story, emoji, "") },
                            ) {
                                Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 20.sp) }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onToggleLike(current.story) }, modifier = Modifier.testTag("story_like_button")) {
                            Icon(
                                imageVector = if (current.isLikedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like story",
                                tint = if (current.isLikedByMe) VeloCoral else Color.White,
                            )
                        }
                        if (current.story.allowSharing) {
                            IconButton(onClick = { showShareSheet = true }, modifier = Modifier.testTag("story_share_button")) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share story", tint = Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (current.canReply) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = replyText,
                                onValueChange = { replyText = it },
                                placeholder = { Text("Reply to story…", color = Color.White.copy(alpha = 0.7f)) },
                                shape = RoundedCornerShape(24.dp),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = VeloCoral,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                                ),
                                modifier = Modifier.weight(1f).testTag("story_reply_input"),
                            )
                            IconButton(
                                onClick = {
                                    if (replyText.isNotBlank()) {
                                        onReactOrReply(current.story, "💬", replyText)
                                        replyText = ""
                                    }
                                },
                                enabled = replyText.isNotBlank(),
                                modifier = Modifier.testTag("story_reply_send_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send story reply", tint = VeloCoral)
                            }
                            IconButton(onClick = { onDismiss(); onOpenChat(current.author.id) }) {
                                Icon(Icons.Rounded.MailOutline, contentDescription = "Message creator", tint = Color.White)
                            }
                        }
                    } else {
                        Text(
                            "Replies are limited by @${current.author.username}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this story?") },
            text = { Text("This story will be permanently removed from your active stories, archive, and highlights.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteStory(current.story.id)
                        if (stories.size <= 1) onDismiss()
                        else currentIndex = safeIndex.coerceAtMost(stories.size - 2)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }

    // Owner-Only Viewer List, Likes, Reactions & Replies Sheet
    if (showViewersSheet && isOwn) {
        ModalBottomSheet(onDismissRequest = { showViewersSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text("Story Activity (${current.viewers.size} unique views)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (current.viewers.isEmpty() && current.reactions.isEmpty() && current.replies.isEmpty()) {
                    Text(
                        "No views, likes, or replies yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(current.replies, key = { "rep_${it.first.id}" }) { (reply, sender) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = sender, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("@${sender.username}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Replied: ${reply.text}", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { showViewersSheet = false; onDismiss(); onOpenChat(sender.id) }) {
                                    Text("Chat")
                                }
                            }
                        }
                        items(current.reactions, key = { "rx_${it.first.id}" }) { (reaction, sender) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = sender, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("@${sender.username}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        reaction.replyText.ifBlank { "Reacted ${reaction.reaction}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(reaction.reaction, fontSize = 20.sp)
                            }
                        }
                        items(current.viewers, key = { "vw_${it.id}" }) { viewer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showViewersSheet = false
                                        onDismiss()
                                        onUserClick(viewer.id)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = viewer, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("@${viewer.username}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(viewer.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Add to Highlight Picker
    if (showHighlightPicker && isOwn) {
        AlertDialog(
            onDismissRequest = { showHighlightPicker = false },
            title = { Text("Add to Highlight") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    myHighlights.forEach { hl ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onAddToHighlight(hl.highlight.id, current.story.id)
                                    showHighlightPicker = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(hl.highlight.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("${hl.stories.size} items", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHighlightPicker = false }) { Text("Close") } },
        )
    }

    // Share Story Sheet
    if (showShareSheet && current.story.allowSharing) {
        val link = "https://vibegram.app/s/${current.story.id}"
        ModalBottomSheet(onDismissRequest = { showShareSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Share Story", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            copyTextToClipboard(context, "VibeGram Story Link", link)
                            showShareSheet = false
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Copy link") }
                    Button(
                        onClick = {
                            shareContentIntent(context, "Check out @${current.author.username}'s story on VibeGram!\n$link")
                            showShareSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Share via…") }
                }
                if (shareableUsers.isNotEmpty()) {
                    HorizontalDivider()
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(shareableUsers, key = { it.id }) { u ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = u, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("@${u.username}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Button(
                                    onClick = {
                                        onShareToChat(u.id, current)
                                        showShareSheet = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                                    modifier = Modifier.height(48.dp),
                                ) { Text("Send") }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
