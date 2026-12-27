package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

data class PlatformConfig(
    val allowRegistrations: Boolean = true,
    val autoHideReported: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maxCaptionLength: Int = 500,
) {
    companion object {
        const val KEY_ALLOW_REG = "allow_registrations"
        const val KEY_AUTO_HIDE = "auto_hide_reported"
        const val KEY_MAINTENANCE = "maintenance_mode"
        const val KEY_MAX_CAPTION = "max_caption_length"

        fun fromEntities(list: List<PlatformSettingEntity>): PlatformConfig {
            val map = list.associate { it.key to it.value }
            return PlatformConfig(
                allowRegistrations = map[KEY_ALLOW_REG]?.toBooleanStrictOrNull() ?: true,
                autoHideReported = map[KEY_AUTO_HIDE]?.toBooleanStrictOrNull() ?: false,
                maintenanceMode = map[KEY_MAINTENANCE]?.toBooleanStrictOrNull() ?: false,
                maxCaptionLength = map[KEY_MAX_CAPTION]?.toIntOrNull()?.coerceIn(100, 2000) ?: 500,
            )
        }
    }
}

data class PasswordResetRequestResult(
    val email: String,
    val expiresAtMs: Long,
    val localDeliveryPreviewCode: String,
)

class VeloRepository(
    private val dao: VeloDao,
    private val prefs: PreferencesManager,
    private val appContext: Context,
) {
    val currentUserId: Flow<String?> = prefs.currentUserId
    val rememberMe: Flow<Boolean> = prefs.rememberMe
    val lastIdentifier: Flow<String> = prefs.lastIdentifier
    val lastActiveTab: Flow<String> = prefs.lastActiveTab
    val themeMode: Flow<ThemeMode> = prefs.themeMode
    val reelsEngine = ReelsEngineRepository(dao, prefs)

    val allUsers: Flow<List<UserEntity>> = dao.observeAllUsers()
    val allProfiles: Flow<List<UserProfileEntity>> = dao.observeAllProfiles()
    val allFollows: Flow<List<FollowEntity>> = dao.observeAllFollows()
    val allPendingFollowRequests: Flow<List<FollowRequestEntity>> = dao.observeAllPendingFollowRequests()
    val allPosts: Flow<List<PostEntity>> = dao.observeAllActivePosts()
    val allPostMedia: Flow<List<PostMediaEntity>> = dao.observeAllPostMedia()
    val allHashtags: Flow<List<HashtagEntity>> = dao.observeAllHashtags()
    val allLikes: Flow<List<LikeEntity>> = dao.observeAllLikes()
    val allComments: Flow<List<CommentEntity>> = dao.observeAllComments()
    val allCommentLikes: Flow<List<CommentLikeEntity>> = dao.observeAllCommentLikes()
    val allStories: Flow<List<StoryEntity>> = dao.observeAllStories()
    val allStoryMedia: Flow<List<StoryMediaEntity>> = dao.observeAllStoryMedia()
    val allStoryViews: Flow<List<StoryViewEntity>> = dao.observeAllStoryViews()
    val allStoryReactions: Flow<List<StoryReactionEntity>> = dao.observeAllStoryReactions()
    val allStoryReplies: Flow<List<StoryReplyEntity>> = dao.observeAllStoryReplies()
    val allStoryHighlights: Flow<List<StoryHighlightEntity>> = dao.observeAllStoryHighlights()
    val allStoryHighlightItems: Flow<List<StoryHighlightItemEntity>> = dao.observeAllStoryHighlightItems()
    val allCloseFriends: Flow<List<CloseFriendEntity>> = dao.observeAllCloseFriends()
    val allHiddenStories: Flow<List<HiddenStoryEntity>> = dao.observeAllHiddenStories()
    val allStoryArchive: Flow<List<StoryArchiveEntity>> = dao.observeAllStoryArchive()
    val allConversations: Flow<List<ConversationEntity>> = dao.observeAllConversations()
    val allConversationMembers: Flow<List<ConversationMemberEntity>> = dao.observeAllConversationMembers()
    val allMessageMedia: Flow<List<MessageMediaEntity>> = dao.observeAllMessageMedia()
    val allMessageReactions: Flow<List<MessageReactionEntity>> = dao.observeAllMessageReactions()
    val allMessageReceipts: Flow<List<MessageReceiptEntity>> = dao.observeAllMessageReceipts()
    val allMessageRequests: Flow<List<MessageRequestEntity>> = dao.observeAllMessageRequests()
    val allGroupSettings: Flow<List<GroupSettingsEntity>> = dao.observeAllGroupSettings()
    val allPinnedMessages: Flow<List<PinnedMessageEntity>> = dao.observeAllPinnedMessages()
    val allBlocks: Flow<List<BlockEntity>> = dao.observeAllBlocks()
    val allBlockedUsers: Flow<List<BlockedUserEntity>> = dao.observeAllBlockedUsers()
    val allReports: Flow<List<ReportEntity>> = dao.observeAllReports()
    val settings: Flow<List<PlatformSettingEntity>> = dao.observeSettings()

    fun observeAccountSettings(userId: String): Flow<AccountSettingsEntity?> =
        dao.observeAccountSettings(userId)

    fun observeActiveStories(now: Long = System.currentTimeMillis()): Flow<List<StoryEntity>> =
        dao.observeActiveStories(now)

    fun observeSavedCollections(userId: String): Flow<List<SavedCollectionEntity>> =
        dao.observeSavedCollections(userId)

    fun observeSavedPosts(userId: String): Flow<List<SavedPostEntity>> =
        dao.observeSavedPosts(userId)

    fun observeMessages(userId: String): Flow<List<MessageEntity>> =
        dao.observeMessagesForUser(userId)

    fun observeNotifications(userId: String): Flow<List<NotificationEntity>> =
        dao.observeNotifications(userId)

    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)

    suspend fun setLastActiveTab(route: String) = prefs.setLastActiveTab(route)

    suspend fun initializeDefaults() {
        dao.purgeExpiredStories(System.currentTimeMillis())
        reelsEngine.ensureSeededCategories()
        if (dao.getSetting(PlatformConfig.KEY_ALLOW_REG) == null) {
            dao.upsertSetting(PlatformSettingEntity(PlatformConfig.KEY_ALLOW_REG, "true"))
        }
        if (dao.getSetting(PlatformConfig.KEY_AUTO_HIDE) == null) {
            dao.upsertSetting(PlatformSettingEntity(PlatformConfig.KEY_AUTO_HIDE, "false"))
        }
        if (dao.getSetting(PlatformConfig.KEY_MAINTENANCE) == null) {
            dao.upsertSetting(PlatformSettingEntity(PlatformConfig.KEY_MAINTENANCE, "false"))
        }
        if (dao.getSetting(PlatformConfig.KEY_MAX_CAPTION) == null) {
            dao.upsertSetting(PlatformSettingEntity(PlatformConfig.KEY_MAX_CAPTION, "500"))
        }
    }

    suspend fun persistPickedMedia(uri: Uri): Result<Pair<String, String>> =
        MediaStorageHelper.copyMediaToAppStorage(appContext, uri)

    suspend fun persistPickedMediaDetailed(
        uri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<StoredMediaResult> =
        MediaStorageHelper.storeValidatedMedia(appContext, uri, onProgress)

    suspend fun bakePhotoEdits(
        sourceUri: String,
        params: PhotoEditParams,
    ): Result<StoredMediaResult> =
        PhotoEditorHelper.bakeEditsToStorage(appContext, sourceUri, params)

    suspend fun isUsernameAvailable(username: String, excludingUserId: String? = null): Boolean {
        val clean = SecurityUtils.normalizeUsername(username)
        if (!SecurityUtils.isValidUsername(clean)) return false
        val existing = dao.getUserByUsername(clean) ?: return true
        return excludingUserId != null && existing.id == excludingUserId
    }

    suspend fun searchUsersByUsername(query: String): List<UserEntity> {
        val clean = query.trim().removePrefix("@")
        if (clean.isEmpty()) return emptyList()
        return dao.searchUsersByUsername(clean)
    }

    // --- AUTH ---
    suspend fun signUp(
        fullName: String,
        username: String,
        email: String,
        phoneNumber: String,
        password: String,
        confirmPassword: String,
        avatarUri: String,
        dateOfBirth: String,
        gender: String,
        acceptedTerms: Boolean,
        rememberMe: Boolean = true,
    ): Result<UserEntity> = runCatching {
        val allowReg = dao.getSetting(PlatformConfig.KEY_ALLOW_REG)?.toBooleanStrictOrNull() ?: true
        if (!allowReg) throw IllegalStateException("New registrations are currently paused by an admin.")

        val cleanFullName = fullName.trim()
        val cleanUsername = SecurityUtils.normalizeUsername(username)
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phoneNumber.trim()
        val cleanDob = dateOfBirth.trim()
        val cleanGender = gender.trim().take(32)

        require(cleanFullName.length in 2..50) { "Enter your full name (2–50 characters)." }
        require(SecurityUtils.isValidUsername(cleanUsername)) {
            "Username must be 3–24 characters using lowercase letters, numbers, dots, or underscores."
        }
        require(SecurityUtils.isValidEmail(cleanEmail)) { "Enter a valid email address." }
        require(SecurityUtils.isValidPhone(cleanPhone)) { "Enter a valid mobile number or leave it blank." }
        require(password.length >= 6) { "Password must be at least 6 characters." }
        require(password == confirmPassword) { "Passwords do not match." }
        require(SecurityUtils.isValidDateOfBirth(cleanDob)) { "Select a valid date of birth (must be 13+ years old)." }
        require(acceptedTerms) { "Please accept the Terms and Conditions to continue." }

        if (dao.getUserByEmail(cleanEmail) != null) {
            throw IllegalStateException("An account with this email already exists.")
        }
        if (dao.getUserByUsername(cleanUsername) != null) {
            throw IllegalStateException("That username is already taken.")
        }

        val isFirstUser = dao.getUsersCount() == 0
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(password, salt)
        val now = System.currentTimeMillis()
        val handleId = generateUniqueHandleId()

        val user = UserEntity(
            id = SecurityUtils.newId(),
            userHandleId = handleId,
            email = cleanEmail,
            username = cleanUsername,
            displayName = cleanFullName,
            passwordHash = hash,
            passwordSalt = salt,
            avatarUri = avatarUri,
            isAdmin = isFirstUser,
            isVerified = isFirstUser,
            isOnline = true,
            lastActiveAt = now,
            createdAt = now,
        )
        dao.insertUser(user)
        dao.upsertProfile(
            UserProfileEntity(
                userId = user.id,
                website = "",
                phoneNumber = cleanPhone,
                dateOfBirth = cleanDob,
                gender = cleanGender,
                acceptedTermsAt = now,
                updatedAt = now,
            )
        )
        dao.upsertAccountSettings(
            AccountSettingsEntity(
                userId = user.id,
                isPrivate = false,
                showOnlineStatus = true,
                updatedAt = now,
            )
        )
        issueSession(user.id, cleanEmail)
        user
    }

    private suspend fun generateUniqueHandleId(): String {
        repeat(10) {
            val candidate = SecurityUtils.generateUserHandleId()
            if (candidate.isNotBlank()) return candidate
        }
        return "VL-${SecurityUtils.newId().take(6).uppercase()}"
    }

    suspend fun signIn(
        emailOrUsername: String,
        password: String,
        rememberMe: Boolean = true,
    ): Result<UserEntity> = runCatching {
        val key = emailOrUsername.trim()
        require(key.isNotEmpty()) { "Enter your email or username." }
        require(password.isNotEmpty()) { "Enter your password." }

        val user = if (key.contains("@")) {
            dao.getUserByEmail(key.lowercase())
        } else {
            dao.getUserByUsername(SecurityUtils.normalizeUsername(key))
        } ?: throw IllegalStateException("No account found matching those details.")

        if (!SecurityUtils.verifyPassword(password, user.passwordSalt, user.passwordHash)) {
            throw IllegalStateException("Incorrect password. Please try again.")
        }
        if (user.isSuspended) {
            throw IllegalStateException("This account has been suspended by a moderator.")
        }

        dao.setUserOnline(user.id, true)
        issueSession(user.id, key)
        user
    }

    /**
     * Creates a persistent session row with hashed CSPRNG access & refresh tokens
     * and stores the raw tokens securely in PreferencesManager.
     */
    suspend fun issueSession(userId: String, identifier: String? = null): AuthSessionEntity {
        val now = System.currentTimeMillis()
        val sessionId = SecurityUtils.newId()
        val rawAccess = SecurityUtils.generateOpaqueToken(32)
        val rawRefresh = SecurityUtils.generateOpaqueToken(48)
        val accessSalt = SecurityUtils.generateSalt()
        val refreshSalt = SecurityUtils.generateSalt()
        val session = AuthSessionEntity(
            id = sessionId,
            userId = userId,
            accessTokenHash = SecurityUtils.hashToken(rawAccess, accessSalt),
            accessTokenSalt = accessSalt,
            accessTokenExpiresAt = now + ACCESS_TOKEN_TTL_MS,
            refreshTokenHash = SecurityUtils.hashToken(rawRefresh, refreshSalt),
            refreshTokenSalt = refreshSalt,
            refreshTokenExpiresAt = now + REFRESH_TOKEN_TTL_MS,
            createdAt = now,
            lastRefreshedAt = now,
            revokedAt = null,
        )
        dao.insertAuthSession(session)
        prefs.saveSessionTokens(
            userId = userId,
            sessionId = sessionId,
            accessToken = rawAccess,
            refreshToken = rawRefresh,
            identifier = identifier,
        )
        return session
    }

    /**
     * Restores the saved session across app restarts.
     * - Valid access token: restores immediately.
     * - Expired access token + valid refresh token: automatically rotates & refreshes both tokens.
     * - Legacy pre-v4 user with only current_user_id saved: upgrades seamlessly to real tokens.
     * - Missing, revoked, expired refresh token, or suspended/deleted user: clears session and returns null.
     */
    suspend fun restoreAndRefreshSession(nowMs: Long = System.currentTimeMillis()): UserEntity? {
        val stored = prefs.readStoredSession()

        // Case 1: Full token pair exists — validate & auto-refresh
        if (stored.hasTokens) {
            val sessionId = stored.sessionId!!
            val session = dao.getAuthSessionById(sessionId)
            if (session == null || session.revokedAt != null) {
                prefs.clearSession()
                return null
            }

            val user = dao.getUserById(session.userId)
            if (user == null || user.isSuspended) {
                dao.revokeAuthSession(session.id, nowMs)
                prefs.clearSession()
                return null
            }

            val accessValid = session.accessTokenExpiresAt > nowMs &&
                SecurityUtils.verifyToken(stored.accessToken!!, session.accessTokenSalt, session.accessTokenHash)
            if (accessValid) {
                dao.touchAuthSession(session.id, nowMs)
                dao.setUserOnline(user.id, true, nowMs)
                return user
            }

            // Access token expired or mismatched — try rotating using the refresh token
            val refreshValid = session.refreshTokenExpiresAt > nowMs &&
                SecurityUtils.verifyToken(stored.refreshToken!!, session.refreshTokenSalt, session.refreshTokenHash)
            if (refreshValid) {
                val newAccess = SecurityUtils.generateOpaqueToken(32)
                val newRefresh = SecurityUtils.generateOpaqueToken(48)
                val newAccessSalt = SecurityUtils.generateSalt()
                val newRefreshSalt = SecurityUtils.generateSalt()
                dao.rotateAuthSessionTokens(
                    sessionId = session.id,
                    accessHash = SecurityUtils.hashToken(newAccess, newAccessSalt),
                    accessSalt = newAccessSalt,
                    accessExpiresAt = nowMs + ACCESS_TOKEN_TTL_MS,
                    refreshHash = SecurityUtils.hashToken(newRefresh, newRefreshSalt),
                    refreshSalt = newRefreshSalt,
                    refreshExpiresAt = nowMs + REFRESH_TOKEN_TTL_MS,
                    now = nowMs,
                )
                prefs.saveSessionTokens(
                    userId = user.id,
                    sessionId = session.id,
                    accessToken = newAccess,
                    refreshToken = newRefresh,
                )
                dao.setUserOnline(user.id, true, nowMs)
                return user
            }

            // Both expired or refresh token invalid — revoke & require login
            dao.revokeAuthSession(session.id, nowMs)
            prefs.clearSession()
            return null
        }

        // Case 2: Seamless upgrade for pre-v4 logged-in users who only had current_user_id stored
        val legacyUserId = stored.userId
        if (!legacyUserId.isNullOrBlank()) {
            val user = dao.getUserById(legacyUserId)
            if (user != null && !user.isSuspended) {
                dao.setUserOnline(user.id, true, nowMs)
                issueSession(user.id, user.email)
                return user
            } else {
                prefs.clearSession()
            }
        }
        return null
    }

    suspend fun requestPasswordReset(email: String): Result<PasswordResetRequestResult> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(SecurityUtils.isValidEmail(cleanEmail)) { "Enter a valid email address." }
        val user = dao.getUserByEmail(cleanEmail)
            ?: throw IllegalStateException("No account found with that email address.")

        val rawCode = SecurityUtils.generateResetCode()
        val salt = SecurityUtils.generateSalt()
        val codeHash = SecurityUtils.hashPassword(rawCode, salt)
        val expiresAt = System.currentTimeMillis() + RESET_TOKEN_TTL_MS

        dao.insertPasswordResetToken(
            PasswordResetTokenEntity(
                id = SecurityUtils.newId(),
                userId = user.id,
                email = cleanEmail,
                codeHash = codeHash,
                codeSalt = salt,
                expiresAt = expiresAt,
            )
        )
        PasswordResetRequestResult(
            email = cleanEmail,
            expiresAtMs = expiresAt,
            localDeliveryPreviewCode = rawCode,
        )
    }

    suspend fun confirmPasswordReset(
        email: String,
        resetCode: String,
        newPassword: String,
        confirmPassword: String,
    ): Result<Unit> = runCatching {
        val cleanEmail = email.trim().lowercase()
        val cleanCode = resetCode.trim()
        require(SecurityUtils.isValidEmail(cleanEmail)) { "Enter a valid email address." }
        require(cleanCode.length == 6 && cleanCode.all { it.isDigit() }) { "Enter the 6-digit verification code." }
        require(newPassword.length >= 6) { "New password must be at least 6 characters." }
        require(newPassword == confirmPassword) { "New passwords do not match." }

        val token = dao.getLatestActiveResetToken(cleanEmail)
            ?: throw IllegalStateException("No active reset request found. Request a new code.")
        val now = System.currentTimeMillis()
        if (token.expiresAt < now) {
            dao.markResetTokenUsed(token.id, now)
            throw IllegalStateException("Reset code has expired. Please request a new one.")
        }
        if (!SecurityUtils.verifyPassword(cleanCode, token.codeSalt, token.codeHash)) {
            throw IllegalStateException("Invalid verification code.")
        }

        val user = dao.getUserById(token.userId)
            ?: throw IllegalStateException("Account no longer exists.")
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(newPassword, salt)
        dao.updatePassword(user.id, hash, salt)
        dao.markResetTokenUsed(token.id, now)
        dao.revokeAllUserSessions(user.id, now)
    }

    suspend fun changePassword(
        userId: String,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
    ): Result<Unit> = runCatching {
        val user = dao.getUserById(userId) ?: throw IllegalStateException("Account not found.")
        require(newPassword.length >= 6) { "New password must be at least 6 characters." }
        require(newPassword == confirmPassword) { "New passwords do not match." }
        require(newPassword != currentPassword) { "New password must be different from your current password." }
        if (!SecurityUtils.verifyPassword(currentPassword, user.passwordSalt, user.passwordHash)) {
            throw IllegalStateException("Current password is incorrect.")
        }
        val now = System.currentTimeMillis()
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(newPassword, salt)
        dao.updatePassword(user.id, hash, salt)
        dao.revokeAllUserSessions(user.id, now)
        issueSession(user.id, user.email)
    }

    suspend fun signOut(userId: String?) {
        val stored = prefs.readStoredSession()
        val now = System.currentTimeMillis()
        if (!stored.sessionId.isNullOrBlank()) {
            dao.revokeAuthSession(stored.sessionId, now)
        }
        if (!userId.isNullOrBlank()) {
            dao.setUserOnline(userId, false, now)
        }
        prefs.clearSession()
    }

    suspend fun deleteAccount(userId: String, password: String): Result<Unit> = runCatching {
        val user = dao.getUserById(userId) ?: throw IllegalStateException("Account not found.")
        if (!SecurityUtils.verifyPassword(password, user.passwordSalt, user.passwordHash)) {
            throw IllegalStateException("Incorrect password. Account deletion cancelled.")
        }
        dao.deleteUserCascade(userId)
        prefs.clearSession()
    }

    // --- PROFILE & ACCOUNT SETTINGS ---
    suspend fun updateProfile(
        userId: String,
        fullName: String,
        username: String,
        bio: String,
        website: String,
        email: String,
        phoneNumber: String,
        dateOfBirth: String,
        gender: String,
        avatarUri: String,
    ): Result<Unit> = runCatching {
        val current = dao.getUserById(userId) ?: throw IllegalStateException("User not found.")
        val currentProfile = dao.getProfileByUserId(userId)
        val cleanFullName = fullName.trim()
        val cleanUsername = SecurityUtils.normalizeUsername(username)
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phoneNumber.trim()
        val cleanDob = dateOfBirth.trim()
        val cleanGender = gender.trim().take(32)
        val normalizedWebsite = SecurityUtils.normalizeWebsiteUrl(website)
            ?: throw IllegalArgumentException("Enter a valid website URL (e.g. https://example.com).")

        require(cleanFullName.length in 2..50) { "Full name must be 2–50 characters." }
        require(SecurityUtils.isValidUsername(cleanUsername)) {
            "Username must be 3–24 characters using letters, numbers, dots, or underscores."
        }
        require(SecurityUtils.isValidEmail(cleanEmail)) { "Enter a valid email address." }
        require(SecurityUtils.isValidPhone(cleanPhone)) { "Enter a valid mobile number or leave it blank." }
        require(bio.length <= 200) { "Bio must be 200 characters or less." }
        if (cleanDob.isNotEmpty()) {
            require(SecurityUtils.isValidDateOfBirth(cleanDob)) { "Enter a valid date of birth (13+ years old)." }
        }

        if (cleanUsername != current.username && dao.getUserByUsername(cleanUsername) != null) {
            throw IllegalStateException("That username is already taken.")
        }
        if (cleanEmail != current.email && dao.getUserByEmail(cleanEmail) != null) {
            throw IllegalStateException("That email address is already registered.")
        }

        val now = System.currentTimeMillis()
        dao.updateUser(
            current.copy(
                displayName = cleanFullName,
                username = cleanUsername,
                email = cleanEmail,
                bio = bio.trim(),
                avatarUri = avatarUri,
            )
        )
        dao.upsertProfile(
            UserProfileEntity(
                userId = userId,
                website = normalizedWebsite,
                phoneNumber = cleanPhone,
                dateOfBirth = cleanDob.ifEmpty { currentProfile?.dateOfBirth.orEmpty() },
                gender = cleanGender,
                acceptedTermsAt = currentProfile?.acceptedTermsAt ?: current.createdAt,
                updatedAt = now,
            )
        )
    }

    suspend fun updateAccountSettings(settings: AccountSettingsEntity): Result<Unit> = runCatching {
        val current = dao.getUserById(settings.userId) ?: throw IllegalStateException("User not found.")
        val updated = settings.copy(updatedAt = System.currentTimeMillis())
        dao.upsertAccountSettings(updated)
        dao.updateUser(
            current.copy(
                isPrivate = updated.isPrivate,
                showOnlineStatus = updated.showOnlineStatus,
                isOnline = updated.showOnlineStatus,
            )
        )
    }

    suspend fun togglePrivateAccount(userId: String, isPrivate: Boolean): Result<Unit> = runCatching {
        val existing = dao.getAccountSettings(userId) ?: AccountSettingsEntity(userId = userId)
        updateAccountSettings(existing.copy(isPrivate = isPrivate)).getOrThrow()
    }

    suspend fun toggleShowOnlineStatus(userId: String, showOnline: Boolean): Result<Unit> = runCatching {
        val existing = dao.getAccountSettings(userId) ?: AccountSettingsEntity(userId = userId)
        updateAccountSettings(existing.copy(showOnlineStatus = showOnline)).getOrThrow()
    }

    suspend fun toggleFollow(currentUserId: String, targetUserId: String, currentlyFollowing: Boolean): Result<String> = runCatching {
        if (currentUserId == targetUserId) return@runCatching "SELF"
        if (currentlyFollowing) {
            dao.deleteFollow(currentUserId, targetUserId)
            return@runCatching "UNFOLLOWED"
        }
        val target = dao.getUserById(targetUserId) ?: throw IllegalStateException("User not found.")
        if (target.isSuspended) throw IllegalStateException("Account unavailable.")
        if (target.isPrivate) {
            val existing = dao.getFollowRequest(currentUserId, targetUserId)
            if (existing?.status == "PENDING") {
                dao.deleteFollowRequest(currentUserId, targetUserId)
                return@runCatching "REQUEST_CANCELLED"
            }
            val now = System.currentTimeMillis()
            dao.upsertFollowRequest(
                FollowRequestEntity(
                    requesterId = currentUserId,
                    targetId = targetUserId,
                    status = "PENDING",
                    createdAt = now,
                    updatedAt = now,
                )
            )
            notifyUser(
                recipientId = targetUserId,
                actorId = currentUserId,
                type = "FOLLOW_REQUEST",
                referenceId = currentUserId,
                previewText = "requested to follow you",
            )
            "REQUESTED"
        } else {
            dao.deleteFollowRequest(currentUserId, targetUserId)
            dao.insertFollow(FollowEntity(currentUserId, targetUserId))
            notifyUser(
                recipientId = targetUserId,
                actorId = currentUserId,
                type = "FOLLOW",
                referenceId = currentUserId,
                previewText = "started following you",
            )
            "FOLLOWED"
        }
    }

    suspend fun cancelFollowRequest(requesterId: String, targetId: String): Result<Unit> = runCatching {
        dao.deleteFollowRequest(requesterId, targetId)
    }

    suspend fun acceptFollowRequest(ownerId: String, requesterId: String): Result<Unit> = runCatching {
        val req = dao.getFollowRequest(requesterId, ownerId)
            ?: throw IllegalStateException("Follow request not found.")
        if (req.targetId != ownerId) throw SecurityException("You can only accept your own follow requests.")
        dao.insertFollow(FollowEntity(followerId = requesterId, followingId = ownerId))
        dao.deleteFollowRequest(requesterId, ownerId)
        notifyUser(
            recipientId = requesterId,
            actorId = ownerId,
            type = "FOLLOW_ACCEPTED",
            referenceId = ownerId,
            previewText = "accepted your follow request",
        )
    }

    suspend fun rejectFollowRequest(ownerId: String, requesterId: String): Result<Unit> = runCatching {
        val req = dao.getFollowRequest(requesterId, ownerId) ?: return@runCatching
        if (req.targetId != ownerId) throw SecurityException("You can only reject your own follow requests.")
        dao.deleteFollowRequest(requesterId, ownerId)
    }

    suspend fun blockUser(blockerId: String, blockedId: String, reason: String = ""): Result<Unit> = runCatching {
        if (blockerId == blockedId) return@runCatching
        dao.insertBlock(BlockEntity(blockerId, blockedId))
        dao.insertBlockedUser(BlockedUserEntity(blockerId, blockedId, reason))
        dao.removeFollowBetween(blockerId, blockedId)
        dao.removeFollowRequestsBetween(blockerId, blockedId)
        val dmConvId = SecurityUtils.conversationIdFor(blockerId, blockedId)
        dao.deleteMessageRequest(dmConvId, blockerId)
        dao.deleteMessageRequest(dmConvId, blockedId)
    }

    suspend fun unblockUser(blockerId: String, blockedId: String): Result<Unit> = runCatching {
        dao.deleteBlock(blockerId, blockedId)
        dao.deleteBlockedUser(blockerId, blockedId)
    }

    // --- POSTS & REELS ---
    suspend fun createPost(
        authorId: String,
        type: String,
        mediaUri: String,
        caption: String,
        location: String,
    ): Result<PostEntity> = createPostWithMedia(
        authorId = authorId,
        postType = type,
        mediaDrafts = listOf(
            PostMediaDraft(
                uri = mediaUri,
                mediaType = if (type == "REEL") "VIDEO" else type,
            )
        ),
        caption = caption,
        location = location,
        altText = "",
        audience = PostAudience.PUBLIC,
    )

    suspend fun createPostWithMedia(
        authorId: String,
        postType: String,
        mediaDrafts: List<PostMediaDraft>,
        caption: String,
        location: String,
        altText: String,
        audience: PostAudience,
        musicTitle: String = "",
        categoryId: String = "cat_entertainment",
        region: String = "Global",
        durationMs: Long = 15_000L,
        onProgress: (Float) -> Unit = {},
    ): Result<PostEntity> = runCatching {
        val maxLen = dao.getSetting(PlatformConfig.KEY_MAX_CAPTION)?.toIntOrNull() ?: 500
        require(mediaDrafts.isNotEmpty() && mediaDrafts.all { it.uri.isNotBlank() }) {
            "Please select at least one photo or video first."
        }
        require(caption.length <= maxLen) { "Caption must be $maxLen characters or less." }

        val author = dao.getUserById(authorId) ?: throw IllegalStateException("Author account not found.")
        val effectiveAudience = if (author.isPrivate && audience == PostAudience.PUBLIC) {
            PostAudience.FOLLOWERS
        } else audience

        onProgress(0.15f)
        val processedMedia = mutableListOf<PostMediaDraft>()
        mediaDrafts.forEachIndexed { index, draft ->
            val baked = if (draft.mediaType == "PHOTO" && draft.editParams.isModified) {
                bakePhotoEdits(draft.uri, draft.editParams).getOrNull()
            } else null

            val resolved = if (baked != null) {
                draft.copy(
                    uri = baked.uri,
                    width = baked.width,
                    height = baked.height,
                    fileSizeBytes = baked.fileSizeBytes,
                    mimeType = baked.mimeType,
                    filterPreset = draft.editParams.filterPreset.label,
                )
            } else {
                draft.copy(filterPreset = draft.editParams.filterPreset.label)
            }
            processedMedia.add(resolved)
            onProgress(0.15f + 0.55f * ((index + 1).toFloat() / mediaDrafts.size.toFloat()))
        }

        val firstMedia = processedMedia.first()
        val resolvedType = when {
            postType == "REEL" -> "REEL"
            firstMedia.mediaType == "VIDEO" -> "VIDEO"
            else -> "PHOTO"
        }
        val cleanCaption = caption.trim()
        val cleanLocation = location.trim().take(60)
        val cleanAlt = altText.trim().take(280)
        val tags = SecurityUtils.extractHashtags(cleanCaption)
        val now = System.currentTimeMillis()
        val postId = SecurityUtils.newId()

        val post = PostEntity(
            id = postId,
            authorId = authorId,
            type = resolvedType,
            mediaUri = firstMedia.uri,
            coverUri = firstMedia.coverUri,
            caption = cleanCaption,
            hashtagsCsv = tags.joinToString(","),
            location = cleanLocation,
            altText = cleanAlt,
            audience = effectiveAudience.key,
            musicTitle = musicTitle.trim().take(80),
            createdAt = now,
            updatedAt = now,
        )
        dao.insertPost(post)
        onProgress(0.82f)

        val mediaEntities = processedMedia.mapIndexed { idx, item ->
            PostMediaEntity(
                id = SecurityUtils.newId(),
                postId = postId,
                mediaUri = item.uri,
                coverUri = item.coverUri,
                mediaType = item.mediaType,
                orderIndex = idx,
                width = item.width,
                height = item.height,
                fileSizeBytes = item.fileSizeBytes,
                mimeType = item.mimeType,
                altText = cleanAlt,
                filterPreset = item.filterPreset,
            )
        }
        dao.insertPostMediaList(mediaEntities)
        dao.replacePostHashtags(postId, tags, now)
        if (postType == "REEL") {
            reelsEngine.syncReelFromPost(
                post = post,
                categoryId = categoryId,
                region = region,
                durationMs = durationMs,
                thumbnailUri = firstMedia.coverUri,
            )
        }
        onProgress(0.95f)
        notifyMentions(authorId, cleanCaption, postId)
        onProgress(1f)
        post
    }

    suspend fun updatePostDetails(
        postId: String,
        requesterId: String,
        caption: String,
        location: String,
        altText: String,
        audience: PostAudience,
    ): Result<Unit> = runCatching {
        val post = dao.getPostById(postId) ?: throw IllegalStateException("Post not found.")
        if (post.authorId != requesterId) {
            throw SecurityException("You can only edit your own posts.")
        }
        val maxLen = dao.getSetting(PlatformConfig.KEY_MAX_CAPTION)?.toIntOrNull() ?: 500
        val cleanCaption = caption.trim()
        require(cleanCaption.length <= maxLen) { "Caption must be $maxLen characters or less." }

        val author = dao.getUserById(requesterId)
        val effectiveAudience = if (author?.isPrivate == true && audience == PostAudience.PUBLIC) {
            PostAudience.FOLLOWERS
        } else audience

        val tags = SecurityUtils.extractHashtags(cleanCaption)
        val now = System.currentTimeMillis()
        dao.updatePostDetails(
            postId = postId,
            caption = cleanCaption,
            hashtagsCsv = tags.joinToString(","),
            location = location.trim().take(60),
            altText = altText.trim().take(280),
            audience = effectiveAudience.key,
            updatedAt = now,
        )
        dao.replacePostHashtags(postId, tags, now)
        if (post.type == "REEL") {
            dao.updateReelCaption(postId, cleanCaption, tags.joinToString(","), now)
        }
    }

    suspend fun deletePost(postId: String, requesterId: String? = null): Result<Unit> = runCatching {
        val post = dao.getPostById(postId) ?: throw IllegalStateException("Post not found.")
        if (requesterId != null && post.authorId != requesterId) {
            val requester = dao.getUserById(requesterId)
            if (requester?.isAdmin != true) {
                throw SecurityException("You can only delete your own posts.")
            }
        }
        dao.softDeletePost(postId)
        dao.replacePostHashtags(postId, emptyList())
        if (post.type == "REEL") {
            dao.setReelRemoved(postId, true)
            reelsEngine.recomputeCreatorStats(post.authorId)
        }
    }

    suspend fun toggleLike(userId: String, post: PostEntity, currentlyLiked: Boolean): Result<Unit> = runCatching {
        if (currentlyLiked) {
            dao.deleteLike(userId, post.id)
            if (post.type == "REEL") {
                reelsEngine.removeReelLike(userId, post.id)
            }
        } else {
            dao.insertLike(LikeEntity(userId, post.id))
            if (post.type == "REEL") {
                reelsEngine.recordEngagementSignal(userId, post.id, liked = true)
            }
            if (post.authorId != userId) {
                notifyUser(
                    recipientId = post.authorId,
                    actorId = userId,
                    type = "LIKE",
                    referenceId = post.id,
                    previewText = if (post.type == "REEL") "liked your reel" else "liked your post",
                )
            }
        }
    }

    suspend fun toggleSavePost(userId: String, postId: String, currentlySaved: Boolean, collectionId: String = ""): Result<Unit> = runCatching {
        if (currentlySaved) {
            dao.deleteSavedPost(userId, postId)
        } else {
            dao.insertSavedPost(SavedPostEntity(userId = userId, postId = postId, collectionId = collectionId))
            val post = dao.getPostById(postId)
            if (post?.type == "REEL") {
                reelsEngine.recordEngagementSignal(userId, postId, saved = true)
            }
        }
    }

    suspend fun createSavedCollection(userId: String, rawName: String): Result<SavedCollectionEntity> = runCatching {
        val clean = rawName.trim().take(40)
        require(clean.isNotEmpty()) { "Collection name cannot be empty." }
        val entity = SavedCollectionEntity(
            id = SecurityUtils.newId(),
            userId = userId,
            name = clean,
        )
        dao.insertSavedCollection(entity)
        entity
    }

    suspend fun deleteSavedCollection(userId: String, collectionId: String): Result<Unit> = runCatching {
        val col = dao.getSavedCollectionById(collectionId) ?: return@runCatching
        if (col.userId != userId) throw SecurityException("You can only delete your own collections.")
        dao.clearCollectionFromSavedPosts(userId, collectionId)
        dao.deleteSavedCollection(userId, collectionId)
    }

    suspend fun assignPostToCollection(userId: String, postId: String, collectionId: String): Result<Unit> = runCatching {
        if (collectionId.isNotBlank()) {
            val col = dao.getSavedCollectionById(collectionId)
                ?: throw IllegalStateException("Collection not found.")
            if (col.userId != userId) throw SecurityException("You can only organize your own collections.")
        }
        val existing = dao.getSavedPost(userId, postId)
        if (existing == null) {
            dao.insertSavedPost(SavedPostEntity(userId = userId, postId = postId, collectionId = collectionId))
        } else {
            dao.updateSavedPostCollection(userId, postId, collectionId)
        }
    }

    suspend fun recordReelView(postId: String, viewerId: String): Boolean =
        runCatching { dao.recordReelView(postId, viewerId) }.getOrDefault(false)

    suspend fun addComment(
        post: PostEntity,
        authorId: String,
        text: String,
        parentCommentId: String? = null,
    ): Result<Unit> = runCatching {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "Comment cannot be empty." }
        require(clean.length <= 400) { "Comment must be 400 characters or less." }

        val comment = CommentEntity(
            id = SecurityUtils.newId(),
            postId = post.id,
            authorId = authorId,
            parentCommentId = parentCommentId,
            text = clean,
        )
        dao.insertComment(comment)
        if (post.type == "REEL") {
            reelsEngine.recordEngagementSignal(authorId, post.id, commented = true)
        }
        if (post.authorId != authorId) {
            notifyUser(
                recipientId = post.authorId,
                actorId = authorId,
                type = "COMMENT",
                referenceId = post.id,
                previewText = if (parentCommentId == null) "commented: $clean" else "replied: $clean",
            )
        }
        if (parentCommentId != null) {
            val parent = dao.getCommentById(parentCommentId)
            if (parent != null && parent.authorId != authorId && parent.authorId != post.authorId) {
                notifyUser(
                    recipientId = parent.authorId,
                    actorId = authorId,
                    type = "COMMENT",
                    referenceId = post.id,
                    previewText = "replied to your comment: $clean",
                )
            }
        }
        notifyMentions(authorId, clean, post.id)
    }

    suspend fun editComment(commentId: String, requesterId: String, newText: String): Result<Unit> = runCatching {
        val comment = dao.getCommentById(commentId) ?: throw IllegalStateException("Comment not found.")
        if (comment.authorId != requesterId) {
            throw SecurityException("You can only edit your own comments.")
        }
        val clean = newText.trim()
        require(clean.isNotEmpty()) { "Comment cannot be empty." }
        require(clean.length <= 400) { "Comment must be 400 characters or less." }
        dao.updateCommentText(commentId, clean, System.currentTimeMillis())
    }

    suspend fun deleteComment(commentId: String, requesterId: String? = null): Result<Unit> = runCatching {
        if (requesterId != null) {
            val comment = dao.getCommentById(commentId) ?: return@runCatching
            val post = dao.getPostById(comment.postId)
            val requester = dao.getUserById(requesterId)
            val allowed = comment.authorId == requesterId ||
                post?.authorId == requesterId ||
                requester?.isAdmin == true
            if (!allowed) {
                throw SecurityException("You can only delete your own comments.")
            }
        }
        dao.deleteCommentAndReplies(commentId)
    }

    suspend fun toggleCommentLike(userId: String, commentId: String, currentlyLiked: Boolean): Result<Unit> = runCatching {
        if (currentlyLiked) {
            dao.deleteCommentLike(userId, commentId)
        } else {
            dao.insertCommentLike(CommentLikeEntity(userId = userId, commentId = commentId))
            val comment = dao.getCommentById(commentId)
            if (comment != null && comment.authorId != userId) {
                notifyUser(
                    recipientId = comment.authorId,
                    actorId = userId,
                    type = "COMMENT_LIKE",
                    referenceId = comment.postId,
                    previewText = "liked your comment: ${comment.text.take(60)}",
                )
            }
        }
    }

    // --- STORIES (Phase 6) ---
    suspend fun createStory(
        authorId: String,
        mediaUri: String,
        mediaType: String,
        caption: String,
    ): Result<StoryEntity> = createStoriesBatch(
        authorId = authorId,
        drafts = listOf(
            StoryDraft(
                mediaUri = mediaUri,
                mediaType = if (mediaUri.isBlank()) "TEXT" else mediaType,
                caption = caption,
            )
        ),
    ).map { it.first() }

    suspend fun createStoriesBatch(
        authorId: String,
        drafts: List<StoryDraft>,
        onProgress: (Float) -> Unit = {},
    ): Result<List<StoryEntity>> = runCatching {
        require(drafts.isNotEmpty()) { "Add at least one story slide before publishing." }
        val author = dao.getUserById(authorId) ?: throw IllegalStateException("Author account not found.")
        val settings = dao.getAccountSettings(authorId)
        val archiveEnabled = settings?.storyArchiveEnabled ?: true
        val created = mutableListOf<StoryEntity>()
        val now = System.currentTimeMillis()

        drafts.forEachIndexed { idx, draft ->
            val isTextOnly = draft.mediaType == "TEXT"
            if (!isTextOnly) {
                require(draft.mediaUri.isNotBlank()) { "Select a photo or video for your story." }
            } else {
                require(draft.caption.isNotBlank() || draft.overlays.texts.isNotEmpty()) {
                    "Add text to your story before posting."
                }
            }

            val baked = if (draft.mediaType == "PHOTO" && draft.editParams.isModified && draft.mediaUri.isNotBlank()) {
                bakePhotoEdits(draft.mediaUri, draft.editParams).getOrNull()
            } else null

            val resolvedUri = baked?.uri ?: draft.mediaUri
            val resolvedWidth = baked?.width ?: draft.width
            val resolvedHeight = baked?.height ?: draft.height
            val resolvedSize = baked?.fileSizeBytes ?: draft.fileSizeBytes
            val resolvedMime = baked?.mimeType ?: draft.mimeType

            val effectiveAudience = if (author.isPrivate && draft.audience == StoryAudience.EVERYONE) {
                StoryAudience.FOLLOWERS
            } else draft.audience

            val storyId = SecurityUtils.newId()
            val story = StoryEntity(
                id = storyId,
                authorId = authorId,
                mediaUri = resolvedUri,
                mediaType = draft.mediaType,
                caption = draft.caption.trim().take(240),
                audience = effectiveAudience.key,
                backgroundColorHex = draft.backgroundColorHex.ifBlank { "#161B26" },
                overlaysJson = draft.overlays.toJson(),
                musicTrackId = draft.musicTrackId,
                musicTitle = draft.musicTitle.trim().take(80),
                musicArtist = draft.musicArtist.trim().take(80),
                musicStartMs = draft.musicStartMs.coerceAtLeast(0L),
                musicVolume = draft.musicVolume.coerceIn(0f, 1f),
                replyPermission = draft.replyPermission.key,
                allowSharing = draft.allowSharing,
                isArchived = archiveEnabled,
                createdAt = now + idx, // preserve order when creating multiple slides
                expiresAt = now + idx + StoryEntity.STORY_TTL_MS,
            )
            dao.insertStory(story)
            dao.insertStoryMediaList(
                listOf(
                    StoryMediaEntity(
                        id = SecurityUtils.newId(),
                        storyId = storyId,
                        mediaUri = resolvedUri,
                        coverUri = draft.coverUri,
                        mediaType = draft.mediaType,
                        orderIndex = 0,
                        width = resolvedWidth,
                        height = resolvedHeight,
                        fileSizeBytes = resolvedSize,
                        mimeType = resolvedMime,
                        durationMs = if (draft.mediaType == "VIDEO") draft.durationMs.coerceIn(3000L, 60_000L) else 6500L,
                    )
                )
            )
            if (archiveEnabled) {
                dao.insertStoryArchive(
                    StoryArchiveEntity(
                        storyId = storyId,
                        ownerId = authorId,
                        archivedAt = now + idx,
                    )
                )
            }
            val mentionText = "${story.caption} ${draft.overlays.extractAllText()}".trim()
            if (mentionText.isNotBlank()) {
                notifyMentions(authorId, mentionText, storyId)
            }
            created.add(story)
            onProgress(((idx + 1).toFloat() / drafts.size.toFloat()).coerceIn(0f, 1f))
        }
        created
    }

    suspend fun markStoryViewed(storyId: String, viewerId: String) {
        dao.insertStoryView(StoryViewEntity(storyId, viewerId))
    }

    suspend fun getStoryViewersForOwner(storyId: String, requesterId: String): Result<List<UserEntity>> = runCatching {
        val story = dao.getStoryById(storyId) ?: throw IllegalStateException("Story not found.")
        val requester = dao.getUserById(requesterId)
        if (story.authorId != requesterId && requester?.isAdmin != true) {
            throw SecurityException("Only the story owner can view the viewer list.")
        }
        dao.getStoryViews(storyId).mapNotNull { dao.getUserById(it.viewerId) }
    }

    suspend fun toggleStoryLike(story: StoryEntity, senderId: String): Result<Boolean> = runCatching {
        val existing = dao.getStoryLike(story.id, senderId)
        if (existing != null) {
            dao.deleteStoryLike(story.id, senderId)
            false
        } else {
            dao.insertStoryReaction(
                StoryReactionEntity(
                    id = SecurityUtils.newId(),
                    storyId = story.id,
                    senderId = senderId,
                    reaction = "❤️",
                    replyText = "",
                    reactionType = "LIKE",
                )
            )
            if (story.authorId != senderId) {
                notifyUser(
                    recipientId = story.authorId,
                    actorId = senderId,
                    type = "STORY_LIKE",
                    referenceId = story.id,
                    previewText = "liked your story",
                )
            }
            true
        }
    }

    suspend fun reactOrReplyToStory(
        story: StoryEntity,
        senderId: String,
        reaction: String,
        replyText: String = "",
    ): Result<Unit> = runCatching {
        val cleanReply = replyText.trim()
        if (story.authorId != senderId && cleanReply.isNotEmpty()) {
            val allowed = canReplyToStory(story, senderId)
            if (!allowed) throw SecurityException("Replies are restricted for this story.")
        }
        var sentMessageId = ""
        if (story.authorId != senderId && cleanReply.isNotEmpty()) {
            val convId = SecurityUtils.conversationIdFor(senderId, story.authorId)
            sentMessageId = SecurityUtils.newId()
            dao.insertMessage(
                MessageEntity(
                    id = sentMessageId,
                    conversationId = convId,
                    senderId = senderId,
                    receiverId = story.authorId,
                    text = "Story reply: $cleanReply",
                    mediaUri = story.mediaUri,
                    mediaType = if (story.mediaUri.isNotBlank()) story.mediaType else "TEXT",
                    isRead = false,
                )
            )
            dao.insertStoryReply(
                StoryReplyEntity(
                    id = SecurityUtils.newId(),
                    storyId = story.id,
                    senderId = senderId,
                    text = cleanReply,
                    messageId = sentMessageId,
                )
            )
            notifyUser(
                recipientId = story.authorId,
                actorId = senderId,
                type = "STORY_REPLY",
                referenceId = story.id,
                previewText = "replied to your story: $cleanReply",
            )
            notifyMentions(senderId, cleanReply, story.id)
        } else {
            dao.insertStoryReaction(
                StoryReactionEntity(
                    id = SecurityUtils.newId(),
                    storyId = story.id,
                    senderId = senderId,
                    reaction = reaction,
                    replyText = cleanReply,
                    reactionType = "EMOJI",
                )
            )
            if (story.authorId != senderId) {
                notifyUser(
                    recipientId = story.authorId,
                    actorId = senderId,
                    type = "STORY_REACTION",
                    referenceId = story.id,
                    previewText = "reacted $reaction to your story",
                )
                sendMessage(
                    senderId = senderId,
                    receiverId = story.authorId,
                    text = "Reacted $reaction to your story",
                    mediaUri = "",
                    mediaType = "TEXT",
                )
            }
        }
    }

    private suspend fun canReplyToStory(story: StoryEntity, senderId: String): Boolean {
        val perm = StoryReplyPermission.fromKey(story.replyPermission)
        return when (perm) {
            StoryReplyPermission.OFF -> false
            StoryReplyPermission.EVERYONE -> true
            StoryReplyPermission.FOLLOWERS -> isFollowing(senderId, story.authorId)
            StoryReplyPermission.CLOSE_FRIENDS -> isInCloseFriends(story.authorId, senderId)
        }
    }

    private suspend fun isFollowing(followerId: String, targetId: String): Boolean {
        var found = false
        dao.observeAllFollows().collectOnce { list ->
            found = list.any { it.followerId == followerId && it.followingId == targetId }
        }
        return found
    }

    private suspend fun isInCloseFriends(ownerId: String, friendId: String): Boolean {
        var found = false
        dao.observeAllCloseFriends().collectOnce { list ->
            found = list.any { it.ownerId == ownerId && it.friendId == friendId }
        }
        return found
    }

    private suspend fun <T> Flow<T>.collectOnce(block: (T) -> Unit) {
        this.firstOrNull()?.let(block)
    }

    suspend fun canUserViewStoryBackend(storyId: String, viewerId: String): Boolean {
        val story = dao.getStoryById(storyId) ?: return false
        val author = dao.getUserById(story.authorId) ?: return false
        val viewer = dao.getUserById(viewerId)
        if (story.authorId == viewerId || viewer?.isAdmin == true) return true
        if (author.isSuspended) return false

        var blocked = false
        dao.observeAllBlocks().collectOnce { list ->
            blocked = list.any {
                (it.blockerId == author.id && it.blockedId == viewerId) ||
                    (it.blockerId == viewerId && it.blockedId == author.id)
            }
        }
        if (blocked) return false

        var hidden = false
        dao.observeAllHiddenStories().collectOnce { list ->
            hidden = list.any { it.ownerId == author.id && it.hiddenUserId == viewerId }
        }
        if (hidden) return false

        val follows = isFollowing(viewerId, author.id)
        if (author.isPrivate && !follows) return false

        return when (StoryAudience.fromKey(story.audience)) {
            StoryAudience.EVERYONE -> true
            StoryAudience.FOLLOWERS -> follows
            StoryAudience.CLOSE_FRIENDS -> isInCloseFriends(author.id, viewerId)
        }
    }

    suspend fun deleteStory(storyId: String, requesterId: String? = null): Result<Unit> = runCatching {
        val story = dao.getStoryById(storyId) ?: return@runCatching
        if (requesterId != null && story.authorId != requesterId) {
            val requester = dao.getUserById(requesterId)
            if (requester?.isAdmin != true) {
                throw SecurityException("You can only delete your own stories.")
            }
        }
        dao.deleteStory(storyId)
    }

    // --- CLOSE FRIENDS, HIDDEN STORIES & ARCHIVE ---
    suspend fun setCloseFriend(ownerId: String, friendId: String, isCloseFriend: Boolean): Result<Unit> = runCatching {
        if (ownerId == friendId) return@runCatching
        if (isCloseFriend) dao.insertCloseFriend(CloseFriendEntity(ownerId = ownerId, friendId = friendId))
        else dao.deleteCloseFriend(ownerId, friendId)
    }

    suspend fun setStoryHiddenFrom(ownerId: String, targetUserId: String, hidden: Boolean): Result<Unit> = runCatching {
        if (ownerId == targetUserId) return@runCatching
        if (hidden) dao.insertHiddenStory(HiddenStoryEntity(ownerId = ownerId, hiddenUserId = targetUserId))
        else dao.deleteHiddenStory(ownerId, targetUserId)
    }

    suspend fun setStoryArchiveEnabled(userId: String, enabled: Boolean): Result<Unit> = runCatching {
        val existing = dao.getAccountSettings(userId) ?: AccountSettingsEntity(userId = userId)
        dao.upsertAccountSettings(existing.copy(storyArchiveEnabled = enabled, updatedAt = System.currentTimeMillis()))
    }

    // --- STORY HIGHLIGHTS ---
    suspend fun createHighlight(
        ownerId: String,
        title: String,
        storyIds: List<String>,
        coverUri: String = "",
    ): Result<StoryHighlightEntity> = runCatching {
        val cleanTitle = title.trim().take(30)
        require(cleanTitle.isNotEmpty()) { "Highlight title cannot be empty." }
        require(storyIds.isNotEmpty()) { "Select at least one story for this highlight." }
        val resolvedCover = coverUri.ifBlank {
            storyIds.firstNotNullOfOrNull { sid ->
                dao.getStoryById(sid)?.mediaUri?.takeIf { it.isNotBlank() }
            }.orEmpty()
        }
        val now = System.currentTimeMillis()
        val highlight = StoryHighlightEntity(
            id = SecurityUtils.newId(),
            ownerId = ownerId,
            title = cleanTitle,
            coverUri = resolvedCover,
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertStoryHighlight(highlight)
        storyIds.distinct().forEachIndexed { idx, sid ->
            val story = dao.getStoryById(sid)
            if (story != null && story.authorId == ownerId) {
                dao.insertStoryHighlightItem(
                    StoryHighlightItemEntity(
                        highlightId = highlight.id,
                        storyId = sid,
                        orderIndex = idx,
                        addedAt = now,
                    )
                )
            }
        }
        highlight
    }

    suspend fun updateHighlight(
        ownerId: String,
        highlightId: String,
        title: String,
        coverUri: String,
    ): Result<Unit> = runCatching {
        val existing = dao.getStoryHighlightById(highlightId)
            ?: throw IllegalStateException("Highlight not found.")
        if (existing.ownerId != ownerId) {
            throw SecurityException("You can only edit your own highlights.")
        }
        val cleanTitle = title.trim().take(30)
        require(cleanTitle.isNotEmpty()) { "Highlight title cannot be empty." }
        dao.upsertStoryHighlight(
            existing.copy(
                title = cleanTitle,
                coverUri = coverUri,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun addStoryToHighlight(
        ownerId: String,
        highlightId: String,
        storyId: String,
    ): Result<Unit> = runCatching {
        val highlight = dao.getStoryHighlightById(highlightId)
            ?: throw IllegalStateException("Highlight not found.")
        if (highlight.ownerId != ownerId) {
            throw SecurityException("You can only manage your own highlights.")
        }
        val story = dao.getStoryById(storyId) ?: throw IllegalStateException("Story not found.")
        if (story.authorId != ownerId) {
            throw SecurityException("You can only add your own stories to highlights.")
        }
        dao.insertStoryHighlightItem(
            StoryHighlightItemEntity(
                highlightId = highlightId,
                storyId = storyId,
                orderIndex = 999,
                addedAt = System.currentTimeMillis(),
            )
        )
        dao.upsertStoryHighlight(highlight.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun removeStoryFromHighlight(
        ownerId: String,
        highlightId: String,
        storyId: String,
    ): Result<Unit> = runCatching {
        val highlight = dao.getStoryHighlightById(highlightId) ?: return@runCatching
        if (highlight.ownerId != ownerId) {
            throw SecurityException("You can only manage your own highlights.")
        }
        dao.deleteStoryHighlightItem(highlightId, storyId)
        dao.upsertStoryHighlight(highlight.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteHighlight(ownerId: String, highlightId: String): Result<Unit> = runCatching {
        val highlight = dao.getStoryHighlightById(highlightId) ?: return@runCatching
        if (highlight.ownerId != ownerId) {
            throw SecurityException("You can only delete your own highlights.")
        }
        dao.deleteStoryHighlight(highlightId)
    }

    // --- MESSAGING & GROUP CHATS (Phase 7) ---
    private suspend fun isBlockedBetween(a: String, b: String): Boolean {
        var blocked = false
        dao.observeAllBlocks().collectOnce { list ->
            blocked = list.any {
                (it.blockerId == a && it.blockedId == b) || (it.blockerId == b && it.blockedId == a)
            }
        }
        return blocked
    }

    private suspend fun buildPreviewText(
        mediaType: String,
        text: String,
        sharedPostId: String,
        sharedProfileUserId: String,
    ): String = when {
        mediaType == "VOICE" -> "Voice message"
        mediaType == "VIDEO" -> text.ifBlank { "Sent a video" }
        mediaType == "PHOTO" -> text.ifBlank { "Sent a photo" }
        mediaType == "REEL_SHARE" || (sharedPostId.isNotBlank() && mediaType == "REEL") -> "Shared a Reel"
        mediaType == "POST_SHARE" || sharedPostId.isNotBlank() -> "Shared a post"
        mediaType == "PROFILE_SHARE" || sharedProfileUserId.isNotBlank() -> "Shared a profile"
        else -> text.take(90)
    }

    private suspend fun ensureDirectConversation(senderId: String, receiverId: String, now: Long): String {
        val convId = SecurityUtils.conversationIdFor(senderId, receiverId)
        if (dao.getConversationById(convId) == null) {
            dao.upsertConversation(
                ConversationEntity(
                    id = convId,
                    type = "DIRECT",
                    createdByUserId = senderId,
                    lastMessageAt = now,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
        dao.insertConversationMemberIfAbsent(
            ConversationMemberEntity(conversationId = convId, userId = senderId, role = "MEMBER", joinedAt = now)
        )
        dao.insertConversationMemberIfAbsent(
            ConversationMemberEntity(conversationId = convId, userId = receiverId, role = "MEMBER", joinedAt = now)
        )
        return convId
    }

    private suspend fun shouldRouteAsMessageRequest(senderId: String, receiverId: String, convId: String): Boolean {
        if (senderId == receiverId) return false
        val existingReq = dao.getMessageRequest(convId, receiverId)
        if (existingReq?.status == "ACCEPTED") return false
        if (existingReq?.status == "PENDING") return true
        // If receiver has already sent a message in this conversation, treat as accepted
        val existingMsgs = dao.getMessagesForConversation(convId)
        if (existingMsgs.any { it.senderId == receiverId }) return false
        // If receiver follows sender, direct inbox!
        val receiverFollowsSender = isFollowing(receiverId, senderId)
        if (receiverFollowsSender) return false
        val receiverPrefs = dao.getAccountSettings(receiverId)
        val privacy = MessagePrivacy.fromKey(receiverPrefs?.messagePrivacy ?: "EVERYONE")
        if (privacy == MessagePrivacy.NOBODY) {
            throw SecurityException("This user is not accepting new message requests.")
        }
        if (privacy == MessagePrivacy.FOLLOWERS && !isFollowing(senderId, receiverId)) {
            throw SecurityException("Only followers can send messages to this account.")
        }
        // Check if recipient is private and sender doesn't follow them
        val receiver = dao.getUserById(receiverId)
        return receiver?.isPrivate == true || !receiverFollowsSender
    }

    suspend fun sendMessage(
        senderId: String,
        receiverId: String,
        text: String,
        mediaUri: String = "",
        mediaType: String = "TEXT",
        replyToMessageId: String = "",
        forwardedFromUserId: String = "",
        sharedPostId: String = "",
        sharedProfileUserId: String = "",
        audioDurationMs: Long = 0L,
        mimeType: String = "",
        coverUri: String = "",
        fileSizeBytes: Long = 0L,
        clientMessageId: String = SecurityUtils.newId(),
        simulateFailure: Boolean = false,
    ): Result<MessageEntity> = runCatching {
        val cleanText = text.trim()
        require(
            cleanText.isNotEmpty() || mediaUri.isNotBlank() ||
                sharedPostId.isNotBlank() || sharedProfileUserId.isNotBlank()
        ) { "Write a message or attach media." }

        if (clientMessageId.isNotBlank()) {
            val dup = dao.getMessageByClientId(clientMessageId)
            if (dup != null && dup.deliveryStatus != "FAILED") return@runCatching dup
        }

        if (senderId != receiverId && isBlockedBetween(senderId, receiverId)) {
            throw SecurityException("You cannot send messages to a blocked account.")
        }

        val now = System.currentTimeMillis()
        val convId = ensureDirectConversation(senderId, receiverId, now)
        val isRequest = shouldRouteAsMessageRequest(senderId, receiverId, convId)

        val resolvedMediaType = when {
            sharedProfileUserId.isNotBlank() -> "PROFILE_SHARE"
            sharedPostId.isNotBlank() -> if (mediaType == "REEL_SHARE" || mediaType == "REEL") "REEL_SHARE" else "POST_SHARE"
            mediaUri.isNotBlank() -> mediaType
            else -> "TEXT"
        }
        val status = if (simulateFailure) "FAILED" else "SENT"
        val message = MessageEntity(
            id = SecurityUtils.newId(),
            conversationId = convId,
            senderId = senderId,
            receiverId = receiverId,
            text = cleanText,
            mediaUri = mediaUri,
            mediaType = resolvedMediaType,
            isRead = false,
            replyToMessageId = replyToMessageId,
            forwardedFromUserId = forwardedFromUserId,
            sharedPostId = sharedPostId,
            sharedProfileUserId = sharedProfileUserId,
            audioDurationMs = audioDurationMs,
            deliveryStatus = status,
            clientMessageId = clientMessageId,
            createdAt = now,
        )
        dao.insertMessage(message)

        if (mediaUri.isNotBlank() && resolvedMediaType in setOf("PHOTO", "VIDEO", "VOICE")) {
            dao.insertMessageMedia(
                MessageMediaEntity(
                    id = SecurityUtils.newId(),
                    messageId = message.id,
                    mediaUri = mediaUri,
                    coverUri = coverUri,
                    mediaType = resolvedMediaType,
                    mimeType = mimeType,
                    durationMs = audioDurationMs,
                    fileSizeBytes = fileSizeBytes,
                )
            )
        }

        val preview = buildPreviewText(resolvedMediaType, cleanText, sharedPostId, sharedProfileUserId)
        dao.updateConversationPreview(convId, preview, now)
        // Clear typing indicator once message sends
        dao.updateMemberTyping(convId, senderId, 0L)

        if (!simulateFailure && senderId != receiverId) {
            if (isRequest) {
                dao.upsertMessageRequest(
                    MessageRequestEntity(
                        conversationId = convId,
                        senderId = senderId,
                        recipientId = receiverId,
                        status = "PENDING",
                        previewText = preview,
                        createdAt = now,
                        updatedAt = now,
                    )
                )
                notifyUser(
                    recipientId = receiverId,
                    actorId = senderId,
                    type = "MESSAGE_REQUEST",
                    referenceId = convId,
                    previewText = "sent you a message request: $preview",
                )
            } else {
                val member = dao.getConversationMember(convId, receiverId)
                if (member?.isMuted != true) {
                    notifyUser(
                        recipientId = receiverId,
                        actorId = senderId,
                        type = "MESSAGE",
                        referenceId = senderId,
                        previewText = preview,
                    )
                    val sender = dao.getUserById(senderId)
                    if (sender != null) {
                        val prefs = dao.getAccountSettings(receiverId)
                        if (prefs?.notifyMessages != false) {
                            VibeGramNotifier.showMessageNotification(
                                appContext,
                                "@${sender.username}",
                                preview,
                                notificationId = convId.hashCode(),
                            )
                        }
                    }
                }
            }
        }
        message
    }

    suspend fun sendGroupMessage(
        senderId: String,
        conversationId: String,
        text: String,
        mediaUri: String = "",
        mediaType: String = "TEXT",
        replyToMessageId: String = "",
        forwardedFromUserId: String = "",
        sharedPostId: String = "",
        sharedProfileUserId: String = "",
        audioDurationMs: Long = 0L,
        mimeType: String = "",
        coverUri: String = "",
        fileSizeBytes: Long = 0L,
        clientMessageId: String = SecurityUtils.newId(),
    ): Result<MessageEntity> = runCatching {
        val cleanText = text.trim()
        require(
            cleanText.isNotEmpty() || mediaUri.isNotBlank() ||
                sharedPostId.isNotBlank() || sharedProfileUserId.isNotBlank()
        ) { "Write a message or attach media." }

        if (clientMessageId.isNotBlank()) {
            val dup = dao.getMessageByClientId(clientMessageId)
            if (dup != null && dup.deliveryStatus != "FAILED") return@runCatching dup
        }

        val conv = dao.getConversationById(conversationId)
            ?: throw IllegalStateException("Group conversation not found.")
        val member = dao.getConversationMember(conversationId, senderId)
        if (member == null || member.leftAt != 0L) {
            throw SecurityException("Only active group members can send messages.")
        }
        val gSettings = dao.getGroupSettings(conversationId)
        if (gSettings?.onlyAdminsCanMessage == true && member.role != "ADMIN") {
            throw SecurityException("Only group admins can send messages right now.")
        }

        val now = System.currentTimeMillis()
        val resolvedMediaType = when {
            sharedProfileUserId.isNotBlank() -> "PROFILE_SHARE"
            sharedPostId.isNotBlank() -> if (mediaType == "REEL_SHARE" || mediaType == "REEL") "REEL_SHARE" else "POST_SHARE"
            mediaUri.isNotBlank() -> mediaType
            else -> "TEXT"
        }
        val message = MessageEntity(
            id = SecurityUtils.newId(),
            conversationId = conversationId,
            senderId = senderId,
            receiverId = conversationId, // group conversation target
            text = cleanText,
            mediaUri = mediaUri,
            mediaType = resolvedMediaType,
            isRead = false,
            replyToMessageId = replyToMessageId,
            forwardedFromUserId = forwardedFromUserId,
            sharedPostId = sharedPostId,
            sharedProfileUserId = sharedProfileUserId,
            audioDurationMs = audioDurationMs,
            deliveryStatus = "SENT",
            clientMessageId = clientMessageId,
            createdAt = now,
        )
        dao.insertMessage(message)
        if (mediaUri.isNotBlank() && resolvedMediaType in setOf("PHOTO", "VIDEO", "VOICE")) {
            dao.insertMessageMedia(
                MessageMediaEntity(
                    id = SecurityUtils.newId(),
                    messageId = message.id,
                    mediaUri = mediaUri,
                    coverUri = coverUri,
                    mediaType = resolvedMediaType,
                    mimeType = mimeType,
                    durationMs = audioDurationMs,
                    fileSizeBytes = fileSizeBytes,
                )
            )
        }
        val preview = buildPreviewText(resolvedMediaType, cleanText, sharedPostId, sharedProfileUserId)
        dao.updateConversationPreview(conversationId, preview, now)
        dao.updateMemberTyping(conversationId, senderId, 0L)

        val members = dao.getConversationMembers(conversationId).filter { it.userId != senderId && it.leftAt == 0L }
        val sender = dao.getUserById(senderId)
        members.forEach { m ->
            if (!m.isMuted && gSettings?.notificationsEnabled != false) {
                notifyUser(
                    recipientId = m.userId,
                    actorId = senderId,
                    type = "GROUP_MESSAGE",
                    referenceId = conversationId,
                    previewText = "${conv.title.ifBlank { "Group" }}: $preview",
                )
                if (sender != null) {
                    val prefs = dao.getAccountSettings(m.userId)
                    if (prefs?.notifyGroupMessages != false) {
                        VibeGramNotifier.showMessageNotification(
                            appContext,
                            "${conv.title.ifBlank { "Group" }} • @${sender.username}",
                            preview,
                            notificationId = conversationId.hashCode(),
                        )
                    }
                }
            }
        }
        message
    }

    suspend fun retryFailedMessage(messageId: String, requesterId: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId) ?: throw IllegalStateException("Message not found.")
        if (msg.senderId != requesterId) throw SecurityException("You can only retry your own messages.")
        dao.updateMessageStatus(messageId, "SENT")
    }

    suspend fun markPendingMessagesDeliveredForUser(userId: String) {
        runCatching { dao.markPendingMessagesDeliveredForUser(userId) }
    }

    suspend fun markConversationRead(currentUserId: String, otherUserId: String) {
        val convId = if (otherUserId.startsWith("grp_")) otherUserId else SecurityUtils.conversationIdFor(currentUserId, otherUserId)
        markConversationReadById(currentUserId, convId)
    }

    suspend fun markConversationReadById(currentUserId: String, conversationId: String) {
        val now = System.currentTimeMillis()
        val settings = dao.getAccountSettings(currentUserId)
        val allowReadReceipts = settings?.showReadReceipts ?: true
        dao.updateMemberLastRead(conversationId, currentUserId, now)
        if (allowReadReceipts) {
            dao.markConversationRead(conversationId, currentUserId)
            val msgs = dao.getMessagesForConversation(conversationId).filter { it.senderId != currentUserId && !it.isDeleted }
            msgs.forEach { m ->
                val existing = dao.getReceipt(m.id, currentUserId)
                if (existing == null || existing.seenAt == 0L) {
                    dao.upsertMessageReceipt(
                        MessageReceiptEntity(
                            messageId = m.id,
                            userId = currentUserId,
                            deliveredAt = existing?.deliveredAt?.takeIf { it > 0L } ?: now,
                            seenAt = now,
                        )
                    )
                    val conv = dao.getConversationById(conversationId)
                    if (conv?.type == "DIRECT" && m.deliveryStatus != "SEEN") {
                        dao.updateMessageStatus(m.id, "SEEN")
                    }
                }
            }
        } else {
            // Still clear unread status locally while keeping sender's delivered receipt intact
            val msgs = dao.getMessagesForConversation(conversationId).filter { it.senderId != currentUserId }
            msgs.forEach { m ->
                val existing = dao.getReceipt(m.id, currentUserId)
                if (existing == null) {
                    dao.upsertMessageReceipt(
                        MessageReceiptEntity(
                            messageId = m.id,
                            userId = currentUserId,
                            deliveredAt = now,
                            seenAt = 0L,
                        )
                    )
                }
            }
        }
    }

    suspend fun setTyping(conversationId: String, userId: String, isTyping: Boolean) {
        val untilMs = if (isTyping) System.currentTimeMillis() + 5_000L else 0L
        runCatching { dao.updateMemberTyping(conversationId, userId, untilMs) }
    }

    suspend fun toggleMessageReaction(messageId: String, userId: String, emoji: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId) ?: throw IllegalStateException("Message not found.")
        val member = dao.getConversationMember(msg.conversationId, userId)
        val isDirectParticipant = msg.senderId == userId || msg.receiverId == userId
        if ((member == null || member.leftAt != 0L) && !isDirectParticipant) {
            throw SecurityException("Only conversation members can react to messages.")
        }
        val existing = dao.getMessageReaction(messageId, userId)
        if (existing?.emoji == emoji) {
            dao.deleteMessageReaction(messageId, userId)
        } else {
            dao.upsertMessageReaction(MessageReactionEntity(messageId = messageId, userId = userId, emoji = emoji))
            if (msg.senderId != userId) {
                notifyUser(
                    recipientId = msg.senderId,
                    actorId = userId,
                    type = "MESSAGE_REACTION",
                    referenceId = msg.conversationId,
                    previewText = "reacted $emoji to your message",
                )
            }
        }
    }

    suspend fun editMessage(messageId: String, requesterId: String, newText: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId) ?: throw IllegalStateException("Message not found.")
        if (msg.senderId != requesterId) throw SecurityException("You can only edit your own messages.")
        if (msg.isDeleted) throw IllegalStateException("Deleted messages cannot be edited.")
        if (msg.mediaType !in setOf("TEXT", "PHOTO", "VIDEO")) {
            throw IllegalStateException("Only text messages can be edited.")
        }
        val clean = newText.trim()
        require(clean.isNotEmpty()) { "Message cannot be empty." }
        dao.updateMessageText(messageId, clean, System.currentTimeMillis())
        dao.updateConversationPreview(msg.conversationId, clean.take(90), System.currentTimeMillis())
    }

    suspend fun deleteMessage(messageId: String, requesterId: String, forEveryone: Boolean = true): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId) ?: return@runCatching
        if (forEveryone) {
            if (msg.senderId != requesterId) {
                throw SecurityException("You can only unsend your own messages.")
            }
            dao.softDeleteMessage(messageId)
            dao.deletePinnedMessage(msg.conversationId, messageId)
        } else {
            val current = msg.deletedForUserIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            current.add(requesterId)
            dao.updateMessageDeletedForUsers(messageId, current.joinToString(","))
        }
    }

    suspend fun forwardMessage(
        sourceMessageId: String,
        senderId: String,
        targetId: String,
        isGroupTarget: Boolean,
    ): Result<MessageEntity> {
        val src = runCatching { dao.getMessageById(sourceMessageId) }.getOrNull()
            ?: return Result.failure(IllegalStateException("Message not found."))
        if (src.isDeleted) return Result.failure(IllegalStateException("Cannot forward a deleted message."))
        return if (isGroupTarget) {
            sendGroupMessage(
                senderId = senderId,
                conversationId = targetId,
                text = src.text,
                mediaUri = src.mediaUri,
                mediaType = src.mediaType,
                forwardedFromUserId = src.senderId,
                sharedPostId = src.sharedPostId,
                sharedProfileUserId = src.sharedProfileUserId,
                audioDurationMs = src.audioDurationMs,
            )
        } else {
            sendMessage(
                senderId = senderId,
                receiverId = targetId,
                text = src.text,
                mediaUri = src.mediaUri,
                mediaType = src.mediaType,
                forwardedFromUserId = src.senderId,
                sharedPostId = src.sharedPostId,
                sharedProfileUserId = src.sharedProfileUserId,
                audioDurationMs = src.audioDurationMs,
            )
        }
    }

    suspend fun togglePinMessage(conversationId: String, messageId: String, requesterId: String, currentlyPinned: Boolean): Result<Unit> = runCatching {
        val member = dao.getConversationMember(conversationId, requesterId)
        if (member == null || member.leftAt != 0L) {
            throw SecurityException("Only conversation members can pin messages.")
        }
        if (currentlyPinned) {
            dao.deletePinnedMessage(conversationId, messageId)
        } else {
            dao.insertPinnedMessage(PinnedMessageEntity(conversationId = conversationId, messageId = messageId, pinnedByUserId = requesterId))
        }
    }

    suspend fun getMessagesPageBefore(
        conversationId: String,
        requesterId: String,
        beforeTimestamp: Long,
        limit: Int = 30,
    ): Result<List<MessageEntity>> = runCatching {
        val member = dao.getConversationMember(conversationId, requesterId)
        if (member == null || member.leftAt != 0L) {
            throw SecurityException("Access denied.")
        }
        dao.getMessagesPageBefore(conversationId, beforeTimestamp, limit).reversed()
    }

    // --- CONVERSATION PREFERENCES ---
    suspend fun setConversationPinned(conversationId: String, userId: String, pinned: Boolean) =
        dao.setConversationPinned(conversationId, userId, pinned)

    suspend fun setConversationMuted(conversationId: String, userId: String, muted: Boolean) =
        dao.setConversationMuted(conversationId, userId, muted)

    suspend fun setConversationArchived(conversationId: String, userId: String, archived: Boolean) =
        dao.setConversationArchived(conversationId, userId, archived)

    suspend fun setConversationCustomSound(conversationId: String, userId: String, enabled: Boolean) =
        dao.setConversationCustomSound(conversationId, userId, enabled)

    suspend fun clearConversationHistory(conversationId: String, userId: String) {
        dao.updateMemberClearedHistory(conversationId, userId, System.currentTimeMillis())
    }

    suspend fun deleteConversationForUser(conversationId: String, userId: String) {
        dao.updateMemberClearedHistory(conversationId, userId, System.currentTimeMillis())
        dao.setConversationArchived(conversationId, userId, true)
    }

    // --- MESSAGE REQUESTS ---
    suspend fun acceptMessageRequest(recipientId: String, conversationId: String): Result<Unit> = runCatching {
        val req = dao.getMessageRequest(conversationId, recipientId) ?: return@runCatching
        if (req.recipientId != recipientId) throw SecurityException("You can only accept your own message requests.")
        dao.updateMessageRequestStatus(conversationId, recipientId, "ACCEPTED")
        notifyUser(
            recipientId = req.senderId,
            actorId = recipientId,
            type = "MESSAGE",
            referenceId = recipientId,
            previewText = "accepted your message request",
        )
    }

    suspend fun rejectMessageRequest(recipientId: String, conversationId: String): Result<Unit> = runCatching {
        val req = dao.getMessageRequest(conversationId, recipientId) ?: return@runCatching
        if (req.recipientId != recipientId) throw SecurityException("You can only reject your own message requests.")
        dao.updateMessageRequestStatus(conversationId, recipientId, "REJECTED")
        dao.setConversationArchived(conversationId, recipientId, true)
    }

    suspend fun blockFromMessageRequest(recipientId: String, senderId: String, conversationId: String): Result<Unit> = runCatching {
        blockUser(recipientId, senderId, "Blocked from message request").getOrThrow()
        dao.deleteMessageRequest(conversationId, recipientId)
    }

    // --- GROUP CHATS ---
    suspend fun createGroupConversation(
        creatorId: String,
        title: String,
        memberIds: List<String>,
        avatarUri: String = "",
        description: String = "",
    ): Result<ConversationEntity> = runCatching {
        val cleanTitle = title.trim().take(50)
        require(cleanTitle.isNotEmpty()) { "Enter a group name." }
        val uniqueMembers = memberIds.filter { it != creatorId }.distinct()
        require(uniqueMembers.isNotEmpty()) { "Add at least one member to create a group." }

        val now = System.currentTimeMillis()
        val convId = "grp_${SecurityUtils.newId()}"
        val creator = dao.getUserById(creatorId)
        val conv = ConversationEntity(
            id = convId,
            type = "GROUP",
            title = cleanTitle,
            avatarUri = avatarUri,
            createdByUserId = creatorId,
            lastMessagePreview = "@${creator?.username ?: "Someone"} created $cleanTitle",
            lastMessageAt = now,
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertConversation(conv)
        dao.upsertGroupSettings(GroupSettingsEntity(conversationId = convId, description = description.trim()))
        dao.upsertConversationMember(
            ConversationMemberEntity(conversationId = convId, userId = creatorId, role = "ADMIN", joinedAt = now)
        )
        uniqueMembers.forEach { uid ->
            if (!isBlockedBetween(creatorId, uid)) {
                dao.upsertConversationMember(
                    ConversationMemberEntity(conversationId = convId, userId = uid, role = "MEMBER", joinedAt = now)
                )
                notifyUser(
                    recipientId = uid,
                    actorId = creatorId,
                    type = "GROUP_INVITE",
                    referenceId = convId,
                    previewText = "added you to group \"$cleanTitle\"",
                )
            }
        }
        dao.insertMessage(
            MessageEntity(
                id = SecurityUtils.newId(),
                conversationId = convId,
                senderId = creatorId,
                receiverId = convId,
                text = "@${creator?.username ?: "Admin"} created the group \"$cleanTitle\"",
                mediaType = "SYSTEM",
                isSystemMessage = true,
                deliveryStatus = "SENT",
                createdAt = now,
            )
        )
        conv
    }

    suspend fun addGroupMembers(requesterId: String, conversationId: String, newMemberIds: List<String>): Result<Unit> = runCatching {
        val conv = dao.getConversationById(conversationId) ?: throw IllegalStateException("Group not found.")
        val requesterMember = dao.getConversationMember(conversationId, requesterId)
            ?: throw SecurityException("You are not in this group.")
        val gSettings = dao.getGroupSettings(conversationId)
        if (gSettings?.onlyAdminsCanAddMembers == true && requesterMember.role != "ADMIN") {
            throw SecurityException("Only group admins can add members.")
        }
        val now = System.currentTimeMillis()
        newMemberIds.distinct().forEach { uid ->
            if (!isBlockedBetween(requesterId, uid)) {
                dao.upsertConversationMember(
                    ConversationMemberEntity(conversationId = conversationId, userId = uid, role = "MEMBER", joinedAt = now, leftAt = 0L)
                )
                notifyUser(
                    recipientId = uid,
                    actorId = requesterId,
                    type = "GROUP_INVITE",
                    referenceId = conversationId,
                    previewText = "added you to group \"${conv.title}\"",
                )
            }
        }
        val actor = dao.getUserById(requesterId)
        dao.insertMessage(
            MessageEntity(
                id = SecurityUtils.newId(),
                conversationId = conversationId,
                senderId = requesterId,
                receiverId = conversationId,
                text = "@${actor?.username ?: "Member"} added ${newMemberIds.size} member(s)",
                mediaType = "SYSTEM",
                isSystemMessage = true,
                deliveryStatus = "SENT",
                createdAt = now,
            )
        )
        dao.updateConversationPreview(conversationId, "Members updated", now)
    }

    suspend fun removeGroupMember(requesterId: String, conversationId: String, targetUserId: String): Result<Unit> = runCatching {
        val requesterMember = dao.getConversationMember(conversationId, requesterId)
            ?: throw SecurityException("You are not in this group.")
        if (requesterMember.role != "ADMIN" && requesterId != targetUserId) {
            throw SecurityException("Only group admins can remove members.")
        }
        val now = System.currentTimeMillis()
        dao.markMemberLeft(conversationId, targetUserId, now)
        val target = dao.getUserById(targetUserId)
        dao.insertMessage(
            MessageEntity(
                id = SecurityUtils.newId(),
                conversationId = conversationId,
                senderId = requesterId,
                receiverId = conversationId,
                text = if (requesterId == targetUserId) "@${target?.username ?: "Member"} left the group"
                else "@${target?.username ?: "Member"} was removed from the group",
                mediaType = "SYSTEM",
                isSystemMessage = true,
                deliveryStatus = "SENT",
                createdAt = now,
            )
        )
    }

    suspend fun setGroupMemberRole(requesterId: String, conversationId: String, targetUserId: String, isAdmin: Boolean): Result<Unit> = runCatching {
        val requesterMember = dao.getConversationMember(conversationId, requesterId)
            ?: throw SecurityException("You are not in this group.")
        if (requesterMember.role != "ADMIN") throw SecurityException("Only group admins can change roles.")
        dao.updateMemberRole(conversationId, targetUserId, if (isAdmin) "ADMIN" else "MEMBER")
    }

    suspend fun updateGroupInfo(
        requesterId: String,
        conversationId: String,
        title: String,
        avatarUri: String,
        description: String,
    ): Result<Unit> = runCatching {
        val requesterMember = dao.getConversationMember(conversationId, requesterId)
            ?: throw SecurityException("You are not in this group.")
        val gSettings = dao.getGroupSettings(conversationId)
        if (gSettings?.onlyAdminsCanEditInfo == true && requesterMember.role != "ADMIN") {
            throw SecurityException("Only group admins can edit group info.")
        }
        val cleanTitle = title.trim().take(50)
        require(cleanTitle.isNotEmpty()) { "Group name cannot be empty." }
        dao.updateGroupInfo(conversationId, cleanTitle, avatarUri)
        dao.upsertGroupSettings((gSettings ?: GroupSettingsEntity(conversationId)).copy(description = description.trim(), updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateGroupSettings(requesterId: String, settings: GroupSettingsEntity): Result<Unit> = runCatching {
        val requesterMember = dao.getConversationMember(settings.conversationId, requesterId)
            ?: throw SecurityException("You are not in this group.")
        if (requesterMember.role != "ADMIN") throw SecurityException("Only group admins can change group settings.")
        dao.upsertGroupSettings(settings.copy(updatedAt = System.currentTimeMillis()))
    }

    // --- NOTIFICATIONS (respecting user AccountSettingsEntity preferences!) ---
    suspend fun markAllNotificationsRead(userId: String) = dao.markAllNotificationsRead(userId)

    suspend fun markNotificationRead(notificationId: String) = dao.markNotificationRead(notificationId)

    private suspend fun notifyUser(
        recipientId: String,
        actorId: String,
        type: String,
        referenceId: String,
        previewText: String,
    ) {
        if (recipientId == actorId && type != "MODERATION") return
        val prefs = dao.getAccountSettings(recipientId)
        val allowed = when (type) {
            "LIKE", "COMMENT_LIKE" -> prefs?.notifyLikes ?: true
            "COMMENT" -> prefs?.notifyComments ?: true
            "FOLLOW", "FOLLOW_REQUEST", "FOLLOW_ACCEPTED" -> prefs?.notifyFollows ?: true
            "MENTION" -> prefs?.notifyMentions ?: true
            "MESSAGE", "MESSAGE_REACTION" -> prefs?.notifyMessages ?: true
            "GROUP_MESSAGE", "GROUP_INVITE" -> prefs?.notifyGroupMessages ?: true
            "MESSAGE_REQUEST" -> prefs?.notifyMessageRequests ?: true
            "STORY_REPLY", "STORY_REACTION", "STORY_LIKE" -> prefs?.notifyStories ?: true
            else -> true
        }
        if (!allowed) return
        dao.insertNotification(
            NotificationEntity(
                id = SecurityUtils.newId(),
                recipientId = recipientId,
                actorId = actorId,
                type = type,
                referenceId = referenceId,
                previewText = previewText,
            )
        )
    }

    private suspend fun notifyMentions(actorId: String, text: String, referenceId: String) {
        val mentions = SecurityUtils.extractMentions(text)
        for (username in mentions) {
            val user = dao.getUserByUsername(username)
            if (user != null && user.id != actorId) {
                notifyUser(
                    recipientId = user.id,
                    actorId = actorId,
                    type = "MENTION",
                    referenceId = referenceId,
                    previewText = "mentioned you: ${text.take(60)}",
                )
            }
        }
    }

    // --- REPORTS & MODERATION ---
    suspend fun submitReport(
        reporterId: String,
        targetType: String,
        targetId: String,
        reason: String,
    ): Result<Unit> = runCatching {
        val cleanReason = reason.trim()
        require(cleanReason.isNotEmpty()) { "Please select or enter a reason." }
        dao.insertReport(
            ReportEntity(
                id = SecurityUtils.newId(),
                reporterId = reporterId,
                targetType = targetType,
                targetId = targetId,
                reason = cleanReason,
            )
        )
        val autoHide = dao.getSetting(PlatformConfig.KEY_AUTO_HIDE)?.toBooleanStrictOrNull() ?: false
        if (targetType == "POST") {
            val post = dao.getPostById(targetId)
            if (post?.type == "REEL") {
                reelsEngine.submitReelContentReport(reporterId, targetId, cleanReason)
            }
            if (autoHide) {
                dao.setPostHidden(targetId, true)
                if (post?.type == "REEL") {
                    dao.setReelRemoved(targetId, true)
                }
            }
        }
    }

    // --- ADMIN ACTIONS ---
    suspend fun adminSetUserSuspended(adminId: String, targetUserId: String, suspended: Boolean): Result<Unit> = runCatching {
        if (adminId == targetUserId) throw IllegalStateException("You cannot suspend your own account.")
        dao.setUserSuspended(targetUserId, suspended)
        notifyUser(
            recipientId = targetUserId,
            actorId = adminId,
            type = "MODERATION",
            referenceId = targetUserId,
            previewText = if (suspended) "Your account was suspended by an administrator."
            else "Your account suspension has been lifted.",
        )
    }

    suspend fun adminSetUserVerified(targetUserId: String, verified: Boolean): Result<Unit> = runCatching {
        dao.setUserVerified(targetUserId, verified)
    }

    suspend fun adminSetUserAdmin(adminId: String, targetUserId: String, isAdmin: Boolean): Result<Unit> = runCatching {
        if (adminId == targetUserId && !isAdmin) {
            throw IllegalStateException("You cannot remove your own admin role.")
        }
        dao.setUserAdmin(targetUserId, isAdmin)
    }

    suspend fun adminResolveReport(
        adminId: String,
        report: ReportEntity,
        action: String,
    ): Result<Unit> = runCatching {
        when (action) {
            "DELETE_CONTENT" -> when (report.targetType) {
                "POST" -> dao.softDeletePost(report.targetId)
                "COMMENT" -> dao.deleteCommentAndReplies(report.targetId)
                "STORY" -> dao.deleteStory(report.targetId)
            }
            "SUSPEND_USER" -> {
                if (report.targetType == "USER") {
                    adminSetUserSuspended(adminId, report.targetId, true).getOrThrow()
                } else if (report.targetType == "POST") {
                    val post = dao.getPostById(report.targetId)
                    if (post != null) {
                        adminSetUserSuspended(adminId, post.authorId, true).getOrThrow()
                    }
                }
            }
        }
        val status = if (action == "DISMISS") "DISMISSED" else "RESOLVED"
        dao.updateReportStatus(report.id, status, System.currentTimeMillis())
        notifyUser(
            recipientId = report.reporterId,
            actorId = adminId,
            type = "MODERATION",
            referenceId = report.id,
            previewText = "Your report was reviewed ($status).",
        )
    }

    suspend fun adminRestorePost(postId: String): Result<Unit> = runCatching {
        dao.setPostHidden(postId, false)
        val post = dao.getPostById(postId)
        if (post?.type == "REEL") {
            dao.setReelRemoved(postId, false)
            reelsEngine.recomputeCreatorStats(post.authorId)
        }
    }

    suspend fun adminUpdateSetting(key: String, value: String): Result<Unit> = runCatching {
        dao.upsertSetting(PlatformSettingEntity(key, value))
    }

    companion object {
        const val RESET_TOKEN_TTL_MS = 15L * 60L * 1000L
        const val ACCESS_TOKEN_TTL_MS = 24L * 60L * 60L * 1000L // 24 hours
        const val REFRESH_TOKEN_TTL_MS = 180L * 24L * 60L * 60L * 1000L // 180 days sliding
    }
}
