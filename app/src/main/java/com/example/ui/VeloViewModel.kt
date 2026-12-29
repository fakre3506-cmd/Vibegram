package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountSettingsEntity
import com.example.data.BlockEntity
import com.example.data.BlockedUserEntity
import com.example.data.CommentEntity
import com.example.data.CommentLikeEntity
import com.example.data.CommentReplyUiModel
import com.example.data.CommentUiModel
import com.example.data.ContentReportEntity
import com.example.data.ConversationEntity
import com.example.data.ConversationMemberEntity
import com.example.data.ConversationUiModel
import com.example.data.CreatorStatisticsEntity
import com.example.data.FollowEntity
import com.example.data.FollowRequestEntity
import com.example.data.FollowRequestUiModel
import com.example.data.GroupSettingsEntity
import com.example.data.HashtagEntity
import com.example.data.LikeEntity
import com.example.data.MessageEntity
import com.example.data.MessageMediaEntity
import com.example.data.MessageReactionEntity
import com.example.data.MessageReceiptEntity
import com.example.data.MessageRequestEntity
import com.example.data.MessageRequestUiModel
import com.example.data.MessageUiModel
import com.example.data.NotificationEntity
import com.example.data.NotificationUiModel
import com.example.data.PinnedMessageEntity
import com.example.data.PasswordResetRequestResult
import com.example.data.PlatformConfig
import com.example.data.PlatformSettingEntity
import com.example.data.PlatformStats
import com.example.data.PostAudience
import com.example.data.PostEntity
import com.example.data.PostMediaDraft
import com.example.data.PostMediaEntity
import com.example.data.PostUiModel
import com.example.data.PreferencesManager
import com.example.data.ReelCategoryEntity
import com.example.data.ReelEntity
import com.example.data.ReelQualityMode
import com.example.data.ReelUiMetadata
import com.example.data.ReelViewEntity
import com.example.data.ReelWatchHistoryEntity
import com.example.data.ReelsCursor
import com.example.data.ReelsRecommendationItem
import com.example.data.ReportEntity
import com.example.data.ReportUiModel
import com.example.data.SavedCollectionEntity
import com.example.data.SavedPostEntity
import com.example.data.TrendingReelEntity
import com.example.data.CloseFriendEntity
import com.example.data.HiddenStoryEntity
import com.example.data.SecurityUtils
import com.example.data.StoredMediaResult
import com.example.data.StoryArchiveEntity
import com.example.data.StoryAudience
import com.example.data.StoryDraft
import com.example.data.StoryEntity
import com.example.data.StoryHighlightEntity
import com.example.data.StoryHighlightItemEntity
import com.example.data.StoryHighlightUiModel
import com.example.data.StoryMediaEntity
import com.example.data.StoryReactionEntity
import com.example.data.StoryReplyEntity
import com.example.data.StoryReplyPermission
import com.example.data.StoryTrayGroup
import com.example.data.StoryUiModel
import com.example.data.StoryViewEntity
import com.example.data.ThemeMode
import com.example.data.UserEntity
import com.example.data.UserProfileEntity
import com.example.data.VeloDatabase
import com.example.data.VeloRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SessionState {
    RESTORING,
    AUTHENTICATED,
    UNAUTHENTICATED,
}

data class VeloUiState(
    val isReady: Boolean = false,
    val sessionState: SessionState = SessionState.RESTORING,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val rememberMe: Boolean = true,
    val lastIdentifier: String = "",
    val lastActiveTab: String = "HOME",
    val currentUser: UserEntity? = null,
    val currentUserProfile: UserProfileEntity? = null,
    val accountSettings: AccountSettingsEntity? = null,
    val profilesByUserId: Map<String, UserProfileEntity> = emptyMap(),
    val allUsers: List<UserEntity> = emptyList(),
    val usersById: Map<String, UserEntity> = emptyMap(),
    val blockedUserIds: Set<String> = emptySet(),
    val blockedByUserIds: Set<String> = emptySet(),
    val myBlockedUsers: List<UserEntity> = emptyList(),
    val followingIds: Set<String> = emptySet(),
    val allFollows: List<FollowEntity> = emptyList(),
    val pendingIncomingRequests: List<FollowRequestUiModel> = emptyList(),
    val outgoingPendingRequestIds: Set<String> = emptySet(),
    val feedPosts: List<PostUiModel> = emptyList(),
    val allPublicPosts: List<PostUiModel> = emptyList(),
    val reels: List<PostUiModel> = emptyList(),
    val savedPosts: List<PostUiModel> = emptyList(),
    val savedCollections: List<SavedCollectionEntity> = emptyList(),
    val savedCollectionByPostId: Map<String, String> = emptyMap(),
    val allAdminPosts: List<PostUiModel> = emptyList(),
    val storyGroups: List<StoryTrayGroup> = emptyList(),
    val myStories: List<StoryUiModel> = emptyList(),
    val myArchivedStories: List<StoryUiModel> = emptyList(),
    val highlightsByOwnerId: Map<String, List<StoryHighlightUiModel>> = emptyMap(),
    val closeFriendIds: Set<String> = emptySet(),
    val hiddenStoryUserIds: Set<String> = emptySet(),
    val commentsByPost: Map<String, List<CommentUiModel>> = emptyMap(),
    val conversations: List<ConversationUiModel> = emptyList(),
    val archivedConversations: List<ConversationUiModel> = emptyList(),
    val messageRequests: List<MessageRequestUiModel> = emptyList(),
    val messagesByConversation: Map<String, List<MessageEntity>> = emptyMap(),
    val messageUiByConversation: Map<String, List<MessageUiModel>> = emptyMap(),
    val unreadMessagesCount: Int = 0,
    val pendingMessageRequestsCount: Int = 0,
    val notifications: List<NotificationUiModel> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val reports: List<ReportUiModel> = emptyList(),
    val stats: PlatformStats = PlatformStats(),
    val platformConfig: PlatformConfig = PlatformConfig(),
    val trendingHashtags: List<Pair<String, Int>> = emptyList(),
    val reelCategories: List<ReelCategoryEntity> = emptyList(),
    val reelMetaById: Map<String, ReelUiMetadata> = emptyMap(),
    val adminReels: List<ReelEntity> = emptyList(),
    val creatorStatsById: Map<String, CreatorStatisticsEntity> = emptyMap(),
    val reelContentReports: List<ContentReportEntity> = emptyList(),
    val notInterestedReelIds: Set<String> = emptySet(),
    val reelQualityMode: ReelQualityMode = ReelQualityMode.AUTO,
    val reelsMuted: Boolean = false,
    val pagedReelIds: List<String> = emptyList(),
    val reelsHasMore: Boolean = false,
    val reelsIsLoadingMore: Boolean = false,
    val reelsLastRefreshedAt: Long = 0L,
)

private data class BaseDataBundle(
    val users: List<UserEntity>,
    val profiles: List<UserProfileEntity>,
    val follows: List<FollowEntity>,
    val followRequests: List<FollowRequestEntity>,
    val posts: List<PostEntity>,
    val postMedia: List<PostMediaEntity>,
    val hashtags: List<HashtagEntity>,
    val likes: List<LikeEntity>,
    val comments: List<CommentEntity>,
    val commentLikes: List<CommentLikeEntity>,
    val stories: List<StoryEntity>,
    val storyMedia: List<StoryMediaEntity>,
    val storyViews: List<StoryViewEntity>,
    val storyReactions: List<StoryReactionEntity>,
    val storyReplies: List<StoryReplyEntity>,
    val storyHighlights: List<StoryHighlightEntity>,
    val storyHighlightItems: List<StoryHighlightItemEntity>,
    val closeFriends: List<CloseFriendEntity>,
    val hiddenStories: List<HiddenStoryEntity>,
    val storyArchive: List<StoryArchiveEntity>,
    val conversations: List<ConversationEntity>,
    val conversationMembers: List<ConversationMemberEntity>,
    val messageMedia: List<MessageMediaEntity>,
    val messageReactions: List<MessageReactionEntity>,
    val messageReceipts: List<MessageReceiptEntity>,
    val messageRequests: List<MessageRequestEntity>,
    val groupSettings: List<GroupSettingsEntity>,
    val pinnedMessages: List<PinnedMessageEntity>,
    val blocks: List<BlockEntity>,
    val blockedUsers: List<BlockedUserEntity>,
    val reports: List<ReportEntity>,
    val settings: List<PlatformSettingEntity>,
)

private data class UserSessionBundle(
    val userId: String?,
    val accountSettings: AccountSettingsEntity?,
    val saved: List<SavedPostEntity>,
    val savedCollections: List<SavedCollectionEntity>,
    val messages: List<MessageEntity>,
    val notifications: List<NotificationEntity>,
)

private data class ReelsEngineBundle(
    val categories: List<ReelCategoryEntity>,
    val adminReels: List<ReelEntity>,
    val reelViews: List<ReelViewEntity>,
    val trending: List<TrendingReelEntity>,
    val creatorStats: List<CreatorStatisticsEntity>,
    val contentReports: List<ContentReportEntity>,
    val notInterested: List<ReelWatchHistoryEntity>,
    val qualityMode: ReelQualityMode,
    val muted: Boolean,
)

private data class ReelsPagingState(
    val orderedIds: List<String> = emptyList(),
    val sourceById: Map<String, Pair<String, String>> = emptyMap(),
    val cursor: ReelsCursor = ReelsCursor(),
    val hasMore: Boolean = true,
    val isLoading: Boolean = false,
    val lastRefreshedAt: Long = 0L,
    val activeCategoryId: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class VeloViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VeloRepository(
        dao = VeloDatabase.getInstance(application).veloDao(),
        prefs = PreferencesManager(application),
        appContext = application,
    )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    // Dedicated session-restoration gate so logged-in users never flash the Login screen
    private val sessionRestored = MutableStateFlow(false)
    private val restoredUserId = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repository.initializeDefaults()
            val user = repository.restoreAndRefreshSession()
            if (user != null) {
                repository.markPendingMessagesDeliveredForUser(user.id)
            }
            restoredUserId.value = user?.id
            sessionRestored.value = true
        }
    }

    private val activeUserIdFlow = combine(
        repository.currentUserId,
        restoredUserId,
        sessionRestored,
    ) { persisted, restored, ready ->
        if (!ready) null else (restored ?: persisted)
    }

    fun setLastActiveTab(route: String) {
        viewModelScope.launch { repository.setLastActiveTab(route) }
    }

    private val _uploadProgress = MutableStateFlow(0f)
    val uploadProgress: StateFlow<Float> = _uploadProgress

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError

    private val _isPublishing = MutableStateFlow(false)
    private val _reelsPaging = MutableStateFlow(ReelsPagingState())
    private var lastReelsBatchCategory: String? = null

    private val reelsEngineBundleFlow = combine(
        combine(
            repository.reelsEngine.allCategories,
            repository.reelsEngine.allAdminReels,
            repository.reelsEngine.allReelViews,
            repository.reelsEngine.trendingReels,
            repository.reelsEngine.allCreatorStats,
        ) { cats, reels, views, tr, cs -> Tuple5(cats, reels, views, tr, cs) },
        combine(
            repository.reelsEngine.allContentReports,
            repository.reelsEngine.allNotInterested,
            repository.reelsEngine.qualityMode,
            repository.reelsEngine.reelsMuted,
        ) { cr, ni, qm, muted -> Tuple4(cr, ni, qm, muted) },
    ) { a, b ->
        ReelsEngineBundle(
            categories = a.a,
            adminReels = a.b,
            reelViews = a.c,
            trending = a.d,
            creatorStats = a.e,
            contentReports = b.a,
            notInterested = b.b,
            qualityMode = b.c,
            muted = b.d,
        )
    }

    private val storiesMetaFlow = combine(
        combine(
            repository.allStories,
            repository.allStoryMedia,
            repository.allStoryViews,
            repository.allStoryReactions,
            repository.allStoryReplies,
        ) { s, sm, sv, sr, srep -> Tuple5(s, sm, sv, sr, srep) },
        combine(
            repository.allStoryHighlights,
            repository.allStoryHighlightItems,
            repository.allCloseFriends,
            repository.allHiddenStories,
            repository.allStoryArchive,
        ) { h, hi, cf, hs, ar -> Tuple5(h, hi, cf, hs, ar) },
    ) { a, b -> a to b }

    private val messagingMetaFlow = combine(
        combine(
            repository.allConversations,
            repository.allConversationMembers,
            repository.allMessageMedia,
            repository.allMessageReactions,
        ) { c, cm, mm, mr -> Tuple4(c, cm, mm, mr) },
        combine(
            repository.allMessageReceipts,
            repository.allMessageRequests,
            repository.allGroupSettings,
            repository.allPinnedMessages,
            repository.allBlockedUsers,
        ) { rec, req, gs, pm, bu -> Tuple5(rec, req, gs, pm, bu) },
    ) { a, b -> a to b }

    private val baseDataFlow = combine(
        combine(
            repository.allUsers,
            repository.allProfiles,
            repository.allFollows,
            repository.allPosts,
            repository.allLikes,
        ) { u, pr, f, p, l -> Tuple5(u, pr, f, p, l) },
        combine(
            repository.allComments,
            repository.allCommentLikes,
            repository.allPostMedia,
            repository.allHashtags,
            repository.allPendingFollowRequests,
        ) { c, cl, pm, h, fr -> Tuple5(c, cl, pm, h, fr) },
        combine(
            storiesMetaFlow,
            messagingMetaFlow,
            repository.allBlocks,
            repository.allReports,
            repository.settings,
        ) { sm, msgM, b, r, st -> Tuple5(sm, msgM, b, r, st) },
    ) { first, meta, second ->
        val sA = second.a.first
        val sB = second.a.second
        val mA = second.b.first
        val mB = second.b.second
        BaseDataBundle(
            users = first.a,
            profiles = first.b,
            follows = first.c,
            followRequests = meta.e,
            posts = first.d,
            postMedia = meta.c,
            hashtags = meta.d,
            likes = first.e,
            comments = meta.a,
            commentLikes = meta.b,
            stories = sA.a,
            storyMedia = sA.b,
            storyViews = sA.c,
            storyReactions = sA.d,
            storyReplies = sA.e,
            storyHighlights = sB.a,
            storyHighlightItems = sB.b,
            closeFriends = sB.c,
            hiddenStories = sB.d,
            storyArchive = sB.e,
            conversations = mA.a,
            conversationMembers = mA.b,
            messageMedia = mA.c,
            messageReactions = mA.d,
            messageReceipts = mB.a,
            messageRequests = mB.b,
            groupSettings = mB.c,
            pinnedMessages = mB.d,
            blocks = second.c,
            blockedUsers = mB.e,
            reports = second.d,
            settings = second.e,
        )
    }

    private val userSessionFlow = activeUserIdFlow.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) {
            flowOf(UserSessionBundle(null, null, emptyList(), emptyList(), emptyList(), emptyList()))
        } else {
            combine(
                repository.observeAccountSettings(uid),
                repository.observeSavedPosts(uid),
                repository.observeSavedCollections(uid),
                repository.observeMessages(uid),
                repository.observeNotifications(uid),
            ) { accSettings, saved, collections, messages, notifications ->
                UserSessionBundle(uid, accSettings, saved, collections, messages, notifications)
            }
        }
    }

    private val prefBundleFlow = combine(
        repository.themeMode,
        repository.rememberMe,
        repository.lastIdentifier,
        repository.lastActiveTab,
        sessionRestored,
    ) { theme, remember, lastId, lastTab, restored ->
        Tuple5(theme, remember, lastId, lastTab, restored)
    }

    val uiState: StateFlow<VeloUiState> = combine(
        prefBundleFlow,
        baseDataFlow,
        userSessionFlow,
        reelsEngineBundleFlow,
        _reelsPaging,
    ) { prefTuple, base, session, reelsBundle, pagingState ->
        val themeMode = prefTuple.a
        val rememberMe = prefTuple.b
        val lastId = prefTuple.c
        val lastTab = prefTuple.d
        val isRestored = prefTuple.e
        val usersById = base.users.associateBy { it.id }
        val profilesByUserId = base.profiles.associateBy { it.userId }
        val activeUser = session.userId?.let { usersById[it] }?.takeUnless { it.isSuspended }
        val uid = activeUser?.id

        val blockedByMe = if (uid != null) {
            base.blocks.filter { it.blockerId == uid }.map { it.blockedId }.toSet()
        } else emptySet()
        val blockedMe = if (uid != null) {
            base.blocks.filter { it.blockedId == uid }.map { it.blockerId }.toSet()
        } else emptySet()
        val hiddenUsers = blockedByMe + blockedMe

        val followingIds = if (uid != null) {
            base.follows.filter { it.followerId == uid }.map { it.followingId }.toSet()
        } else emptySet()

        val likesByPost = base.likes.groupBy { it.postId }
        val commentLikesByComment = base.commentLikes.groupBy { it.commentId }
        val commentsByPostRaw = base.comments.groupBy { it.postId }
        val savedIds = session.saved.map { it.postId }.toSet()
        val savedCollectionByPostId = session.saved.associate { it.postId to it.collectionId }

        val pendingIncomingRequests = if (uid != null) {
            base.followRequests
                .filter { it.targetId == uid && it.requesterId !in hiddenUsers }
                .mapNotNull { req ->
                    val requester = usersById[req.requesterId] ?: return@mapNotNull null
                    FollowRequestUiModel(req, requester)
                }
        } else emptyList()
        val outgoingPendingRequestIds = if (uid != null) {
            base.followRequests
                .filter { it.requesterId == uid }
                .map { it.targetId }
                .toSet()
        } else emptySet()

        val hydratedComments = commentsByPostRaw.mapValues { (_, list) ->
            val repliesMap = list.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
            list.filter { it.parentCommentId == null }.mapNotNull { comment ->
                val author = usersById[comment.authorId] ?: return@mapNotNull null
                if (author.id in hiddenUsers) return@mapNotNull null
                val cLikes = commentLikesByComment[comment.id].orEmpty()
                val replies = repliesMap[comment.id].orEmpty().mapNotNull { r ->
                    val rAuthor = usersById[r.authorId] ?: return@mapNotNull null
                    if (rAuthor.id in hiddenUsers) return@mapNotNull null
                    val rLikes = commentLikesByComment[r.id].orEmpty()
                    CommentReplyUiModel(
                        comment = r,
                        author = rAuthor,
                        likesCount = rLikes.size,
                        isLiked = uid != null && rLikes.any { it.userId == uid },
                    )
                }
                CommentUiModel(
                    comment = comment,
                    author = author,
                    replies = replies,
                    likesCount = cLikes.size,
                    isLiked = uid != null && cLikes.any { it.userId == uid },
                )
            }
        }

        val mediaByPost = base.postMedia.groupBy { it.postId }.mapValues { (_, list) -> list.sortedBy { it.orderIndex } }

        fun PostEntity.toUi(): PostUiModel? {
            val author = usersById[authorId] ?: return null
            val postLikes = likesByPost[id].orEmpty()
            val likedBy = postLikes.mapNotNull { usersById[it.userId] }.filter { it.id !in hiddenUsers && !it.isSuspended }
            val tags = if (hashtagsCsv.isBlank()) emptyList() else hashtagsCsv.split(",").filter { it.isNotBlank() }
            return PostUiModel(
                post = this,
                author = author,
                likesCount = postLikes.size,
                commentsCount = commentsByPostRaw[id]?.size ?: 0,
                isLiked = uid != null && postLikes.any { it.userId == uid },
                isSaved = id in savedIds,
                isFollowingAuthor = author.id in followingIds,
                hashtags = tags,
                mediaItems = mediaByPost[id].orEmpty(),
                likedByUsers = likedBy,
            )
        }

        val allAdminPosts = base.posts.mapNotNull { it.toUi() }

        val visiblePosts = base.posts.mapNotNull { post ->
            if (post.isHidden && activeUser?.isAdmin != true && post.authorId != uid) return@mapNotNull null
            val author = usersById[post.authorId] ?: return@mapNotNull null
            if (author.isSuspended && activeUser?.isAdmin != true) return@mapNotNull null
            if (author.id in hiddenUsers) return@mapNotNull null
            val isOwnerOrAdmin = post.authorId == uid || activeUser?.isAdmin == true
            val canViewPrivateAccount = !author.isPrivate || author.id in followingIds || isOwnerOrAdmin
            if (!canViewPrivateAccount) return@mapNotNull null
            val canViewAudience = when (PostAudience.fromKey(post.audience)) {
                PostAudience.PUBLIC -> true
                PostAudience.FOLLOWERS -> isOwnerOrAdmin || author.id in followingIds
                PostAudience.PRIVATE -> isOwnerOrAdmin
            }
            if (!canViewAudience) return@mapNotNull null
            post.toUi()
        }

        val feedPosts = visiblePosts.filter {
            it.post.type != "REEL" && (uid == null || it.post.authorId == uid || it.post.authorId in followingIds)
        }
        val reels = visiblePosts.filter { it.post.type == "REEL" }
        val savedPosts = session.saved.mapNotNull { s -> visiblePosts.find { it.post.id == s.postId } }

        val now = System.currentTimeMillis()
        val mediaByStory = base.storyMedia.groupBy { it.storyId }
        val viewsByStory = base.storyViews.groupBy { it.storyId }
        val reactionsByStory = base.storyReactions.groupBy { it.storyId }
        val repliesByStory = base.storyReplies.groupBy { it.storyId }
        val closeFriendsByOwner = base.closeFriends.groupBy { it.ownerId }.mapValues { (_, list) -> list.map { it.friendId }.toSet() }
        val hiddenByOwner = base.hiddenStories.groupBy { it.ownerId }.mapValues { (_, list) -> list.map { it.hiddenUserId }.toSet() }
        val myCloseFriendIds = uid?.let { closeFriendsByOwner[it].orEmpty() }.orEmpty()
        val myHiddenStoryUserIds = uid?.let { hiddenByOwner[it].orEmpty() }.orEmpty()
        val archivedStoryIdsByOwner = base.storyArchive.groupBy { it.ownerId }.mapValues { (_, list) -> list.map { it.storyId }.toSet() }

        fun StoryEntity.canViewerSee(): Boolean {
            val author = usersById[authorId] ?: return false
            if (authorId == uid || activeUser?.isAdmin == true) return true
            if (author.isSuspended || author.id in hiddenUsers) return false
            if (uid != null && uid in hiddenByOwner[authorId].orEmpty()) return false
            val followsAuthor = authorId in followingIds
            if (author.isPrivate && !followsAuthor) return false
            return when (StoryAudience.fromKey(audience)) {
                StoryAudience.EVERYONE -> true
                StoryAudience.FOLLOWERS -> followsAuthor
                StoryAudience.CLOSE_FRIENDS -> uid != null && uid in closeFriendsByOwner[authorId].orEmpty()
            }
        }

        fun StoryEntity.canViewerReply(): Boolean {
            if (authorId == uid) return false
            return when (StoryReplyPermission.fromKey(replyPermission)) {
                StoryReplyPermission.OFF -> false
                StoryReplyPermission.EVERYONE -> true
                StoryReplyPermission.FOLLOWERS -> authorId in followingIds
                StoryReplyPermission.CLOSE_FRIENDS -> uid != null && uid in closeFriendsByOwner[authorId].orEmpty()
            }
        }

        fun StoryEntity.toUi(): StoryUiModel? {
            val author = usersById[authorId] ?: return null
            val views = viewsByStory[id].orEmpty()
            val viewerUsers = views.mapNotNull { usersById[it.viewerId] }
            val allReacts = reactionsByStory[id].orEmpty()
            val likes = allReacts.filter { it.reactionType == "LIKE" }
            val storyReactions = allReacts.filter { it.reactionType != "LIKE" }.mapNotNull { r ->
                val sender = usersById[r.senderId] ?: return@mapNotNull null
                r to sender
            }
            val storyReplies = repliesByStory[id].orEmpty().mapNotNull { rep ->
                val sender = usersById[rep.senderId] ?: return@mapNotNull null
                rep to sender
            }
            return StoryUiModel(
                story = this,
                author = author,
                isViewed = uid != null && views.any { it.viewerId == uid },
                viewers = viewerUsers,
                reactions = storyReactions,
                replies = storyReplies,
                mediaItems = mediaByStory[id].orEmpty(),
                isLikedByMe = uid != null && likes.any { it.senderId == uid },
                likesCount = likes.size,
                isCloseFriendStory = audience == StoryAudience.CLOSE_FRIENDS.key,
                canReply = canViewerReply(),
            )
        }

        val activeStories = base.stories.filter { it.expiresAt > now }
        val activeStoryModels = activeStories.mapNotNull { s -> if (s.canViewerSee()) s.toUi() else null }

        val myStories = activeStoryModels.filter { it.author.id == uid }.sortedBy { it.story.createdAt }
        val storyGroups = activeStoryModels
            .filter { it.author.id != uid && (it.author.id in followingIds || !it.author.isPrivate) }
            .groupBy { it.author.id }
            .values
            .mapNotNull { group ->
                val author = group.firstOrNull()?.author ?: return@mapNotNull null
                StoryTrayGroup(
                    author = author,
                    stories = group.sortedBy { it.story.createdAt },
                    hasUnseen = group.any { !it.isViewed },
                    hasCloseFriends = group.any { it.isCloseFriendStory && !it.isViewed },
                )
            }
            .sortedWith(compareByDescending<StoryTrayGroup> { it.hasUnseen }.thenByDescending { it.hasCloseFriends })

        val myArchivedIds = uid?.let { archivedStoryIdsByOwner[it].orEmpty() }.orEmpty()
        val myArchivedStories = if (uid != null) {
            base.stories
                .filter { it.authorId == uid && (it.id in myArchivedIds || it.isArchived) }
                .sortedByDescending { it.createdAt }
                .mapNotNull { it.toUi() }
        } else emptyList()

        val storiesById = base.stories.associateBy { it.id }
        val highlightItemsByHighlight = base.storyHighlightItems.groupBy { it.highlightId }
        val highlightsByOwnerId = base.storyHighlights
            .mapNotNull { hl ->
                val owner = usersById[hl.ownerId] ?: return@mapNotNull null
                val hlStories = highlightItemsByHighlight[hl.id].orEmpty()
                    .sortedWith(compareBy<StoryHighlightItemEntity> { it.orderIndex }.thenBy { it.addedAt })
                    .mapNotNull { item -> storiesById[item.storyId] }
                    .filter { it.canViewerSee() }
                    .mapNotNull { it.toUi() }
                if (hlStories.isEmpty() && hl.ownerId != uid) return@mapNotNull null
                StoryHighlightUiModel(highlight = hl, owner = owner, stories = hlStories)
            }
            .groupBy { it.highlight.ownerId }

        val convEntitiesById = base.conversations.associateBy { it.id }
        val membersByConv = base.conversationMembers.groupBy { it.conversationId }
        val mediaByMsgId = base.messageMedia.associateBy { it.messageId }
        val reactionsByMsgId = base.messageReactions.groupBy { it.messageId }
        val receiptsByMsgId = base.messageReceipts.groupBy { it.messageId }
        val pinsByConv = base.pinnedMessages.groupBy { it.conversationId }
        val groupSettingsByConv = base.groupSettings.associateBy { it.conversationId }
        val allPostsById = allAdminPosts.associateBy { it.post.id }
        val pendingReqByConvForMe = if (uid != null) {
            base.messageRequests
                .filter { it.recipientId == uid && it.status == "PENDING" && it.senderId !in hiddenUsers }
                .associateBy { it.conversationId }
        } else emptyMap()

        val messagesByConv = session.messages
            .filter { m ->
                val conv = convEntitiesById[m.conversationId]
                val isGroup = conv?.type == "GROUP" || m.conversationId.startsWith("grp_")
                val hiddenForMe = uid != null && m.deletedForUserIdsCsv.split(",").contains(uid)
                val myMember = uid?.let { u -> membersByConv[m.conversationId]?.find { it.userId == u } }
                val afterClear = myMember == null || m.createdAt > myMember.clearedHistoryAt
                !hiddenForMe && afterClear && (isGroup || run {
                    val other = if (m.senderId == uid) m.receiverId else m.senderId
                    other !in hiddenUsers
                })
            }
            .groupBy { it.conversationId }

        val messageUiByConv = messagesByConv.mapValues { (convId, list) ->
            val byId = list.associateBy { it.id }
            val pinnedIds = pinsByConv[convId].orEmpty().map { it.messageId }.toSet()
            list.map { m ->
                val replyTarget = m.replyToMessageId.takeIf { it.isNotBlank() }?.let { byId[it] }
                val candidatePost = m.sharedPostId.takeIf { it.isNotBlank() }?.let { allPostsById[it] }
                val visibleSharedPost = candidatePost?.takeIf { postUi ->
                    if (postUi.author.id == uid || activeUser?.isAdmin == true) true
                    else if (postUi.author.id in hiddenUsers) false
                    else when (PostAudience.fromKey(postUi.post.audience)) {
                        PostAudience.PRIVATE -> false
                        PostAudience.FOLLOWERS -> postUi.author.id in followingIds
                        PostAudience.PUBLIC -> !postUi.author.isPrivate || postUi.author.id in followingIds
                    }
                }
                val sharedProfile = m.sharedProfileUserId.takeIf { it.isNotBlank() }?.let { usersById[it] }
                MessageUiModel(
                    message = m,
                    sender = usersById[m.senderId],
                    media = mediaByMsgId[m.id],
                    replyTo = replyTarget,
                    replyToSender = replyTarget?.let { usersById[it.senderId] },
                    forwardedFrom = m.forwardedFromUserId.takeIf { it.isNotBlank() }?.let { usersById[it] },
                    sharedPost = visibleSharedPost,
                    sharedProfile = sharedProfile,
                    reactions = reactionsByMsgId[m.id].orEmpty().mapNotNull { r ->
                        usersById[r.userId]?.let { r to it }
                    },
                    receipts = receiptsByMsgId[m.id].orEmpty(),
                    isPinned = m.id in pinnedIds,
                )
            }
        }

        val allConvUiModels = if (uid != null) {
            val myConvIds = (messagesByConv.keys + membersByConv.filter { (_, ms) ->
                ms.any { it.userId == uid && it.leftAt == 0L }
            }.keys).distinct()

            myConvIds.mapNotNull { convId ->
                val convEntity = convEntitiesById[convId]
                val isGroup = convEntity?.type == "GROUP" || convId.startsWith("grp_")
                val msgs = messagesByConv[convId].orEmpty()
                val myMember = membersByConv[convId].orEmpty().find { it.userId == uid }
                if (isGroup && myMember != null && myMember.leftAt != 0L) return@mapNotNull null

                val last = msgs.maxByOrNull { it.createdAt }
                    ?: if (isGroup && convEntity != null) {
                        MessageEntity(
                            id = "sys_${convId}",
                            conversationId = convId,
                            senderId = convEntity.createdByUserId,
                            receiverId = convId,
                            text = convEntity.lastMessagePreview.ifBlank { "Group created" },
                            mediaType = "SYSTEM",
                            isSystemMessage = true,
                            isRead = true,
                            createdAt = convEntity.lastMessageAt,
                        )
                    } else return@mapNotNull null

                val activeMembers = membersByConv[convId].orEmpty()
                    .filter { it.leftAt == 0L }
                    .mapNotNull { cm -> usersById[cm.userId]?.let { cm to it } }

                val typingNames = membersByConv[convId].orEmpty()
                    .filter { it.userId != uid && it.leftAt == 0L && it.typingUntilMs > now }
                    .mapNotNull { usersById[it.userId]?.username }

                val pinnedMsgs = pinsByConv[convId].orEmpty().mapNotNull { p ->
                    msgs.find { it.id == p.messageId && !it.isDeleted }
                }

                val otherUser = if (isGroup) {
                    activeUser
                } else {
                    val otherId = if (last.senderId == uid) last.receiverId else last.senderId
                    usersById[otherId] ?: return@mapNotNull null
                }

                val unread = if (isGroup) {
                    val lastReadAt = myMember?.lastReadMessageAt ?: 0L
                    msgs.count { it.senderId != uid && !it.isSystemMessage && it.createdAt > lastReadAt }
                } else {
                    msgs.count { it.receiverId == uid && !it.isRead }
                }

                ConversationUiModel(
                    conversationId = convId,
                    otherUser = otherUser,
                    lastMessage = last,
                    unreadCount = unread,
                    isGroup = isGroup,
                    title = convEntity?.title.orEmpty(),
                    avatarUri = convEntity?.avatarUri.orEmpty(),
                    isPinned = myMember?.isPinned == true,
                    isMuted = myMember?.isMuted == true,
                    isArchived = myMember?.isArchived == true,
                    isPendingRequest = convId in pendingReqByConvForMe,
                    members = activeMembers,
                    groupSettings = groupSettingsByConv[convId],
                    typingUsernames = typingNames,
                    pinnedMessages = pinnedMsgs,
                    lastMessagePreviewOverride = convEntity?.lastMessagePreview.orEmpty(),
                )
            }.sortedWith(
                compareByDescending<ConversationUiModel> { it.isPinned }
                    .thenByDescending { it.lastMessage.createdAt }
            )
        } else emptyList()

        val activeConversations = allConvUiModels.filter { !it.isArchived && !it.isPendingRequest }
        val archivedConversations = allConvUiModels.filter { it.isArchived && !it.isPendingRequest }
        val messageRequests = pendingReqByConvForMe.values.mapNotNull { req ->
            val sender = usersById[req.senderId] ?: return@mapNotNull null
            val last = messagesByConv[req.conversationId]?.maxByOrNull { it.createdAt }
            MessageRequestUiModel(req, sender, last)
        }.sortedByDescending { it.request.updatedAt }

        val notifications = session.notifications.map { n ->
            NotificationUiModel(n, usersById[n.actorId])
        }

        val reports = base.reports.map { r ->
            val reporter = usersById[r.reporterId]
            val (label, preview) = when (r.targetType) {
                "USER" -> {
                    val u = usersById[r.targetId]
                    "User" to (u?.let { "@${it.username}" } ?: "Removed user")
                }
                "POST" -> {
                    val p = base.posts.find { it.id == r.targetId }
                    "Post" to (p?.caption?.take(60)?.ifBlank { p.type } ?: "Deleted post")
                }
                "STORY" -> {
                    val s = activeStories.find { it.id == r.targetId }
                    "Story" to (s?.caption?.take(60)?.ifBlank { "Story media" } ?: "Expired/deleted story")
                }
                "COMMENT" -> {
                    val c = base.comments.find { it.id == r.targetId }
                    "Comment" to (c?.text?.take(60) ?: "Deleted comment")
                }
                else -> r.targetType to r.targetId
            }
            ReportUiModel(r, reporter, label, preview)
        }

        val hashtagCounts = mutableMapOf<String, Int>()
        visiblePosts.forEach { p ->
            p.hashtags.forEach { tag ->
                hashtagCounts[tag] = (hashtagCounts[tag] ?: 0) + 1
            }
        }
        val trendingHashtags = if (hashtagCounts.isNotEmpty()) {
            hashtagCounts.entries
                .sortedByDescending { it.value }
                .take(16)
                .map { it.key to it.value }
        } else {
            base.hashtags
                .filter { it.postCount > 0 }
                .take(16)
                .map { it.tag to it.postCount }
        }

        val stats = PlatformStats(
            totalUsers = base.users.size,
            suspendedUsers = base.users.count { it.isSuspended },
            totalPosts = base.posts.count { it.type != "REEL" },
            totalReels = base.posts.count { it.type == "REEL" },
            activeStories = activeStories.size,
            openReports = base.reports.count { it.status == "OPEN" },
            totalComments = base.comments.size,
            totalLikes = base.likes.size,
            totalBlocks = base.blocks.size,
        )

        val sessionState = when {
            !isRestored -> SessionState.RESTORING
            activeUser != null -> SessionState.AUTHENTICATED
            else -> SessionState.UNAUTHENTICATED
        }

        val catById = reelsBundle.categories.associateBy { it.id }
        val trendingByReel = reelsBundle.trending.associateBy { it.reelId }
        val authenticViewsByReel = reelsBundle.reelViews.filter { it.isAuthentic }.groupBy { it.reelId }
        val myNotInterested = if (uid != null) {
            reelsBundle.notInterested.filter { it.userId == uid }.map { it.reelId }.toSet()
        } else emptySet()
        val creatorStatsById = reelsBundle.creatorStats.associateBy { it.creatorId }
        val reelMetaById = reelsBundle.adminReels.associate { reel ->
            val cat = catById[reel.categoryId]
            val tr = trendingByReel[reel.id]
            val recMeta = pagingState.sourceById[reel.id]
            val authViews = authenticViewsByReel[reel.id]?.size ?: 0
            reel.id to ReelUiMetadata(
                reel = reel,
                categoryName = cat?.name ?: "Entertainment",
                categoryIcon = cat?.icon ?: "🎬",
                trendingScore = tr?.trendingScore ?: 0.0,
                isPinnedTrending = tr?.isPinnedTrending ?: false,
                avgCompletionPercent = tr?.avgCompletionPercent ?: 0f,
                shareCount = tr?.shareCount ?: 0,
                authenticViewCount = authViews,
                recommendationSource = recMeta?.first ?: if (reel.creatorId in followingIds) "FOLLOWING" else "DISCOVERY",
                recommendationReason = recMeta?.second.orEmpty(),
            )
        }

        val statsWithReels = stats.copy(
            openReports = stats.openReports + reelsBundle.contentReports.count { it.status == "OPEN" },
        )

        VeloUiState(
            isReady = isRestored,
            sessionState = sessionState,
            themeMode = themeMode,
            rememberMe = rememberMe,
            lastIdentifier = lastId,
            lastActiveTab = lastTab,
            currentUser = activeUser,
            currentUserProfile = uid?.let { profilesByUserId[it] },
            accountSettings = session.accountSettings ?: uid?.let {
                AccountSettingsEntity(
                    userId = it,
                    isPrivate = activeUser.isPrivate,
                    showOnlineStatus = activeUser.showOnlineStatus,
                )
            },
            profilesByUserId = profilesByUserId,
            allUsers = base.users,
            usersById = usersById,
            blockedUserIds = blockedByMe,
            blockedByUserIds = blockedMe,
            myBlockedUsers = blockedByMe.mapNotNull { usersById[it] },
            followingIds = followingIds,
            allFollows = base.follows,
            pendingIncomingRequests = pendingIncomingRequests,
            outgoingPendingRequestIds = outgoingPendingRequestIds,
            feedPosts = feedPosts,
            allPublicPosts = visiblePosts,
            reels = reels,
            savedPosts = savedPosts,
            savedCollections = session.savedCollections,
            savedCollectionByPostId = savedCollectionByPostId,
            allAdminPosts = allAdminPosts,
            storyGroups = storyGroups,
            myStories = myStories,
            myArchivedStories = myArchivedStories,
            highlightsByOwnerId = highlightsByOwnerId,
            closeFriendIds = myCloseFriendIds,
            hiddenStoryUserIds = myHiddenStoryUserIds,
            commentsByPost = hydratedComments,
            conversations = activeConversations,
            archivedConversations = archivedConversations,
            messageRequests = messageRequests,
            messagesByConversation = messagesByConv,
            messageUiByConversation = messageUiByConv,
            unreadMessagesCount = activeConversations.sumOf { it.unreadCount },
            pendingMessageRequestsCount = messageRequests.size,
            notifications = notifications,
            unreadNotificationsCount = session.notifications.count { !it.isRead },
            reports = reports,
            stats = statsWithReels,
            platformConfig = PlatformConfig.fromEntities(base.settings),
            trendingHashtags = trendingHashtags,
            reelCategories = reelsBundle.categories,
            reelMetaById = reelMetaById,
            adminReels = reelsBundle.adminReels,
            creatorStatsById = creatorStatsById,
            reelContentReports = reelsBundle.contentReports,
            notInterestedReelIds = myNotInterested,
            reelQualityMode = reelsBundle.qualityMode,
            reelsMuted = reelsBundle.muted,
            pagedReelIds = pagingState.orderedIds,
            reelsHasMore = pagingState.hasMore,
            reelsIsLoadingMore = pagingState.isLoading,
            reelsLastRefreshedAt = pagingState.lastRefreshedAt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = VeloUiState(),
    )

    private fun toast(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun cycleTheme() {
        val next = when (uiState.value.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    // --- MEDIA & USERNAME CHECK ---
    suspend fun persistMedia(uri: Uri): Result<Pair<String, String>> =
        repository.persistPickedMedia(uri)

    suspend fun persistMediaDetailed(
        uri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<StoredMediaResult> =
        repository.persistPickedMediaDetailed(uri, onProgress)

    fun clearUploadError() {
        _uploadError.value = null
    }

    suspend fun checkUsernameAvailable(username: String, excludingUserId: String? = null): Boolean =
        repository.isUsernameAvailable(username, excludingUserId)

    // --- AUTH ---
    fun signUp(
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
        rememberMe: Boolean,
        onError: (String) -> Unit,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.signUp(
                fullName = fullName,
                username = username,
                email = email,
                phoneNumber = phoneNumber,
                password = password,
                confirmPassword = confirmPassword,
                avatarUri = avatarUri,
                dateOfBirth = dateOfBirth,
                gender = gender,
                acceptedTerms = acceptedTerms,
                rememberMe = rememberMe,
            )
            _isBusy.value = false
            res.onSuccess { user ->
                restoredUserId.value = user.id
                sessionRestored.value = true
                val roleNote = if (user.isAdmin) " (Admin account)" else ""
                toast("Welcome to VibeGram, @${user.username}$roleNote")
                onSuccess()
            }.onFailure { e ->
                onError(e.message ?: "Unable to create account.")
            }
        }
    }

    fun signIn(
        emailOrUsername: String,
        password: String,
        rememberMe: Boolean,
        onError: (String) -> Unit,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.signIn(emailOrUsername, password, rememberMe = true)
            _isBusy.value = false
            res.onSuccess { user ->
                restoredUserId.value = user.id
                sessionRestored.value = true
                toast("Signed in as @${user.username}")
                onSuccess()
            }.onFailure { e ->
                onError(e.message ?: "Unable to sign in.")
            }
        }
    }

    fun requestPasswordReset(
        email: String,
        onError: (String) -> Unit,
        onSuccess: (PasswordResetRequestResult) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.requestPasswordReset(email)
            _isBusy.value = false
            res.onSuccess {
                toast("Reset verification code generated")
                onSuccess(it)
            }.onFailure { e ->
                onError(e.message ?: "Unable to start password reset.")
            }
        }
    }

    fun confirmPasswordReset(
        email: String,
        code: String,
        newPassword: String,
        confirmPassword: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.confirmPasswordReset(email, code, newPassword, confirmPassword)
            _isBusy.value = false
            res.onSuccess {
                toast("Password reset successfully! Please log in.")
                onSuccess()
            }.onFailure { e ->
                onError(e.message ?: "Unable to reset password.")
            }
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.changePassword(uid, currentPassword, newPassword, confirmPassword)
                .onSuccess {
                    toast("Password updated securely")
                    onResult(true, "Password updated securely.")
                }
                .onFailure { onResult(false, it.message ?: "Failed to update password.") }
        }
    }

    fun signOut() {
        val uid = uiState.value.currentUser?.id
        viewModelScope.launch {
            restoredUserId.value = null
            repository.signOut(uid)
            toast("Logged out")
        }
    }

    fun deleteAccount(password: String, onResult: (Boolean, String) -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.deleteAccount(uid, password)
                .onSuccess {
                    restoredUserId.value = null
                    toast("Account permanently deleted")
                    onResult(true, "Account deleted")
                }
                .onFailure { onResult(false, it.message ?: "Failed to delete account.") }
        }
    }

    // --- PROFILE / SETTINGS / PRIVACY ---
    fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        website: String,
        email: String,
        phoneNumber: String,
        dateOfBirth: String,
        gender: String,
        avatarUri: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.updateProfile(
                userId = uid,
                fullName = fullName,
                username = username,
                bio = bio,
                website = website,
                email = email,
                phoneNumber = phoneNumber,
                dateOfBirth = dateOfBirth,
                gender = gender,
                avatarUri = avatarUri,
            ).onSuccess {
                toast("Profile saved")
                onResult(true, "Profile saved")
            }.onFailure { onResult(false, it.message ?: "Failed to update profile.") }
        }
    }

    fun updateAccountSettings(settings: AccountSettingsEntity) {
        viewModelScope.launch {
            repository.updateAccountSettings(settings)
                .onFailure { toast(it.message ?: "Unable to update setting.") }
        }
    }

    fun togglePrivateAccount(isPrivate: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.togglePrivateAccount(uid, isPrivate)
                .onSuccess { toast(if (isPrivate) "Account is now private" else "Account is now public") }
        }
    }

    fun toggleOnlineVisibility(showOnline: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.toggleShowOnlineStatus(uid, showOnline)
                .onSuccess { toast(if (showOnline) "Online status visible" else "Online status hidden") }
        }
    }

    fun toggleFollow(targetUserId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        val currentlyFollowing = targetUserId in uiState.value.followingIds
        viewModelScope.launch {
            repository.toggleFollow(uid, targetUserId, currentlyFollowing)
                .onSuccess { status ->
                    when (status) {
                        "REQUESTED" -> toast("Follow request sent")
                        "REQUEST_CANCELLED" -> toast("Follow request cancelled")
                        "UNFOLLOWED" -> toast("Unfollowed")
                    }
                }
                .onFailure { toast(it.message ?: "Unable to update follow status.") }
        }
    }

    fun acceptFollowRequest(requesterId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.acceptFollowRequest(uid, requesterId)
                .onSuccess { toast("Follow request accepted") }
                .onFailure { toast(it.message ?: "Unable to accept request.") }
        }
    }

    fun rejectFollowRequest(requesterId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.rejectFollowRequest(uid, requesterId)
                .onSuccess { toast("Follow request removed") }
                .onFailure { toast(it.message ?: "Unable to reject request.") }
        }
    }

    fun cancelFollowRequest(targetUserId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.cancelFollowRequest(uid, targetUserId)
                .onSuccess { toast("Follow request cancelled") }
        }
    }

    fun blockUser(targetUserId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.blockUser(uid, targetUserId)
                .onSuccess { toast("User blocked") }
        }
    }

    fun unblockUser(targetUserId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.unblockUser(uid, targetUserId)
                .onSuccess { toast("User unblocked") }
        }
    }

    // --- POSTS / REELS / COMMENTS ---
    fun createPost(
        type: String,
        mediaUri: String,
        caption: String,
        location: String,
        onSuccess: (PostEntity) -> Unit,
    ) {
        publishPostWithMedia(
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
            onSuccess = onSuccess,
        )
    }

    fun publishPostWithMedia(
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
        onSuccess: (PostEntity) -> Unit,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        if (_isPublishing.value) return // Prevent duplicate submissions
        viewModelScope.launch {
            _isPublishing.value = true
            _isBusy.value = true
            _uploadError.value = null
            _uploadProgress.value = 0.05f
            val res = repository.createPostWithMedia(
                authorId = uid,
                postType = postType,
                mediaDrafts = mediaDrafts,
                caption = caption,
                location = location,
                altText = altText,
                audience = audience,
                musicTitle = musicTitle,
                categoryId = categoryId,
                region = region,
                durationMs = durationMs,
                onProgress = { p -> _uploadProgress.value = p },
            )
            _isBusy.value = false
            _isPublishing.value = false
            res.onSuccess { post ->
                _uploadProgress.value = 1f
                if (postType == "REEL") {
                    refreshReelsRecommendations()
                }
                toast(if (postType == "REEL") "Reel published!" else "Post published successfully!")
                onSuccess(post)
            }.onFailure { e ->
                _uploadProgress.value = 0f
                _uploadError.value = e.message ?: "Upload failed. Please try again."
            }
        }
    }

    fun updatePostDetails(
        postId: String,
        caption: String,
        location: String,
        altText: String,
        audience: PostAudience,
        onResult: (Boolean, String) -> Unit,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.updatePostDetails(postId, uid, caption, location, altText, audience)
                .onSuccess {
                    toast("Post updated")
                    onResult(true, "Post updated")
                }
                .onFailure { onResult(false, it.message ?: "Unable to update post.") }
        }
    }

    fun deletePost(postId: String) {
        val uid = uiState.value.currentUser?.id
        viewModelScope.launch {
            repository.deletePost(postId, requesterId = uid)
                .onSuccess { toast("Post deleted") }
                .onFailure { toast(it.message ?: "Unable to delete post.") }
        }
    }

    fun toggleLike(post: PostUiModel) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.toggleLike(uid, post.post, post.isLiked)
        }
    }

    fun recordReelView(postId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.recordReelView(postId, uid)
        }
    }

    fun toggleSave(post: PostUiModel) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.toggleSavePost(uid, post.post.id, post.isSaved)
                .onSuccess { toast(if (post.isSaved) "Removed from saved" else "Saved to your profile") }
        }
    }

    fun createSavedCollection(name: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.createSavedCollection(uid, name)
                .onSuccess {
                    toast("Collection \"${it.name}\" created")
                    onResult(true, it.id)
                }
                .onFailure { onResult(false, it.message ?: "Unable to create collection.") }
        }
    }

    fun deleteSavedCollection(collectionId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.deleteSavedCollection(uid, collectionId)
                .onSuccess { toast("Collection deleted") }
                .onFailure { toast(it.message ?: "Unable to delete collection.") }
        }
    }

    fun assignPostToCollection(postId: String, collectionId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.assignPostToCollection(uid, postId, collectionId)
                .onSuccess { toast(if (collectionId.isBlank()) "Moved to All Saved" else "Saved to collection") }
                .onFailure { toast(it.message ?: "Unable to update collection.") }
        }
    }

    fun sharePostToChat(receiverId: String, post: PostUiModel, isGroup: Boolean = false) {
        val uid = uiState.value.currentUser?.id ?: return
        val label = if (post.post.type == "REEL") "Reel" else "post"
        val shareType = if (post.post.type == "REEL") "REEL_SHARE" else "POST_SHARE"
        val snippet = post.post.caption.take(120)
        viewModelScope.launch {
            val res = if (isGroup) {
                repository.sendGroupMessage(
                    senderId = uid,
                    conversationId = receiverId,
                    text = snippet,
                    mediaType = shareType,
                    sharedPostId = post.post.id,
                )
            } else {
                repository.sendMessage(
                    senderId = uid,
                    receiverId = receiverId,
                    text = snippet,
                    mediaType = shareType,
                    sharedPostId = post.post.id,
                )
            }
            res.onSuccess {
                if (post.post.type == "REEL") {
                    repository.reelsEngine.recordEngagementSignal(uid, post.post.id, shared = true)
                }
                toast("Shared $label in chat")
            }
                .onFailure { toast(it.message ?: "Unable to share $label.") }
        }
    }

    fun shareProfileToChat(receiverId: String, profileUser: UserEntity, isGroup: Boolean = false) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            val res = if (isGroup) {
                repository.sendGroupMessage(
                    senderId = uid,
                    conversationId = receiverId,
                    text = "@${profileUser.username}",
                    mediaType = "PROFILE_SHARE",
                    sharedProfileUserId = profileUser.id,
                )
            } else {
                repository.sendMessage(
                    senderId = uid,
                    receiverId = receiverId,
                    text = "@${profileUser.username}",
                    mediaType = "PROFILE_SHARE",
                    sharedProfileUserId = profileUser.id,
                )
            }
            res.onSuccess { toast("Shared @${profileUser.username}'s profile") }
                .onFailure { toast(it.message ?: "Unable to share profile.") }
        }
    }

    fun addComment(post: PostEntity, text: String, parentCommentId: String? = null) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.addComment(post, uid, text, parentCommentId)
                .onFailure { toast(it.message ?: "Unable to post comment.") }
        }
    }

    fun editComment(commentId: String, newText: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.editComment(commentId, uid, newText)
                .onSuccess {
                    toast("Comment updated")
                    onResult(true, "Updated")
                }
                .onFailure {
                    toast(it.message ?: "Unable to edit comment.")
                    onResult(false, it.message ?: "Unable to edit comment.")
                }
        }
    }

    fun deleteComment(commentId: String) {
        val uid = uiState.value.currentUser?.id
        viewModelScope.launch {
            repository.deleteComment(commentId, requesterId = uid)
                .onSuccess { toast("Comment deleted") }
                .onFailure { toast(it.message ?: "Unable to delete comment.") }
        }
    }

    fun toggleCommentLike(commentId: String, currentlyLiked: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.toggleCommentLike(uid, commentId, currentlyLiked)
        }
    }

    // --- STORIES (Phase 6) ---
    fun createStory(mediaUri: String, mediaType: String, caption: String, onSuccess: () -> Unit) {
        publishStoriesBatch(
            drafts = listOf(StoryDraft(mediaUri = mediaUri, mediaType = if (mediaUri.isBlank()) "TEXT" else mediaType, caption = caption)),
            onSuccess = onSuccess,
        )
    }

    fun publishStoriesBatch(
        drafts: List<StoryDraft>,
        onSuccess: () -> Unit,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            _isBusy.value = true
            _uploadError.value = null
            _uploadProgress.value = 0.05f
            val res = repository.createStoriesBatch(
                authorId = uid,
                drafts = drafts,
                onProgress = { p -> _uploadProgress.value = p },
            )
            _isBusy.value = false
            _isPublishing.value = false
            res.onSuccess { list ->
                _uploadProgress.value = 1f
                val msg = if (list.size == 1) "Story posted (expires in 24h)" else "${list.size} stories posted (expire in 24h)"
                toast(msg)
                onSuccess()
            }.onFailure {
                _uploadProgress.value = 0f
                _uploadError.value = it.message ?: "Unable to post story."
                toast(it.message ?: "Unable to post story.")
            }
        }
    }

    fun markStoryViewed(storyId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repository.markStoryViewed(storyId, uid) }
    }

    fun toggleStoryLike(story: StoryEntity) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.toggleStoryLike(story, uid)
                .onFailure { toast(it.message ?: "Unable to like story.") }
        }
    }

    fun reactToStory(story: StoryEntity, reaction: String, replyText: String = "") {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.reactOrReplyToStory(story, uid, reaction, replyText)
                .onSuccess { toast(if (replyText.isNotBlank()) "Reply sent to creator" else "Sent $reaction") }
                .onFailure { toast(it.message ?: "Unable to send reply.") }
        }
    }

    fun shareStoryToChat(receiverId: String, storyUi: StoryUiModel) {
        val uid = uiState.value.currentUser?.id ?: return
        if (!storyUi.story.allowSharing) {
            toast("Sharing is disabled for this story.")
            return
        }
        val snippet = storyUi.story.caption.take(80).let { if (it.isBlank()) "" else ": \"$it\"" }
        val text = "Shared @${storyUi.author.username}'s story$snippet\nhttps://vibegram.app/s/${storyUi.story.id}"
        viewModelScope.launch {
            repository.sendMessage(uid, receiverId, text)
                .onSuccess { toast("Story shared in chat") }
                .onFailure { toast(it.message ?: "Unable to share story.") }
        }
    }

    fun deleteStory(storyId: String) {
        val uid = uiState.value.currentUser?.id
        viewModelScope.launch {
            repository.deleteStory(storyId, requesterId = uid)
                .onSuccess { toast("Story deleted") }
                .onFailure { toast(it.message ?: "Unable to delete story.") }
        }
    }

    fun setCloseFriend(friendId: String, isCloseFriend: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setCloseFriend(uid, friendId, isCloseFriend)
        }
    }

    fun setStoryHiddenFrom(targetUserId: String, hidden: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setStoryHiddenFrom(uid, targetUserId, hidden)
        }
    }

    fun setStoryArchiveEnabled(enabled: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setStoryArchiveEnabled(uid, enabled)
                .onSuccess { toast(if (enabled) "Story Archive turned on" else "Story Archive paused") }
        }
    }

    fun createHighlight(
        title: String,
        storyIds: List<String>,
        coverUri: String = "",
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.createHighlight(uid, title, storyIds, coverUri)
                .onSuccess {
                    toast("Highlight \"${it.title}\" created")
                    onResult(true, it.id)
                }
                .onFailure {
                    toast(it.message ?: "Unable to create highlight.")
                    onResult(false, it.message ?: "Unable to create highlight.")
                }
        }
    }

    fun updateHighlight(highlightId: String, title: String, coverUri: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.updateHighlight(uid, highlightId, title, coverUri)
                .onSuccess { toast("Highlight updated") }
                .onFailure { toast(it.message ?: "Unable to update highlight.") }
        }
    }

    fun addStoryToHighlight(highlightId: String, storyId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.addStoryToHighlight(uid, highlightId, storyId)
                .onSuccess { toast("Added to highlight") }
                .onFailure { toast(it.message ?: "Unable to add story.") }
        }
    }

    fun removeStoryFromHighlight(highlightId: String, storyId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.removeStoryFromHighlight(uid, highlightId, storyId)
                .onSuccess { toast("Removed from highlight") }
                .onFailure { toast(it.message ?: "Unable to remove story.") }
        }
    }

    fun deleteHighlight(highlightId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.deleteHighlight(uid, highlightId)
                .onSuccess { toast("Highlight deleted") }
                .onFailure { toast(it.message ?: "Unable to delete highlight.") }
        }
    }

    // --- MESSAGES & GROUPS (Phase 7) ---
    fun sendMessage(
        receiverId: String,
        text: String,
        mediaUri: String = "",
        mediaType: String = "TEXT",
        replyToMessageId: String = "",
        audioDurationMs: Long = 0L,
        mimeType: String = "",
        coverUri: String = "",
        fileSizeBytes: Long = 0L,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            val res = if (receiverId.startsWith("grp_")) {
                repository.sendGroupMessage(
                    senderId = uid,
                    conversationId = receiverId,
                    text = text,
                    mediaUri = mediaUri,
                    mediaType = mediaType,
                    replyToMessageId = replyToMessageId,
                    audioDurationMs = audioDurationMs,
                    mimeType = mimeType,
                    coverUri = coverUri,
                    fileSizeBytes = fileSizeBytes,
                )
            } else {
                repository.sendMessage(
                    senderId = uid,
                    receiverId = receiverId,
                    text = text,
                    mediaUri = mediaUri,
                    mediaType = mediaType,
                    replyToMessageId = replyToMessageId,
                    audioDurationMs = audioDurationMs,
                    mimeType = mimeType,
                    coverUri = coverUri,
                    fileSizeBytes = fileSizeBytes,
                )
            }
            res.onFailure { toast(it.message ?: "Failed to send message.") }
        }
    }

    fun retryFailedMessage(messageId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.retryFailedMessage(messageId, uid)
                .onFailure { toast(it.message ?: "Retry failed.") }
        }
    }

    fun markConversationRead(otherUserId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repository.markConversationRead(uid, otherUserId) }
    }

    fun markConversationReadById(conversationId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repository.markConversationReadById(uid, conversationId) }
    }

    fun setTyping(conversationId: String, isTyping: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repository.setTyping(conversationId, uid, isTyping) }
    }

    fun toggleMessageReaction(messageId: String, emoji: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.toggleMessageReaction(messageId, uid, emoji)
                .onFailure { toast(it.message ?: "Unable to react.") }
        }
    }

    fun editMessage(messageId: String, newText: String, onResult: (Boolean) -> Unit = {}) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.editMessage(messageId, uid, newText)
                .onSuccess { toast("Message edited"); onResult(true) }
                .onFailure { toast(it.message ?: "Unable to edit message."); onResult(false) }
        }
    }

    fun deleteMessage(messageId: String, forEveryone: Boolean = true) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.deleteMessage(messageId, uid, forEveryone)
                .onSuccess { toast(if (forEveryone) "Message unsent" else "Removed for you") }
                .onFailure { toast(it.message ?: "Unable to delete message.") }
        }
    }

    fun forwardMessage(sourceMessageId: String, targetId: String, isGroup: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.forwardMessage(sourceMessageId, uid, targetId, isGroup)
                .onSuccess { toast("Message forwarded") }
                .onFailure { toast(it.message ?: "Unable to forward message.") }
        }
    }

    fun togglePinMessage(conversationId: String, messageId: String, currentlyPinned: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.togglePinMessage(conversationId, messageId, uid, currentlyPinned)
                .onSuccess { toast(if (currentlyPinned) "Message unpinned" else "Message pinned") }
                .onFailure { toast(it.message ?: "Unable to pin message.") }
        }
    }

    fun setConversationPinned(conversationId: String, pinned: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setConversationPinned(conversationId, uid, pinned)
            toast(if (pinned) "Conversation pinned" else "Conversation unpinned")
        }
    }

    fun setConversationMuted(conversationId: String, muted: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setConversationMuted(conversationId, uid, muted)
            toast(if (muted) "Conversation muted" else "Notifications unmuted")
        }
    }

    fun setConversationArchived(conversationId: String, archived: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setConversationArchived(conversationId, uid, archived)
            toast(if (archived) "Conversation archived" else "Moved to Inbox")
        }
    }

    fun setConversationCustomSound(conversationId: String, enabled: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repository.setConversationCustomSound(conversationId, uid, enabled) }
    }

    fun clearConversationHistory(conversationId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.clearConversationHistory(conversationId, uid)
            toast("Chat history cleared")
        }
    }

    fun deleteConversationForUser(conversationId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.deleteConversationForUser(conversationId, uid)
            toast("Conversation deleted")
        }
    }

    fun acceptMessageRequest(conversationId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.acceptMessageRequest(uid, conversationId)
                .onSuccess { toast("Request accepted") }
                .onFailure { toast(it.message ?: "Unable to accept request.") }
        }
    }

    fun rejectMessageRequest(conversationId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.rejectMessageRequest(uid, conversationId)
                .onSuccess { toast("Request rejected") }
                .onFailure { toast(it.message ?: "Unable to reject request.") }
        }
    }

    fun blockFromMessageRequest(senderId: String, conversationId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.blockFromMessageRequest(uid, senderId, conversationId)
                .onSuccess { toast("User blocked") }
                .onFailure { toast(it.message ?: "Unable to block user.") }
        }
    }

    fun createGroupConversation(
        title: String,
        memberIds: List<String>,
        avatarUri: String = "",
        description: String = "",
        onSuccess: (String) -> Unit,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.createGroupConversation(uid, title, memberIds, avatarUri, description)
                .onSuccess {
                    toast("Group \"${it.title}\" created")
                    onSuccess(it.id)
                }
                .onFailure { toast(it.message ?: "Unable to create group.") }
        }
    }

    fun addGroupMembers(conversationId: String, memberIds: List<String>) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.addGroupMembers(uid, conversationId, memberIds)
                .onSuccess { toast("Members added") }
                .onFailure { toast(it.message ?: "Unable to add members.") }
        }
    }

    fun removeGroupMember(conversationId: String, targetUserId: String, onLeft: () -> Unit = {}) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.removeGroupMember(uid, conversationId, targetUserId)
                .onSuccess {
                    if (targetUserId == uid) {
                        toast("Left group")
                        onLeft()
                    } else {
                        toast("Member removed")
                    }
                }
                .onFailure { toast(it.message ?: "Unable to update group.") }
        }
    }

    fun setGroupMemberRole(conversationId: String, targetUserId: String, isAdmin: Boolean) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.setGroupMemberRole(uid, conversationId, targetUserId, isAdmin)
                .onSuccess { toast(if (isAdmin) "Promoted to admin" else "Role updated") }
                .onFailure { toast(it.message ?: "Unable to update role.") }
        }
    }

    fun updateGroupInfo(conversationId: String, title: String, avatarUri: String, description: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.updateGroupInfo(uid, conversationId, title, avatarUri, description)
                .onSuccess { toast("Group updated") }
                .onFailure { toast(it.message ?: "Unable to update group.") }
        }
    }

    fun updateGroupSettings(settings: GroupSettingsEntity) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.updateGroupSettings(uid, settings)
                .onFailure { toast(it.message ?: "Unable to update group settings.") }
        }
    }

    suspend fun loadOlderMessages(conversationId: String, beforeTimestamp: Long, limit: Int = 30): Result<List<MessageEntity>> {
        val uid = uiState.value.currentUser?.id ?: return Result.success(emptyList())
        return repository.getMessagesPageBefore(conversationId, uid, beforeTimestamp, limit)
    }

    // --- NOTIFICATIONS ---
    fun markAllNotificationsRead() {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repository.markAllNotificationsRead(uid) }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    // --- REPORTS ---
    fun submitReport(targetType: String, targetId: String, reason: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.submitReport(uid, targetType, targetId, reason)
                .onSuccess { toast("Report submitted for moderation") }
                .onFailure { toast(it.message ?: "Failed to submit report.") }
        }
    }

    // --- ADMIN ---
    fun adminSetUserSuspended(targetUserId: String, suspended: Boolean) {
        val adminId = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.adminSetUserSuspended(adminId, targetUserId, suspended)
                .onSuccess { toast(if (suspended) "Account suspended" else "Account restored") }
                .onFailure { toast(it.message ?: "Action failed.") }
        }
    }

    fun adminSetUserVerified(targetUserId: String, verified: Boolean) {
        viewModelScope.launch {
            repository.adminSetUserVerified(targetUserId, verified)
                .onSuccess { toast(if (verified) "User verified" else "Verification removed") }
        }
    }

    fun adminSetUserAdmin(targetUserId: String, isAdmin: Boolean) {
        val adminId = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.adminSetUserAdmin(adminId, targetUserId, isAdmin)
                .onSuccess { toast(if (isAdmin) "Granted admin access" else "Removed admin access") }
                .onFailure { toast(it.message ?: "Action failed.") }
        }
    }

    fun adminResolveReport(report: ReportEntity, action: String) {
        val adminId = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.adminResolveReport(adminId, report, action)
                .onSuccess { toast("Report updated") }
                .onFailure { toast(it.message ?: "Action failed.") }
        }
    }

    fun adminRestorePost(postId: String) {
        viewModelScope.launch {
            repository.adminRestorePost(postId).onSuccess { toast("Post restored") }
        }
    }

    fun adminUpdateSetting(key: String, value: String) {
        viewModelScope.launch {
            repository.adminUpdateSetting(key, value).onSuccess { toast("Setting saved") }
        }
    }

    // --- ADVANCED INFINITE REELS ENGINE ---
    fun loadMoreReelsIfNeeded(categoryId: String? = null, forceReset: Boolean = false) {
        val uid = uiState.value.currentUser?.id ?: return
        val current = _reelsPaging.value
        val categoryChanged = lastReelsBatchCategory != categoryId
        if (!forceReset && !categoryChanged && current.isLoading) return
        if (!forceReset && !categoryChanged && !current.hasMore) {
            // Check for newly published public Reels even after initial cursor exhaustion
            val newestKnown = uiState.value.reels
                .filter { it.post.id in current.orderedIds }
                .maxOfOrNull { it.post.createdAt } ?: return
            viewModelScope.launch {
                val newlyPublished = runCatching {
                    repository.reelsEngine.checkForNewPublicReels(
                        userId = uid,
                        sinceCreatedAt = newestKnown,
                        alreadyLoadedIds = current.orderedIds.toSet(),
                        categoryFilterId = categoryId,
                    )
                }.getOrDefault(emptyList())
                if (newlyPublished.isNotEmpty()) {
                    val latest = _reelsPaging.value
                    _reelsPaging.value = latest.copy(
                        orderedIds = (newlyPublished.map { it.reel.id } + latest.orderedIds).distinct(),
                        sourceById = latest.sourceById + newlyPublished.associate { it.reel.id to (it.source to it.reason) },
                        lastRefreshedAt = System.currentTimeMillis(),
                    )
                }
            }
            return
        }

        lastReelsBatchCategory = categoryId
        val startState = if (forceReset || categoryChanged) {
            ReelsPagingState(activeCategoryId = categoryId, isLoading = true)
        } else {
            current.copy(isLoading = true)
        }
        _reelsPaging.value = startState

        viewModelScope.launch {
            val batchResult = runCatching {
                repository.reelsEngine.loadNextReelsBatchWithMeta(
                    userId = uid,
                    cursor = startState.cursor,
                    categoryFilterId = categoryId,
                    alreadyLoadedIds = startState.orderedIds.toSet(),
                )
            }.getOrElse {
                _reelsPaging.value = startState.copy(isLoading = false)
                toast("Unable to load more reels right now. Check connection and retry.")
                return@launch
            }
            val mergedIds = (startState.orderedIds + batchResult.items.map { it.reel.id }).distinct()
            val mergedSources = startState.sourceById + batchResult.items.associate { it.reel.id to (it.source to it.reason) }
            _reelsPaging.value = startState.copy(
                orderedIds = mergedIds,
                sourceById = mergedSources,
                cursor = batchResult.nextCursor,
                hasMore = batchResult.hasMore,
                isLoading = false,
                lastRefreshedAt = System.currentTimeMillis(),
            )
        }
    }

    fun refreshReelsRecommendations(categoryId: String? = null) {
        val uid = uiState.value.currentUser?.id ?: return
        val cur = _reelsPaging.value
        if (cur.isLoading) return
        _reelsPaging.value = cur.copy(isLoading = true)
        viewModelScope.launch {
            val ranked = runCatching {
                repository.reelsEngine.refreshRecommendations(uid)
            }.getOrElse {
                _reelsPaging.value = cur.copy(isLoading = false)
                toast("Couldn't refresh recommendations.")
                return@launch
            }
            val filtered = if (!categoryId.isNullOrBlank()) {
                ranked.filter { it.reel.categoryId == categoryId }
            } else ranked
            _reelsPaging.value = ReelsPagingState(
                orderedIds = filtered.map { it.reel.id }.distinct(),
                sourceById = filtered.associate { it.reel.id to (it.source to it.reason) },
                cursor = ReelsCursor(offset = filtered.size),
                hasMore = false,
                isLoading = false,
                lastRefreshedAt = System.currentTimeMillis(),
                activeCategoryId = categoryId,
            )
        }
    }

    fun recordReelWatchProgress(
        reelId: String,
        watchDurationMs: Long,
        videoDurationMs: Long,
        source: String = "FOR_YOU",
        rewatched: Boolean = false,
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.reelsEngine.recordWatchProgress(
                reelId = reelId,
                viewerId = uid,
                watchDurationMs = watchDurationMs,
                videoDurationMs = videoDurationMs,
                source = source,
                rewatched = rewatched,
            )
        }
    }

    fun markReelNotInterested(reelId: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.reelsEngine.recordNotInterested(uid, reelId)
            val cur = _reelsPaging.value
            _reelsPaging.value = cur.copy(orderedIds = cur.orderedIds.filterNot { it == reelId })
            toast("We'll show fewer reels like this")
        }
    }

    fun setReelQualityMode(mode: ReelQualityMode) {
        viewModelScope.launch {
            repository.reelsEngine.setQualityMode(mode)
            toast("Video quality: ${mode.label}")
        }
    }

    fun setReelsMuted(muted: Boolean) {
        viewModelScope.launch { repository.reelsEngine.setReelsMuted(muted) }
    }

    fun recordSearchHistory(query: String) {
        viewModelScope.launch { repository.reelsEngine.recordSearchKeyword(query) }
    }

    fun adminAddReelCategory(name: String, icon: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val adminId = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.reelsEngine.adminAddCategory(adminId, name, icon)
                .onSuccess {
                    toast("Added category \"${it.name}\"")
                    onDone(true, it.id)
                }
                .onFailure { onDone(false, it.message ?: "Unable to add category.") }
        }
    }

    fun adminSetReelCategoryActive(categoryId: String, active: Boolean) {
        viewModelScope.launch {
            repository.reelsEngine.adminSetCategoryActive(categoryId, active)
                .onSuccess { toast(if (active) "Category enabled" else "Category disabled") }
        }
    }

    fun adminDeleteCustomReelCategory(categoryId: String) {
        viewModelScope.launch {
            repository.reelsEngine.adminDeleteCustomCategory(categoryId)
                .onSuccess { toast("Category removed") }
                .onFailure { toast(it.message ?: "Unable to remove category.") }
        }
    }

    fun adminSetReelFeatured(reelId: String, featured: Boolean) {
        viewModelScope.launch {
            repository.reelsEngine.adminSetReelFeatured(reelId, featured)
                .onSuccess { toast(if (featured) "Reel featured" else "Removed from featured") }
        }
    }

    fun adminSetReelPinnedTrending(reelId: String, pinned: Boolean, boostScore: Double = 0.0) {
        viewModelScope.launch {
            repository.reelsEngine.adminSetReelPinnedTrending(reelId, pinned, boostScore)
                .onSuccess { toast(if (pinned) "Pinned to Trending" else "Unpinned from Trending") }
        }
    }

    fun adminSetReelRemoved(reelId: String, removed: Boolean) {
        viewModelScope.launch {
            repository.reelsEngine.adminSetReelRemoved(reelId, removed)
                .onSuccess { toast(if (removed) "Reel removed" else "Reel restored") }
        }
    }

    fun adminSetCreatorFeatured(creatorId: String, featured: Boolean) {
        viewModelScope.launch {
            repository.reelsEngine.adminSetCreatorFeatured(creatorId, featured)
                .onSuccess { toast(if (featured) "Creator featured" else "Creator unfeatured") }
        }
    }

    fun adminResolveContentReport(report: ContentReportEntity, action: String) {
        val adminId = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            repository.reelsEngine.adminResolveContentReport(adminId, report, action)
                .onSuccess { toast("Content report updated") }
                .onFailure { toast(it.message ?: "Unable to update report.") }
        }
    }

    fun getConversationIdWith(otherUserId: String): String {
        val uid = uiState.value.currentUser?.id ?: return ""
        return SecurityUtils.conversationIdFor(uid, otherUserId)
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}
