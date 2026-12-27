package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.StoryAudience
import com.example.data.StoryDraft
import com.example.data.StoryDrawPath
import com.example.data.StoryDrawPoint
import com.example.data.StoryReplyPermission
import com.example.data.StoryStickerOverlay
import com.example.data.StoryTextOverlay
import com.example.ui.VeloViewModel
import com.example.ui.components.MediaRenderer
import com.example.ui.components.StoryBackdrop
import com.example.ui.components.StoryMusicPickerSheet
import com.example.ui.components.StoryOverlaysLayer
import com.example.ui.components.parseHexColorSafe
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.launch
import java.io.File

private val StoryPaletteHexes = listOf(
    "#161B26", "#050608", "#FF5733", "#D9385A", "#7B2CBF", "#1D4ED8", "#0F766E", "#1F2937",
)

private val TextColorHexes = listOf(
    "#FFFFFF", "#000000", "#FF5733", "#FFB703", "#00C896", "#38BDF8", "#F472B6", "#A78BFA",
)

private val StoryEmojis = listOf("🔥", "❤️", "✨", "😍", "🎉", "😂", "👏", "💯", "🌙", "☕", "🎶", "🚀")
private val StoryTagStickers = listOf("NEW POST", "GOOD VIBES", "LIVE NOW", "MOOD", "CHECK IN", "VIBEGRAM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryEditorScreen(
    viewModel: VeloViewModel,
    isPrivateAccount: Boolean,
    defaultReplyPermission: StoryReplyPermission,
    onPublished: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadError by viewModel.uploadError.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val initialAudience = if (isPrivateAccount) StoryAudience.FOLLOWERS else StoryAudience.EVERYONE
    val slides = remember {
        mutableStateListOf(
            StoryDraft(
                mediaType = "TEXT",
                backgroundColorHex = "#161B26",
                audience = initialAudience,
                replyPermission = defaultReplyPermission,
            )
        )
    }
    var activeIndex by remember { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, slides.lastIndex)
    val active = slides[safeIndex]

    var isDrawing by remember { mutableStateOf(false) }
    var drawColorHex by remember { mutableStateOf("#FF5733") }
    var drawWidth by remember { mutableFloatStateOf(12f) }
    var currentStroke by remember { mutableStateOf<List<StoryDrawPoint>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    var showTextDialog by remember { mutableStateOf(false) }
    var showStickerSheet by remember { mutableStateOf(false) }
    var showMusicSheet by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showCropSheet by remember { mutableStateOf(false) }
    var showCaptionDialog by remember { mutableStateOf(false) }
    var isPreviewMode by remember { mutableStateOf(false) }
    var isPickingMedia by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraIsVideo by remember { mutableStateOf(false) }

    fun updateActive(transform: (StoryDraft) -> StoryDraft) {
        if (safeIndex in slides.indices) {
            slides[safeIndex] = transform(slides[safeIndex])
        }
    }

    fun appendPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            isPickingMedia = true
            localError = null
            val added = mutableListOf<StoryDraft>()
            uris.forEach { uri ->
                viewModel.persistMediaDetailed(uri)
                    .onSuccess { res ->
                        added.add(
                            StoryDraft(
                                mediaUri = res.uri,
                                coverUri = res.coverUri,
                                mediaType = res.mediaType,
                                mimeType = res.mimeType,
                                width = res.width,
                                height = res.height,
                                fileSizeBytes = res.fileSizeBytes,
                                audience = active.audience,
                                replyPermission = active.replyPermission,
                                allowSharing = active.allowSharing,
                            )
                        )
                    }
                    .onFailure { localError = it.message ?: "Unable to load selected media." }
            }
            if (added.isNotEmpty()) {
                val replaceBlankText = slides.size == 1 &&
                    slides[0].mediaType == "TEXT" &&
                    slides[0].caption.isBlank() &&
                    slides[0].overlays.isEmpty
                if (replaceBlankText) slides.clear()
                slides.addAll(added)
                activeIndex = slides.lastIndex
            }
            isPickingMedia = false
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris -> appendPickedUris(uris) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) appendPickedUris(listOf(uri)) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) appendPickedUris(listOf(uri))
        pendingCameraUri = null
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) appendPickedUris(listOf(uri))
        pendingCameraUri = null
    }

    fun launchCameraInternal(isVideo: Boolean) {
        runCatching {
            val dir = File(context.cacheDir, "story_camera").apply { mkdirs() }
            val ext = if (isVideo) "mp4" else "jpg"
            val file = File(dir, "capture_${System.currentTimeMillis()}.$ext")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            if (isVideo) captureVideoLauncher.launch(uri) else takePictureLauncher.launch(uri)
        }.onFailure {
            localError = "Camera is unavailable on this device. Try selecting from Gallery."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraInternal(pendingCameraIsVideo)
        } else {
            localError = "Camera permission is needed to capture stories. You can still pick photos or videos from your Gallery."
        }
    }

    fun launchCamera(isVideo: Boolean) {
        pendingCameraIsVideo = isVideo
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            launchCameraInternal(isVideo)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun publishAll() {
        val invalid = slides.any { it.mediaType == "TEXT" && it.caption.isBlank() && it.overlays.texts.isEmpty() }
        if (invalid) {
            localError = "Add text or media to every story slide before posting."
            return
        }
        localError = null
        viewModel.publishStoriesBatch(slides.toList()) {
            onPublished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Vertical 9:16 Story Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it },
        ) {
            StoryBackdrop(
                backgroundColorHex = active.backgroundColorHex,
                modifier = Modifier.fillMaxSize(),
            )
            if (active.mediaType != "TEXT" && active.mediaUri.isNotBlank()) {
                MediaRenderer(
                    mediaUri = active.mediaUri,
                    mediaType = active.mediaType,
                    autoPlayVideo = active.mediaType == "VIDEO",
                    contentDescription = "Story preview",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = active.editParams.rotationDegrees.toFloat()
                            scaleX = active.editParams.zoom
                            scaleY = active.editParams.zoom
                        },
                )
            }
            StoryOverlaysLayer(
                overlays = active.overlays,
                editable = !isDrawing && !isPreviewMode,
                onMoveText = { id, nx, ny ->
                    updateActive { d ->
                        d.copy(
                            overlays = d.overlays.copy(
                                texts = d.overlays.texts.map { if (it.id == id) it.copy(xFraction = nx, yFraction = ny) else it }
                            )
                        )
                    }
                },
                onMoveSticker = { id, nx, ny ->
                    updateActive { d ->
                        d.copy(
                            overlays = d.overlays.copy(
                                stickers = d.overlays.stickers.map { if (it.id == id) it.copy(xFraction = nx, yFraction = ny) else it }
                            )
                        )
                    }
                },
            )

            // Active drawing capture layer
            if (isDrawing && !isPreviewMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(drawColorHex, drawWidth, canvasSize) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val pt = StoryDrawPoint(
                                        xFraction = (offset.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        yFraction = (offset.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    )
                                    currentStroke = listOf(pt)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val pt = StoryDrawPoint(
                                        xFraction = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        yFraction = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    )
                                    currentStroke = currentStroke + pt
                                },
                                onDragEnd = {
                                    if (currentStroke.isNotEmpty()) {
                                        val finished = StoryDrawPath(drawColorHex, drawWidth, currentStroke)
                                        updateActive { d ->
                                            d.copy(overlays = d.overlays.copy(paths = d.overlays.paths + finished))
                                        }
                                        currentStroke = emptyList()
                                    }
                                },
                            )
                        },
                )
            }

            // Music Pill Badge on canvas
            if (active.musicTitle.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 60.dp)
                        .clickable(enabled = !isPreviewMode) { showMusicSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(16.dp))
                        Text(
                            "${active.musicTitle} · ${(active.musicVolume * 100).toInt()}%",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Top Bar Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close story editor", tint = Color.White)
            }

            if (isPreviewMode) {
                Button(
                    onClick = { isPreviewMode = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.65f), contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp),
                ) { Text("Exit Preview") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showTextDialog = true }, modifier = Modifier.testTag("story_tool_text")) {
                        Icon(Icons.Rounded.TextFields, contentDescription = "Add text", tint = Color.White)
                    }
                    IconButton(onClick = { showStickerSheet = true }, modifier = Modifier.testTag("story_tool_sticker")) {
                        Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Add emoji or sticker", tint = Color.White)
                    }
                    IconButton(
                        onClick = { isDrawing = !isDrawing },
                        modifier = Modifier.testTag("story_tool_draw"),
                    ) {
                        Icon(
                            Icons.Rounded.Brush,
                            contentDescription = "Draw on story",
                            tint = if (isDrawing) VeloCoral else Color.White,
                        )
                    }
                    IconButton(onClick = { showMusicSheet = true }, modifier = Modifier.testTag("story_tool_music")) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = "Add music",
                            tint = if (active.musicTrackId.isNotBlank()) VeloCoral else Color.White,
                        )
                    }
                    if (active.mediaType == "PHOTO") {
                        IconButton(onClick = { showCropSheet = true }) {
                            Icon(Icons.Rounded.Crop, contentDescription = "Crop or rotate photo", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = {
                            val nextIdx = (StoryPaletteHexes.indexOf(active.backgroundColorHex) + 1) % StoryPaletteHexes.size
                            updateActive { it.copy(backgroundColorHex = StoryPaletteHexes[nextIdx]) }
                        },
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Change background color", tint = Color.White)
                    }
                }
            }
        }

        // Drawing Bar when active
        if (isDrawing && !isPreviewMode) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp),
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextColorHexes.take(6).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColorSafe(hex, Color.White))
                                .border(if (drawColorHex == hex) 2.5.dp else 1.dp, Color.White, CircleShape)
                                .clickable { drawColorHex = hex },
                        )
                    }
                    IconButton(
                        onClick = {
                            updateActive { d ->
                                d.copy(overlays = d.overlays.copy(paths = d.overlays.paths.dropLast(1)))
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo drawing", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            updateActive { d -> d.copy(overlays = d.overlays.copy(paths = emptyList())) }
                        },
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear drawings", tint = Color.White)
                    }
                    TextButton(onClick = { isDrawing = false }) {
                        Text("Done", color = VeloCoral, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Bottom Dock: Media sources, slides strip, preview, privacy, Publish
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.76f))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (uploadError ?: localError)?.let { err ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { localError = null; viewModel.clearUploadError() }) {
                            Text("OK")
                        }
                    }
                }
            }

            if (isBusy || isPickingMedia) {
                LinearProgressIndicator(
                    progress = { if (isBusy) uploadProgress else 0.6f },
                    color = VeloCoral,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!isPreviewMode) {
                // Multi-story slides strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(slides) { idx, slide ->
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = 58.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(parseHexColorSafe(slide.backgroundColorHex))
                                .border(
                                    width = if (idx == safeIndex) 2.dp else 1.dp,
                                    color = if (idx == safeIndex) VeloCoral else Color.White.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { activeIndex = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (slide.mediaUri.isNotBlank()) {
                                AsyncImage(
                                    model = slide.coverUri.ifBlank { slide.mediaUri },
                                    contentDescription = "Story slide ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text("Aa", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            if (slides.size > 1) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clickable {
                                            slides.removeAt(idx)
                                            activeIndex = activeIndex.coerceAtMost(slides.lastIndex)
                                        },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove slide", tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(width = 44.dp, height = 58.dp)
                                .clickable {
                                    slides.add(
                                        StoryDraft(
                                            mediaType = "TEXT",
                                            backgroundColorHex = StoryPaletteHexes[(slides.size) % StoryPaletteHexes.size],
                                            audience = active.audience,
                                            replyPermission = active.replyPermission,
                                        )
                                    )
                                    activeIndex = slides.lastIndex
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add text slide", tint = Color.White)
                            }
                        }
                    }
                }

                // Media source shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Photos") },
                        modifier = Modifier.height(48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Video") },
                        modifier = Modifier.height(48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { launchCamera(false) },
                        leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Camera") },
                        modifier = Modifier.height(48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { launchCamera(true) },
                        leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Rec Video") },
                        modifier = Modifier.height(48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showCaptionDialog = true },
                        label = { Text(if (active.caption.isBlank()) "Caption" else "Edit Caption") },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            // Bottom Action Bar: Privacy | Preview | Share Story
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val audIcon = when (active.audience) {
                    StoryAudience.EVERYONE -> Icons.Rounded.Public
                    StoryAudience.FOLLOWERS -> Icons.Rounded.Group
                    StoryAudience.CLOSE_FRIENDS -> Icons.Rounded.Star
                }
                OutlinedButton(
                    onClick = { showPrivacySheet = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("story_privacy_button"),
                ) {
                    Icon(
                        audIcon,
                        contentDescription = null,
                        tint = if (active.audience == StoryAudience.CLOSE_FRIENDS) Color(0xFF00C896) else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(active.audience.label, color = Color.White, maxLines = 1)
                }
                IconButton(onClick = { isPreviewMode = !isPreviewMode }) {
                    Icon(Icons.Rounded.Visibility, contentDescription = "Preview story", tint = if (isPreviewMode) VeloCoral else Color.White)
                }
                Button(
                    onClick = { publishAll() },
                    enabled = !isBusy && !isPickingMedia,
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("publish_story_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            if (slides.size > 1) "Share ${slides.size} Stories" else "Share Story",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    // Add Text Overlay Dialog
    if (showTextDialog) {
        var textInput by remember { mutableStateOf("") }
        var colorHex by remember { mutableStateOf("#FFFFFF") }
        var sizeSp by remember { mutableFloatStateOf(26f) }
        var withBg by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Story Text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it.take(120) },
                        label = { Text("Text (supports @mentions)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("story_text_overlay_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextColorHexes.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColorSafe(hex, Color.White))
                                    .border(if (colorHex == hex) 2.5.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { colorHex = hex },
                            )
                        }
                    }
                    Text("Size: ${sizeSp.toInt()}sp", style = MaterialTheme.typography.labelMedium)
                    Slider(value = sizeSp, onValueChange = { sizeSp = it }, valueRange = 16f..46f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Background pill", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = withBg, onCheckedChange = { withBg = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            val overlay = StoryTextOverlay(
                                text = textInput.trim(),
                                colorHex = colorHex,
                                sizeSp = sizeSp,
                                hasBackground = withBg,
                            )
                            updateActive { d -> d.copy(overlays = d.overlays.copy(texts = d.overlays.texts + overlay)) }
                        }
                        showTextDialog = false
                    },
                    enabled = textInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancel") } },
        )
    }

    // Caption Dialog
    if (showCaptionDialog) {
        var cap by remember(active.id) { mutableStateOf(active.caption) }
        AlertDialog(
            onDismissRequest = { showCaptionDialog = false },
            title = { Text("Story Caption") },
            text = {
                OutlinedTextField(
                    value = cap,
                    onValueChange = { cap = it.take(240) },
                    label = { Text("Caption (#hashtags & @mentions)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        updateActive { it.copy(caption = cap) }
                        showCaptionDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCaptionDialog = false }) { Text("Cancel") } },
        )
    }

    // Stickers & Emojis Sheet
    if (showStickerSheet) {
        ModalBottomSheet(onDismissRequest = { showStickerSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Emojis & Stickers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(StoryEmojis) { _, emoji ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(52.dp).clickable {
                                updateActive { d ->
                                    d.copy(overlays = d.overlays.copy(stickers = d.overlays.stickers + StoryStickerOverlay(content = emoji, kind = "EMOJI")))
                                }
                                showStickerSheet = false
                            },
                        ) { Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 26.sp) } }
                    }
                }
                Text("VibeGram Stickers", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(StoryTagStickers) { idx, label ->
                        val hex = StoryPaletteHexes[(idx + 2) % StoryPaletteHexes.size]
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = parseHexColorSafe(hex, VeloCoral),
                            modifier = Modifier.height(48.dp).clickable {
                                updateActive { d ->
                                    d.copy(overlays = d.overlays.copy(stickers = d.overlays.stickers + StoryStickerOverlay(content = label, kind = "TAG", colorHex = hex)))
                                }
                                showStickerSheet = false
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(label, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Crop & Rotate Sheet for Photos
    if (showCropSheet) {
        ModalBottomSheet(onDismissRequest = { showCropSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Crop & Rotate Photo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Zoom: ${String.format("%.1f", active.editParams.zoom)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = active.editParams.zoom,
                    onValueChange = { z -> updateActive { it.copy(editParams = it.editParams.copy(zoom = z)) } },
                    valueRange = 1f..2.5f,
                )
                OutlinedButton(
                    onClick = {
                        updateActive { d ->
                            val rot = (d.editParams.rotationDegrees + 90) % 360
                            d.copy(editParams = d.editParams.copy(rotationDegrees = rot))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Rotate 90° (${active.editParams.rotationDegrees}°)")
                }
                Button(
                    onClick = { showCropSheet = false },
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Done") }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Music Picker Sheet
    if (showMusicSheet) {
        StoryMusicPickerSheet(
            initialTrackId = active.musicTrackId,
            initialStartMs = active.musicStartMs,
            initialVolume = active.musicVolume,
            onSelect = { track, startMs, vol ->
                updateActive { d ->
                    d.copy(
                        musicTrackId = track?.id.orEmpty(),
                        musicTitle = track?.title.orEmpty(),
                        musicArtist = track?.artist.orEmpty(),
                        musicStartMs = startMs,
                        musicVolume = vol,
                    )
                }
            },
            onDismiss = { showMusicSheet = false },
        )
    }

    // Story Privacy Sheet
    if (showPrivacySheet) {
        ModalBottomSheet(onDismissRequest = { showPrivacySheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Story Privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Who can view this story?", style = MaterialTheme.typography.titleSmall)
                StoryAudience.entries.forEach { aud ->
                    val disabled = isPrivateAccount && aud == StoryAudience.EVERYONE
                    val selected = active.audience == aud
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) VeloCoral.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !disabled) { updateActive { it.copy(audience = aud) } },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(aud.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    if (disabled) "Unavailable for private accounts" else aud.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = VeloCoral)
                            else if (disabled) Icon(Icons.Rounded.Lock, contentDescription = "Locked", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text("Who can reply?", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoryReplyPermission.entries.forEach { perm ->
                        FilterChip(
                            selected = active.replyPermission == perm,
                            onClick = { updateActive { it.copy(replyPermission = perm) } },
                            label = { Text(perm.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VeloCoral.copy(alpha = 0.18f),
                                selectedLabelColor = VeloCoral,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Allow viewers to share this story", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = active.allowSharing,
                        onCheckedChange = { allow -> updateActive { it.copy(allowSharing = allow) } },
                    )
                }
                Button(
                    onClick = { showPrivacySheet = false },
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Save Privacy") }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
