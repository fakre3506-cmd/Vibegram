package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VeloDao {
    // --- USERS ---
    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUserById(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getUserByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(username) LIKE '%' || LOWER(:query) || '%' OR LOWER(displayName) LIKE '%' || LOWER(:query) || '%' ORDER BY username ASC LIMIT 50")
    suspend fun searchUsersByUsername(query: String): List<UserEntity>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUsersCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET isOnline = :online, lastActiveAt = :now WHERE id = :userId")
    suspend fun setUserOnline(userId: String, online: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE users SET isSuspended = :suspended WHERE id = :userId")
    suspend fun setUserSuspended(userId: String, suspended: Boolean)

    @Query("UPDATE users SET isAdmin = :isAdmin WHERE id = :userId")
    suspend fun setUserAdmin(userId: String, isAdmin: Boolean)

    @Query("UPDATE users SET isVerified = :isVerified WHERE id = :userId")
    suspend fun setUserVerified(userId: String, isVerified: Boolean)

    @Query("UPDATE users SET passwordHash = :hash, passwordSalt = :salt WHERE id = :userId")
    suspend fun updatePassword(userId: String, hash: String, salt: String)

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUserById(userId: String)

    // --- USER PROFILES ---
    @Query("SELECT * FROM user_profiles")
    fun observeAllProfiles(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileByUserId(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    // --- ACCOUNT SETTINGS ---
    @Query("SELECT * FROM account_settings WHERE userId = :userId LIMIT 1")
    fun observeAccountSettings(userId: String): Flow<AccountSettingsEntity?>

    @Query("SELECT * FROM account_settings WHERE userId = :userId LIMIT 1")
    suspend fun getAccountSettings(userId: String): AccountSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccountSettings(settings: AccountSettingsEntity)

    // --- PASSWORD RESET TOKENS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPasswordResetToken(token: PasswordResetTokenEntity)

    @Query("SELECT * FROM password_reset_tokens WHERE LOWER(email) = LOWER(:email) AND usedAt IS NULL ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestActiveResetToken(email: String): PasswordResetTokenEntity?

    @Query("UPDATE password_reset_tokens SET usedAt = :usedAt WHERE id = :tokenId")
    suspend fun markResetTokenUsed(tokenId: String, usedAt: Long)

    @Query("DELETE FROM password_reset_tokens WHERE userId = :userId")
    suspend fun deleteResetTokensForUser(userId: String)

    // --- AUTH SESSIONS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuthSession(session: AuthSessionEntity)

    @Query("SELECT * FROM auth_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getAuthSessionById(sessionId: String): AuthSessionEntity?

    @Query("UPDATE auth_sessions SET accessTokenHash = :accessHash, accessTokenSalt = :accessSalt, accessTokenExpiresAt = :accessExpiresAt, refreshTokenHash = :refreshHash, refreshTokenSalt = :refreshSalt, refreshTokenExpiresAt = :refreshExpiresAt, lastRefreshedAt = :now WHERE id = :sessionId")
    suspend fun rotateAuthSessionTokens(
        sessionId: String,
        accessHash: String,
        accessSalt: String,
        accessExpiresAt: Long,
        refreshHash: String,
        refreshSalt: String,
        refreshExpiresAt: Long,
        now: Long,
    )

    @Query("UPDATE auth_sessions SET lastRefreshedAt = :now WHERE id = :sessionId")
    suspend fun touchAuthSession(sessionId: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE auth_sessions SET revokedAt = :revokedAt WHERE id = :sessionId")
    suspend fun revokeAuthSession(sessionId: String, revokedAt: Long = System.currentTimeMillis())

    @Query("UPDATE auth_sessions SET revokedAt = :revokedAt WHERE userId = :userId AND revokedAt IS NULL")
    suspend fun revokeAllUserSessions(userId: String, revokedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM auth_sessions WHERE userId = :userId")
    suspend fun deleteSessionsForUser(userId: String)

    // --- FOLLOWS ---
    @Query("SELECT * FROM follows")
    fun observeAllFollows(): Flow<List<FollowEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFollow(follow: FollowEntity)

    @Query("DELETE FROM follows WHERE followerId = :followerId AND followingId = :followingId")
    suspend fun deleteFollow(followerId: String, followingId: String)

    @Query("DELETE FROM follows WHERE (followerId = :a AND followingId = :b) OR (followerId = :b AND followingId = :a)")
    suspend fun removeFollowBetween(a: String, b: String)

    @Query("DELETE FROM follows WHERE followerId = :userId OR followingId = :userId")
    suspend fun deleteAllFollowsForUser(userId: String)

    // --- FOLLOW REQUESTS ---
    @Query("SELECT * FROM follow_requests WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun observeAllPendingFollowRequests(): Flow<List<FollowRequestEntity>>

    @Query("SELECT * FROM follow_requests WHERE requesterId = :requesterId AND targetId = :targetId LIMIT 1")
    suspend fun getFollowRequest(requesterId: String, targetId: String): FollowRequestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollowRequest(request: FollowRequestEntity)

    @Query("DELETE FROM follow_requests WHERE requesterId = :requesterId AND targetId = :targetId")
    suspend fun deleteFollowRequest(requesterId: String, targetId: String)

    @Query("DELETE FROM follow_requests WHERE (requesterId = :a AND targetId = :b) OR (requesterId = :b AND targetId = :a)")
    suspend fun removeFollowRequestsBetween(a: String, b: String)

    @Query("DELETE FROM follow_requests WHERE requesterId = :userId OR targetId = :userId")
    suspend fun deleteFollowRequestsForUser(userId: String)

    // --- POSTS & REELS ---
    @Query("SELECT * FROM posts WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAllActivePosts(): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE id = :postId LIMIT 1")
    suspend fun getPostById(postId: String): PostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: PostEntity)

    @Query("UPDATE posts SET isDeleted = 1 WHERE id = :postId")
    suspend fun softDeletePost(postId: String)

    @Query("UPDATE posts SET isHidden = :hidden WHERE id = :postId")
    suspend fun setPostHidden(postId: String, hidden: Boolean)

    @Query(
        "UPDATE posts SET caption = :caption, hashtagsCsv = :hashtagsCsv, location = :location, " +
            "altText = :altText, audience = :audience, updatedAt = :updatedAt WHERE id = :postId"
    )
    suspend fun updatePostDetails(
        postId: String,
        caption: String,
        hashtagsCsv: String,
        location: String,
        altText: String,
        audience: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM posts WHERE authorId = :userId")
    suspend fun deletePostsByAuthor(userId: String)

    // --- POST / REEL VIEWS ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPostView(view: PostViewEntity): Long

    @Query("UPDATE posts SET viewCount = viewCount + 1 WHERE id = :postId")
    suspend fun incrementPostViewCount(postId: String)

    @Query("DELETE FROM post_views WHERE viewerId = :userId")
    suspend fun deletePostViewsByUser(userId: String)

    @Transaction
    suspend fun recordReelView(postId: String, viewerId: String, now: Long = System.currentTimeMillis()): Boolean {
        val inserted = insertPostView(PostViewEntity(postId = postId, viewerId = viewerId, viewedAt = now))
        if (inserted != -1L) {
            incrementPostViewCount(postId)
            return true
        }
        return false
    }

    // --- POST MEDIA ---
    @Query("SELECT * FROM post_media ORDER BY orderIndex ASC")
    fun observeAllPostMedia(): Flow<List<PostMediaEntity>>

    @Query("SELECT * FROM post_media WHERE postId = :postId ORDER BY orderIndex ASC")
    suspend fun getMediaForPost(postId: String): List<PostMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPostMediaList(items: List<PostMediaEntity>)

    @Query("DELETE FROM post_media WHERE postId = :postId")
    suspend fun deleteMediaForPost(postId: String)

    // --- HASHTAGS ---
    @Query("SELECT * FROM hashtags ORDER BY postCount DESC, lastUsedAt DESC")
    fun observeAllHashtags(): Flow<List<HashtagEntity>>

    @Query("SELECT * FROM hashtags WHERE tag = :tag LIMIT 1")
    suspend fun getHashtag(tag: String): HashtagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHashtagIfAbsent(hashtag: HashtagEntity)

    @Query("UPDATE hashtags SET postCount = :postCount, lastUsedAt = :lastUsedAt WHERE tag = :tag")
    suspend fun updateHashtagCount(tag: String, postCount: Int, lastUsedAt: Long)

    @Query("SELECT tag FROM post_hashtags WHERE postId = :postId")
    suspend fun getTagsForPost(postId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPostHashtag(ref: PostHashtagCrossRef)

    @Query("DELETE FROM post_hashtags WHERE postId = :postId")
    suspend fun deletePostHashtags(postId: String)

    @Query("SELECT COUNT(*) FROM post_hashtags ph INNER JOIN posts p ON ph.postId = p.id WHERE ph.tag = :tag AND p.isDeleted = 0")
    suspend fun countActivePostsForTag(tag: String): Int

    @Query("DELETE FROM hashtags WHERE postCount <= 0")
    suspend fun pruneEmptyHashtags()

    @Transaction
    suspend fun replacePostHashtags(postId: String, newTags: List<String>, now: Long = System.currentTimeMillis()) {
        val oldTags = getTagsForPost(postId)
        deletePostHashtags(postId)
        val cleanNew = newTags.map { it.lowercase() }.distinct()
        cleanNew.forEach { tag ->
            insertHashtagIfAbsent(HashtagEntity(tag = tag, postCount = 1, lastUsedAt = now))
            insertPostHashtag(PostHashtagCrossRef(postId = postId, tag = tag))
        }
        (oldTags + cleanNew).distinct().forEach { tag ->
            val count = countActivePostsForTag(tag)
            updateHashtagCount(tag = tag, postCount = count, lastUsedAt = now)
        }
        pruneEmptyHashtags()
    }

    // --- LIKES ---
    @Query("SELECT * FROM post_likes")
    fun observeAllLikes(): Flow<List<LikeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLike(like: LikeEntity)

    @Query("DELETE FROM post_likes WHERE userId = :userId AND postId = :postId")
    suspend fun deleteLike(userId: String, postId: String)

    @Query("DELETE FROM post_likes WHERE userId = :userId")
    suspend fun deleteLikesByUser(userId: String)

    // --- SAVED COLLECTIONS & SAVED POSTS ---
    @Query("SELECT * FROM saved_collections WHERE userId = :userId ORDER BY createdAt ASC")
    fun observeSavedCollections(userId: String): Flow<List<SavedCollectionEntity>>

    @Query("SELECT * FROM saved_collections WHERE id = :collectionId LIMIT 1")
    suspend fun getSavedCollectionById(collectionId: String): SavedCollectionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSavedCollection(collection: SavedCollectionEntity)

    @Query("DELETE FROM saved_collections WHERE id = :collectionId AND userId = :userId")
    suspend fun deleteSavedCollection(userId: String, collectionId: String)

    @Query("UPDATE saved_posts SET collectionId = '' WHERE userId = :userId AND collectionId = :collectionId")
    suspend fun clearCollectionFromSavedPosts(userId: String, collectionId: String)

    @Query("DELETE FROM saved_collections WHERE userId = :userId")
    suspend fun deleteSavedCollectionsByUser(userId: String)

    @Query("SELECT * FROM saved_posts WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeSavedPosts(userId: String): Flow<List<SavedPostEntity>>

    @Query("SELECT * FROM saved_posts WHERE userId = :userId AND postId = :postId LIMIT 1")
    suspend fun getSavedPost(userId: String, postId: String): SavedPostEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSavedPost(saved: SavedPostEntity)

    @Query("UPDATE saved_posts SET collectionId = :collectionId WHERE userId = :userId AND postId = :postId")
    suspend fun updateSavedPostCollection(userId: String, postId: String, collectionId: String)

    @Query("DELETE FROM saved_posts WHERE userId = :userId AND postId = :postId")
    suspend fun deleteSavedPost(userId: String, postId: String)

    @Query("DELETE FROM saved_posts WHERE userId = :userId")
    suspend fun deleteSavedPostsByUser(userId: String)

    // --- COMMENTS & COMMENT LIKES ---
    @Query("SELECT * FROM comments ORDER BY createdAt ASC")
    fun observeAllComments(): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: CommentEntity)

    @Query("UPDATE comments SET text = :text, updatedAt = :updatedAt WHERE id = :commentId")
    suspend fun updateCommentText(commentId: String, text: String, updatedAt: Long)

    @Query("DELETE FROM comments WHERE id = :commentId OR parentCommentId = :commentId")
    suspend fun deleteCommentAndReplies(commentId: String)

    @Query("DELETE FROM comments WHERE authorId = :userId")
    suspend fun deleteCommentsByUser(userId: String)

    @Query("SELECT * FROM comments WHERE id = :commentId LIMIT 1")
    suspend fun getCommentById(commentId: String): CommentEntity?

    @Query("SELECT * FROM comment_likes")
    fun observeAllCommentLikes(): Flow<List<CommentLikeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCommentLike(like: CommentLikeEntity)

    @Query("DELETE FROM comment_likes WHERE userId = :userId AND commentId = :commentId")
    suspend fun deleteCommentLike(userId: String, commentId: String)

    @Query("DELETE FROM comment_likes WHERE userId = :userId")
    suspend fun deleteCommentLikesByUser(userId: String)

    // --- STORIES ---
    @Query("SELECT * FROM stories ORDER BY createdAt DESC")
    fun observeAllStories(): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE expiresAt > :now ORDER BY createdAt DESC")
    fun observeActiveStories(now: Long): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE id = :storyId LIMIT 1")
    suspend fun getStoryById(storyId: String): StoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStory(story: StoryEntity)

    @Query("DELETE FROM stories WHERE id = :storyId")
    suspend fun deleteStory(storyId: String)

    @Query("DELETE FROM stories WHERE authorId = :userId")
    suspend fun deleteStoriesByUser(userId: String)

    @Query("DELETE FROM stories WHERE expiresAt <= :now AND isArchived = 0 AND id NOT IN (SELECT storyId FROM story_highlight_items)")
    suspend fun purgeExpiredStories(now: Long)

    @Query("SELECT * FROM story_media ORDER BY orderIndex ASC")
    fun observeAllStoryMedia(): Flow<List<StoryMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryMediaList(items: List<StoryMediaEntity>)

    @Query("SELECT * FROM story_views")
    fun observeAllStoryViews(): Flow<List<StoryViewEntity>>

    @Query("SELECT * FROM story_views WHERE storyId = :storyId")
    suspend fun getStoryViews(storyId: String): List<StoryViewEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStoryView(view: StoryViewEntity)

    @Query("DELETE FROM story_views WHERE viewerId = :userId")
    suspend fun deleteStoryViewsByUser(userId: String)

    @Query("SELECT * FROM story_reactions ORDER BY createdAt DESC")
    fun observeAllStoryReactions(): Flow<List<StoryReactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryReaction(reaction: StoryReactionEntity)

    @Query("DELETE FROM story_reactions WHERE storyId = :storyId AND senderId = :senderId AND reactionType = 'LIKE'")
    suspend fun deleteStoryLike(storyId: String, senderId: String)

    @Query("SELECT * FROM story_reactions WHERE storyId = :storyId AND senderId = :senderId AND reactionType = 'LIKE' LIMIT 1")
    suspend fun getStoryLike(storyId: String, senderId: String): StoryReactionEntity?

    @Query("DELETE FROM story_reactions WHERE senderId = :userId")
    suspend fun deleteStoryReactionsByUser(userId: String)

    @Query("SELECT * FROM story_replies ORDER BY createdAt ASC")
    fun observeAllStoryReplies(): Flow<List<StoryReplyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryReply(reply: StoryReplyEntity)

    @Query("DELETE FROM story_replies WHERE senderId = :userId")
    suspend fun deleteStoryRepliesByUser(userId: String)

    // --- STORY HIGHLIGHTS ---
    @Query("SELECT * FROM story_highlights ORDER BY updatedAt DESC")
    fun observeAllStoryHighlights(): Flow<List<StoryHighlightEntity>>

    @Query("SELECT * FROM story_highlights WHERE id = :highlightId LIMIT 1")
    suspend fun getStoryHighlightById(highlightId: String): StoryHighlightEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoryHighlight(highlight: StoryHighlightEntity)

    @Query("DELETE FROM story_highlights WHERE id = :highlightId")
    suspend fun deleteStoryHighlight(highlightId: String)

    @Query("DELETE FROM story_highlights WHERE ownerId = :userId")
    suspend fun deleteStoryHighlightsByUser(userId: String)

    @Query("SELECT * FROM story_highlight_items ORDER BY orderIndex ASC, addedAt ASC")
    fun observeAllStoryHighlightItems(): Flow<List<StoryHighlightItemEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStoryHighlightItem(item: StoryHighlightItemEntity)

    @Query("DELETE FROM story_highlight_items WHERE highlightId = :highlightId AND storyId = :storyId")
    suspend fun deleteStoryHighlightItem(highlightId: String, storyId: String)

    // --- CLOSE FRIENDS & HIDDEN STORIES ---
    @Query("SELECT * FROM close_friends")
    fun observeAllCloseFriends(): Flow<List<CloseFriendEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCloseFriend(entry: CloseFriendEntity)

    @Query("DELETE FROM close_friends WHERE ownerId = :ownerId AND friendId = :friendId")
    suspend fun deleteCloseFriend(ownerId: String, friendId: String)

    @Query("DELETE FROM close_friends WHERE ownerId = :userId OR friendId = :userId")
    suspend fun deleteCloseFriendsForUser(userId: String)

    @Query("SELECT * FROM hidden_stories")
    fun observeAllHiddenStories(): Flow<List<HiddenStoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHiddenStory(entry: HiddenStoryEntity)

    @Query("DELETE FROM hidden_stories WHERE ownerId = :ownerId AND hiddenUserId = :hiddenUserId")
    suspend fun deleteHiddenStory(ownerId: String, hiddenUserId: String)

    @Query("DELETE FROM hidden_stories WHERE ownerId = :userId OR hiddenUserId = :userId")
    suspend fun deleteHiddenStoriesForUser(userId: String)

    // --- STORY ARCHIVE ---
    @Query("SELECT * FROM story_archive ORDER BY archivedAt DESC")
    fun observeAllStoryArchive(): Flow<List<StoryArchiveEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStoryArchive(entry: StoryArchiveEntity)

    @Query("DELETE FROM story_archive WHERE storyId = :storyId")
    suspend fun deleteStoryArchive(storyId: String)

    @Query("DELETE FROM story_archive WHERE ownerId = :userId")
    suspend fun deleteStoryArchiveByUser(userId: String)

    // --- CONVERSATIONS & GROUP CHATS (Phase 7) ---
    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversationById(conversationId: String): ConversationEntity?

    @Query("SELECT * FROM conversations ORDER BY lastMessageAt DESC")
    fun observeAllConversations(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET lastMessagePreview = :preview, lastMessageAt = :lastMessageAt, updatedAt = :updatedAt WHERE id = :conversationId")
    suspend fun updateConversationPreview(conversationId: String, preview: String, lastMessageAt: Long, updatedAt: Long = lastMessageAt)

    @Query("UPDATE conversations SET title = :title, avatarUri = :avatarUri, updatedAt = :updatedAt WHERE id = :conversationId")
    suspend fun updateGroupInfo(conversationId: String, title: String, avatarUri: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    suspend fun deleteConversation(conversationId: String)

    // --- CONVERSATION MEMBERS ---
    @Query("SELECT * FROM conversation_members")
    fun observeAllConversationMembers(): Flow<List<ConversationMemberEntity>>

    @Query("SELECT * FROM conversation_members WHERE conversationId = :conversationId")
    suspend fun getConversationMembers(conversationId: String): List<ConversationMemberEntity>

    @Query("SELECT * FROM conversation_members WHERE conversationId = :conversationId AND userId = :userId LIMIT 1")
    suspend fun getConversationMember(conversationId: String, userId: String): ConversationMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversationMember(member: ConversationMemberEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversationMemberIfAbsent(member: ConversationMemberEntity)

    @Query("UPDATE conversation_members SET isPinned = :pinned WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun setConversationPinned(conversationId: String, userId: String, pinned: Boolean)

    @Query("UPDATE conversation_members SET isMuted = :muted WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun setConversationMuted(conversationId: String, userId: String, muted: Boolean)

    @Query("UPDATE conversation_members SET isArchived = :archived WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun setConversationArchived(conversationId: String, userId: String, archived: Boolean)

    @Query("UPDATE conversation_members SET customSoundEnabled = :enabled WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun setConversationCustomSound(conversationId: String, userId: String, enabled: Boolean)

    @Query("UPDATE conversation_members SET lastReadMessageAt = :ts WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun updateMemberLastRead(conversationId: String, userId: String, ts: Long)

    @Query("UPDATE conversation_members SET clearedHistoryAt = :ts WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun updateMemberClearedHistory(conversationId: String, userId: String, ts: Long)

    @Query("UPDATE conversation_members SET typingUntilMs = :untilMs WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun updateMemberTyping(conversationId: String, userId: String, untilMs: Long)

    @Query("UPDATE conversation_members SET role = :role WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun updateMemberRole(conversationId: String, userId: String, role: String)

    @Query("UPDATE conversation_members SET leftAt = :leftAt WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun markMemberLeft(conversationId: String, userId: String, leftAt: Long)

    @Query("DELETE FROM conversation_members WHERE userId = :userId")
    suspend fun deleteConversationMembershipsForUser(userId: String)

    // --- MESSAGES ---
    @Query(
        "SELECT m.* FROM messages m WHERE m.senderId = :userId OR m.receiverId = :userId " +
            "OR EXISTS (SELECT 1 FROM conversation_members cm WHERE cm.conversationId = m.conversationId AND cm.userId = :userId AND cm.leftAt = 0) " +
            "ORDER BY m.createdAt ASC"
    )
    fun observeMessagesForUser(userId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId AND createdAt < :beforeTimestamp ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getMessagesPageBefore(conversationId: String, beforeTimestamp: Long, limit: Int): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE clientMessageId = :clientMessageId AND clientMessageId != '' LIMIT 1")
    suspend fun getMessageByClientId(clientMessageId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesForConversation(conversationId: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE messages SET isRead = 1, deliveryStatus = 'SEEN' WHERE conversationId = :conversationId AND receiverId = :userId AND isRead = 0")
    suspend fun markConversationRead(conversationId: String, userId: String)

    @Query("UPDATE messages SET deliveryStatus = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("UPDATE messages SET deliveryStatus = 'DELIVERED' WHERE (receiverId = :userId OR EXISTS (SELECT 1 FROM conversation_members cm WHERE cm.conversationId = messages.conversationId AND cm.userId = :userId AND cm.leftAt = 0)) AND senderId != :userId AND deliveryStatus = 'SENT'")
    suspend fun markPendingMessagesDeliveredForUser(userId: String)

    @Query("UPDATE messages SET text = :newText, editedAt = :editedAt WHERE id = :messageId")
    suspend fun updateMessageText(messageId: String, newText: String, editedAt: Long)

    @Query("UPDATE messages SET isDeleted = 1, text = '', mediaUri = '', sharedPostId = '', sharedProfileUserId = '' WHERE id = :messageId")
    suspend fun softDeleteMessage(messageId: String)

    @Query("UPDATE messages SET deletedForUserIdsCsv = :csv WHERE id = :messageId")
    suspend fun updateMessageDeletedForUsers(messageId: String, csv: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("DELETE FROM messages WHERE senderId = :userId OR receiverId = :userId")
    suspend fun deleteMessagesForUser(userId: String)

    // --- MESSAGE MEDIA ---
    @Query("SELECT * FROM message_media")
    fun observeAllMessageMedia(): Flow<List<MessageMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessageMedia(media: MessageMediaEntity)

    @Query("SELECT * FROM message_media WHERE messageId = :messageId LIMIT 1")
    suspend fun getMessageMedia(messageId: String): MessageMediaEntity?

    // --- MESSAGE REACTIONS ---
    @Query("SELECT * FROM message_reactions ORDER BY createdAt ASC")
    fun observeAllMessageReactions(): Flow<List<MessageReactionEntity>>

    @Query("SELECT * FROM message_reactions WHERE messageId = :messageId AND userId = :userId LIMIT 1")
    suspend fun getMessageReaction(messageId: String, userId: String): MessageReactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessageReaction(reaction: MessageReactionEntity)

    @Query("DELETE FROM message_reactions WHERE messageId = :messageId AND userId = :userId")
    suspend fun deleteMessageReaction(messageId: String, userId: String)

    // --- MESSAGE RECEIPTS ---
    @Query("SELECT * FROM message_receipts")
    fun observeAllMessageReceipts(): Flow<List<MessageReceiptEntity>>

    @Query("SELECT * FROM message_receipts WHERE messageId = :messageId")
    suspend fun getReceiptsForMessage(messageId: String): List<MessageReceiptEntity>

    @Query("SELECT * FROM message_receipts WHERE messageId = :messageId AND userId = :userId LIMIT 1")
    suspend fun getReceipt(messageId: String, userId: String): MessageReceiptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessageReceipt(receipt: MessageReceiptEntity)

    // --- MESSAGE REQUESTS ---
    @Query("SELECT * FROM message_requests ORDER BY updatedAt DESC")
    fun observeAllMessageRequests(): Flow<List<MessageRequestEntity>>

    @Query("SELECT * FROM message_requests WHERE conversationId = :conversationId AND recipientId = :recipientId LIMIT 1")
    suspend fun getMessageRequest(conversationId: String, recipientId: String): MessageRequestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessageRequest(request: MessageRequestEntity)

    @Query("UPDATE message_requests SET status = :status, updatedAt = :updatedAt WHERE conversationId = :conversationId AND recipientId = :recipientId")
    suspend fun updateMessageRequestStatus(conversationId: String, recipientId: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM message_requests WHERE conversationId = :conversationId AND recipientId = :recipientId")
    suspend fun deleteMessageRequest(conversationId: String, recipientId: String)

    // --- GROUP SETTINGS ---
    @Query("SELECT * FROM group_settings")
    fun observeAllGroupSettings(): Flow<List<GroupSettingsEntity>>

    @Query("SELECT * FROM group_settings WHERE conversationId = :conversationId LIMIT 1")
    suspend fun getGroupSettings(conversationId: String): GroupSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroupSettings(settings: GroupSettingsEntity)

    // --- PINNED MESSAGES ---
    @Query("SELECT * FROM pinned_messages ORDER BY pinnedAt DESC")
    fun observeAllPinnedMessages(): Flow<List<PinnedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPinnedMessage(pin: PinnedMessageEntity)

    @Query("DELETE FROM pinned_messages WHERE conversationId = :conversationId AND messageId = :messageId")
    suspend fun deletePinnedMessage(conversationId: String, messageId: String)

    // --- NOTIFICATIONS ---
    @Query("SELECT * FROM notifications WHERE recipientId = :userId ORDER BY createdAt DESC")
    fun observeNotifications(userId: String): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE recipientId = :userId AND isRead = 0")
    suspend fun markAllNotificationsRead(userId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :notificationId")
    suspend fun markNotificationRead(notificationId: String)

    @Query("DELETE FROM notifications WHERE recipientId = :userId OR actorId = :userId")
    suspend fun deleteNotificationsForUser(userId: String)

    // --- BLOCKS & BLOCKED USERS ---
    @Query("SELECT * FROM blocks")
    fun observeAllBlocks(): Flow<List<BlockEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlock(block: BlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedUser(entry: BlockedUserEntity)

    @Query("DELETE FROM blocks WHERE blockerId = :blockerId AND blockedId = :blockedId")
    suspend fun deleteBlock(blockerId: String, blockedId: String)

    @Query("DELETE FROM blocked_users WHERE blockerId = :blockerId AND blockedId = :blockedId")
    suspend fun deleteBlockedUser(blockerId: String, blockedId: String)

    @Query("DELETE FROM blocks WHERE blockerId = :userId OR blockedId = :userId")
    suspend fun deleteBlocksForUser(userId: String)

    @Query("DELETE FROM blocked_users WHERE blockerId = :userId OR blockedId = :userId")
    suspend fun deleteBlockedUsersForUser(userId: String)

    @Query("SELECT * FROM blocked_users")
    fun observeAllBlockedUsers(): Flow<List<BlockedUserEntity>>

    // --- REPORTS ---
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun observeAllReports(): Flow<List<ReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: ReportEntity)

    @Query("UPDATE reports SET status = :status, resolvedAt = :resolvedAt WHERE id = :reportId")
    suspend fun updateReportStatus(reportId: String, status: String, resolvedAt: Long)

    @Query("DELETE FROM reports WHERE reporterId = :userId OR (targetType = 'USER' AND targetId = :userId)")
    suspend fun deleteReportsForUser(userId: String)

    // --- PLATFORM SETTINGS ---
    @Query("SELECT * FROM platform_settings")
    fun observeSettings(): Flow<List<PlatformSettingEntity>>

    @Query("SELECT value FROM platform_settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: PlatformSettingEntity)

    // --- REEL CATEGORIES ---
    @Query("SELECT * FROM reel_categories ORDER BY sortOrder ASC, name ASC")
    fun observeAllReelCategories(): Flow<List<ReelCategoryEntity>>

    @Query("SELECT * FROM reel_categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllReelCategories(): List<ReelCategoryEntity>

    @Query("SELECT * FROM reel_categories WHERE isActive = 1 ORDER BY sortOrder ASC, name ASC")
    fun observeActiveReelCategories(): Flow<List<ReelCategoryEntity>>

    @Query("SELECT * FROM reel_categories WHERE id = :id LIMIT 1")
    suspend fun getReelCategoryById(id: String): ReelCategoryEntity?

    @Query("SELECT * FROM reel_categories WHERE slug = :slug LIMIT 1")
    suspend fun getReelCategoryBySlug(slug: String): ReelCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReelCategoriesIfAbsent(categories: List<ReelCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReelCategory(category: ReelCategoryEntity)

    @Query("UPDATE reel_categories SET isActive = :active WHERE id = :id")
    suspend fun setReelCategoryActive(id: String, active: Boolean)

    @Query("DELETE FROM reel_categories WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustomReelCategory(id: String)

    // --- REELS (CURSOR-PAGINATED) ---
    @Query("SELECT * FROM reels WHERE isRemoved = 0 ORDER BY createdAt DESC, id DESC")
    fun observeAllActiveReels(): Flow<List<ReelEntity>>

    @Query("SELECT * FROM reels ORDER BY createdAt DESC, id DESC")
    fun observeAllReelsForAdmin(): Flow<List<ReelEntity>>

    @Query("SELECT * FROM reels WHERE id = :reelId LIMIT 1")
    suspend fun getReelById(reelId: String): ReelEntity?

    @Query(
        """
        SELECT * FROM reels
        WHERE isRemoved = 0
          AND (createdAt < :lastCreatedAt OR (createdAt = :lastCreatedAt AND id < :lastReelId))
        ORDER BY createdAt DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun getReelsPage(
        lastCreatedAt: Long,
        lastReelId: String,
        limit: Int,
    ): List<ReelEntity>

    @Query(
        """
        SELECT * FROM reels
        WHERE isRemoved = 0 AND categoryId = :categoryId
          AND (createdAt < :lastCreatedAt OR (createdAt = :lastCreatedAt AND id < :lastReelId))
        ORDER BY createdAt DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun getReelsPageByCategory(
        categoryId: String,
        lastCreatedAt: Long,
        lastReelId: String,
        limit: Int,
    ): List<ReelEntity>

    @Query("SELECT * FROM reels WHERE creatorId = :creatorId AND isRemoved = 0 ORDER BY createdAt DESC")
    suspend fun getReelsByCreator(creatorId: String): List<ReelEntity>

    @Query("SELECT * FROM reels WHERE isRemoved = 0 ORDER BY createdAt DESC")
    suspend fun getAllActiveReels(): List<ReelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReel(reel: ReelEntity)

    @Query("UPDATE reels SET isRemoved = :removed, updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun setReelRemoved(reelId: String, removed: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE reels SET isFeatured = :featured, updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun setReelFeatured(reelId: String, featured: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE reels SET caption = :caption, hashtagsCsv = :hashtagsCsv, updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun updateReelCaption(reelId: String, caption: String, hashtagsCsv: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM reels WHERE creatorId = :userId")
    suspend fun deleteReelsByCreator(userId: String)

    // --- REEL VIEWS ---
    @Query("SELECT * FROM reel_views")
    fun observeAllReelViews(): Flow<List<ReelViewEntity>>

    @Query("SELECT * FROM reel_views WHERE reelId = :reelId")
    suspend fun getViewsForReel(reelId: String): List<ReelViewEntity>

    @Query("SELECT * FROM reel_views WHERE reelId = :reelId AND viewerId = :viewerId LIMIT 1")
    suspend fun getReelView(reelId: String, viewerId: String): ReelViewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReelView(view: ReelViewEntity)

    @Query("DELETE FROM reel_views WHERE viewerId = :userId")
    suspend fun deleteReelViewsByUser(userId: String)

    // --- REEL WATCH HISTORY ---
    @Query("SELECT * FROM reel_watch_history WHERE userId = :userId ORDER BY watchedAt DESC LIMIT 500")
    fun observeWatchHistoryForUser(userId: String): Flow<List<ReelWatchHistoryEntity>>

    @Query("SELECT * FROM reel_watch_history WHERE userId = :userId ORDER BY watchedAt DESC LIMIT 500")
    suspend fun getWatchHistoryForUser(userId: String): List<ReelWatchHistoryEntity>

    @Query("SELECT * FROM reel_watch_history WHERE reelId = :reelId AND feedback = 'NOT_INTERESTED'")
    suspend fun getNotInterestedForReel(reelId: String): List<ReelWatchHistoryEntity>

    @Query("SELECT * FROM reel_watch_history WHERE feedback = 'NOT_INTERESTED'")
    fun observeAllNotInterested(): Flow<List<ReelWatchHistoryEntity>>

    @Query("SELECT * FROM reel_watch_history WHERE feedback = 'SHARE'")
    suspend fun getAllShareEvents(): List<ReelWatchHistoryEntity>

    @Query("SELECT COUNT(*) FROM reel_watch_history WHERE reelId = :reelId AND feedback = 'SHARE'")
    suspend fun countSharesForReel(reelId: String): Int

    @Query("SELECT COUNT(*) FROM saved_posts WHERE postId = :postId")
    suspend fun countSavesForPost(postId: String): Int

    @Query("SELECT * FROM saved_posts")
    fun observeAllSavedPosts(): Flow<List<SavedPostEntity>>

    @Query("SELECT COUNT(*) FROM comments WHERE postId = :postId")
    suspend fun countCommentsForPost(postId: String): Int

    @Query("SELECT * FROM reels WHERE isRemoved = 0 AND createdAt > :sinceCreatedAt ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun getReelsAfterTimestamp(sinceCreatedAt: Long, limit: Int = 20): List<ReelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchHistory(entry: ReelWatchHistoryEntity)

    @Query("DELETE FROM reel_watch_history WHERE userId = :userId")
    suspend fun deleteWatchHistoryForUser(userId: String)

    // --- REEL LIKES ---
    @Query("SELECT * FROM reel_likes")
    fun observeAllReelLikes(): Flow<List<ReelLikeEntity>>

    @Query("SELECT COUNT(*) FROM reel_likes WHERE reelId = :reelId")
    suspend fun countReelLikes(reelId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReelLike(like: ReelLikeEntity)

    @Query("DELETE FROM reel_likes WHERE reelId = :reelId AND userId = :userId")
    suspend fun deleteReelLike(reelId: String, userId: String)

    @Query("DELETE FROM reel_likes WHERE userId = :userId")
    suspend fun deleteReelLikesByUser(userId: String)

    // --- USER INTERESTS ---
    @Query("SELECT * FROM user_interests WHERE userId = :userId ORDER BY score DESC")
    fun observeUserInterests(userId: String): Flow<List<UserInterestEntity>>

    @Query("SELECT * FROM user_interests WHERE userId = :userId")
    suspend fun getUserInterests(userId: String): List<UserInterestEntity>

    @Query("SELECT * FROM user_interests WHERE userId = :userId AND categoryId = :categoryId LIMIT 1")
    suspend fun getUserInterest(userId: String, categoryId: String): UserInterestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserInterest(interest: UserInterestEntity)

    @Query("DELETE FROM user_interests WHERE userId = :userId")
    suspend fun deleteUserInterests(userId: String)

    // --- REEL RECOMMENDATIONS ---
    @Query("SELECT * FROM reel_recommendations WHERE userId = :userId ORDER BY batchCursor ASC, score DESC")
    fun observeReelRecommendations(userId: String): Flow<List<ReelRecommendationEntity>>

    @Query("SELECT * FROM reel_recommendations WHERE userId = :userId ORDER BY batchCursor ASC, score DESC")
    suspend fun getReelRecommendations(userId: String): List<ReelRecommendationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReelRecommendations(items: List<ReelRecommendationEntity>)

    @Query("UPDATE reel_recommendations SET shownAt = :shownAt WHERE userId = :userId AND reelId = :reelId")
    suspend fun markRecommendationShown(userId: String, reelId: String, shownAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM reel_recommendations WHERE userId = :userId")
    suspend fun clearRecommendationsForUser(userId: String)

    // --- TRENDING REELS ---
    @Query("SELECT * FROM trending_reels ORDER BY isPinnedTrending DESC, trendingScore DESC")
    fun observeTrendingReels(): Flow<List<TrendingReelEntity>>

    @Query("SELECT * FROM trending_reels WHERE reelId = :reelId LIMIT 1")
    suspend fun getTrendingReel(reelId: String): TrendingReelEntity?

    @Query("SELECT * FROM trending_reels")
    suspend fun getAllTrendingReels(): List<TrendingReelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrendingReel(trending: TrendingReelEntity)

    // --- CREATOR STATISTICS ---
    @Query("SELECT * FROM creator_statistics ORDER BY isFeatured DESC, totalViews DESC")
    fun observeAllCreatorStatistics(): Flow<List<CreatorStatisticsEntity>>

    @Query("SELECT * FROM creator_statistics WHERE creatorId = :creatorId LIMIT 1")
    suspend fun getCreatorStatistics(creatorId: String): CreatorStatisticsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCreatorStatistics(stats: CreatorStatisticsEntity)

    // --- CONTENT REPORTS ---
    @Query("SELECT * FROM content_reports ORDER BY createdAt DESC")
    fun observeAllContentReports(): Flow<List<ContentReportEntity>>

    @Query("SELECT * FROM content_reports WHERE reelId = :reelId AND status = 'OPEN'")
    suspend fun getOpenContentReportsForReel(reelId: String): List<ContentReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContentReport(report: ContentReportEntity)

    @Query("UPDATE content_reports SET status = :status, reviewedByAdminId = :adminId, resolvedAt = :resolvedAt WHERE id = :reportId")
    suspend fun updateContentReportStatus(reportId: String, status: String, adminId: String, resolvedAt: Long)

    @Transaction
    suspend fun deleteUserCascade(userId: String) {
        deleteSessionsForUser(userId)
        deleteResetTokensForUser(userId)
        deleteAllFollowsForUser(userId)
        deleteFollowRequestsForUser(userId)
        deleteLikesByUser(userId)
        deleteReelLikesByUser(userId)
        deleteCommentLikesByUser(userId)
        deleteSavedPostsByUser(userId)
        deleteSavedCollectionsByUser(userId)
        deleteCommentsByUser(userId)
        deleteStoryViewsByUser(userId)
        deletePostViewsByUser(userId)
        deleteReelViewsByUser(userId)
        deleteWatchHistoryForUser(userId)
        deleteUserInterests(userId)
        clearRecommendationsForUser(userId)
        deleteStoryReactionsByUser(userId)
        deleteStoryRepliesByUser(userId)
        deleteStoryArchiveByUser(userId)
        deleteStoryHighlightsByUser(userId)
        deleteCloseFriendsForUser(userId)
        deleteHiddenStoriesForUser(userId)
        deleteStoriesByUser(userId)
        deleteReelsByCreator(userId)
        deletePostsByAuthor(userId)
        deleteConversationMembershipsForUser(userId)
        deleteMessagesForUser(userId)
        deleteNotificationsForUser(userId)
        deleteBlocksForUser(userId)
        deleteBlockedUsersForUser(userId)
        deleteReportsForUser(userId)
        deleteUserById(userId) // CASCADE deletes user_profiles & account_settings
    }
}
