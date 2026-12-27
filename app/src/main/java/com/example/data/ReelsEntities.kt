package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object DefaultReelCategories {
    val all: List<Triple<String, String, String>> = listOf(
        Triple("cat_comedy", "Comedy", "😂"),
        Triple("cat_funny_videos", "Funny Videos", "🤣"),
        Triple("cat_love_stories", "Love Stories", "💌"),
        Triple("cat_romantic_videos", "Romantic Videos", "❤️"),
        Triple("cat_sad_shayari", "Sad Shayari", "💔"),
        Triple("cat_motivation", "Motivation", "🔥"),
        Triple("cat_life_lessons", "Life Lessons", "🌱"),
        Triple("cat_friendship", "Friendship", "🤝"),
        Triple("cat_family", "Family", "👨‍👩‍👧"),
        Triple("cat_entertainment", "Entertainment", "🎬"),
        Triple("cat_dance", "Dance", "💃"),
        Triple("cat_music", "Music", "🎵"),
        Triple("cat_singing", "Singing", "🎤"),
        Triple("cat_fashion", "Fashion", "👗"),
        Triple("cat_beauty", "Beauty", "💄"),
        Triple("cat_lifestyle", "Lifestyle", "✨"),
        Triple("cat_travel", "Travel", "✈️"),
        Triple("cat_food", "Food", "🍔"),
        Triple("cat_cooking", "Cooking", "🍳"),
        Triple("cat_technology", "Technology", "💻"),
        Triple("cat_ai_videos", "AI Videos", "🤖"),
        Triple("cat_gaming", "Gaming", "🎮"),
        Triple("cat_sports", "Sports", "⚽"),
        Triple("cat_education", "Education", "📚"),
        Triple("cat_science", "Science", "🔬"),
        Triple("cat_facts", "Facts", "🧠"),
        Triple("cat_animals", "Animals", "🐾"),
        Triple("cat_nature", "Nature", "🌿"),
        Triple("cat_news", "News", "📰"),
        Triple("cat_devotional", "Devotional", "🙏"),
        Triple("cat_art", "Art", "🎨"),
        Triple("cat_photography", "Photography", "📷"),
        Triple("cat_diy", "DIY", "🛠️"),
        Triple("cat_fitness", "Fitness", "💪"),
        Triple("cat_business", "Business", "💼"),
        Triple("cat_cars", "Cars", "🚗"),
        Triple("cat_movies", "Movies", "🎥"),
        Triple("cat_web_series", "Web Series", "📺"),
        Triple("cat_anime", "Anime", "⚡"),
        Triple("cat_memes", "Memes", "😎"),
        Triple("cat_pranks", "Pranks", "😜"),
        Triple("cat_horror", "Horror", "👻"),
        Triple("cat_mystery", "Mystery", "🕵️"),
        Triple("cat_relationship_advice", "Relationship Advice", "💬"),
        Triple("cat_indian_culture", "Indian Culture", "🪔"),
        Triple("cat_international_videos", "International Videos", "🌍"),
        Triple("cat_viral_trends", "Viral Trends", "📈"),
    )

    val regions: List<String> = listOf(
        "Global",
        "India",
        "North America",
        "Europe",
        "Asia",
        "Latin America",
        "Middle East",
        "Africa",
    )

    fun slugify(name: String): String =
        name.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "general" }

    fun seedEntities(now: Long = System.currentTimeMillis()): List<ReelCategoryEntity> =
        all.mapIndexed { idx, (id, name, icon) ->
            ReelCategoryEntity(
                id = id,
                name = name,
                slug = slugify(name),
                icon = icon,
                sortOrder = idx,
                isActive = true,
                isDefault = true,
                createdByAdminId = "",
                createdAt = now,
            )
        }
}

@Entity(
    tableName = "reel_categories",
    indices = [Index(value = ["slug"], unique = true), Index("isActive"), Index("sortOrder")],
)
data class ReelCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slug: String,
    val icon: String = "🎬",
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val isDefault: Boolean = false,
    val createdByAdminId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reels",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["creatorId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("creatorId"),
        Index("categoryId"),
        Index("region"),
        Index("createdAt"),
        Index("isRemoved"),
        Index("isFeatured"),
    ],
)
data class ReelEntity(
    @PrimaryKey val id: String,
    val creatorId: String,
    val postId: String,
    val mediaUri: String,
    val thumbnailUri: String = "",
    val lowQualityUri: String = "",
    val caption: String = "",
    val musicTitle: String = "",
    val categoryId: String = "cat_entertainment",
    val region: String = "Global",
    val language: String = "en",
    val durationMs: Long = 15_000L,
    val aspectRatio: Float = 9f / 16f,
    val hashtagsCsv: String = "",
    val isFeatured: Boolean = false,
    val isRemoved: Boolean = false,
    val qualityTier: String = "AUTO", // "AUTO", "DATA_SAVER", "HIGH"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reel_views",
    primaryKeys = ["reelId", "viewerId"],
    foreignKeys = [
        ForeignKey(
            entity = ReelEntity::class,
            parentColumns = ["id"],
            childColumns = ["reelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reelId"), Index("viewerId"), Index("viewedAt")],
)
data class ReelViewEntity(
    val reelId: String,
    val viewerId: String,
    val watchDurationMs: Long = 0L,
    val videoDurationMs: Long = 15_000L,
    val completionPercent: Float = 0f,
    val rewatchCount: Int = 0,
    val totalWatchMs: Long = 0L,
    val isAuthentic: Boolean = true,
    val viewedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reel_watch_history",
    foreignKeys = [
        ForeignKey(
            entity = ReelEntity::class,
            parentColumns = ["id"],
            childColumns = ["reelId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("userId"), Index("reelId"), Index("watchedAt"), Index("feedback")],
)
data class ReelWatchHistoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val reelId: String,
    val watchDurationMs: Long = 0L,
    val completionPercent: Float = 0f,
    val source: String = "DISCOVERY",
    val feedback: String = "NONE", // "NONE", "LIKE", "SKIP", "NOT_INTERESTED", "REWATCH", "SHARE", "SAVE"
    val watchedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reel_likes",
    primaryKeys = ["reelId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = ReelEntity::class,
            parentColumns = ["id"],
            childColumns = ["reelId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reelId"), Index("userId")],
)
data class ReelLikeEntity(
    val reelId: String,
    val userId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "user_interests",
    primaryKeys = ["userId", "categoryId"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("userId"), Index("categoryId"), Index("score")],
)
data class UserInterestEntity(
    val userId: String,
    val categoryId: String,
    val score: Double = 0.0,
    val watchTimeMs: Long = 0L,
    val likeCount: Int = 0,
    val shareCount: Int = 0,
    val commentCount: Int = 0,
    val saveCount: Int = 0,
    val skipCount: Int = 0,
    val notInterestedCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reel_recommendations",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ReelEntity::class,
            parentColumns = ["id"],
            childColumns = ["reelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("userId"), Index("reelId"), Index("score"), Index("createdAt")],
)
data class ReelRecommendationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val reelId: String,
    val score: Double = 0.0,
    val source: String = "DISCOVERY", // FOLLOWING, TRENDING, INTEREST, FRESH, NEW_CREATOR, REGIONAL, GLOBAL, DISCOVERY, CATEGORY
    val reason: String = "",
    val batchCursor: Int = 0,
    val shownAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "trending_reels",
    foreignKeys = [
        ForeignKey(
            entity = ReelEntity::class,
            parentColumns = ["id"],
            childColumns = ["reelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("trendingScore"), Index("isPinnedTrending")],
)
data class TrendingReelEntity(
    @PrimaryKey val reelId: String,
    val trendingScore: Double = 0.0,
    val recentWatchTimeMs: Long = 0L,
    val avgCompletionPercent: Float = 0f,
    val engagementScore: Double = 0.0,
    val shareCount: Int = 0,
    val freshnessScore: Double = 0.0,
    val satisfactionScore: Double = 0.0,
    val adminBoostScore: Double = 0.0,
    val isPinnedTrending: Boolean = false,
    val computedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "creator_statistics",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["creatorId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("totalViews"), Index("engagementRate"), Index("isFeatured")],
)
data class CreatorStatisticsEntity(
    @PrimaryKey val creatorId: String,
    val totalReels: Int = 0,
    val totalViews: Int = 0,
    val totalLikes: Int = 0,
    val totalComments: Int = 0,
    val totalShares: Int = 0,
    val totalSaves: Int = 0,
    val totalWatchTimeMs: Long = 0L,
    val avgCompletionPercent: Float = 0f,
    val engagementRate: Float = 0f,
    val isFeatured: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "content_reports",
    foreignKeys = [
        ForeignKey(
            entity = ReelEntity::class,
            parentColumns = ["id"],
            childColumns = ["reelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reelId"), Index("reporterId"), Index("status")],
)
data class ContentReportEntity(
    @PrimaryKey val id: String,
    val reelId: String,
    val reporterId: String,
    val reason: String,
    val details: String = "",
    val status: String = "OPEN", // "OPEN", "REVIEWED", "REMOVED", "DISMISSED"
    val reviewedByAdminId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
)
