package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["email"], unique = true),
        Index(value = ["username"], unique = true),
        Index(value = ["userHandleId"], unique = true),
    ]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val userHandleId: String,
    val email: String,
    val username: String,
    val displayName: String,
    val passwordHash: String,
    val passwordSalt: String,
    val bio: String = "",
    val avatarUri: String = "",
    val isPrivate: Boolean = false,
    val isAdmin: Boolean = false,
    val isSuspended: Boolean = false,
    val isVerified: Boolean = false,
    val showOnlineStatus: Boolean = true,
    val isOnline: Boolean = true,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "user_profiles",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
)
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val website: String = "",
    val phoneNumber: String = "",
    val dateOfBirth: String = "", // ISO yyyy-MM-dd
    val gender: String = "",
    val acceptedTermsAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "account_settings",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
)
data class AccountSettingsEntity(
    @PrimaryKey val userId: String,
    val isPrivate: Boolean = false,
    val showOnlineStatus: Boolean = true,
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFollows: Boolean = true,
    val notifyMentions: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyStories: Boolean = true,
    val storyArchiveEnabled: Boolean = true,
    val storyReplyPermission: String = "EVERYONE", // "EVERYONE", "FOLLOWERS", "CLOSE_FRIENDS", "OFF"
    val messagePrivacy: String = "EVERYONE", // "EVERYONE", "FOLLOWERS", "NOBODY"
    val showReadReceipts: Boolean = true,
    val notifyGroupMessages: Boolean = true,
    val notifyMessageRequests: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "password_reset_tokens",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("userId"), Index("email")],
)
data class PasswordResetTokenEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val email: String,
    val codeHash: String,
    val codeSalt: String,
    val expiresAt: Long,
    val usedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "auth_sessions",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("userId")],
)
data class AuthSessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val accessTokenHash: String,
    val accessTokenSalt: String,
    val accessTokenExpiresAt: Long,
    val refreshTokenHash: String,
    val refreshTokenSalt: String,
    val refreshTokenExpiresAt: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val lastRefreshedAt: Long = System.currentTimeMillis(),
    val revokedAt: Long? = null,
)

@Entity(
    tableName = "follows",
    primaryKeys = ["followerId", "followingId"],
    indices = [Index("followingId")],
)
data class FollowEntity(
    val followerId: String,
    val followingId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "follow_requests",
    primaryKeys = ["requesterId", "targetId"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["requesterId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("targetId"), Index("status")],
)
data class FollowRequestEntity(
    val requesterId: String,
    val targetId: String,
    val status: String = "PENDING", // "PENDING", "ACCEPTED", "REJECTED"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "posts",
    indices = [Index("authorId"), Index("createdAt"), Index("type")],
)
data class PostEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val type: String, // "PHOTO", "VIDEO", "REEL"
    val mediaUri: String,
    val coverUri: String = "",
    val caption: String = "",
    val hashtagsCsv: String = "",
    val location: String = "",
    val altText: String = "",
    val audience: String = "PUBLIC", // "PUBLIC", "FOLLOWERS", "PRIVATE"
    val musicTitle: String = "",
    val viewCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isHidden: Boolean = false,
    val isDeleted: Boolean = false,
)

@Entity(
    tableName = "post_views",
    primaryKeys = ["postId", "viewerId"],
    foreignKeys = [
        ForeignKey(
            entity = PostEntity::class,
            parentColumns = ["id"],
            childColumns = ["postId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("viewerId")],
)
data class PostViewEntity(
    val postId: String,
    val viewerId: String,
    val viewedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "post_media",
    foreignKeys = [
        ForeignKey(
            entity = PostEntity::class,
            parentColumns = ["id"],
            childColumns = ["postId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("postId"), Index("orderIndex")],
)
data class PostMediaEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val mediaUri: String,
    val coverUri: String = "",
    val mediaType: String, // "PHOTO", "VIDEO"
    val orderIndex: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val altText: String = "",
    val filterPreset: String = "Original",
)

@Entity(tableName = "hashtags")
data class HashtagEntity(
    @PrimaryKey val tag: String, // lowercase without '#'
    val postCount: Int = 0,
    val lastUsedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "post_hashtags",
    primaryKeys = ["postId", "tag"],
    foreignKeys = [
        ForeignKey(
            entity = PostEntity::class,
            parentColumns = ["id"],
            childColumns = ["postId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HashtagEntity::class,
            parentColumns = ["tag"],
            childColumns = ["tag"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tag")],
)
data class PostHashtagCrossRef(
    val postId: String,
    val tag: String,
)

@Entity(
    tableName = "post_likes",
    primaryKeys = ["userId", "postId"],
    indices = [Index("postId")],
)
data class LikeEntity(
    val userId: String,
    val postId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "saved_collections",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("userId")],
)
data class SavedCollectionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "saved_posts",
    primaryKeys = ["userId", "postId"],
    indices = [Index("postId"), Index("collectionId")],
)
data class SavedPostEntity(
    val userId: String,
    val postId: String,
    val collectionId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "comments",
    indices = [Index("postId"), Index("authorId"), Index("parentCommentId")],
)
data class CommentEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val authorId: String,
    val parentCommentId: String? = null,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "comment_likes",
    primaryKeys = ["userId", "commentId"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CommentEntity::class,
            parentColumns = ["id"],
            childColumns = ["commentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("commentId")],
)
data class CommentLikeEntity(
    val userId: String,
    val commentId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "stories",
    indices = [Index("authorId"), Index("expiresAt"), Index("audience")],
)
data class StoryEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val mediaUri: String,
    val mediaType: String, // "PHOTO", "VIDEO", "TEXT"
    val caption: String = "",
    val audience: String = "EVERYONE", // "EVERYONE", "FOLLOWERS", "CLOSE_FRIENDS"
    val backgroundColorHex: String = "#161B26",
    val overlaysJson: String = "",
    val musicTrackId: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicStartMs: Long = 0L,
    val musicVolume: Float = 0.8f,
    val replyPermission: String = "EVERYONE", // "EVERYONE", "FOLLOWERS", "CLOSE_FRIENDS", "OFF"
    val allowSharing: Boolean = true,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + STORY_TTL_MS,
) {
    companion object {
        const val STORY_TTL_MS = 24L * 60L * 60L * 1000L
    }
}

@Entity(
    tableName = "story_media",
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("storyId"), Index("orderIndex")],
)
data class StoryMediaEntity(
    @PrimaryKey val id: String,
    val storyId: String,
    val mediaUri: String,
    val coverUri: String = "",
    val mediaType: String, // "PHOTO", "VIDEO", "TEXT"
    val orderIndex: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val durationMs: Long = 6500L,
)

@Entity(
    tableName = "story_views",
    primaryKeys = ["storyId", "viewerId"],
    indices = [Index("viewerId")],
)
data class StoryViewEntity(
    val storyId: String,
    val viewerId: String,
    val viewedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "story_reactions",
    indices = [Index("storyId"), Index("senderId")],
)
data class StoryReactionEntity(
    @PrimaryKey val id: String,
    val storyId: String,
    val senderId: String,
    val reaction: String,
    val replyText: String = "",
    val reactionType: String = "EMOJI", // "EMOJI", "LIKE", "REPLY"
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "story_replies",
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("storyId"), Index("senderId")],
)
data class StoryReplyEntity(
    @PrimaryKey val id: String,
    val storyId: String,
    val senderId: String,
    val text: String,
    val messageId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "story_highlights",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("ownerId")],
)
data class StoryHighlightEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String,
    val coverUri: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "story_highlight_items",
    primaryKeys = ["highlightId", "storyId"],
    foreignKeys = [
        ForeignKey(
            entity = StoryHighlightEntity::class,
            parentColumns = ["id"],
            childColumns = ["highlightId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("storyId")],
)
data class StoryHighlightItemEntity(
    val highlightId: String,
    val storyId: String,
    val orderIndex: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "close_friends",
    primaryKeys = ["ownerId", "friendId"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["friendId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("friendId")],
)
data class CloseFriendEntity(
    val ownerId: String,
    val friendId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "hidden_stories",
    primaryKeys = ["ownerId", "hiddenUserId"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["hiddenUserId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("hiddenUserId")],
)
data class HiddenStoryEntity(
    val ownerId: String,
    val hiddenUserId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "story_archive",
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("ownerId")],
)
data class StoryArchiveEntity(
    @PrimaryKey val storyId: String,
    val ownerId: String,
    val archivedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "conversations",
    indices = [Index("type"), Index("lastMessageAt")],
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val type: String = "DIRECT", // "DIRECT", "GROUP"
    val title: String = "",
    val avatarUri: String = "",
    val createdByUserId: String = "",
    val lastMessagePreview: String = "",
    val lastMessageAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "conversation_members",
    primaryKeys = ["conversationId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("userId"), Index("isArchived"), Index("isPinned")],
)
data class ConversationMemberEntity(
    val conversationId: String,
    val userId: String,
    val role: String = "MEMBER", // "ADMIN", "MEMBER"
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false,
    val customSoundEnabled: Boolean = true,
    val lastReadMessageAt: Long = 0L,
    val clearedHistoryAt: Long = 0L,
    val typingUntilMs: Long = 0L,
    val joinedAt: Long = System.currentTimeMillis(),
    val leftAt: Long = 0L,
)

@Entity(
    tableName = "messages",
    indices = [
        Index("conversationId"),
        Index("senderId"),
        Index("receiverId"),
        Index("createdAt"),
        Index("clientMessageId"),
    ],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val receiverId: String,
    val text: String = "",
    val mediaUri: String = "",
    val mediaType: String = "TEXT", // "TEXT", "PHOTO", "VIDEO", "VOICE", "POST_SHARE", "REEL_SHARE", "PROFILE_SHARE", "SYSTEM"
    val isRead: Boolean = false,
    val replyToMessageId: String = "",
    val forwardedFromUserId: String = "",
    val sharedPostId: String = "",
    val sharedProfileUserId: String = "",
    val audioDurationMs: Long = 0L,
    val deliveryStatus: String = "SENT", // "SENDING", "SENT", "DELIVERED", "SEEN", "FAILED"
    val clientMessageId: String = "",
    val editedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val deletedForUserIdsCsv: String = "",
    val isSystemMessage: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "message_media",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("messageId")],
)
data class MessageMediaEntity(
    @PrimaryKey val id: String,
    val messageId: String,
    val mediaUri: String,
    val coverUri: String = "",
    val mediaType: String, // "PHOTO", "VIDEO", "VOICE"
    val mimeType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
)

@Entity(
    tableName = "message_reactions",
    primaryKeys = ["messageId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("messageId"), Index("userId")],
)
data class MessageReactionEntity(
    val messageId: String,
    val userId: String,
    val emoji: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "message_receipts",
    primaryKeys = ["messageId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("messageId"), Index("userId")],
)
data class MessageReceiptEntity(
    val messageId: String,
    val userId: String,
    val deliveredAt: Long = 0L,
    val seenAt: Long = 0L,
)

@Entity(
    tableName = "message_requests",
    primaryKeys = ["conversationId", "recipientId"],
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["senderId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipientId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipientId"), Index("senderId"), Index("status")],
)
data class MessageRequestEntity(
    val conversationId: String,
    val senderId: String,
    val recipientId: String,
    val status: String = "PENDING", // "PENDING", "ACCEPTED", "REJECTED"
    val previewText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "group_settings",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
)
data class GroupSettingsEntity(
    @PrimaryKey val conversationId: String,
    val description: String = "",
    val onlyAdminsCanMessage: Boolean = false,
    val onlyAdminsCanAddMembers: Boolean = false,
    val onlyAdminsCanEditInfo: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "blocked_users",
    primaryKeys = ["blockerId", "blockedId"],
    indices = [Index("blockedId")],
)
data class BlockedUserEntity(
    val blockerId: String,
    val blockedId: String,
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "pinned_messages",
    primaryKeys = ["conversationId", "messageId"],
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("conversationId"), Index("messageId")],
)
data class PinnedMessageEntity(
    val conversationId: String,
    val messageId: String,
    val pinnedByUserId: String,
    val pinnedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "notifications",
    indices = [Index("recipientId"), Index("createdAt")],
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val recipientId: String,
    val actorId: String,
    val type: String, // "LIKE", "COMMENT", "FOLLOW", "MENTION", "MESSAGE", "STORY_REPLY", "MODERATION"
    val referenceId: String = "",
    val previewText: String = "",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "blocks",
    primaryKeys = ["blockerId", "blockedId"],
    indices = [Index("blockedId")],
)
data class BlockEntity(
    val blockerId: String,
    val blockedId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reports",
    indices = [Index("reporterId"), Index("status"), Index("targetId")],
)
data class ReportEntity(
    @PrimaryKey val id: String,
    val reporterId: String,
    val targetType: String, // "USER", "POST", "COMMENT", "STORY"
    val targetId: String,
    val reason: String,
    val status: String = "OPEN", // "OPEN", "RESOLVED", "DISMISSED"
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
)

@Entity(tableName = "platform_settings")
data class PlatformSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
