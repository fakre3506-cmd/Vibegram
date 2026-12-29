package com.vibegram.app.data.model

import com.example.data.CommentEntity
import com.example.data.FollowEntity
import com.example.data.LikeEntity
import com.example.data.PostEntity
import com.example.data.ReelCategoryEntity
import com.example.data.ReelEntity
import com.example.data.SavedPostEntity
import com.example.data.UserEntity
import com.squareup.moshi.Json

/**
 * Remote Supabase DTOs matching `com/vibegram/app/supabase/schema.sql`.
 * Includes mapping helpers to/from the existing Room entities in `com.example.data`
 * so the app operates seamlessly in hybrid (offline-first Room + Supabase) mode.
 */
data class ProfileDto(
    val id: String,
    @Json(name = "user_handle_id") val userHandleId: String = "",
    val email: String = "",
    val username: String,
    @Json(name = "display_name") val displayName: String = "",
    val bio: String = "",
    @Json(name = "avatar_url") val avatarUrl: String = "",
    @Json(name = "is_private") val isPrivate: Boolean = false,
    @Json(name = "is_verified") val isVerified: Boolean = false,
    @Json(name = "is_admin") val isAdmin: Boolean = false,
    @Json(name = "is_suspended") val isSuspended: Boolean = false,
    @Json(name = "show_online_status") val showOnlineStatus: Boolean = true,
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
)

data class PostDto(
    val id: String,
    @Json(name = "author_id") val authorId: String,
    val type: String = "PHOTO", // "PHOTO", "VIDEO", "REEL"
    @Json(name = "media_url") val mediaUrl: String,
    @Json(name = "cover_url") val coverUrl: String = "",
    val caption: String = "",
    @Json(name = "hashtags_csv") val hashtagsCsv: String = "",
    val location: String = "",
    @Json(name = "alt_text") val altText: String = "",
    val audience: String = "PUBLIC", // "PUBLIC", "FOLLOWERS", "PRIVATE"
    @Json(name = "music_title") val musicTitle: String = "",
    @Json(name = "view_count") val viewCount: Int = 0,
    @Json(name = "is_hidden") val isHidden: Boolean = false,
    @Json(name = "is_deleted") val isDeleted: Boolean = false,
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
    @Json(name = "updated_at_ms") val updatedAtMs: Long = System.currentTimeMillis(),
)

data class ReelCategoryDto(
    val id: String,
    val name: String,
    val slug: String,
    val icon: String = "🎬",
    @Json(name = "sort_order") val sortOrder: Int = 0,
    @Json(name = "is_active") val isActive: Boolean = true,
    @Json(name = "is_default") val isDefault: Boolean = false,
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
)

data class ReelDto(
    val id: String,
    @Json(name = "creator_id") val creatorId: String,
    @Json(name = "post_id") val postId: String,
    @Json(name = "media_url") val mediaUrl: String,
    @Json(name = "thumbnail_url") val thumbnailUrl: String = "",
    @Json(name = "low_quality_url") val lowQualityUrl: String = "",
    val caption: String = "",
    @Json(name = "music_title") val musicTitle: String = "",
    @Json(name = "category_id") val categoryId: String = "cat_entertainment",
    val region: String = "Global",
    val language: String = "en",
    @Json(name = "duration_ms") val durationMs: Long = 15_000L,
    @Json(name = "aspect_ratio") val aspectRatio: Float = 9f / 16f,
    @Json(name = "hashtags_csv") val hashtagsCsv: String = "",
    @Json(name = "is_featured") val isFeatured: Boolean = false,
    @Json(name = "is_removed") val isRemoved: Boolean = false,
    @Json(name = "quality_tier") val qualityTier: String = "AUTO",
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
    @Json(name = "updated_at_ms") val updatedAtMs: Long = System.currentTimeMillis(),
)

data class PostLikeDto(
    @Json(name = "user_id") val userId: String,
    @Json(name = "post_id") val postId: String,
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
)

data class SavedPostDto(
    @Json(name = "user_id") val userId: String,
    @Json(name = "post_id") val postId: String,
    @Json(name = "collection_id") val collectionId: String = "",
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
)

data class CommentDto(
    val id: String,
    @Json(name = "post_id") val postId: String,
    @Json(name = "author_id") val authorId: String,
    @Json(name = "parent_comment_id") val parentCommentId: String? = null,
    val text: String,
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
    @Json(name = "updated_at_ms") val updatedAtMs: Long = 0L,
)

data class FollowDto(
    @Json(name = "follower_id") val followerId: String,
    @Json(name = "following_id") val followingId: String,
    @Json(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
)

sealed interface SyncResult {
    data class Synced(
        val profilesCount: Int = 0,
        val postsCount: Int = 0,
        val reelsCount: Int = 0,
        val categoriesCount: Int = 0,
    ) : SyncResult

    data class OfflineFallback(val reason: String) : SyncResult
    data class Error(val message: String, val cause: Throwable? = null) : SyncResult
}

// ---- DTO <-> Room Entity mappers ----

fun ProfileDto.toEntity(): UserEntity = UserEntity(
    id = id,
    userHandleId = userHandleId.ifBlank { username },
    email = email.ifBlank { "$username@vibegram.local" },
    username = username,
    displayName = displayName.ifBlank { username },
    // Remote Supabase Auth owns credentials; local cache never stores plaintext passwords.
    passwordHash = "SUPABASE_MANAGED",
    passwordSalt = "",
    bio = bio,
    avatarUri = avatarUrl,
    isPrivate = isPrivate,
    isAdmin = isAdmin,
    isSuspended = isSuspended,
    isVerified = isVerified,
    showOnlineStatus = showOnlineStatus,
    createdAt = createdAtMs,
)

fun UserEntity.toDto(): ProfileDto = ProfileDto(
    id = id,
    userHandleId = userHandleId,
    email = email,
    username = username,
    displayName = displayName,
    bio = bio,
    avatarUrl = avatarUri,
    isPrivate = isPrivate,
    isVerified = isVerified,
    isAdmin = isAdmin,
    isSuspended = isSuspended,
    showOnlineStatus = showOnlineStatus,
    createdAtMs = createdAt,
)

fun PostDto.toEntity(): PostEntity = PostEntity(
    id = id,
    authorId = authorId,
    type = type,
    mediaUri = mediaUrl,
    coverUri = coverUrl,
    caption = caption,
    hashtagsCsv = hashtagsCsv,
    location = location,
    altText = altText,
    audience = audience,
    musicTitle = musicTitle,
    viewCount = viewCount,
    createdAt = createdAtMs,
    updatedAt = updatedAtMs,
    isHidden = isHidden,
    isDeleted = isDeleted,
)

fun PostEntity.toDto(): PostDto = PostDto(
    id = id,
    authorId = authorId,
    type = type,
    mediaUrl = mediaUri,
    coverUrl = coverUri,
    caption = caption,
    hashtagsCsv = hashtagsCsv,
    location = location,
    altText = altText,
    audience = audience,
    musicTitle = musicTitle,
    viewCount = viewCount,
    isHidden = isHidden,
    isDeleted = isDeleted,
    createdAtMs = createdAt,
    updatedAtMs = updatedAt,
)

fun ReelCategoryDto.toEntity(): ReelCategoryEntity = ReelCategoryEntity(
    id = id,
    name = name,
    slug = slug,
    icon = icon,
    sortOrder = sortOrder,
    isActive = isActive,
    isDefault = isDefault,
    createdAt = createdAtMs,
)

fun ReelDto.toEntity(): ReelEntity = ReelEntity(
    id = id,
    creatorId = creatorId,
    postId = postId,
    mediaUri = mediaUrl,
    thumbnailUri = thumbnailUrl,
    lowQualityUri = lowQualityUrl,
    caption = caption,
    musicTitle = musicTitle,
    categoryId = categoryId,
    region = region,
    language = language,
    durationMs = durationMs,
    aspectRatio = aspectRatio,
    hashtagsCsv = hashtagsCsv,
    isFeatured = isFeatured,
    isRemoved = isRemoved,
    qualityTier = qualityTier,
    createdAt = createdAtMs,
    updatedAt = updatedAtMs,
)

fun ReelEntity.toDto(): ReelDto = ReelDto(
    id = id,
    creatorId = creatorId,
    postId = postId,
    mediaUrl = mediaUri,
    thumbnailUrl = thumbnailUri,
    lowQualityUrl = lowQualityUri,
    caption = caption,
    musicTitle = musicTitle,
    categoryId = categoryId,
    region = region,
    language = language,
    durationMs = durationMs,
    aspectRatio = aspectRatio,
    hashtagsCsv = hashtagsCsv,
    isFeatured = isFeatured,
    isRemoved = isRemoved,
    qualityTier = qualityTier,
    createdAtMs = createdAt,
    updatedAtMs = updatedAt,
)

fun PostLikeDto.toEntity(): LikeEntity = LikeEntity(
    userId = userId,
    postId = postId,
    createdAt = createdAtMs,
)

fun LikeEntity.toDto(): PostLikeDto = PostLikeDto(
    userId = userId,
    postId = postId,
    createdAtMs = createdAt,
)

fun SavedPostDto.toEntity(): SavedPostEntity = SavedPostEntity(
    userId = userId,
    postId = postId,
    collectionId = collectionId,
    createdAt = createdAtMs,
)

fun SavedPostEntity.toDto(): SavedPostDto = SavedPostDto(
    userId = userId,
    postId = postId,
    collectionId = collectionId,
    createdAtMs = createdAt,
)

fun CommentDto.toEntity(): CommentEntity = CommentEntity(
    id = id,
    postId = postId,
    authorId = authorId,
    parentCommentId = parentCommentId,
    text = text,
    createdAt = createdAtMs,
    updatedAt = updatedAtMs,
)

fun CommentEntity.toDto(): CommentDto = CommentDto(
    id = id,
    postId = postId,
    authorId = authorId,
    parentCommentId = parentCommentId,
    text = text,
    createdAtMs = createdAt,
    updatedAtMs = updatedAt,
)

fun FollowDto.toEntity(): FollowEntity = FollowEntity(
    followerId = followerId,
    followingId = followingId,
    createdAt = createdAtMs,
)

fun FollowEntity.toDto(): FollowDto = FollowDto(
    followerId = followerId,
    followingId = followingId,
    createdAtMs = createdAt,
)
