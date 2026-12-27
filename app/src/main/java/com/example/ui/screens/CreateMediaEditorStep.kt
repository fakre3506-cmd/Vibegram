package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.CropPreset
import com.example.data.MediaStorageHelper
import com.example.data.PhotoEditParams
import com.example.data.PhotoEditorHelper
import com.example.data.PhotoFilterPreset
import com.example.data.PostMediaDraft
import com.example.ui.components.MediaRenderer

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreateMediaEditorStep(
    items: List<PostMediaDraft>,
    activeIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onUpdateEditParams: (Int, PhotoEditParams) -> Unit,
    onPickVideoCover: (Int, android.net.Uri) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val active = items.getOrNull(activeIndex) ?: return
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickVideoCover(activeIndex, uri)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { idx, item ->
                    val selected = idx == activeIndex
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelectIndex(idx) },
                    ) {
                        AsyncImage(
                            model = item.coverUri.ifBlank { item.uri },
                            contentDescription = "Item ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (active.mediaType == "VIDEO") {
            val videoAspect = when {
                active.width > 0 && active.height > 0 -> (active.width.toFloat() / active.height.toFloat()).coerceIn(0.6f, 1.85f)
                else -> 0.85f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(videoAspect)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
            ) {
                MediaRenderer(
                    mediaUri = active.uri,
                    mediaType = "VIDEO",
                    autoPlayVideo = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Dimensions & file size badge
            val metaParts = buildList {
                if (active.width > 0 && active.height > 0) {
                    val orientation = if (active.height > active.width) "Vertical" else "Horizontal"
                    add("$orientation ${active.width}×${active.height}")
                } else add("Video ready")
                val sz = MediaStorageHelper.formatFileSize(active.fileSizeBytes)
                if (sz.isNotBlank()) add(sz)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Video Cover Image", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(metaParts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (active.coverUri.isNotBlank()) {
                        AsyncImage(
                            model = active.coverUri,
                            contentDescription = "Selected video cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_video_cover_button"),
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (active.coverUri.isBlank()) "Select Cover Image" else "Change Cover Image")
            }
        } else {
            // Live Photo Editor Preview
            val params = active.editParams
            val previewMatrix = remember(params.filterPreset, params.brightness, params.contrast) {
                ColorMatrix(
                    PhotoEditorHelper.buildColorMatrixValues(
                        params.filterPreset,
                        params.brightness,
                        params.contrast,
                    )
                )
            }
            val previewAspect = params.cropPreset.ratio ?: when {
                active.width > 0 && active.height > 0 -> (active.width.toFloat() / active.height.toFloat()).coerceIn(0.75f, 1.8f)
                else -> 1f
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(previewAspect)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = active.uri,
                    contentDescription = "Edited photo preview",
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(previewMatrix),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = params.rotationDegrees.toFloat()
                            scaleX = params.zoom
                            scaleY = params.zoom
                        },
                )
            }

            // Crop + Rotate + Reset row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Crop", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = {
                        onUpdateEditParams(
                            activeIndex,
                            params.copy(rotationDegrees = (params.rotationDegrees + 90) % 360),
                        )
                    },
                    modifier = Modifier.height(48.dp).testTag("editor_rotate_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rotate")
                }
                OutlinedButton(
                    onClick = { onUpdateEditParams(activeIndex, PhotoEditParams()) },
                    modifier = Modifier.height(48.dp).testTag("editor_reset_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset edits", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CropPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = params.cropPreset == preset,
                        onClick = { onUpdateEditParams(activeIndex, params.copy(cropPreset = preset)) },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("crop_${preset.name.lowercase()}"),
                    )
                }
            }

            // Filter Presets
            Text("Filters", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhotoFilterPreset.entries.forEach { filter ->
                    FilterChip(
                        selected = params.filterPreset == filter,
                        onClick = { onUpdateEditParams(activeIndex, params.copy(filterPreset = filter)) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    )
                }
            }

            // Zoom Slider
            LabeledSlider(
                icon = { Icon(Icons.Rounded.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = "Zoom",
                valueLabel = String.format(java.util.Locale.US, "%.1fx", params.zoom),
                value = params.zoom,
                valueRange = 1f..3f,
                onValueChange = { onUpdateEditParams(activeIndex, params.copy(zoom = it)) },
                tag = "editor_zoom_slider",
            )

            // Brightness Slider
            LabeledSlider(
                icon = { Icon(Icons.Rounded.Brightness6, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = "Brightness",
                valueLabel = "${(params.brightness * 100).toInt()}%",
                value = params.brightness,
                valueRange = -0.35f..0.35f,
                onValueChange = { onUpdateEditParams(activeIndex, params.copy(brightness = it)) },
                tag = "editor_brightness_slider",
            )

            // Contrast Slider
            LabeledSlider(
                icon = { Icon(Icons.Rounded.Contrast, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = "Contrast",
                valueLabel = "${(params.contrast * 100).toInt()}%",
                value = params.contrast,
                valueRange = 0.65f..1.55f,
                onValueChange = { onUpdateEditParams(activeIndex, params.copy(contrast = it)) },
                tag = "editor_contrast_slider",
            )
        }

        // Step Navigation
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(50.dp).testTag("editor_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Back")
            }
            Button(
                onClick = onNext,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.4f).height(50.dp).testTag("editor_next_button"),
            ) {
                Text("Next: Details")
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    icon: @Composable () -> Unit,
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    tag: String,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
    }
}
