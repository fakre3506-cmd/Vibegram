package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.DefaultReelCategories
import com.example.data.MediaStorageHelper
import com.example.data.PhotoEditParams
import com.example.data.PostAudience
import com.example.data.PostMediaDraft
import com.example.data.ReelCategoryEntity
import com.example.data.SecurityUtils
import com.example.data.UserEntity
import com.example.ui.VeloViewModel
import com.example.ui.components.MediaRenderer
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import com.example.ui.theme.VeloTeal
import kotlinx.coroutines.launch

enum class CreateMode(val label: String) {
    POST("Post"),
    REEL("Reel"),
    STORY("Story"),
}

private enum class UploadStep(val number: Int, val label: String) {
    MEDIA(1, "Media"),
    EDIT(2, "Edit"),
    DETAILS(3, "Details"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateScreen(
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
    val scope = rememberCoroutineScope()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadError by viewModel.uploadError.collectAsStateWithLifecycle()

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var step by remember { mutableStateOf(UploadStep.MEDIA) }
    val selectedMedia = remember { mutableStateListOf<PostMediaDraft>() }
    var activeMediaIndex by remember { mutableIntStateOf(0) }
    var isPicking by remember { mutableStateOf(false) }
    var pickProgress by remember { mutableStateOf(0f) }
    var localError by remember { mutableStateOf<String?>(null) }

    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var musicTitle by remember { mutableStateOf("") }
    var altText by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("cat_entertainment") }
    var selectedRegion by remember { mutableStateOf("Global") }
    var audience by remember(isPrivateAccount) {
        mutableStateOf(if (isPrivateAccount) PostAudience.FOLLOWERS else PostAudience.PUBLIC)
    }
    var showSuccessBanner by remember { mutableStateOf(false) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isPicking = true
                localError = null
                viewModel.clearUploadError()
                val added = mutableListOf<PostMediaDraft>()
                uris.forEachIndexed { idx, uri ->
                    viewModel.persistMediaDetailed(uri) { p ->
                        pickProgress = (idx + p) / uris.size.toFloat()
                    }.onSuccess { result ->
                        added.add(
                            PostMediaDraft(
                                uri = result.uri,
                                coverUri = result.coverUri,
                                mediaType = result.mediaType,
                                mimeType = result.mimeType,
                                width = result.width,
                                height = result.height,
                                fileSizeBytes = result.fileSizeBytes,
                            )
                        )
                    }.onFailure { err ->
                        localError = err.message ?: "One or more selected photos failed validation."
                    }
                }
                if (added.isNotEmpty()) {
                    if (selectedMedia.any { it.mediaType == "VIDEO" }) selectedMedia.clear()
                    val remaining = (10 - selectedMedia.size).coerceAtLeast(0)
                    selectedMedia.addAll(added.take(remaining))
                    activeMediaIndex = (selectedMedia.lastIndex).coerceAtLeast(0)
                }
                isPicking = false
                pickProgress = 0f
            }
        }
    }

    val singleVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPicking = true
                localError = null
                viewModel.clearUploadError()
                viewModel.persistMediaDetailed(uri) { p -> pickProgress = p }
                    .onSuccess { result ->
                        selectedMedia.clear()
                        selectedMedia.add(
                            PostMediaDraft(
                                uri = result.uri,
                                coverUri = result.coverUri,
                                mediaType = result.mediaType,
                                mimeType = result.mimeType,
                                width = result.width,
                                height = result.height,
                                fileSizeBytes = result.fileSizeBytes,
                            )
                        )
                        activeMediaIndex = 0
                    }
                    .onFailure { err ->
                        localError = err.message ?: "Failed to load selected video."
                    }
                isPicking = false
                pickProgress = 0f
            }
        }
    }

    val extractedTags = remember(caption) { SecurityUtils.extractHashtags(caption) }

    val resetAll = {
        selectedMedia.clear()
        activeMediaIndex = 0
        caption = ""
        location = ""
        musicTitle = ""
        altText = ""
        step = UploadStep.MEDIA
        localError = null
        viewModel.clearUploadError()
    }

    val performPublish = {
        if (selectedMedia.isEmpty()) {
            localError = "Please select a photo or video first."
        } else {
            localError = null
            when (mode) {
                CreateMode.STORY -> {
                    val first = selectedMedia.first()
                    viewModel.createStory(first.uri, first.mediaType, caption) {
                        resetAll()
                        onPublished(CreateMode.STORY)
                    }
                }
                CreateMode.REEL -> viewModel.publishPostWithMedia(
                    postType = "REEL",
                    mediaDrafts = listOf(selectedMedia.first()),
                    caption = caption,
                    location = "",
                    altText = altText,
                    audience = audience,
                    musicTitle = musicTitle,
                    categoryId = selectedCategoryId,
                    region = selectedRegion,
                ) {
                    resetAll()
                    showSuccessBanner = true
                    onPublished(CreateMode.REEL)
                }
                CreateMode.POST -> viewModel.publishPostWithMedia(
                    postType = selectedMedia.first().mediaType,
                    mediaDrafts = selectedMedia.toList(),
                    caption = caption,
                    location = location,
                    altText = altText,
                    audience = audience,
                ) {
                    resetAll()
                    showSuccessBanner = true
                    onPublished(CreateMode.POST)
                }
            }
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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Create", style = MaterialTheme.typography.headlineMedium)
            if (mode == CreateMode.STORY) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(14.dp))
                        Text("24h Expiry", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            } else if (selectedMedia.isNotEmpty()) {
                Text(
                    "${selectedMedia.size} selected",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TabRow(
                selectedTabIndex = mode.ordinal,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                divider = {},
                modifier = Modifier.clip(RoundedCornerShape(14.dp)),
            ) {
                CreateMode.entries.forEach { tab ->
                    Tab(
                        selected = mode == tab,
                        onClick = {
                            if (tab == CreateMode.STORY && onOpenStoryStudio != null) {
                                onOpenStoryStudio()
                                return@Tab
                            }
                            mode = tab
                            step = UploadStep.MEDIA
                            if (tab == CreateMode.REEL && selectedMedia.any { it.mediaType == "PHOTO" }) {
                                selectedMedia.clear()
                            }
                            localError = null
                            showSuccessBanner = false
                        },
                        text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("create_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            // Step indicator for multi-step upload wizard
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UploadStep.entries.forEach { s ->
                    val isCurrent = step == s
                    val isDone = s.number < step.number
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                            isDone -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = selectedMedia.isNotEmpty() || s == UploadStep.MEDIA) {
                                step = s
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isDone) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = "${s.number}. ${s.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isDone -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            if (showSuccessBanner) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusOnline.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusOnline)
                        Text("Uploaded and published!", style = MaterialTheme.typography.labelLarge, color = StatusOnline)
                    }
                }
            }

            AnimatedContent(targetState = step, label = "upload_step_anim") { currentStep ->
                when (currentStep) {
                    UploadStep.MEDIA -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val active = selectedMedia.getOrNull(activeMediaIndex)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (mode == CreateMode.REEL || mode == CreateMode.STORY) 0.78f else 1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(listOf(VeloCoral.copy(alpha = 0.6f), VeloAmber.copy(alpha = 0.6f), VeloTeal.copy(alpha = 0.6f))),
                                    shape = RoundedCornerShape(22.dp),
                                )
                                .clickable {
                                    if (mode == CreateMode.REEL) {
                                        singleVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    } else {
                                        multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                }
                                .testTag("create_pick_media"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (active != null) {
                                MediaRenderer(
                                    mediaUri = active.uri,
                                    mediaType = if (mode == CreateMode.REEL) "REEL" else active.mediaType,
                                    autoPlayVideo = active.mediaType == "VIDEO",
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (selectedMedia.size > 1) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                                    ) {
                                        Text(
                                            "${activeMediaIndex + 1}/${selectedMedia.size}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp),
                                ) {
                                    Icon(
                                        imageVector = if (mode == CreateMode.REEL) Icons.Rounded.Movie else Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(54.dp),
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = when (mode) {
                                            CreateMode.POST -> "Select photos or a video"
                                            CreateMode.REEL -> "Choose a vertical video (9:16)"
                                            CreateMode.STORY -> "Choose a photo or video story"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Supports multi-photo selection (up to 10) and MP4/WebM videos using Android's private Photo Picker.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        // Explicit Gallery Buttons: Photos (multi) & Video
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (mode != CreateMode.REEL) {
                                OutlinedButton(
                                    onClick = {
                                        multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    enabled = !isPicking && !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pick_photos_button"),
                                ) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (selectedMedia.any { it.mediaType == "PHOTO" }) "Add Photos" else "Photos")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    singleVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                enabled = !isPicking && !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("pick_video_button"),
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Video")
                            }
                        }

                        if (isPicking) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Optimizing & validating media… ${(pickProgress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(progress = { pickProgress }, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        // Selected media thumbnail strip with remove buttons
                        if (selectedMedia.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                selectedMedia.forEachIndexed { idx, item ->
                                    Box(modifier = Modifier.size(68.dp)) {
                                        AsyncImage(
                                            model = item.coverUri.ifBlank { item.uri },
                                            contentDescription = "Selected media ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    width = if (idx == activeMediaIndex) 2.5.dp else 1.dp,
                                                    color = if (idx == activeMediaIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = RoundedCornerShape(12.dp),
                                                )
                                                .clickable { activeMediaIndex = idx },
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.7f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(22.dp)
                                                .clickable {
                                                    selectedMedia.removeAt(idx)
                                                    activeMediaIndex = (activeMediaIndex).coerceAtMost((selectedMedia.size - 1).coerceAtLeast(0))
                                                },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove media", tint = Color.White, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                                if (mode != CreateMode.REEL && selectedMedia.none { it.mediaType == "VIDEO" } && selectedMedia.size < 10) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clickable {
                                                multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Add more photos", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                            active?.let {
                                val sizeTxt = MediaStorageHelper.formatFileSize(it.fileSizeBytes)
                                if (sizeTxt.isNotBlank() || it.width > 0) {
                                    Text(
                                        text = listOfNotNull(
                                            it.mediaType,
                                            if (it.width > 0 && it.height > 0) "${it.width}×${it.height}" else null,
                                            sizeTxt.takeIf { s -> s.isNotBlank() },
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { step = UploadStep.EDIT },
                            enabled = selectedMedia.isNotEmpty() && !isPicking,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_next_button"),
                        ) {
                            Text("Next: Edit", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    }

                    UploadStep.EDIT -> CreateMediaEditorStep(
                        items = selectedMedia,
                        activeIndex = activeMediaIndex.coerceIn(0, (selectedMedia.size - 1).coerceAtLeast(0)),
                        onSelectIndex = { activeMediaIndex = it },
                        onUpdateEditParams = { idx, params ->
                            if (idx in selectedMedia.indices) {
                                selectedMedia[idx] = selectedMedia[idx].copy(editParams = params, filterPreset = params.filterPreset.label)
                            }
                        },
                        onPickVideoCover = { idx, uri ->
                            scope.launch {
                                viewModel.persistMediaDetailed(uri)
                                    .onSuccess { res ->
                                        if (idx in selectedMedia.indices) {
                                            selectedMedia[idx] = selectedMedia[idx].copy(coverUri = res.uri)
                                        }
                                    }
                                    .onFailure { localError = it.message ?: "Unable to load cover image." }
                            }
                        },
                        onBack = { step = UploadStep.MEDIA },
                        onNext = { step = UploadStep.DETAILS },
                    )

                    UploadStep.DETAILS -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Caption
                        OutlinedTextField(
                            value = caption,
                            onValueChange = { if (it.length <= maxCaptionLength) caption = it; localError = null },
                            label = { Text("Caption (#hashtags & @mentions)") },
                            supportingText = { Text("${caption.length}/$maxCaptionLength") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("create_caption_input"),
                        )

                        if (extractedTags.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                Text(extractedTags.joinToString(" ") { "#$it" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }

                        // Quick hashtag suggestions
                        if (trendingHashtags.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                trendingHashtags.take(6).forEach { (tag, _) ->
                                    AssistChip(
                                        onClick = {
                                            val append = if (caption.isBlank()) "#$tag " else " #$tag "
                                            if (caption.length + append.length <= maxCaptionLength) caption += append
                                        },
                                        label = { Text("#$tag") },
                                    )
                                }
                            }
                        }

                        // Quick @mention suggestions
                        if (availableUsers.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.AlternateEmail, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                availableUsers.take(6).forEach { u ->
                                    AssistChip(
                                        onClick = {
                                            val append = if (caption.isBlank()) "@${u.username} " else " @${u.username} "
                                            if (caption.length + append.length <= maxCaptionLength) caption += append
                                        },
                                        label = { Text("@${u.username}") },
                                    )
                                }
                            }
                        }

                        if (mode == CreateMode.POST) {
                            OutlinedTextField(
                                value = location,
                                onValueChange = { location = it.take(60) },
                                label = { Text("Location (optional)") },
                                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().testTag("create_location_input"),
                            )
                        } else if (mode == CreateMode.REEL) {
                            OutlinedTextField(
                                value = musicTitle,
                                onValueChange = { musicTitle = it.take(80) },
                                label = { Text("Audio / Music title (optional)") },
                                placeholder = { Text("Original audio") },
                                leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().testTag("create_music_input"),
                            )
                            val activeCats = remember(reelCategories) { reelCategories.filter { it.isActive } }
                            if (activeCats.isNotEmpty()) {
                                Text("Reel Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    activeCats.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategoryId == cat.id,
                                            onClick = { selectedCategoryId = cat.id },
                                            label = { Text("${cat.icon} ${cat.name}") },
                                            modifier = Modifier.testTag("create_reel_cat_${cat.slug}"),
                                        )
                                    }
                                }
                            }
                            Text("Region", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DefaultReelCategories.regions.forEach { region ->
                                    FilterChip(
                                        selected = selectedRegion == region,
                                        onClick = { selectedRegion = region },
                                        label = { Text(region) },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = altText,
                            onValueChange = { altText = it.take(280) },
                            label = { Text("Accessibility alt text (optional)") },
                            placeholder = { Text("Describe your photo or video for screen readers") },
                            leadingIcon = { Icon(Icons.Rounded.AccessibilityNew, contentDescription = null) },
                            maxLines = 2,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("create_alt_text_input"),
                        )

                        // Audience Selector
                        Text("Audience", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PostAudience.entries.forEach { aud ->
                                val disabled = isPrivateAccount && aud == PostAudience.PUBLIC
                                val icon = when (aud) {
                                    PostAudience.PUBLIC -> Icons.Rounded.Public
                                    PostAudience.FOLLOWERS -> Icons.Rounded.Group
                                    PostAudience.PRIVATE -> Icons.Rounded.Lock
                                }
                                FilterChip(
                                    selected = audience == aud,
                                    enabled = !disabled,
                                    onClick = { audience = aud },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(aud.label) },
                                    modifier = Modifier.testTag("audience_${aud.name.lowercase()}"),
                                )
                            }
                        }
                        if (isPrivateAccount) {
                            Text(
                                "Your account is private, so posts can only be shared with Followers or Private.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Upload progress during publish
                        if (isBusy) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Publishing… ${(uploadProgress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { step = UploadStep.EDIT },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(52.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit")
                            }
                            Button(
                                onClick = performPublish,
                                enabled = !isBusy && selectedMedia.isNotEmpty(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1.6f).height(52.dp).testTag("create_publish_button"),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        when (mode) {
                                            CreateMode.POST -> "Publish Post"
                                            CreateMode.REEL -> "Publish Reel"
                                            CreateMode.STORY -> "Post 24h Story"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shared error banner with Retry
            val activeError = uploadError ?: localError
            if (activeError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("upload_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text(activeError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            if (uploadError != null) performPublish()
                            else localError = null
                        }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (uploadError != null) "Retry" else "Dismiss")
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
