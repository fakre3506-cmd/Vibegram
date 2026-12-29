package com.example.ui.components

import android.content.Context
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ReelQualityMode
import com.example.data.ReelsRecommendationEngine
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.delay

/**
 * Full-screen 9:16 vertical Reel player with:
 * - Auto-play on active page, pause/resume on single tap, double-tap heart burst to like
 * - Sound mute/unmute synchronized with remembered preference
 * - Live playback progress bar and buffering / slow-network retry UI
 * - Adaptive quality URI selection (Auto metered-aware / Data Saver / HD) + auto fallback
 * - Immediate MediaPlayer/VideoView release when offscreen to keep memory usage low
 * - Watch duration & completion percentage callback for authentic views & recommendations
 */
@Composable
fun ReelVideoPlayer(
    mediaUri: String,
    thumbnailUri: String = "",
    lowQualityUri: String = "",
    qualityMode: ReelQualityMode = ReelQualityMode.AUTO,
    isActive: Boolean,
    isMuted: Boolean,
    contentDescription: String = "Reel video",
    onDoubleTapLike: () -> Unit = {},
    onWatchProgressReport: (watchDurationMs: Long, videoDurationMs: Long, rewatched: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isMeteredNetwork = remember(context, isActive, qualityMode) {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.isActiveNetworkMetered ?: false
        }.getOrDefault(false)
    }
    var forceLowQuality by remember(mediaUri, qualityMode) { mutableStateOf(false) }

    val resolvedUri = remember(mediaUri, lowQualityUri, qualityMode, isMeteredNetwork, forceLowQuality) {
        ReelsRecommendationEngine.resolveEffectiveReelUri(
            mediaUri = mediaUri,
            lowQualityUri = lowQualityUri,
            qualityMode = qualityMode,
            isMeteredNetwork = isMeteredNetwork,
            forceLowQuality = forceLowQuality,
        )
    }

    var isPlaying by remember(resolvedUri, isActive) { mutableStateOf(isActive) }
    var isBuffering by remember(resolvedUri) { mutableStateOf(isActive && resolvedUri.isNotBlank()) }
    var showSlowNetworkHint by remember(resolvedUri) { mutableStateOf(false) }
    var hasError by remember(resolvedUri) { mutableStateOf(false) }
    var retryToken by remember(resolvedUri) { mutableIntStateOf(0) }
    var progress by remember(resolvedUri) { mutableFloatStateOf(0f) }
    var durationMs by remember(resolvedUri) { mutableLongStateOf(15_000L) }
    var accumulatedWatchMs by remember(resolvedUri, isActive) { mutableLongStateOf(0L) }
    var loopCount by remember(resolvedUri, isActive) { mutableIntStateOf(0) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var showPauseIndicator by remember { mutableStateOf(false) }

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    // Surface a slow-internet hint after 6s of continuous buffering on the active Reel
    LaunchedEffect(isActive, isBuffering, hasError, resolvedUri, retryToken) {
        showSlowNetworkHint = false
        if (isActive && isBuffering && !hasError && resolvedUri.isNotBlank()) {
            delay(6_000L)
            if (isBuffering && !hasError) {
                showSlowNetworkHint = true
            }
        }
    }

    LaunchedEffect(isActive) {
        isPlaying = isActive
        if (!isActive) {
            videoViewRef?.pause()
            if (accumulatedWatchMs > 0L) {
                onWatchProgressReport(accumulatedWatchMs, durationMs, loopCount > 0)
                accumulatedWatchMs = 0L
                loopCount = 0
            }
        } else {
            runCatching { videoViewRef?.start() }
        }
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650)
            showHeartBurst = false
        }
    }

    LaunchedEffect(showPauseIndicator) {
        if (showPauseIndicator) {
            delay(700)
            showPauseIndicator = false
        }
    }

    // Track authentic playback progress & watch duration every 250ms while actively playing
    LaunchedEffect(isActive, isPlaying, hasError, resolvedUri, retryToken) {
        while (isActive && isPlaying && !hasError && resolvedUri.isNotBlank()) {
            delay(250)
            val vv = videoViewRef
            if (vv != null && vv.isPlaying) {
                val dur = vv.duration.toLong().coerceAtLeast(1_000L)
                val pos = vv.currentPosition.toLong().coerceAtLeast(0L)
                durationMs = dur
                val newProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                if (newProgress + 0.3f < progress && progress > 0.7f) {
                    loopCount += 1
                }
                progress = newProgress
                accumulatedWatchMs += 250L
            }
        }
    }

    DisposableEffect(resolvedUri) {
        onDispose {
            if (accumulatedWatchMs > 0L) {
                onWatchProgressReport(accumulatedWatchMs, durationMs, loopCount > 0)
                accumulatedWatchMs = 0L
            }
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(isActive, resolvedUri) {
                detectTapGestures(
                    onTap = {
                        isPlaying = !isPlaying
                        showPauseIndicator = true
                    },
                    onDoubleTap = {
                        showHeartBurst = true
                        onDoubleTapLike()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // Poster / thumbnail backdrop (prevents black flash while preparing or on slow connections)
        if (thumbnailUri.isNotBlank()) {
            AsyncImage(
                model = thumbnailUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (resolvedUri.isNotBlank() && !hasError) {
            androidx.compose.runtime.key(resolvedUri, retryToken) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(resolvedUri))
                            setOnPreparedListener { mp ->
                                mediaPlayerRef = mp
                                mp.isLooping = true
                                val vol = if (isMuted) 0f else 1f
                                mp.setVolume(vol, vol)
                                durationMs = mp.duration.toLong().coerceAtLeast(1_000L)
                                isBuffering = false
                                hasError = false
                                if (isActive && isPlaying) start() else seekTo(1)
                            }
                            setOnInfoListener { _, what, _ ->
                                when (what) {
                                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                                    MediaPlayer.MEDIA_INFO_BUFFERING_END,
                                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> isBuffering = false
                                }
                                false
                            }
                            setOnErrorListener { _, _, _ ->
                                if (!forceLowQuality && lowQualityUri.isNotBlank() && resolvedUri != lowQualityUri) {
                                    forceLowQuality = true
                                    isBuffering = true
                                    hasError = false
                                } else {
                                    isBuffering = false
                                    hasError = true
                                }
                                true
                            }
                            videoViewRef = this
                        }
                    },
                    update = { view ->
                        if (isActive && isPlaying && !view.isPlaying && !isBuffering && !hasError) {
                            runCatching { view.start() }
                        } else if ((!isActive || !isPlaying) && view.isPlaying) {
                            runCatching { view.pause() }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else if (resolvedUri.isBlank() && thumbnailUri.isBlank()) {
            AsyncImage(
                model = R.drawable.img_empty_feed,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Slow-network / Buffering spinner
        if (isBuffering && !hasError) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    color = VeloCoral,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp),
                )
                if (qualityMode == ReelQualityMode.DATA_SAVER || forceLowQuality) {
                    Spacer(Modifier.height(6.dp))
                    Text("Data Saver mode", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                } else if (showSlowNetworkHint) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Slow connection detected",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                            if (lowQualityUri.isNotBlank() && resolvedUri != lowQualityUri) {
                                TextButton(
                                    onClick = {
                                        forceLowQuality = true
                                        isBuffering = true
                                        showSlowNetworkHint = false
                                    },
                                    colors = ButtonDefaults.textButtonColors(contentColor = VeloCoral),
                                ) {
                                    Text("Switch to Data Saver")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Failed video request UI with Retry
        if (hasError) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier.padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(30.dp))
                    Text(
                        text = if (thumbnailUri.isNotBlank()) "Video unavailable · showing preview" else "Unable to play video",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                    TextButton(
                        onClick = {
                            hasError = false
                            isBuffering = true
                            retryToken += 1
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = VeloCoral),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Retry")
                    }
                }
            }
        }

        // Tap Pause / Play indicator
        AnimatedVisibility(
            visible = showPauseIndicator && !hasError,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPlaying) "Playing" else "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(spring(dampingRatio = 0.45f)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = VeloCoral,
                modifier = Modifier.size(96.dp),
            )
        }

        // Thin live progress bar along bottom edge
        if (resolvedUri.isNotBlank() && !hasError) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = VeloCoral,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                )
            }
        }
    }
}
