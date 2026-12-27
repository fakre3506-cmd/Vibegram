package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AccountSettingsEntity
import com.example.data.SecurityUtils
import com.example.data.StoryHighlightUiModel
import com.example.data.StoryReplyPermission
import com.example.data.StoryUiModel
import com.example.data.UserEntity
import com.example.ui.VeloViewModel
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.launch

@Composable
fun CreateHighlightDialog(
    archivedStories: List<StoryUiModel>,
    viewModel: VeloViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var customCoverUri by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMediaDetailed(uri).onSuccess { customCoverUri = it.uri }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Story Highlight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(30); errorMsg = null },
                    label = { Text("Highlight title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("highlight_title_input"),
                )
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (customCoverUri.isBlank()) "Pick custom cover (optional)" else "Custom cover selected")
                }
                if (archivedStories.isEmpty()) {
                    Text(
                        "Post a story first (with Story Archive enabled) to add it to a Highlight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("Select stories (${selectedIds.size}):", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(archivedStories, key = { it.story.id }) { s ->
                            val picked = s.story.id in selectedIds
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (picked) 2.5.dp else 1.dp,
                                        color = if (picked) VeloCoral else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable {
                                        if (picked) selectedIds.remove(s.story.id) else selectedIds.add(s.story.id)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                StoryBackdrop(backgroundColorHex = s.story.backgroundColorHex, modifier = Modifier.fillMaxSize())
                                if (s.story.mediaUri.isNotBlank()) {
                                    AsyncImage(
                                        model = s.story.mediaUri,
                                        contentDescription = "Story thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        s.story.caption.ifBlank { "Text" },
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(4.dp),
                                    )
                                }
                                if (picked) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = VeloCoral,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.createHighlight(title, selectedIds.toList(), customCoverUri) { ok, res ->
                        if (ok) onDismiss() else errorMsg = res
                    }
                },
                enabled = title.isNotBlank() && selectedIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                modifier = Modifier.testTag("create_highlight_confirm_button"),
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageHighlightSheet(
    highlight: StoryHighlightUiModel,
    archivedStories: List<StoryUiModel>,
    viewModel: VeloViewModel,
    onViewHighlight: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var title by remember(highlight.highlight.id) { mutableStateOf(highlight.highlight.title) }
    var coverUri by remember(highlight.highlight.id) { mutableStateOf(highlight.highlight.coverUri) }
    val existingIds = remember(highlight.stories) { highlight.stories.map { it.story.id }.toSet() }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMediaDetailed(uri).onSuccess { coverUri = it.uri }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = VeloCoral)
                Spacer(Modifier.width(8.dp))
                Text("Edit Highlight", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onDismiss(); onViewHighlight() }) { Text("View") }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(30) },
                label = { Text("Highlight title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Change Cover") }
                Button(
                    onClick = {
                        viewModel.updateHighlight(highlight.highlight.id, title, coverUri)
                        onDismiss()
                    },
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Save") }
            }
            HorizontalDivider()
            Text("Stories in this Highlight (${highlight.stories.size})", style = MaterialTheme.typography.titleSmall)
            LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(archivedStories, key = { it.story.id }) { s ->
                    val included = s.story.id in existingIds
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            StoryBackdrop(s.story.backgroundColorHex, Modifier.fillMaxSize())
                            if (s.story.mediaUri.isNotBlank()) {
                                AsyncImage(model = s.story.mediaUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Text("Aa", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.story.caption.ifBlank { "${s.story.mediaType} story" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(SecurityUtils.formatRelativeTime(s.story.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (included) {
                            OutlinedButton(
                                onClick = { viewModel.removeStoryFromHighlight(highlight.highlight.id, s.story.id) },
                                modifier = Modifier.height(48.dp),
                            ) { Text("Remove") }
                        } else {
                            Button(
                                onClick = { viewModel.addStoryToHighlight(highlight.highlight.id, s.story.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                                modifier = Modifier.height(48.dp),
                            ) { Text("Add") }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    viewModel.deleteHighlight(highlight.highlight.id)
                    onDismiss()
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete Highlight")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryArchiveSheet(
    archivedStories: List<StoryUiModel>,
    archiveEnabled: Boolean,
    myHighlights: List<StoryHighlightUiModel>,
    onToggleArchive: (Boolean) -> Unit,
    onOpenStories: (List<StoryUiModel>) -> Unit,
    onCreateHighlight: () -> Unit,
    onAddToHighlight: (String, String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickHighlightForStoryId by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Archive, contentDescription = null, tint = VeloCoral)
                Spacer(Modifier.width(8.dp))
                Text("Story Archive", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onCreateHighlight) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Highlight")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Save Stories to Archive", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Automatically keep expired stories privately so you can add them to Highlights.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = archiveEnabled, onCheckedChange = onToggleArchive)
            }
            HorizontalDivider()
            if (archivedStories.isEmpty()) {
                Text(
                    "Your archived stories will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(archivedStories.chunked(3)) { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { s ->
                                val isExpired = s.story.expiresAt <= System.currentTimeMillis()
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.72f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenStories(listOf(s)) },
                                ) {
                                    StoryBackdrop(s.story.backgroundColorHex, Modifier.fillMaxSize())
                                    if (s.story.mediaUri.isNotBlank()) {
                                        AsyncImage(model = s.story.mediaUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Text(
                                            s.story.caption.ifBlank { "Story" },
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            maxLines = 3,
                                            modifier = Modifier.align(Alignment.Center).padding(6.dp),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                                    ) {
                                        Text(
                                            if (isExpired) "Expired" else "Active",
                                            color = if (isExpired) Color.White.copy(alpha = 0.85f) else Color(0xFF00C896),
                                            fontSize = 9.sp,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.align(Alignment.BottomEnd),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        if (myHighlights.isNotEmpty()) {
                                            IconButton(onClick = { pickHighlightForStoryId = s.story.id }) {
                                                Icon(Icons.Rounded.Add, contentDescription = "Add to highlight", tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        IconButton(onClick = { onDeleteStory(s.story.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete story", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    pickHighlightForStoryId?.let { storyId ->
        AlertDialog(
            onDismissRequest = { pickHighlightForStoryId = null },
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
                                .clickable {
                                    onAddToHighlight(hl.highlight.id, storyId)
                                    pickHighlightForStoryId = null
                                },
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(hl.highlight.title, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickHighlightForStoryId = null }) { Text("Close") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryPrivacyManagerSheet(
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    settings: AccountSettingsEntity,
    closeFriendIds: Set<String>,
    hiddenStoryUserIds: Set<String>,
    onSetCloseFriend: (String, Boolean) -> Unit,
    onSetHiddenFrom: (String, Boolean) -> Unit,
    onUpdateSettings: (AccountSettingsEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var tabMode by remember { mutableStateOf(0) } // 0 = Close Friends, 1 = Hidden From
    var query by remember { mutableStateOf("") }
    val candidates = remember(allUsers, currentUser.id, query) {
        val q = query.trim().lowercase()
        allUsers.filter {
            it.id != currentUser.id && !it.isSuspended &&
                (q.isEmpty() || it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q))
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Story Privacy & Controls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Default Reply Permission", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StoryReplyPermission.entries) { perm ->
                    FilterChip(
                        selected = settings.storyReplyPermission == perm.key,
                        onClick = { onUpdateSettings(settings.copy(storyReplyPermission = perm.key)) },
                        label = { Text(perm.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VeloCoral.copy(alpha = 0.18f),
                            selectedLabelColor = VeloCoral,
                        ),
                        modifier = Modifier.height(48.dp),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tabMode == 0,
                    onClick = { tabMode = 0 },
                    leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF00C896)) },
                    label = { Text("Close Friends (${closeFriendIds.size})") },
                    modifier = Modifier.weight(1f).height(48.dp),
                )
                FilterChip(
                    selected = tabMode == 1,
                    onClick = { tabMode = 1 },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Hide From (${hiddenStoryUserIds.size})") },
                    modifier = Modifier.weight(1f).height(48.dp),
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search users by username...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                items(candidates, key = { it.id }) { u ->
                    val checked = if (tabMode == 0) u.id in closeFriendIds else u.id in hiddenStoryUserIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (tabMode == 0) onSetCloseFriend(u.id, !checked)
                                else onSetHiddenFrom(u.id, !checked)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(user = u, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("@${u.username}", style = MaterialTheme.typography.titleSmall)
                            Text(u.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (checked) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = if (tabMode == 0) Color(0xFF00C896) else VeloCoral,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
