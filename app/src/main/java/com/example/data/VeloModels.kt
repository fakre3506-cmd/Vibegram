package com.example.data

enum class PostAudience(val key: String, val label: String, val description: String) {
    PUBLIC("PUBLIC", "Public", "Visible to everyone on VibeGram"),
    FOLLOWERS("FOLLOWERS", "Followers", "Only your followers can see this post"),
    PRIVATE("PRIVATE", "Private", "Only you can view this post"),
    ;

    companion object {
        fun fromKey(raw: String): PostAudience =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: PUBLIC
    }
}

data class StoredMediaResult(
    val uri: String,
    val coverUri: String = "",
    val mediaType: String, // "PHOTO" or "VIDEO"
    val mimeType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
)

data class PostMediaDraft(
    val id: String = SecurityUtils.newId(),
    val uri: String,
    val coverUri: String = "",
    val mediaType: String, // "PHOTO" or "VIDEO"
    val mimeType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val filterPreset: String = "Original",
    val editParams: PhotoEditParams = PhotoEditParams(),
)

data class PostUiModel(
    val post: PostEntity,
    val author: UserEntity,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean,
    val isSaved: Boolean,
    val isFollowingAuthor: Boolean,
    val hashtags: List<String>,
    val mediaItems: List<PostMediaEntity> = emptyList(),
    val likedByUsers: List<UserEntity> = emptyList(),
)

data class CommentUiModel(
    val comment: CommentEntity,
    val author: UserEntity,
    val replies: List<CommentReplyUiModel>,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
)

data class CommentReplyUiModel(
    val comment: CommentEntity,
    val author: UserEntity,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
)

data class FollowRequestUiModel(
    val request: FollowRequestEntity,
    val requester: UserEntity,
)

data class StoryUiModel(
    val story: StoryEntity,
    val author: UserEntity,
    val isViewed: Boolean,
    val viewers: List<UserEntity>,
    val reactions: List<Pair<StoryReactionEntity, UserEntity>>,
    val replies: List<Pair<StoryReplyEntity, UserEntity>> = emptyList(),
    val mediaItems: List<StoryMediaEntity> = emptyList(),
    val isLikedByMe: Boolean = false,
    val likesCount: Int = 0,
    val isCloseFriendStory: Boolean = false,
    val canReply: Boolean = true,
)

data class StoryTrayGroup(
    val author: UserEntity,
    val stories: List<StoryUiModel>,
    val hasUnseen: Boolean,
    val hasCloseFriends: Boolean = false,
)

data class StoryHighlightUiModel(
    val highlight: StoryHighlightEntity,
    val owner: UserEntity,
    val stories: List<StoryUiModel>,
)

enum class MessagePrivacy(val key: String, val label: String, val description: String) {
    EVERYONE("EVERYONE", "Everyone", "Non-followers send message requests"),
    FOLLOWERS("FOLLOWERS", "Followers Only", "Only people you follow can message you directly"),
    NOBODY("NOBODY", "No One", "Block all new message requests"),
    ;

    companion object {
        fun fromKey(raw: String): MessagePrivacy =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: EVERYONE
    }
}

data class MessageUiModel(
    val message: MessageEntity,
    val sender: UserEntity?,
    val media: MessageMediaEntity? = null,
    val replyTo: MessageEntity? = null,
    val replyToSender: UserEntity? = null,
    val forwardedFrom: UserEntity? = null,
    val sharedPost: PostUiModel? = null,
    val sharedProfile: UserEntity? = null,
    val reactions: List<Pair<MessageReactionEntity, UserEntity>> = emptyList(),
    val receipts: List<MessageReceiptEntity> = emptyList(),
    val isPinned: Boolean = false,
)

data class ConversationUiModel(
    val conversationId: String,
    val otherUser: UserEntity,
    val lastMessage: MessageEntity,
    val unreadCount: Int,
    val isGroup: Boolean = false,
    val title: String = "",
    val avatarUri: String = "",
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false,
    val isPendingRequest: Boolean = false,
    val members: List<Pair<ConversationMemberEntity, UserEntity>> = emptyList(),
    val groupSettings: GroupSettingsEntity? = null,
    val typingUsernames: List<String> = emptyList(),
    val pinnedMessages: List<MessageEntity> = emptyList(),
    val lastMessagePreviewOverride: String = "",
)

data class MessageRequestUiModel(
    val request: MessageRequestEntity,
    val sender: UserEntity,
    val lastMessage: MessageEntity? = null,
)

data class NotificationUiModel(
    val notification: NotificationEntity,
    val actor: UserEntity?,
)

data class ReportUiModel(
    val report: ReportEntity,
    val reporter: UserEntity?,
    val targetLabel: String,
    val targetPreview: String,
)

data class PlatformStats(
    val totalUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val totalPosts: Int = 0,
    val totalReels: Int = 0,
    val activeStories: Int = 0,
    val openReports: Int = 0,
    val totalComments: Int = 0,
    val totalLikes: Int = 0,
    val totalBlocks: Int = 0,
)
