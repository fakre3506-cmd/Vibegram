package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PasswordResetRequestResult
import com.example.data.SecurityUtils
import com.example.data.ThemeMode
import com.example.ui.VeloViewModel
import com.example.ui.components.VeloWordmark
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthTab(val label: String) {
    SIGN_IN("Login"),
    SIGN_UP("Sign Up"),
    RESET("Reset Password"),
}

private val GENDER_OPTIONS = listOf("Prefer not to say", "Female", "Male", "Non-binary", "Other")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    viewModel: VeloViewModel,
    themeMode: ThemeMode,
    isBusy: Boolean,
    initialIdentifier: String = "",
    initialRememberMe: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(AuthTab.SIGN_IN) }

    // Login state
    var loginIdentifier by remember(initialIdentifier) { mutableStateOf(initialIdentifier) }
    var loginPassword by remember { mutableStateOf("") }
    var rememberMe by remember(initialRememberMe) { mutableStateOf(initialRememberMe) }

    // Sign-up state
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var signUpEmail by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("Prefer not to say") }
    var acceptedTerms by remember { mutableStateOf(false) }

    // Password reset state
    var resetEmail by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var resetNewPassword by remember { mutableStateOf("") }
    var resetConfirmPassword by remember { mutableStateOf("") }
    var pendingReset by remember { mutableStateOf<PasswordResetRequestResult?>(null) }

    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(username, activeTab) {
        if (activeTab != AuthTab.SIGN_UP) return@LaunchedEffect
        val clean = SecurityUtils.normalizeUsername(username)
        if (!SecurityUtils.isValidUsername(clean)) {
            usernameAvailable = null
            return@LaunchedEffect
        }
        delay(220)
        usernameAvailable = viewModel.checkUsernameAvailable(clean)
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.persistMedia(uri).onSuccess { (stored, _) ->
                    avatarUri = stored
                }
            }
        }
    }

    val previewBg = if (LocalInspectionMode.current) painterResource(R.drawable.img_vibegram_auth_bg) else null
    val isLight = themeMode == ThemeMode.LIGHT
    val cardBg = if (isLight) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    } else {
        Color(0xFF0D0F14).copy(alpha = 0.88f)
    }
    val cardBorder = if (isLight) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        Color.White.copy(alpha = 0.12f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed cinematic twilight skyline background
        AsyncImage(
            model = R.drawable.img_vibegram_auth_bg,
            contentDescription = "VibeGram twilight cityscape",
            placeholder = previewBg,
            error = painterResource(R.drawable.img_vibegram_auth_bg),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Atmospheric obsidian gradient scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = if (isLight) 0.35f else 0.55f),
                        0.45f to Color(0xFF08090C).copy(alpha = if (isLight) 0.48f else 0.72f),
                        1.0f to if (isLight) Color(0xFF141110).copy(alpha = 0.82f) else Color(0xFF050608).copy(alpha = 0.96f),
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Theme toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(
                    onClick = { viewModel.cycleTheme() },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .testTag("auth_theme_toggle"),
                ) {
                    Icon(
                        imageVector = if (isLight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = "Switch light or dark theme",
                        tint = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Hero VibeGram Branding
            VeloWordmark(
                fontSizeSp = 34f,
                textColor = Color.White,
                showIcon = true,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Moments That Connect.",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                ),
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))

            // Frosted Glass Auth Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    // Segmented Pill Tabs: Login | Sign Up | Reset Password
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AuthTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val label = if (tab == AuthTab.RESET) "Reset" else tab.label
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeloCoral else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        activeTab = tab
                                        errorMsg = null
                                        successMsg = null
                                    }
                                    .testTag("auth_tab_${tab.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "vibegram_auth_tab_content",
                    ) { tab ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (tab) {
                                AuthTab.SIGN_IN -> {
                                    Text(
                                        text = "Welcome back",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "Sign in to pick up right where you left off.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = loginIdentifier,
                                        onValueChange = { loginIdentifier = it; errorMsg = null; successMsg = null },
                                        label = { Text("Email or username") },
                                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("login_identifier_input"),
                                    )
                                    OutlinedTextField(
                                        value = loginPassword,
                                        onValueChange = { loginPassword = it; errorMsg = null; successMsg = null },
                                        label = { Text("Password") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { showPassword = !showPassword }) {
                                                Icon(
                                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Toggle password visibility",
                                                )
                                            }
                                        },
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("login_password_input"),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { rememberMe = !rememberMe }
                                                .padding(end = 8.dp),
                                        ) {
                                            Checkbox(
                                                checked = rememberMe,
                                                onCheckedChange = { rememberMe = it },
                                                colors = CheckboxDefaults.colors(checkedColor = VeloCoral),
                                                modifier = Modifier.testTag("login_remember_me"),
                                            )
                                            Text("Remember me", style = MaterialTheme.typography.bodySmall)
                                        }
                                        TextButton(
                                            onClick = {
                                                if (loginIdentifier.contains("@")) resetEmail = loginIdentifier
                                                activeTab = AuthTab.RESET
                                                errorMsg = null
                                                successMsg = null
                                            },
                                            modifier = Modifier.testTag("login_forgot_password_button"),
                                        ) {
                                            Text("Forgot password?", color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }

                                AuthTab.SIGN_UP -> {
                                    Text(
                                        text = "Create your account",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    // Profile Photo Upload
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                            .clickable {
                                                avatarPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .padding(12.dp)
                                            .testTag("signup_pick_avatar"),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, Brush.linearGradient(listOf(VeloCoral, VeloAmber)), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (avatarUri.isNotBlank()) {
                                                AsyncImage(
                                                    model = avatarUri,
                                                    contentDescription = "Selected profile picture",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = VeloCoral)
                                            }
                                        }
                                        Column {
                                            Text("Profile photo", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                if (avatarUri.isBlank()) "Tap to upload from gallery (optional)" else "Photo attached — tap to change",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = fullName,
                                        onValueChange = { fullName = it; errorMsg = null },
                                        label = { Text("Full name *") },
                                        leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("signup_display_name_input"),
                                    )

                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = { username = it.lowercase(); errorMsg = null },
                                        label = { Text("Unique username *") },
                                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                                        trailingIcon = {
                                            when (usernameAvailable) {
                                                true -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Available", tint = StatusOnline)
                                                false -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Taken", tint = MaterialTheme.colorScheme.error)
                                                null -> {}
                                            }
                                        },
                                        supportingText = {
                                            when (usernameAvailable) {
                                                true -> Text("@${SecurityUtils.normalizeUsername(username)} is available", color = StatusOnline)
                                                false -> Text("Username already taken", color = MaterialTheme.colorScheme.error)
                                                null -> Text("3–24 chars: lowercase letters, numbers, . or _")
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("signup_username_input"),
                                    )

                                    OutlinedTextField(
                                        value = signUpEmail,
                                        onValueChange = { signUpEmail = it; errorMsg = null },
                                        label = { Text("Email address *") },
                                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("signup_email_input"),
                                    )

                                    OutlinedTextField(
                                        value = phoneNumber,
                                        onValueChange = { phoneNumber = it; errorMsg = null },
                                        label = { Text("Mobile number (optional)") },
                                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("signup_phone_input"),
                                    )

                                    OutlinedTextField(
                                        value = dateOfBirth,
                                        onValueChange = { dateOfBirth = it; errorMsg = null },
                                        label = { Text("Date of birth * (YYYY-MM-DD)") },
                                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { showDatePicker = true }) {
                                                Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick date of birth")
                                            }
                                        },
                                        supportingText = { Text("Must be 13+ years old. Kept private.") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_dob_input"),
                                    )

                                    Text("Gender (optional)", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        GENDER_OPTIONS.forEach { option ->
                                            FilterChip(
                                                selected = gender == option,
                                                onClick = { gender = option },
                                                label = { Text(option, style = MaterialTheme.typography.labelMedium) },
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = signUpPassword,
                                        onValueChange = { signUpPassword = it; errorMsg = null },
                                        label = { Text("Password * (6+ chars)") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { showPassword = !showPassword }) {
                                                Icon(
                                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Toggle password visibility",
                                                )
                                            }
                                        },
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("signup_password_input"),
                                    )

                                    val passwordMismatch = confirmPassword.isNotEmpty() && signUpPassword != confirmPassword
                                    OutlinedTextField(
                                        value = confirmPassword,
                                        onValueChange = { confirmPassword = it; errorMsg = null },
                                        label = { Text("Confirm password *") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                                Icon(
                                                    if (showConfirmPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Toggle confirm password visibility",
                                                )
                                            }
                                        },
                                        isError = passwordMismatch,
                                        supportingText = {
                                            if (passwordMismatch) Text("Passwords do not match", color = MaterialTheme.colorScheme.error)
                                        },
                                        visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("signup_confirm_password_input"),
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { acceptedTerms = !acceptedTerms },
                                    ) {
                                        Checkbox(
                                            checked = acceptedTerms,
                                            onCheckedChange = { acceptedTerms = it },
                                            colors = CheckboxDefaults.colors(checkedColor = VeloCoral),
                                            modifier = Modifier.testTag("signup_terms_checkbox"),
                                        )
                                        Text("I agree to the ", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "Terms & Conditions",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.clickable { showTermsDialog = true },
                                        )
                                    }
                                }

                                AuthTab.RESET -> {
                                    Text(
                                        text = "Reset Password",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = if (pendingReset == null) {
                                            "Enter your registered email to receive a 6-digit password reset code."
                                        } else {
                                            "Enter the 6-digit code sent to ${pendingReset!!.email} and choose a new password."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )

                                    OutlinedTextField(
                                        value = resetEmail,
                                        onValueChange = { resetEmail = it; errorMsg = null; successMsg = null },
                                        label = { Text("Account email") },
                                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true,
                                        enabled = pendingReset == null,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("reset_email_input"),
                                    )

                                    pendingReset?.let { result ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    "Local Delivery Preview (on-device database mode)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    "Verification code: ${result.localDeliveryPreviewCode}",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                                Text(
                                                    "Expires in 15 minutes · Single use",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = resetCode,
                                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) resetCode = it; errorMsg = null },
                                            label = { Text("6-digit verification code") },
                                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("reset_code_input"),
                                        )
                                        OutlinedTextField(
                                            value = resetNewPassword,
                                            onValueChange = { resetNewPassword = it; errorMsg = null },
                                            label = { Text("New password (6+ chars)") },
                                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showPassword = !showPassword }) {
                                                    Icon(
                                                        if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Toggle password visibility",
                                                    )
                                                }
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("reset_password_input"),
                                        )
                                        OutlinedTextField(
                                            value = resetConfirmPassword,
                                            onValueChange = { resetConfirmPassword = it; errorMsg = null },
                                            label = { Text("Confirm new password") },
                                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                            visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("reset_confirm_password_input"),
                                        )
                                        TextButton(onClick = { pendingReset = null; resetCode = ""; errorMsg = null }) {
                                            Text("Use a different email / resend code")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (successMsg != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = successMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Large Coral-Orange Primary Action Button
                    Button(
                        onClick = {
                            errorMsg = null
                            successMsg = null
                            when (activeTab) {
                                AuthTab.SIGN_IN -> viewModel.signIn(
                                    emailOrUsername = loginIdentifier,
                                    password = loginPassword,
                                    rememberMe = rememberMe,
                                    onError = { errorMsg = it },
                                    onSuccess = {},
                                )

                                AuthTab.SIGN_UP -> viewModel.signUp(
                                    fullName = fullName,
                                    username = username,
                                    email = signUpEmail,
                                    phoneNumber = phoneNumber,
                                    password = signUpPassword,
                                    confirmPassword = confirmPassword,
                                    avatarUri = avatarUri,
                                    dateOfBirth = dateOfBirth,
                                    gender = if (gender == "Prefer not to say") "" else gender,
                                    acceptedTerms = acceptedTerms,
                                    rememberMe = rememberMe,
                                    onError = { errorMsg = it },
                                    onSuccess = {},
                                )

                                AuthTab.RESET -> {
                                    if (pendingReset == null) {
                                        viewModel.requestPasswordReset(
                                            email = resetEmail,
                                            onError = { errorMsg = it },
                                            onSuccess = { result ->
                                                pendingReset = result
                                                successMsg = "Verification code generated for ${result.email}."
                                            },
                                        )
                                    } else {
                                        viewModel.confirmPasswordReset(
                                            email = pendingReset!!.email,
                                            code = resetCode,
                                            newPassword = resetNewPassword,
                                            confirmPassword = resetConfirmPassword,
                                            onError = { errorMsg = it },
                                            onSuccess = {
                                                loginIdentifier = pendingReset!!.email
                                                loginPassword = ""
                                                pendingReset = null
                                                resetCode = ""
                                                resetNewPassword = ""
                                                resetConfirmPassword = ""
                                                activeTab = AuthTab.SIGN_IN
                                                successMsg = "Password updated! Sign in with your new password."
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VeloCoral,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("auth_submit_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = when (activeTab) {
                                    AuthTab.SIGN_IN -> "Login"
                                    AuthTab.SIGN_UP -> "Create Account"
                                    AuthTab.RESET -> if (pendingReset == null) "Send Reset Code" else "Reset Password"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    if (activeTab == AuthTab.SIGN_IN) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { activeTab = AuthTab.SIGN_UP; errorMsg = null; successMsg = null },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("create_new_account_link"),
                        ) {
                            Text(
                                text = "New to VibeGram? Create new account",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "VibeGram · Encrypted local session storage · First account gets Admin access",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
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
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms & Conditions") },
            text = {
                Text(
                    "By creating a VibeGram account you agree to follow community safety guidelines, respect others' privacy, refrain from abusive or misleading content, and maintain control of your password. Private details like email, mobile number, and date of birth are never displayed publicly on your profile.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(onClick = { acceptedTerms = true; showTermsDialog = false }) {
                    Text("Accept")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTermsDialog = false }) { Text("Close") }
            },
        )
    }
}
