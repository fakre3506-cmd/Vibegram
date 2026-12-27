package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.UserEntity
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.SyneFontFamily
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import com.example.ui.theme.VeloTeal
import com.example.ui.theme.VerifiedBlue

fun shareContentIntent(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share via"))
}

@Composable
fun VeloWordmark(
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 26f,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    showIcon: Boolean = true,
) {
    val iconSize = (fontSizeSp * 1.18f).dp.coerceIn(26.dp, 46.dp)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showIcon) {
            AsyncImage(
                model = R.drawable.vibegram_launcher_fg,
                contentDescription = "VibeGram logo",
                placeholder = if (LocalInspectionMode.current) painterResource(R.drawable.vibegram_launcher_fg) else null,
                error = painterResource(R.drawable.vibegram_launcher_fg),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape((iconSize * 0.28f)))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(VeloCoral, VeloAmber)),
                        shape = RoundedCornerShape((iconSize * 0.28f)),
                    ),
            )
        }
        Text(
            text = "VibeGram",
            fontFamily = SyneFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSizeSp.sp,
            letterSpacing = (-0.6).sp,
            color = textColor,
        )
    }
}

@Composable
fun UserAvatar(
    user: UserEntity?,
    size: Dp = 44.dp,
    showStoryRing: Boolean = false,
    storySeen: Boolean = false,
    isCloseFriends: Boolean = false,
    showOnlineBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_avatar_default)
    } else null

    val ringBrush = when {
        showStoryRing && !storySeen && isCloseFriends -> Brush.sweepGradient(listOf(Color(0xFF00C896), Color(0xFF10B981), Color(0xFF34D399), Color(0xFF00C896)))
        showStoryRing && !storySeen -> Brush.sweepGradient(listOf(VeloCoral, VeloAmber, Color(0xFFFF3D71), VeloCoral))
        showStoryRing && storySeen -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outlineVariant)
        )
        else -> null
    }

    val clickableModifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier

    Box(
        modifier = clickableModifier.size(if (showStoryRing) size + 8.dp else size),
        contentAlignment = Alignment.Center,
    ) {
        if (ringBrush != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 2.5.dp, brush = ringBrush, shape = CircleShape)
            )
        }
        val avatarModel: Any = if (!user?.avatarUri.isNullOrBlank()) {
            user!!.avatarUri
        } else {
            R.drawable.img_avatar_default
        }
        AsyncImage(
            model = avatarModel,
            contentDescription = user?.displayName?.let { "$it avatar" } ?: "User avatar",
            placeholder = previewPainter,
            error = painterResource(R.drawable.img_avatar_default),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        if (showOnlineBadge && user != null && user.isOnline && user.showOnlineStatus) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size * 0.28f).coerceAtLeast(10.dp))
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(StatusOnline)
            )
        }
    }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "Verified account",
        tint = VerifiedBlue,
        modifier = modifier.size(size),
    )
}

@Composable
fun CaptionWithHashtags(
    username: String?,
    caption: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val accentColor = MaterialTheme.colorScheme.secondary
    val baseColor = MaterialTheme.colorScheme.onSurface
    val annotated = remember(username, caption, accentColor, baseColor) {
        buildAnnotatedString {
            if (!username.isNullOrBlank()) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                    append(username)
                    append("  ")
                }
            }
            val words = caption.split(" ")
            words.forEachIndexed { idx, word ->
                if (word.startsWith("#") && word.length > 1 || word.startsWith("@") && word.length > 1) {
                    withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.SemiBold)) {
                        append(word)
                    }
                } else {
                    withStyle(SpanStyle(color = baseColor)) {
                        append(word)
                    }
                }
                if (idx < words.lastIndex) append(" ")
            }
        }
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun MediaRenderer(
    mediaUri: String,
    mediaType: String,
    modifier: Modifier = Modifier,
    contentDescription: String = "Media content",
    autoPlayVideo: Boolean = false,
) {
    val isVideo = mediaType == "VIDEO" || mediaType == "REEL"
    var isPlaying by remember(mediaUri, autoPlayVideo) { mutableStateOf(autoPlayVideo) }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.Center,
    ) {
        if (isVideo && mediaUri.isNotBlank()) {
            var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(mediaUri))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            if (autoPlayVideo) {
                                start()
                                isPlaying = true
                            } else {
                                seekTo(1)
                            }
                        }
                        setOnErrorListener { _, _, _ -> true }
                        videoViewRef = this
                    }
                },
                update = { view ->
                    if (isPlaying && !view.isPlaying) {
                        view.start()
                    } else if (!isPlaying && view.isPlaying) {
                        view.pause()
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        isPlaying = !isPlaying
                    },
            )
            DisposableEffect(mediaUri) {
                onDispose {
                    videoViewRef?.stopPlayback()
                }
            }
            if (!isPlaying) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (mediaType == "REEL") "REEL" else "VIDEO",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        } else {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_empty_feed)
            } else null
            AsyncImage(
                model = mediaUri.ifBlank { R.drawable.img_empty_feed },
                contentDescription = contentDescription,
                placeholder = previewPainter,
                error = painterResource(R.drawable.img_empty_feed),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_feed)
    } else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = R.drawable.img_empty_feed,
            contentDescription = title,
            placeholder = previewPainter,
            error = painterResource(R.drawable.img_empty_feed),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(170.dp)
                .clip(RoundedCornerShape(22.dp)),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_action"),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ReportDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val reasons = listOf(
        "Spam or misleading",
        "Harassment or hate speech",
        "Inappropriate media",
        "Impersonation",
        "Scam or fraud",
    )
    var selected by remember { mutableStateOf(reasons.first()) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selected = reason }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == reason, onClick = { selected = reason })
                        Spacer(Modifier.width(6.dp))
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Extra details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val full = if (notes.isBlank()) selected else "$selected: ${notes.trim()}"
                    onSubmit(full)
                    onDismiss()
                },
                modifier = Modifier.testTag("submit_report_button"),
            ) { Text("Submit Report") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
