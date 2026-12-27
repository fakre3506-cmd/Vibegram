package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AccountSettingsEntity
import com.example.data.MessagePrivacy
import com.example.data.SecurityUtils
import com.example.data.ThemeMode
import com.example.data.UserEntity
import com.example.data.UserProfileEntity
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.components.UserAvatar
import com.example.ui.theme.StatusOnline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PROFILE_GENDER_OPTIONS = listOf("Prefer not to say", "Female", "Male", "Non-binary", "Other")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EditProfileSheet(
    user: UserEntity,
    profile: UserProfileEntity?,
    viewModel: VeloViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var fullName by remember(user.id) { mutableStateOf(user.displayName) }
    var username by remember(user.id) { mutableStateOf(user.username) }
    var usernameAvailable by remember(user.id) { mutableStateOf<Boolean?>(true) }
    var bio by remember(user.id) { mutableStateOf(user.bio) }
    var website by remember(user.id) { mutableStateOf(profile?.website.orEmpty()) }
    var email by remember(user.id) { mutableStateOf(user.email) }
    var phoneNumber by remember(user.id) { mutableStateOf(profile?.phoneNumber.orEmpty()) }
    var dateOfBirth by remember(user.id) { mutableStateOf(profile?.dateOfBirth.orEmpty()) }
    var gender by remember(user.id) { mutableStateOf(profile?.gender.orEmpty()) }
    var avatarUri by remember(user.id) { mutableStateOf(user.avatarUri) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMedia(uri)
                    .onSuccess { (stored, _) -> avatarUri = stored }
                    .onFailure { errorMsg = it.message ?: "Unable to save profile photo." }
            }
        }
    }

    LaunchedEffect(username) {
        val clean = SecurityUtils.normalizeUsername(username)
        if (clean == user.username) {
            usernameAvailable = true
        } else if (!SecurityUtils.isValidUsername(clean)) {
            usernameAvailable = null
        } else {
            delay(250)
            usernameAvailable = viewModel.checkUsernameAvailable(clean, excludingUserId = user.id)
        }
    }

    val websiteValid = website.isBlank() || SecurityUtils.normalizeWebsiteUrl(website) != null

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit Profile", style = MaterialTheme.typography.headlineMedium)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .padding(vertical = 4.dp)
                    .testTag("edit_profile_avatar_button"),
            ) {
                UserAvatar(user = user.copy(avatarUri = avatarUri), size = 64.dp)
                Column {
                    Text(
                        "Change profile photo",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Stored securely on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMsg = null },
                label = { Text("Full name") },
                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_fullname_input"),
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it.filter { ch -> !ch.isWhitespace() }; errorMsg = null },
                label = { Text("Username") },
                leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                trailingIcon = {
                    when (usernameAvailable) {
                        true -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Username available", tint = StatusOnline)
                        false -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Username taken", tint = MaterialTheme.colorScheme.error)
                        null -> {}
                    }
                },
                supportingText = {
                    when (usernameAvailable) {
                        false -> Text("That username is already taken.", color = MaterialTheme.colorScheme.error)
                        true -> if (SecurityUtils.normalizeUsername(username) != user.username) {
                            Text("Username is available!", color = StatusOnline)
                        }
                        null -> Text("3–24 chars: lowercase letters, numbers, dots, or underscores.")
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_username_input"),
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 200) { bio = it; errorMsg = null } },
                label = { Text("Bio (${bio.length}/200)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("edit_bio_input"),
            )

            OutlinedTextField(
                value = website,
                onValueChange = { website = it; errorMsg = null },
                label = { Text("Website link") },
                placeholder = { Text("https://yoursite.com") },
                leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                isError = !websiteValid,
                supportingText = {
                    if (!websiteValid) {
                        Text("Enter a valid http(s) URL.", color = MaterialTheme.colorScheme.error)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_website_input"),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Private Account Information",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Only visible to you. Never shown on your public profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMsg = null },
                label = { Text("Email address") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_email_input"),
            )

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it; errorMsg = null },
                label = { Text("Mobile number (optional)") },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_phone_input"),
            )

            OutlinedTextField(
                value = dateOfBirth,
                onValueChange = { dateOfBirth = it; errorMsg = null },
                label = { Text("Date of birth (YYYY-MM-DD)") },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.testTag("edit_dob_picker_button"),
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick date of birth")
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_dob_input"),
            )

            Text("Gender (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PROFILE_GENDER_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = gender == option,
                        onClick = { gender = if (gender == option) "" else option },
                        label = { Text(option) },
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("edit_profile_error"),
                )
            }

            Button(
                onClick = {
                    viewModel.updateProfile(
                        fullName = fullName,
                        username = username,
                        bio = bio,
                        website = website,
                        email = email,
                        phoneNumber = phoneNumber,
                        dateOfBirth = dateOfBirth,
                        gender = gender,
                        avatarUri = avatarUri,
                    ) { ok, msg ->
                        if (ok) onDismiss() else errorMsg = msg
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button"),
            ) {
                Text("Save Changes")
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateOfBirth = SecurityUtils.formatIsoDateFromMillis(millis)
                        }
                        showDatePicker = false
                    },
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountSettingsSheet(
    state: VeloUiState,
    viewModel: VeloViewModel,
    onOpenAdmin: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenChangePassword: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onOpenStoryArchive: () -> Unit = {},
    onOpenStoryPrivacy: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val currentUser = state.currentUser ?: return
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val settings = state.accountSettings ?: AccountSettingsEntity(
        userId = currentUser.id,
        isPrivate = currentUser.isPrivate,
        showOnlineStatus = currentUser.showOnlineStatus,
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Account Settings", style = MaterialTheme.typography.headlineMedium)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Appearance", style = MaterialTheme.typography.titleSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Account Privacy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

            SettingsSwitchRow(
                icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                title = "Private Account",
                subtitle = if (settings.isPrivate) "Only approved followers see posts & stories" else "Public — anyone can see your posts & reels",
                checked = settings.isPrivate,
                onCheckedChange = { viewModel.updateAccountSettings(settings.copy(isPrivate = it)) },
                tag = "toggle_private_account",
            )

            SettingsSwitchRow(
                icon = { Icon(Icons.Rounded.Visibility, contentDescription = null) },
                title = "Online Status",
                subtitle = "Show green dot when active",
                checked = settings.showOnlineStatus,
                onCheckedChange = { viewModel.updateAccountSettings(settings.copy(showOnlineStatus = it)) },
                tag = "toggle_online_status",
            )

            SettingsSwitchRow(
                icon = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
                title = "Read Receipts",
                subtitle = "Let others see when you've seen their messages",
                checked = settings.showReadReceipts,
                onCheckedChange = { viewModel.updateAccountSettings(settings.copy(showReadReceipts = it)) },
                tag = "toggle_read_receipts",
            )

            Text(
                "Who Can Message You",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            val currentMsgPrivacy = MessagePrivacy.fromKey(settings.messagePrivacy)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MessagePrivacy.entries.forEach { privacy ->
                    FilterChip(
                        selected = currentMsgPrivacy == privacy,
                        onClick = { viewModel.updateAccountSettings(settings.copy(messagePrivacy = privacy.key)) },
                        label = { Text(privacy.label, maxLines = 1) },
                        modifier = Modifier.testTag("message_privacy_${privacy.key.lowercase()}"),
                    )
                }
            }
            Text(
                currentMsgPrivacy.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Notification Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }

            NotificationToggleRow("Likes", settings.notifyLikes, "notify_likes_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyLikes = it))
            }
            NotificationToggleRow("Comments & replies", settings.notifyComments, "notify_comments_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyComments = it))
            }
            NotificationToggleRow("New followers", settings.notifyFollows, "notify_follows_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyFollows = it))
            }
            NotificationToggleRow("Mentions", settings.notifyMentions, "notify_mentions_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyMentions = it))
            }
            NotificationToggleRow("Direct messages", settings.notifyMessages, "notify_messages_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyMessages = it))
            }
            NotificationToggleRow("Group messages & invites", settings.notifyGroupMessages, "notify_group_messages_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyGroupMessages = it))
            }
            NotificationToggleRow("Message requests", settings.notifyMessageRequests, "notify_message_requests_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyMessageRequests = it))
            }
            NotificationToggleRow("Story replies & reactions", settings.notifyStories, "notify_stories_switch") {
                viewModel.updateAccountSettings(settings.copy(notifyStories = it))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Security & Account", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

            OutlinedButton(
                onClick = { onDismiss(); onOpenStoryArchive() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_story_archive_button"),
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Story Archive (${state.myArchivedStories.size})")
            }

            OutlinedButton(
                onClick = { onDismiss(); onOpenStoryPrivacy() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_story_privacy_button"),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Close Friends & Story Privacy")
            }

            OutlinedButton(
                onClick = { onDismiss(); onOpenBlocked() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_blocked_users_button"),
            ) {
                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Blocked Users (${state.myBlockedUsers.size})")
            }

            OutlinedButton(
                onClick = { onDismiss(); onOpenChangePassword() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_change_password_button"),
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Change Password")
            }

            if (currentUser.isAdmin) {
                Button(
                    onClick = { onDismiss(); onOpenAdmin() },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_admin_button"),
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Dashboard")
                }
            }

            Button(
                onClick = { showLogoutConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log Out")
            }

            OutlinedButton(
                onClick = { onDismiss(); onOpenDeleteAccount() },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_delete_account_button"),
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Delete Account Permanently")
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
            title = { Text("Log out of @${currentUser.username}?") },
            text = {
                Text(
                    "You will remain signed out until you log back in with your email or username and password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onDismiss()
                        viewModel.signOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) { Text("Log Out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            icon()
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
internal fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, (Boolean, String) -> Unit) -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNext by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = current,
                    onValueChange = { current = it; msg = null },
                    label = { Text("Current password") },
                    visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showCurrent = !showCurrent }) {
                            Icon(
                                if (showCurrent) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showCurrent) "Hide password" else "Show password",
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("change_pw_current"),
                )
                OutlinedTextField(
                    value = next,
                    onValueChange = { next = it; msg = null },
                    label = { Text("New password (6+ chars)") },
                    visualTransformation = if (showNext) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showNext = !showNext }) {
                            Icon(
                                if (showNext) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showNext) "Hide password" else "Show password",
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("change_pw_new"),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it; msg = null },
                    label = { Text("Confirm new password") },
                    visualTransformation = if (showNext) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = confirm.isNotEmpty() && confirm != next,
                    supportingText = {
                        if (confirm.isNotEmpty() && confirm != next) {
                            Text("Passwords do not match.", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("change_pw_confirm"),
                )
                if (msg != null) {
                    Text(msg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(current, next, confirm) { ok, resMsg ->
                        if (ok) onDismiss() else msg = resMsg
                    }
                },
                modifier = Modifier.testTag("change_pw_submit"),
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun DeleteAccountDialog(
    username: String,
    onDismiss: () -> Unit,
    onConfirmDelete: (String, (Boolean, String) -> Unit) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Delete @$username?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This permanently deletes your account, profile details, posts, reels, stories, messages, and settings. This cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text("Enter your password to confirm") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("delete_account_password"),
                )
                if (errorMsg != null) {
                    Text(
                        errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmDelete(password) { ok, res ->
                        if (ok) onDismiss() else errorMsg = res
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_account_button"),
            ) { Text("Delete Forever") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
