package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LicensedMusicCatalog
import com.example.data.LicensedMusicTrack
import com.example.data.StoryMusicPreviewPlayer
import com.example.ui.theme.VeloCoral

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryMusicPickerSheet(
    initialTrackId: String,
    initialStartMs: Long,
    initialVolume: Float,
    onSelect: (track: LicensedMusicTrack?, startMs: Long, volume: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val player = remember { StoryMusicPreviewPlayer() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var query by remember { mutableStateOf("") }
    var selectedTrack by remember { mutableStateOf(LicensedMusicCatalog.findById(initialTrackId)) }
    var startMs by remember { mutableLongStateOf(initialStartMs) }
    var volume by remember { mutableFloatStateOf(initialVolume.coerceIn(0f, 1f)) }
    var previewingId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(query) { LicensedMusicCatalog.search(query) }

    DisposableEffect(Unit) {
        onDispose { player.stop() }
    }

    ModalBottomSheet(
        onDismissRequest = {
            player.stop()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = VeloCoral)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Licensed Music", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "VibeGram Original royalty-free tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selectedTrack != null) {
                    IconButton(onClick = {
                        player.stop()
                        previewingId = null
                        selectedTrack = null
                        onSelect(null, 0L, volume)
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove music")
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search tracks or moods (Chill, Lo-Fi, Upbeat)...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("story_music_search_input"),
            )

            LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtered, key = { it.id }) { track ->
                    val isSelected = selectedTrack?.id == track.id
                    val isPlaying = previewingId == track.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) VeloCoral.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedTrack = track
                                startMs = startMs.coerceIn(0L, (track.durationMs - 15_000L).coerceAtLeast(0L))
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        player.stop()
                                        previewingId = null
                                    } else {
                                        selectedTrack = track
                                        player.start(scope, track, startMs, volume)
                                        previewingId = track.id
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause preview" else "Preview track",
                                    tint = VeloCoral,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${track.artist} · ${track.mood} · ${track.bpm} BPM",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = VeloCoral)
                            }
                        }
                    }
                }
            }

            selectedTrack?.let { track ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val maxStartSec = ((track.durationMs - 15_000L).coerceAtLeast(0L) / 1000L).toFloat()
                Text(
                    "Clip section: starts at ${startMs / 1000L}s (15s loop)",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = (startMs / 1000f).coerceIn(0f, maxStartSec.coerceAtLeast(1f)),
                    onValueChange = { startMs = (it * 1000f).toLong() },
                    valueRange = 0f..maxStartSec.coerceAtLeast(1f),
                    enabled = maxStartSec > 0f,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Music volume", modifier = Modifier.size(20.dp))
                    Text("Volume ${(volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = volume,
                    onValueChange = {
                        volume = it
                        player.updateVolume(it)
                    },
                    valueRange = 0f..1f,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        player.stop()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        player.stop()
                        onSelect(selectedTrack, startMs, volume)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("story_music_apply_button"),
                ) { Text(if (selectedTrack != null) "Use Track" else "No Music") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
