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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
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
import com.example.data.ConversationUiModel
import com.example.data.GroupSettingsEntity
import com.example.data.MessageRequestUiModel
import com.example.data.MessageUiModel
import com.example.data.PostUiModel
import com.example.data.UserEntity
import com.example.ui.VeloViewModel
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.launch

val QuickChatEmojis = listOf("❤️", "😂", "🔥", "😮", "😢", "👏", "👍", "🙏")

@Composable
fun CreateGroupDialog(
    candidates: List<UserEntity>,
    viewModel: VeloViewModel,
    onCreated: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMediaDetailed(uri).onSuccess { avatarUri = it.uri }
            }
        }
    }

    val filtered = remember(candidates, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) candidates
        else candidates.filter { it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Group Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.5.dp, VeloCoral.copy(alpha = 0.6f), CircleShape)
                            .clickable {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarUri.isNotBlank()) {
                            AsyncImage(
                                model = avatarUri,
                                contentDescription = "Group picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.Image, contentDescription = "Add group photo", tint = VeloCoral)
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(50) },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("create_group_name_input"),
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(160) },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search members (${selectedIds.size} selected)…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    items(filtered, key = { it.id }) { u ->
                        val picked = u.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (picked) selectedIds.remove(u.id) else selectedIds.add(u.id)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(user = u, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("@${u.username}", style = MaterialTheme.typography.titleSmall)
                                Text(u.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (picked) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = VeloCoral)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.createGroupConversation(title, selectedIds.toList(), avatarUri, description) { grpId ->
                        onCreated(grpId)
                    }
                },
                enabled = title.isNotBlank() && selectedIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                modifier = Modifier.testTag("create_group_confirm_button"),
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoSheet(
    conversation: ConversationUiModel,
    currentUser: UserEntity,
    allCandidateUsers: List<UserEntity>,
    viewModel: VeloViewModel,
    onLeftGroup: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val myMember = conversation.members.find { it.second.id == currentUser.id }?.first
    val isAdmin = myMember?.role == "ADMIN"
    val settings = conversation.groupSettings ?: GroupSettingsEntity(conversation.conversationId)

    var title by remember(conversation.conversationId) { mutableStateOf(conversation.title) }
    var description by remember(conversation.conversationId) { mutableStateOf(settings.description) }
    var avatarUri by remember(conversation.conversationId) { mutableStateOf(conversation.avatarUri) }
    var showAddMemberPicker by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMediaDetailed(uri).onSuccess { avatarUri = it.uri }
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = isAdmin || !settings.onlyAdminsCanEditInfo) {
                            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarUri.isNotBlank()) {
                        AsyncImage(
                            model = avatarUri,
                            contentDescription = "Group avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.Group, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(30.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(conversation.title.ifBlank { "Group Chat" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${conversation.members.size} members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (isAdmin || !settings.onlyAdminsCanEditInfo) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(50) },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(160) },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { viewModel.updateGroupInfo(conversation.conversationId, title, avatarUri, description) },
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Save Group Info") }
            } else if (settings.description.isNotBlank()) {
                Text(settings.description, style = MaterialTheme.typography.bodyMedium)
            }

            if (isAdmin) {
                HorizontalDivider()
                Text("Admin Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Only admins can send messages", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = settings.onlyAdminsCanMessage,
                        onCheckedChange = { viewModel.updateGroupSettings(settings.copy(onlyAdminsCanMessage = it)) },
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Only admins can add members", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = settings.onlyAdminsCanAddMembers,
                        onCheckedChange = { viewModel.updateGroupSettings(settings.copy(onlyAdminsCanAddMembers = it)) },
                    )
                }
            }

            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Members (${conversation.members.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (isAdmin || !settings.onlyAdminsCanAddMembers) {
                    TextButton(onClick = { showAddMemberPicker = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Add")
                    }
                }
            }
            LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                items(conversation.members, key = { it.second.id }) { (member, user) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onOpenProfile(user.id) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(user = user, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("@${user.username}", style = MaterialTheme.typography.titleSmall)
                                if (member.role == "ADMIN") {
                                    Surface(shape = RoundedCornerShape(6.dp), color = VeloCoral.copy(alpha = 0.16f)) {
                                        Text("Admin", fontSize = 10.sp, color = VeloCoral, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text(user.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isAdmin && user.id != currentUser.id) {
                            IconButton(onClick = {
                                viewModel.setGroupMemberRole(conversation.conversationId, user.id, member.role != "ADMIN")
                            }) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "Toggle admin", tint = if (member.role == "ADMIN") VeloCoral else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                viewModel.removeGroupMember(conversation.conversationId, user.id)
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    viewModel.removeGroupMember(conversation.conversationId, currentUser.id) {
                        onDismiss()
                        onLeftGroup()
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Leave Group")
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showAddMemberPicker) {
        val currentMemberIds = conversation.members.map { it.second.id }.toSet()
        val addable = allCandidateUsers.filter { it.id !in currentMemberIds }
        AlertDialog(
            onDismissRequest = { showAddMemberPicker = false },
            title = { Text("Add Members") },
            text = {
                if (addable.isEmpty()) {
                    Text("All available users are already in this group.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(addable, key = { it.id }) { u ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.addGroupMembers(conversation.conversationId, listOf(u.id))
                                        showAddMemberPicker = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = u, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("@${u.username}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.Add, contentDescription = "Add", tint = VeloCoral)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddMemberPicker = false }) { Text("Done") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageRequestsSheet(
    requests: List<MessageRequestUiModel>,
    onOpenChat: (String) -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onBlock: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Message Requests (${requests.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (requests.isEmpty()) {
                Text(
                    "You have no pending message requests.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(requests, key = { it.request.conversationId }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        onDismiss()
                                        onOpenChat(item.sender.id)
                                    },
                                ) {
                                    UserAvatar(user = item.sender, size = 42.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("@${item.sender.username}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            item.request.previewText.ifBlank { item.lastMessage?.text.orEmpty() },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onAccept(item.request.conversationId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VeloCoral, contentColor = Color.White),
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) { Text("Accept") }
                                    OutlinedButton(
                                        onClick = { onReject(item.request.conversationId) },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) { Text("Decline") }
                                    IconButton(
                                        onClick = { onBlock(item.sender.id, item.request.conversationId) },
                                    ) {
                                        Icon(Icons.Rounded.Block, contentDescription = "Block user", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    msgUi: MessageUiModel,
    isMine: Boolean,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onForward: () -> Unit,
    onPin: () -> Unit,
    onDeleteForMe: () -> Unit,
    onUnsend: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                items(QuickChatEmojis) { emoji ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onReact(emoji); onDismiss() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            ActionSheetRow(Icons.AutoMirrored.Rounded.Reply, "Reply") { onReply(); onDismiss() }
            if (msgUi.message.text.isNotBlank()) {
                ActionSheetRow(Icons.Rounded.ContentCopy, "Copy text") { onCopy(); onDismiss() }
            }
            ActionSheetRow(Icons.AutoMirrored.Rounded.Forward, "Forward") { onForward(); onDismiss() }
            ActionSheetRow(Icons.Rounded.PushPin, if (msgUi.isPinned) "Unpin message" else "Pin message") { onPin(); onDismiss() }
            if (isMine && !msgUi.message.isDeleted && msgUi.message.mediaType in setOf("TEXT", "PHOTO", "VIDEO")) {
                ActionSheetRow(Icons.Rounded.Edit, "Edit message") { onEdit(); onDismiss() }
            }
            ActionSheetRow(Icons.Rounded.DeleteOutline, "Remove for me") { onDeleteForMe(); onDismiss() }
            if (isMine && !msgUi.message.isDeleted) {
                ActionSheetRow(Icons.Rounded.DeleteOutline, "Unsend for everyone", tint = MaterialTheme.colorScheme.error) {
                    onUnsend(); onDismiss()
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
fun ForwardTargetDialog(
    title: String = "Forward to…",
    users: List<UserEntity>,
    groups: List<ConversationUiModel>,
    onSelect: (targetId: String, isGroup: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (groups.isNotEmpty()) {
                    item {
                        Text("Groups", style = MaterialTheme.typography.labelLarge, color = VeloCoral, modifier = Modifier.padding(vertical = 4.dp))
                    }
                    items(groups, key = { it.conversationId }) { g ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(g.conversationId, true); onDismiss() }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = VeloCoral, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(g.title.ifBlank { "Group" }, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                item {
                    Text("People", style = MaterialTheme.typography.labelLarge, color = VeloCoral, modifier = Modifier.padding(vertical = 4.dp))
                }
                items(users, key = { it.id }) { u ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(u.id, false); onDismiss() }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(user = u, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("@${u.username}", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun ShareInChatPickerDialog(
    posts: List<PostUiModel>,
    profiles: List<UserEntity>,
    onSharePost: (PostUiModel) -> Unit,
    onShareProfile: (UserEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share in Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { tab = 0 },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Posts & Reels", color = if (tab == 0) VeloCoral else MaterialTheme.colorScheme.onSurface) }
                    OutlinedButton(
                        onClick = { tab = 1 },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Profiles", color = if (tab == 1) VeloCoral else MaterialTheme.colorScheme.onSurface) }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    if (tab == 0) {
                        items(posts.take(30), key = { it.post.id }) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSharePost(p); onDismiss() }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))) {
                                    MediaRenderer(
                                        mediaUri = p.post.coverUri.ifBlank { p.post.mediaUri },
                                        mediaType = if (p.post.coverUri.isNotBlank()) "PHOTO" else p.post.type,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("@${p.author.username} · ${p.post.type}", style = MaterialTheme.typography.titleSmall)
                                    Text(p.post.caption.ifBlank { "No caption" }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        items(profiles, key = { it.id }) { u ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onShareProfile(u); onDismiss() }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(user = u, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("@${u.username}", style = MaterialTheme.typography.titleSmall)
                                    Text(u.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
