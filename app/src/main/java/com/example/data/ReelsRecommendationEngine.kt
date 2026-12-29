package com.example.data

import kotlin.math.exp

enum class ReelQualityMode(val key: String, val label: String, val description: String) {
    AUTO("AUTO", "Auto", "Adaptive quality based on connection"),
    DATA_SAVER("DATA_SAVER", "Data Saver", "Lower bandwidth for slow networks"),
    HIGH("HIGH", "HD", "Highest available video clarity"),
    ;

    companion object {
        fun fromKey(raw: String): ReelQualityMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

data class ReelsCursor(
    val offset: Int = 0,
    val lastCreatedAt: Long = Long.MAX_VALUE,
    val lastReelId: String = "",
    val pageSize: Int = 6,
)

data class ReelsRecommendationItem(
    val reel: ReelEntity,
    val score: Double,
    val source: String, // FOLLOWING, TRENDING, INTEREST, FRESH, NEW_CREATOR, REGIONAL, GLOBAL, DISCOVERY, CATEGORY
    val reason: String,
)

data class ReelsBatchResult(
    val items: List<ReelsRecommendationItem>,
    val nextCursor: ReelsCursor,
    val hasMore: Boolean,
)

data class ReelUiMetadata(
    val reel: ReelEntity,
    val categoryName: String = "Entertainment",
    val categoryIcon: String = "🎬",
    val trendingScore: Double = 0.0,
    val isPinnedTrending: Boolean = false,
    val avgCompletionPercent: Float = 0f,
    val shareCount: Int = 0,
    val authenticViewCount: Int = 0,
    val recommendationSource: String = "DISCOVERY",
    val recommendationReason: String = "",
)

/**
 * Pure, testable recommendation, trending, content-mixing, and diversity engine.
 * Never fabricates fake videos — only scores and mixes real database rows.
 */
object ReelsRecommendationEngine {

    const val MIN_AUTHENTIC_WATCH_MS = 1_500L
    const val SHORT_VIDEO_THRESHOLD_MS = 3_000L

    /**
     * Selects the optimal playback URI based on user quality preference, metered network status,
     * and slow-network fallback state. Never invents URLs.
     */
    fun resolveEffectiveReelUri(
        mediaUri: String,
        lowQualityUri: String,
        qualityMode: ReelQualityMode,
        isMeteredNetwork: Boolean = false,
        forceLowQuality: Boolean = false,
    ): String {
        val hasLow = lowQualityUri.isNotBlank()
        return when {
            forceLowQuality && hasLow -> lowQualityUri
            qualityMode == ReelQualityMode.DATA_SAVER && hasLow -> lowQualityUri
            qualityMode == ReelQualityMode.AUTO && isMeteredNetwork && hasLow -> lowQualityUri
            else -> mediaUri
        }
    }

    fun isAuthenticView(watchDurationMs: Long, videoDurationMs: Long): Boolean {
        if (watchDurationMs <= 0L) return false
        val safeVideoMs = videoDurationMs.coerceAtLeast(1_000L)
        return if (safeVideoMs <= SHORT_VIDEO_THRESHOLD_MS) {
            watchDurationMs >= (safeVideoMs * 0.5).toLong().coerceAtLeast(500L)
        } else {
            watchDurationMs >= MIN_AUTHENTIC_WATCH_MS
        }
    }

    fun computeTrendingScore(
        reel: ReelEntity,
        views: List<ReelViewEntity>,
        likesCount: Int,
        commentsCount: Int,
        sharesCount: Int,
        savesCount: Int,
        notInterestedCount: Int,
        openReportsCount: Int,
        adminBoostScore: Double = 0.0,
        isPinned: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): TrendingReelEntity {
        val recentCutoff = nowMs - 7L * 24L * 3_600_000L
        val authenticViews = views.filter { it.isAuthentic }
        val recentWatchTimeMs = authenticViews
            .filter { it.viewedAt >= recentCutoff }
            .sumOf { it.totalWatchMs.coerceAtLeast(it.watchDurationMs) }
        val avgCompletion = if (authenticViews.isNotEmpty()) {
            authenticViews.map { it.completionPercent.coerceIn(0f, 100f) }.average().toFloat()
        } else 0f

        val engagementScore = (likesCount * 2.2) + (commentsCount * 3.2) + (savesCount * 2.8) + (sharesCount * 4.0)
        val watchMinutes = recentWatchTimeMs / 60_000.0
        val ageHours = ((nowMs - reel.createdAt).coerceAtLeast(0L)) / 3_600_000.0
        val freshnessScore = 100.0 * exp(-ageHours / 72.0)

        val positiveSignals = (likesCount + savesCount + sharesCount + 1).toDouble()
        val negativeSignals = (notInterestedCount * 2.5) + (openReportsCount * 4.0)
        val satisfactionScore = (positiveSignals / (positiveSignals + negativeSignals)) * 100.0

        val rawScore = (watchMinutes * 8.0) +
            (avgCompletion * 0.65) +
            engagementScore +
            (freshnessScore * 0.5) +
            (satisfactionScore * 0.35) +
            adminBoostScore +
            (if (isPinned) 1_000.0 else 0.0)

        return TrendingReelEntity(
            reelId = reel.id,
            trendingScore = rawScore.coerceAtLeast(0.0),
            recentWatchTimeMs = recentWatchTimeMs,
            avgCompletionPercent = avgCompletion,
            engagementScore = engagementScore,
            shareCount = sharesCount,
            freshnessScore = freshnessScore,
            satisfactionScore = satisfactionScore,
            adminBoostScore = adminBoostScore,
            isPinnedTrending = isPinned,
            computedAt = nowMs,
        )
    }

    fun computeInterestDelta(
        watchDurationMs: Long = 0L,
        completionPercent: Float = 0f,
        liked: Boolean = false,
        shared: Boolean = false,
        commented: Boolean = false,
        saved: Boolean = false,
        rewatched: Boolean = false,
        skipped: Boolean = false,
        notInterested: Boolean = false,
    ): Double {
        var delta = 0.0
        delta += (watchDurationMs / 10_000.0).coerceIn(0.0, 4.0)
        if (completionPercent >= 80f) delta += 3.0
        else if (completionPercent >= 50f) delta += 1.2
        if (liked) delta += 4.0
        if (shared) delta += 5.0
        if (commented) delta += 4.5
        if (saved) delta += 4.5
        if (rewatched) delta += 3.5
        if (skipped) delta -= 2.0
        if (notInterested) delta -= 12.0
        return delta
    }

    /**
     * Generates a diversified, personalized, duplicate-free ranking over eligible reels.
     */
    fun buildMixedRecommendations(
        userId: String,
        eligibleReels: List<ReelEntity>,
        creatorStatsById: Map<String, CreatorStatisticsEntity>,
        followingIds: Set<String>,
        interestsByCategory: Map<String, UserInterestEntity>,
        trendingByReelId: Map<String, TrendingReelEntity>,
        watchHistory: List<ReelWatchHistoryEntity>,
        searchKeywords: List<String>,
        likesCountByReel: Map<String, Int>,
        commentsCountByReel: Map<String, Int>,
        sharesCountByReel: Map<String, Int>,
        savesCountByReel: Map<String, Int>,
        preferredRegion: String = "Global",
        excludeIds: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis(),
    ): List<ReelsRecommendationItem> {
        val notInterestedIds = watchHistory
            .filter { it.userId == userId && it.feedback == "NOT_INTERESTED" }
            .map { it.reelId }
            .toSet()

        val watchCountByReel = watchHistory
            .filter { it.userId == userId }
            .groupingBy { it.reelId }
            .eachCount()

        val rewatchedIds = watchHistory
            .filter { it.userId == userId && it.feedback == "REWATCH" }
            .map { it.reelId }
            .toSet()

        val avgCompletionByReel = watchHistory
            .filter { it.userId == userId && it.completionPercent > 0f }
            .groupBy { it.reelId }
            .mapValues { (_, items) -> items.map { it.completionPercent }.average() }

        val cleanKeywords = searchKeywords
            .map { it.trim().lowercase().removePrefix("#").removePrefix("@") }
            .filter { it.length >= 2 }

        val candidates = eligibleReels
            .distinctBy { it.id }
            .filter { it.id !in notInterestedIds && it.id !in excludeIds }

        if (candidates.isEmpty()) return emptyList()

        val scored = candidates.map { reel ->
            val interest = interestsByCategory[reel.categoryId]
            val interestScore = interest?.score ?: 0.0
            val trending = trendingByReelId[reel.id]
            val trendingScore = trending?.trendingScore ?: 0.0
            val creatorStats = creatorStatsById[reel.creatorId]
            val isFollowed = reel.creatorId in followingIds
            val isNewCreator = (creatorStats?.totalReels ?: 0) <= 2 && reel.creatorId != userId
            val isFresh = (nowMs - reel.createdAt) <= 48L * 3_600_000L
            val isRegionalMatch = preferredRegion != "Global" && reel.region.equals(preferredRegion, ignoreCase = true)

            val likes = likesCountByReel[reel.id] ?: 0
            val comments = commentsCountByReel[reel.id] ?: 0
            val shares = sharesCountByReel[reel.id] ?: 0
            val saves = savesCountByReel[reel.id] ?: 0
            val engagementBoost = likes * 1.8 + comments * 2.5 + shares * 3.5 + saves * 2.6

            val keywordHit = cleanKeywords.any { kw ->
                reel.caption.lowercase().contains(kw) ||
                    reel.hashtagsCsv.lowercase().contains(kw) ||
                    reel.musicTitle.lowercase().contains(kw)
            }
            val searchBoost = if (keywordHit) 18.0 else 0.0
            val followBoost = if (isFollowed) 16.0 else 0.0
            val featuredBoost = if (reel.isFeatured || creatorStats?.isFeatured == true) 12.0 else 0.0
            val rewatchBoost = if (reel.id in rewatchedIds) 6.0 else 0.0
            val userCompBoost = ((avgCompletionByReel[reel.id] ?: 0.0) / 25.0)
            val ageHours = ((nowMs - reel.createdAt).coerceAtLeast(0L)) / 3_600_000.0
            val freshnessBoost = 24.0 * exp(-ageHours / 60.0)
            val seenPenalty = (watchCountByReel[reel.id] ?: 0) * 14.0
            val negativeCatPenalty = if (interestScore < -4.0) 15.0 else 0.0

            val total = (interestScore * 2.4) +
                (trendingScore * 0.25) +
                engagementBoost +
                searchBoost +
                followBoost +
                featuredBoost +
                rewatchBoost +
                userCompBoost +
                freshnessBoost +
                (if (isNewCreator) 8.0 else 0.0) +
                (if (isRegionalMatch) 7.0 else 0.0) +
                (if (reel.region == "Global") 2.0 else 0.0) -
                seenPenalty -
                negativeCatPenalty

            val (source, reason) = when {
                trending?.isPinnedTrending == true -> "TRENDING" to "Featured trending"
                isFollowed -> "FOLLOWING" to "From a creator you follow"
                keywordHit -> "INTEREST" to "Matches your search"
                interestScore >= 4.0 -> "INTEREST" to "Because you like this category"
                isFresh && isNewCreator -> "NEW_CREATOR" to "Fresh from a new creator"
                isFresh -> "FRESH" to "Just uploaded"
                isRegionalMatch -> "REGIONAL" to "Popular in ${reel.region}"
                trendingScore >= 40.0 -> "TRENDING" to "Trending now"
                reel.region == "Global" -> "GLOBAL" to "Global pick"
                else -> "DISCOVERY" to "Recommended for you"
            }

            ReelsRecommendationItem(
                reel = reel,
                score = total,
                source = source,
                reason = reason,
            )
        }.sortedByDescending { it.score }

        return diversifyAndMix(scored)
    }

    /**
     * Prevents repeating the same category or creator more than twice in a row and weaves
     * multiple content sources (Following, Trending, Interest, Fresh, New Creator, Discovery).
     */
    fun diversifyAndMix(ranked: List<ReelsRecommendationItem>): List<ReelsRecommendationItem> {
        if (ranked.size <= 2) return ranked
        val remaining = ranked.toMutableList()
        val result = ArrayList<ReelsRecommendationItem>(ranked.size)

        while (remaining.isNotEmpty()) {
            val last = result.lastOrNull()
            val secondLast = result.getOrNull(result.lastIndex - 1)
            val lastCat = last?.reel?.categoryId
            val secondLastCat = secondLast?.reel?.categoryId
            val lastCreator = last?.reel?.creatorId
            val secondLastCreator = secondLast?.reel?.creatorId
            val lastSource = last?.source

            val avoidCat = lastCat != null && lastCat == secondLastCat
            val avoidCreator = lastCreator != null && lastCreator == secondLastCreator

            val pickIdx = when {
                avoidCat && avoidCreator -> {
                    remaining.indexOfFirst { it.reel.categoryId != lastCat && it.reel.creatorId != lastCreator }
                        .takeIf { it >= 0 }
                        ?: remaining.indexOfFirst { it.reel.categoryId != lastCat }.takeIf { it >= 0 }
                        ?: remaining.indexOfFirst { it.reel.creatorId != lastCreator }.takeIf { it >= 0 }
                        ?: 0
                }
                avoidCat -> {
                    remaining.indexOfFirst { it.reel.categoryId != lastCat && it.reel.creatorId != lastCreator }
                        .takeIf { it >= 0 }
                        ?: remaining.indexOfFirst { it.reel.categoryId != lastCat }.takeIf { it >= 0 }
                        ?: 0
                }
                avoidCreator -> {
                    remaining.indexOfFirst { it.reel.creatorId != lastCreator && it.reel.categoryId != lastCat }
                        .takeIf { it >= 0 }
                        ?: remaining.indexOfFirst { it.reel.creatorId != lastCreator }.takeIf { it >= 0 }
                        ?: 0
                }
                // Encourage mixing categories, creators, and sources among top 6 candidates
                lastCat != null && remaining.size > 1 -> {
                    val window = remaining.take(6)
                    val diffAll = window.indexOfFirst {
                        it.reel.categoryId != lastCat &&
                            it.reel.creatorId != lastCreator &&
                            it.source != lastSource
                    }
                    val diffCatSource = window.indexOfFirst {
                        it.reel.categoryId != lastCat && it.source != lastSource
                    }
                    val diffCat = window.indexOfFirst { it.reel.categoryId != lastCat }
                    when {
                        diffAll >= 0 -> diffAll
                        diffCatSource >= 0 -> diffCatSource
                        diffCat >= 0 -> diffCat
                        else -> 0
                    }
                }
                else -> 0
            }
            result.add(remaining.removeAt(pickIdx))
        }
        return result
    }
}
