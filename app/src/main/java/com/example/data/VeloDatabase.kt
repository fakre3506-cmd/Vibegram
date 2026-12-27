package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        UserProfileEntity::class,
        AccountSettingsEntity::class,
        PasswordResetTokenEntity::class,
        AuthSessionEntity::class,
        FollowEntity::class,
        FollowRequestEntity::class,
        PostEntity::class,
        PostViewEntity::class,
        PostMediaEntity::class,
        HashtagEntity::class,
        PostHashtagCrossRef::class,
        LikeEntity::class,
        SavedCollectionEntity::class,
        SavedPostEntity::class,
        CommentEntity::class,
        CommentLikeEntity::class,
        StoryEntity::class,
        StoryMediaEntity::class,
        StoryViewEntity::class,
        StoryReactionEntity::class,
        StoryReplyEntity::class,
        StoryHighlightEntity::class,
        StoryHighlightItemEntity::class,
        CloseFriendEntity::class,
        HiddenStoryEntity::class,
        StoryArchiveEntity::class,
        ConversationEntity::class,
        ConversationMemberEntity::class,
        MessageEntity::class,
        MessageMediaEntity::class,
        MessageReactionEntity::class,
        MessageReceiptEntity::class,
        MessageRequestEntity::class,
        GroupSettingsEntity::class,
        BlockedUserEntity::class,
        PinnedMessageEntity::class,
        NotificationEntity::class,
        BlockEntity::class,
        ReportEntity::class,
        PlatformSettingEntity::class,
        ReelCategoryEntity::class,
        ReelEntity::class,
        ReelViewEntity::class,
        ReelWatchHistoryEntity::class,
        ReelLikeEntity::class,
        UserInterestEntity::class,
        ReelRecommendationEntity::class,
        TrendingReelEntity::class,
        CreatorStatisticsEntity::class,
        ContentReportEntity::class,
    ],
    version = 9,
    exportSchema = false,
)
abstract class VeloDatabase : RoomDatabase() {
    abstract fun veloDao(): VeloDao

    companion object {
        @Volatile
        private var INSTANCE: VeloDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profiles` (
                        `userId` TEXT NOT NULL,
                        `website` TEXT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `dateOfBirth` TEXT NOT NULL,
                        `gender` TEXT NOT NULL,
                        `acceptedTermsAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `account_settings` (
                        `userId` TEXT NOT NULL,
                        `isPrivate` INTEGER NOT NULL,
                        `showOnlineStatus` INTEGER NOT NULL,
                        `notifyLikes` INTEGER NOT NULL,
                        `notifyComments` INTEGER NOT NULL,
                        `notifyFollows` INTEGER NOT NULL,
                        `notifyMentions` INTEGER NOT NULL,
                        `notifyMessages` INTEGER NOT NULL,
                        `notifyStories` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `password_reset_tokens` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `codeHash` TEXT NOT NULL,
                        `codeSalt` TEXT NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `usedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_password_reset_tokens_userId` ON `password_reset_tokens` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_password_reset_tokens_email` ON `password_reset_tokens` (`email`)")

                // Backfill existing v1 users into normalized tables
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO `user_profiles` (`userId`, `website`, `phoneNumber`, `dateOfBirth`, `gender`, `acceptedTermsAt`, `updatedAt`) " +
                        "SELECT `id`, '', '', '', '', `createdAt`, $now FROM `users`"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `account_settings` (`userId`, `isPrivate`, `showOnlineStatus`, `notifyLikes`, `notifyComments`, `notifyFollows`, `notifyMentions`, `notifyMessages`, `notifyStories`, `updatedAt`) " +
                        "SELECT `id`, `isPrivate`, `showOnlineStatus`, 1, 1, 1, 1, 1, 1, $now FROM `users`"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `coverUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `altText` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `audience` TEXT NOT NULL DEFAULT 'PUBLIC'")
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `posts` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `post_media` (
                        `id` TEXT NOT NULL,
                        `postId` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `coverUri` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `altText` TEXT NOT NULL,
                        `filterPreset` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_media_postId` ON `post_media` (`postId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_media_orderIndex` ON `post_media` (`orderIndex`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hashtags` (
                        `tag` TEXT NOT NULL,
                        `postCount` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`tag`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `post_hashtags` (
                        `postId` TEXT NOT NULL,
                        `tag` TEXT NOT NULL,
                        PRIMARY KEY(`postId`, `tag`),
                        FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`tag`) REFERENCES `hashtags`(`tag`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_hashtags_tag` ON `post_hashtags` (`tag`)")

                // Backfill existing v2 posts into post_media
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `post_media`
                        (`id`, `postId`, `mediaUri`, `coverUri`, `mediaType`, `orderIndex`, `width`, `height`, `fileSizeBytes`, `mimeType`, `altText`, `filterPreset`)
                    SELECT `id` || '_m0', `id`, `mediaUri`, '', CASE WHEN `type` = 'REEL' THEN 'VIDEO' ELSE `type` END, 0, 0, 0, 0, '', '', 'Original'
                    FROM `posts`
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auth_sessions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `accessTokenHash` TEXT NOT NULL,
                        `accessTokenSalt` TEXT NOT NULL,
                        `accessTokenExpiresAt` INTEGER NOT NULL,
                        `refreshTokenHash` TEXT NOT NULL,
                        `refreshTokenSalt` TEXT NOT NULL,
                        `refreshTokenExpiresAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastRefreshedAt` INTEGER NOT NULL,
                        `revokedAt` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_auth_sessions_userId` ON `auth_sessions` (`userId`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `musicTitle` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `viewCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `post_views` (
                        `postId` TEXT NOT NULL,
                        `viewerId` TEXT NOT NULL,
                        `viewedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`postId`, `viewerId`),
                        FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_views_viewerId` ON `post_views` (`viewerId`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `follow_requests` (
                        `requesterId` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`requesterId`, `targetId`),
                        FOREIGN KEY(`requesterId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`targetId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_follow_requests_targetId` ON `follow_requests` (`targetId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_follow_requests_status` ON `follow_requests` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_collections` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_collections_userId` ON `saved_collections` (`userId`)")

                db.execSQL("ALTER TABLE `saved_posts` ADD COLUMN `collectionId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_posts_collectionId` ON `saved_posts` (`collectionId`)")

                db.execSQL("ALTER TABLE `comments` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `comment_likes` (
                        `userId` TEXT NOT NULL,
                        `commentId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`, `commentId`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`commentId`) REFERENCES `comments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_comment_likes_commentId` ON `comment_likes` (`commentId`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `account_settings` ADD COLUMN `storyArchiveEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `account_settings` ADD COLUMN `storyReplyPermission` TEXT NOT NULL DEFAULT 'EVERYONE'")

                db.execSQL("ALTER TABLE `stories` ADD COLUMN `audience` TEXT NOT NULL DEFAULT 'EVERYONE'")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `backgroundColorHex` TEXT NOT NULL DEFAULT '#161B26'")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `overlaysJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `musicTrackId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `musicTitle` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `musicArtist` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `musicStartMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `musicVolume` REAL NOT NULL DEFAULT 0.8")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `replyPermission` TEXT NOT NULL DEFAULT 'EVERYONE'")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `allowSharing` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `stories` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_audience` ON `stories` (`audience`)")

                db.execSQL("ALTER TABLE `story_reactions` ADD COLUMN `reactionType` TEXT NOT NULL DEFAULT 'EMOJI'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `story_media` (
                        `id` TEXT NOT NULL,
                        `storyId` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `coverUri` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`storyId`) REFERENCES `stories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_media_storyId` ON `story_media` (`storyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_media_orderIndex` ON `story_media` (`orderIndex`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `story_replies` (
                        `id` TEXT NOT NULL,
                        `storyId` TEXT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `messageId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`storyId`) REFERENCES `stories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_replies_storyId` ON `story_replies` (`storyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_replies_senderId` ON `story_replies` (`senderId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `story_highlights` (
                        `id` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `coverUri` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_highlights_ownerId` ON `story_highlights` (`ownerId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `story_highlight_items` (
                        `highlightId` TEXT NOT NULL,
                        `storyId` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`highlightId`, `storyId`),
                        FOREIGN KEY(`highlightId`) REFERENCES `story_highlights`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`storyId`) REFERENCES `stories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_highlight_items_storyId` ON `story_highlight_items` (`storyId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `close_friends` (
                        `ownerId` TEXT NOT NULL,
                        `friendId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`ownerId`, `friendId`),
                        FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`friendId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_close_friends_friendId` ON `close_friends` (`friendId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hidden_stories` (
                        `ownerId` TEXT NOT NULL,
                        `hiddenUserId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`ownerId`, `hiddenUserId`),
                        FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`hiddenUserId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hidden_stories_hiddenUserId` ON `hidden_stories` (`hiddenUserId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `story_archive` (
                        `storyId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `archivedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`storyId`),
                        FOREIGN KEY(`storyId`) REFERENCES `stories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_archive_ownerId` ON `story_archive` (`ownerId`)")

                // Backfill existing v6 stories into story_media and story_archive
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `story_media`
                        (`id`, `storyId`, `mediaUri`, `coverUri`, `mediaType`, `orderIndex`, `width`, `height`, `fileSizeBytes`, `mimeType`, `durationMs`)
                    SELECT `id` || '_sm0', `id`, `mediaUri`, '', `mediaType`, 0, 0, 0, 0, '', 6500
                    FROM `stories`
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `account_settings` ADD COLUMN `messagePrivacy` TEXT NOT NULL DEFAULT 'EVERYONE'")
                db.execSQL("ALTER TABLE `account_settings` ADD COLUMN `showReadReceipts` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `account_settings` ADD COLUMN `notifyGroupMessages` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `account_settings` ADD COLUMN `notifyMessageRequests` INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE `messages` ADD COLUMN `replyToMessageId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `forwardedFromUserId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `sharedPostId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `sharedProfileUserId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `audioDurationMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `deliveryStatus` TEXT NOT NULL DEFAULT 'SENT'")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `clientMessageId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `editedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `deletedForUserIdsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isSystemMessage` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `messages` SET `deliveryStatus` = 'SEEN' WHERE `isRead` = 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_clientMessageId` ON `messages` (`clientMessageId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `conversations` (
                        `id` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `avatarUri` TEXT NOT NULL,
                        `createdByUserId` TEXT NOT NULL,
                        `lastMessagePreview` TEXT NOT NULL,
                        `lastMessageAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_type` ON `conversations` (`type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_lastMessageAt` ON `conversations` (`lastMessageAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `conversation_members` (
                        `conversationId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isMuted` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `customSoundEnabled` INTEGER NOT NULL,
                        `lastReadMessageAt` INTEGER NOT NULL,
                        `clearedHistoryAt` INTEGER NOT NULL,
                        `typingUntilMs` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `leftAt` INTEGER NOT NULL,
                        PRIMARY KEY(`conversationId`, `userId`),
                        FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversation_members_userId` ON `conversation_members` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversation_members_isArchived` ON `conversation_members` (`isArchived`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversation_members_isPinned` ON `conversation_members` (`isPinned`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `message_media` (
                        `id` TEXT NOT NULL,
                        `messageId` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `coverUri` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`messageId`) REFERENCES `messages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_media_messageId` ON `message_media` (`messageId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `message_reactions` (
                        `messageId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`messageId`, `userId`),
                        FOREIGN KEY(`messageId`) REFERENCES `messages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_reactions_messageId` ON `message_reactions` (`messageId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_reactions_userId` ON `message_reactions` (`userId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `message_receipts` (
                        `messageId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `deliveredAt` INTEGER NOT NULL,
                        `seenAt` INTEGER NOT NULL,
                        PRIMARY KEY(`messageId`, `userId`),
                        FOREIGN KEY(`messageId`) REFERENCES `messages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_receipts_messageId` ON `message_receipts` (`messageId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_receipts_userId` ON `message_receipts` (`userId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `message_requests` (
                        `conversationId` TEXT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `recipientId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `previewText` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`conversationId`, `recipientId`),
                        FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`senderId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`recipientId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_requests_recipientId` ON `message_requests` (`recipientId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_requests_senderId` ON `message_requests` (`senderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_message_requests_status` ON `message_requests` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `group_settings` (
                        `conversationId` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `onlyAdminsCanMessage` INTEGER NOT NULL,
                        `onlyAdminsCanAddMembers` INTEGER NOT NULL,
                        `onlyAdminsCanEditInfo` INTEGER NOT NULL,
                        `notificationsEnabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`conversationId`),
                        FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blocked_users` (
                        `blockerId` TEXT NOT NULL,
                        `blockedId` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`blockerId`, `blockedId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_blocked_users_blockedId` ON `blocked_users` (`blockedId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pinned_messages` (
                        `conversationId` TEXT NOT NULL,
                        `messageId` TEXT NOT NULL,
                        `pinnedByUserId` TEXT NOT NULL,
                        `pinnedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`conversationId`, `messageId`),
                        FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`messageId`) REFERENCES `messages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pinned_messages_conversationId` ON `pinned_messages` (`conversationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pinned_messages_messageId` ON `pinned_messages` (`messageId`)")

                // Lossless backfill of existing v7 direct messages into conversations & conversation_members
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `conversations` (`id`, `type`, `title`, `avatarUri`, `createdByUserId`, `lastMessagePreview`, `lastMessageAt`, `createdAt`, `updatedAt`)
                    SELECT `conversationId`, 'DIRECT', '', '', MIN(`senderId`), '', MAX(`createdAt`), MIN(`createdAt`), MAX(`createdAt`)
                    FROM `messages`
                    GROUP BY `conversationId`
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `conversation_members`
                        (`conversationId`, `userId`, `role`, `isPinned`, `isMuted`, `isArchived`, `customSoundEnabled`, `lastReadMessageAt`, `clearedHistoryAt`, `typingUntilMs`, `joinedAt`, `leftAt`)
                    SELECT DISTINCT m.`conversationId`, m.`senderId`, 'MEMBER', 0, 0, 0, 1, 0, 0, 0, MIN(m.`createdAt`), 0
                    FROM `messages` m INNER JOIN `users` u ON u.`id` = m.`senderId`
                    GROUP BY m.`conversationId`, m.`senderId`
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `conversation_members`
                        (`conversationId`, `userId`, `role`, `isPinned`, `isMuted`, `isArchived`, `customSoundEnabled`, `lastReadMessageAt`, `clearedHistoryAt`, `typingUntilMs`, `joinedAt`, `leftAt`)
                    SELECT DISTINCT m.`conversationId`, m.`receiverId`, 'MEMBER', 0, 0, 0, 1, 0, 0, 0, MIN(m.`createdAt`), 0
                    FROM `messages` m INNER JOIN `users` u ON u.`id` = m.`receiverId`
                    GROUP BY m.`conversationId`, m.`receiverId`
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `blocked_users` (`blockerId`, `blockedId`, `reason`, `createdAt`)
                    SELECT `blockerId`, `blockedId`, '', `createdAt` FROM `blocks`
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reel_categories` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `slug` TEXT NOT NULL,
                        `icon` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `createdByAdminId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_reel_categories_slug` ON `reel_categories` (`slug`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_categories_isActive` ON `reel_categories` (`isActive`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_categories_sortOrder` ON `reel_categories` (`sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reels` (
                        `id` TEXT NOT NULL,
                        `creatorId` TEXT NOT NULL,
                        `postId` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `thumbnailUri` TEXT NOT NULL,
                        `lowQualityUri` TEXT NOT NULL,
                        `caption` TEXT NOT NULL,
                        `musicTitle` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `region` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `aspectRatio` REAL NOT NULL,
                        `hashtagsCsv` TEXT NOT NULL,
                        `isFeatured` INTEGER NOT NULL,
                        `isRemoved` INTEGER NOT NULL,
                        `qualityTier` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`creatorId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_creatorId` ON `reels` (`creatorId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_categoryId` ON `reels` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_region` ON `reels` (`region`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_createdAt` ON `reels` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_isRemoved` ON `reels` (`isRemoved`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_isFeatured` ON `reels` (`isFeatured`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reel_views` (
                        `reelId` TEXT NOT NULL,
                        `viewerId` TEXT NOT NULL,
                        `watchDurationMs` INTEGER NOT NULL,
                        `videoDurationMs` INTEGER NOT NULL,
                        `completionPercent` REAL NOT NULL,
                        `rewatchCount` INTEGER NOT NULL,
                        `totalWatchMs` INTEGER NOT NULL,
                        `isAuthentic` INTEGER NOT NULL,
                        `viewedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`reelId`, `viewerId`),
                        FOREIGN KEY(`reelId`) REFERENCES `reels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_reelId` ON `reel_views` (`reelId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_viewerId` ON `reel_views` (`viewerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_viewedAt` ON `reel_views` (`viewedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reel_watch_history` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `reelId` TEXT NOT NULL,
                        `watchDurationMs` INTEGER NOT NULL,
                        `completionPercent` REAL NOT NULL,
                        `source` TEXT NOT NULL,
                        `feedback` TEXT NOT NULL,
                        `watchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`reelId`) REFERENCES `reels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_watch_history_userId` ON `reel_watch_history` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_watch_history_reelId` ON `reel_watch_history` (`reelId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_watch_history_watchedAt` ON `reel_watch_history` (`watchedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_watch_history_feedback` ON `reel_watch_history` (`feedback`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reel_likes` (
                        `reelId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`reelId`, `userId`),
                        FOREIGN KEY(`reelId`) REFERENCES `reels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_likes_reelId` ON `reel_likes` (`reelId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_likes_userId` ON `reel_likes` (`userId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_interests` (
                        `userId` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `score` REAL NOT NULL,
                        `watchTimeMs` INTEGER NOT NULL,
                        `likeCount` INTEGER NOT NULL,
                        `shareCount` INTEGER NOT NULL,
                        `commentCount` INTEGER NOT NULL,
                        `saveCount` INTEGER NOT NULL,
                        `skipCount` INTEGER NOT NULL,
                        `notInterestedCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`, `categoryId`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_user_interests_userId` ON `user_interests` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_user_interests_categoryId` ON `user_interests` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_user_interests_score` ON `user_interests` (`score`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reel_recommendations` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `reelId` TEXT NOT NULL,
                        `score` REAL NOT NULL,
                        `source` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `batchCursor` INTEGER NOT NULL,
                        `shownAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`reelId`) REFERENCES `reels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_recommendations_userId` ON `reel_recommendations` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_recommendations_reelId` ON `reel_recommendations` (`reelId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_recommendations_score` ON `reel_recommendations` (`score`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_recommendations_createdAt` ON `reel_recommendations` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trending_reels` (
                        `reelId` TEXT NOT NULL,
                        `trendingScore` REAL NOT NULL,
                        `recentWatchTimeMs` INTEGER NOT NULL,
                        `avgCompletionPercent` REAL NOT NULL,
                        `engagementScore` REAL NOT NULL,
                        `shareCount` INTEGER NOT NULL,
                        `freshnessScore` REAL NOT NULL,
                        `satisfactionScore` REAL NOT NULL,
                        `adminBoostScore` REAL NOT NULL,
                        `isPinnedTrending` INTEGER NOT NULL,
                        `computedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`reelId`),
                        FOREIGN KEY(`reelId`) REFERENCES `reels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trending_reels_trendingScore` ON `trending_reels` (`trendingScore`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trending_reels_isPinnedTrending` ON `trending_reels` (`isPinnedTrending`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `creator_statistics` (
                        `creatorId` TEXT NOT NULL,
                        `totalReels` INTEGER NOT NULL,
                        `totalViews` INTEGER NOT NULL,
                        `totalLikes` INTEGER NOT NULL,
                        `totalComments` INTEGER NOT NULL,
                        `totalShares` INTEGER NOT NULL,
                        `totalSaves` INTEGER NOT NULL,
                        `totalWatchTimeMs` INTEGER NOT NULL,
                        `avgCompletionPercent` REAL NOT NULL,
                        `engagementRate` REAL NOT NULL,
                        `isFeatured` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`creatorId`),
                        FOREIGN KEY(`creatorId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_creator_statistics_totalViews` ON `creator_statistics` (`totalViews`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_creator_statistics_engagementRate` ON `creator_statistics` (`engagementRate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_creator_statistics_isFeatured` ON `creator_statistics` (`isFeatured`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `content_reports` (
                        `id` TEXT NOT NULL,
                        `reelId` TEXT NOT NULL,
                        `reporterId` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `reviewedByAdminId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `resolvedAt` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`reelId`) REFERENCES `reels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_content_reports_reelId` ON `content_reports` (`reelId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_content_reports_reporterId` ON `content_reports` (`reporterId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_content_reports_status` ON `content_reports` (`status`)")

                // Seed default 47 categories
                val now = System.currentTimeMillis()
                DefaultReelCategories.all.forEachIndexed { idx, (id, name, icon) ->
                    val slug = DefaultReelCategories.slugify(name)
                    db.execSQL(
                        "INSERT OR IGNORE INTO `reel_categories` (`id`, `name`, `slug`, `icon`, `sortOrder`, `isActive`, `isDefault`, `createdByAdminId`, `createdAt`) VALUES (?, ?, ?, ?, ?, 1, 1, '', ?)",
                        arrayOf<Any>(id, name, slug, icon, idx, now),
                    )
                }

                // Losslessly backfill existing v8 Reels from posts
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `reels`
                        (`id`, `creatorId`, `postId`, `mediaUri`, `thumbnailUri`, `lowQualityUri`, `caption`, `musicTitle`, `categoryId`, `region`, `language`, `durationMs`, `aspectRatio`, `hashtagsCsv`, `isFeatured`, `isRemoved`, `qualityTier`, `createdAt`, `updatedAt`)
                    SELECT p.`id`, p.`authorId`, p.`id`, p.`mediaUri`, p.`coverUri`, '', p.`caption`, p.`musicTitle`, 'cat_entertainment', 'Global', 'en', 15000, 0.5625, p.`hashtagsCsv`, 0, p.`isDeleted`, 'AUTO', p.`createdAt`, p.`updatedAt`
                    FROM `posts` p
                    INNER JOIN `users` u ON u.`id` = p.`authorId`
                    WHERE p.`type` = 'REEL'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `reel_views`
                        (`reelId`, `viewerId`, `watchDurationMs`, `videoDurationMs`, `completionPercent`, `rewatchCount`, `totalWatchMs`, `isAuthentic`, `viewedAt`)
                    SELECT pv.`postId`, pv.`viewerId`, 5000, 15000, 33.3, 0, 5000, 1, pv.`viewedAt`
                    FROM `post_views` pv
                    INNER JOIN `reels` r ON r.`id` = pv.`postId`
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `reel_likes` (`reelId`, `userId`, `createdAt`)
                    SELECT l.`postId`, l.`userId`, l.`createdAt`
                    FROM `likes` l
                    INNER JOIN `reels` r ON r.`id` = l.`postId`
                    INNER JOIN `users` u ON u.`id` = l.`userId`
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): VeloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeloDatabase::class.java,
                    "velo_social.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
