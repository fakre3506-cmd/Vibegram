package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

/**
 * Modular repository handling VibeGram's Advanced Infinite Reels Engine:
 * - Cursor-based batch loading & caching
 * - Authentic view, watch duration, completion & rewatch tracking
 * - Personalized recommendation & interest scoring
 * - Trending score calculation & content mixing
 * - Dynamic category management, creator statistics & content moderation
 */
class ReelsEngineRepository(
    private val dao: VeloDao,
    private val prefs: PreferencesManager,
) {
    val allCategories: Flow<List<ReelCategoryEntity>> = dao.observeAllReelCategories()
    val activeCategories: Flow<List<ReelCategoryEntity>> = dao.observeActiveReelCategories()
    val allActiveReels: Flow<List<ReelEntity>> = dao.observeAllActiveReels()
    val allAdminReels: Flow<List<ReelEntity>> = dao.observeAllReelsForAdmin()
    val allReelViews: Flow<List<ReelViewEntity>> = dao.observeAllReelViews()
    val allReelLikes: Flow<List<ReelLikeEntity>> = dao.observeAllReelLikes()
    val allNotInterested: Flow<List<ReelWatchHistoryEntity>> = dao.observeAllNotInterested()
    val trendingReels: Flow<List<TrendingReelEntity>> = dao.observeTrendingReels()
    val allCreatorStats: Flow<List<CreatorStatisticsEntity>> = dao.observeAllCreatorStatistics()
    val allContentReports: Flow<List<ContentReportEntity>> = dao.observeAllContentReports()
    val qualityMode: Flow<ReelQualityMode> = prefs.reelQualityMode
    val reelsMuted: Flow<Boolean> = prefs.reelsMuted
    val searchHistory: Flow<List<String>> = prefs.searchHistory

    fun observeWatchHistory(userId: String): Flow<List<ReelWatchHistoryEntity>> =
        dao.observeWatchHistoryForUser(userId)

    fun observeUserInterests(userId: String): Flow<List<UserInterestEntity>> =
        dao.observeUserInterests(userId)

    fun observeRecommendations(userId: String): Flow<List<ReelRecommendationEntity>> =
        dao.observeReelRecommendations(userId)

    suspend fun ensureSeededCategories() {
        val existing = dao.getAllReelCategories()
        if (existing.size < DefaultReelCategories.all.size) {
            dao.insertReelCategoriesIfAbsent(DefaultReelCategories.seedEntities())
        }
    }

    suspend fun syncReelFromPost(
        post: PostEntity,
        categoryId: String = "cat_entertainment",
        region: String = "Global",
        durationMs: Long = 15_000L,
        thumbnailUri: String = "",
    ) {
        if (post.type != "REEL") return
        val existing = dao.getReelById(post.id)
        val safeCatId = categoryId.ifBlank { existing?.categoryId ?: "cat_entertainment" }
        val safeRegion = region.ifBlank { existing?.region ?: "Global" }
        val reel = ReelEntity(
            id = post.id,
            creatorId = post.authorId,
            postId = post.id,
            mediaUri = post.mediaUri,
            thumbnailUri = thumbnailUri.ifBlank { post.coverUri.ifBlank { existing?.thumbnailUri.orEmpty() } },
            lowQualityUri = existing?.lowQualityUri.orEmpty(),
            caption = post.caption,
            musicTitle = post.musicTitle,
            categoryId = safeCatId,
            region = safeRegion,
            language = existing?.language ?: "en",
            durationMs = durationMs.coerceAtLeast(1_000L),
            aspectRatio = 9f / 16f,
            hashtagsCsv = post.hashtagsCsv,
            isFeatured = existing?.isFeatured ?: false,
            isRemoved = post.isDeleted || post.isHidden,
            qualityTier = existing?.qualityTier ?: "AUTO",
            createdAt = post.createdAt,
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertReel(reel)
        recomputeTrendingForReel(reel.id)
        recomputeCreatorStats(reel.creatorId)
    }

    suspend fun setQualityMode(mode: ReelQualityMode) = prefs.setReelQualityMode(mode)

    suspend fun setReelsMuted(muted: Boolean) = prefs.setReelsMuted(muted)

    suspend fun recordSearchKeyword(query: String) = prefs.recordSearchQuery(query)

    /**
     * Fetches the next cursor-based batch of eligible public reels directly from SQLite.
     * Enforces blocks, privacy, removed status, and Not Interested filtering inside the cursor
     * scan loop so filtered rows never shrink a batch or falsely terminate the infinite feed.
     */
    suspend fun loadNextReelsBatch(
        userId: String,
        cursor: ReelsCursor,
        categoryFilterId: String? = null,
        alreadyLoadedIds: Set<String> = emptySet(),
    ): Pair<List<ReelsRecommendationItem>, ReelsCursor> {
        val result = loadNextReelsBatchWithMeta(
            userId = userId,
            cursor = cursor,
            categoryFilterId = categoryFilterId,
            alreadyLoadedIds = alreadyLoadedIds,
        )
        return result.items to result.nextCursor
    }

    suspend fun loadNextReelsBatchWithMeta(
        userId: String,
        cursor: ReelsCursor,
        categoryFilterId: String? = null,
        alreadyLoadedIds: Set<String> = emptySet(),
    ): ReelsBatchResult {
        ensureSeededCategories()
        val blockedIds = collectBlockedIds(userId)
        val followingIds = collectFollowingIds(userId)
        val notInterestedIds = dao.getWatchHistoryForUser(userId)
            .filter { it.feedback == "NOT_INTERESTED" }
            .map { it.reelId }
            .toSet()
        val activePosts = dao.observeAllActivePosts().firstOrNull().orEmpty()
            .filter { it.type == "REEL" && !it.isDeleted && !it.isHidden }
            .associateBy { it.id }

        val collectedEligible = mutableListOf<ReelEntity>()
        val seenInThisCall = alreadyLoadedIds.toMutableSet()
        var scanCursor = cursor
        val chunkSize = cursor.pageSize.coerceAtLeast(1)
        var databaseExhausted = false

        while (collectedEligible.size < cursor.pageSize) {
            val rawBatch = if (!categoryFilterId.isNullOrBlank()) {
                dao.getReelsPageByCategory(categoryFilterId, scanCursor.lastCreatedAt, scanCursor.lastReelId, chunkSize)
            } else {
                dao.getReelsPage(scanCursor.lastCreatedAt, scanCursor.lastReelId, chunkSize)
            }
            if (rawBatch.isEmpty()) {
                databaseExhausted = true
                break
            }

            var consumed = 0
            for (reel in rawBatch) {
                consumed++
                scanCursor = scanCursor.copy(
                    offset = scanCursor.offset + 1,
                    lastCreatedAt = reel.createdAt,
                    lastReelId = reel.id,
                )
                val post = activePosts[reel.postId]
                val audienceOk = when (post?.audience ?: "PUBLIC") {
                    "PRIVATE" -> reel.creatorId == userId
                    "FOLLOWERS" -> reel.creatorId == userId || reel.creatorId in followingIds
                    else -> true
                }
                if (!reel.isRemoved &&
                    audienceOk &&
                    reel.creatorId !in blockedIds &&
                    reel.id !in notInterestedIds &&
                    seenInThisCall.add(reel.id)
                ) {
                    collectedEligible.add(reel)
                    if (collectedEligible.size >= cursor.pageSize) break
                }
            }

            if (consumed < rawBatch.size) {
                // Unconsumed rows remain in rawBatch -> DB definitely has more rows.
                databaseExhausted = false
                break
            }
            if (rawBatch.size < chunkSize) {
                databaseExhausted = true
                break
            }
        }

        if (collectedEligible.isEmpty()) {
            return ReelsBatchResult(
                items = emptyList(),
                nextCursor = scanCursor,
                hasMore = !databaseExhausted,
            )
        }

        val mixed = scoreAndMix(
            userId = userId,
            eligibleReels = collectedEligible,
            followingIds = followingIds,
            excludeIds = alreadyLoadedIds,
        )

        if (mixed.isNotEmpty()) {
            val now = System.currentTimeMillis()
            dao.insertReelRecommendations(
                mixed.mapIndexed { idx, item ->
                    ReelRecommendationEntity(
                        id = "${userId}_${item.reel.id}",
                        userId = userId,
                        reelId = item.reel.id,
                        score = item.score,
                        source = item.source,
                        reason = item.reason,
                        batchCursor = cursor.offset + idx,
                        shownAt = now,
                        createdAt = now,
                    )
                }
            )
        }
        return ReelsBatchResult(
            items = mixed,
            nextCursor = scanCursor,
            hasMore = !databaseExhausted,
        )
    }

    /**
     * Checks for newly published eligible public/followed Reels created after [sinceCreatedAt]
     * so the infinite feed can surface fresh uploads without reloading the entire feed.
     */
    suspend fun checkForNewPublicReels(
        userId: String,
        sinceCreatedAt: Long,
        alreadyLoadedIds: Set<String> = emptySet(),
        categoryFilterId: String? = null,
        limit: Int = 20,
    ): List<ReelsRecommendationItem> {
        if (sinceCreatedAt <= 0L) return emptyList()
        val rawNew = dao.getReelsAfterTimestamp(sinceCreatedAt, limit)
        if (rawNew.isEmpty()) return emptyList()

        val blockedIds = collectBlockedIds(userId)
        val followingIds = collectFollowingIds(userId)
        val notInterestedIds = dao.getWatchHistoryForUser(userId)
            .filter { it.feedback == "NOT_INTERESTED" }
            .map { it.reelId }
            .toSet()
        val activePosts = dao.observeAllActivePosts().firstOrNull().orEmpty()
            .filter { it.type == "REEL" && !it.isDeleted && !it.isHidden }
            .associateBy { it.id }

        val eligible = rawNew.filter { reel ->
            val post = activePosts[reel.postId]
            val audienceOk = when (post?.audience ?: "PUBLIC") {
                "PRIVATE" -> reel.creatorId == userId
                "FOLLOWERS" -> reel.creatorId == userId || reel.creatorId in followingIds
                else -> true
            }
            val categoryOk = categoryFilterId.isNullOrBlank() || reel.categoryId == categoryFilterId
            !reel.isRemoved &&
                audienceOk &&
                categoryOk &&
                reel.creatorId !in blockedIds &&
                reel.id !in notInterestedIds &&
                reel.id !in alreadyLoadedIds
        }
        if (eligible.isEmpty()) return emptyList()
        return scoreAndMix(
            userId = userId,
            eligibleReels = eligible,
            followingIds = followingIds,
            excludeIds = alreadyLoadedIds,
        )
    }

    /**
     * Rebuilds personalized recommendations from scratch (pull-to-refresh / Discover new Reels).
     * Always fetches real DB rows and never returns duplicates or fake videos.
     */
    suspend fun refreshRecommendations(
        userId: String,
        preferredRegion: String = "Global",
    ): List<ReelsRecommendationItem> {
        ensureSeededCategories()
        dao.clearRecommendationsForUser(userId)
        val blockedIds = collectBlockedIds(userId)
        val followingIds = collectFollowingIds(userId)
        val activePosts = dao.observeAllActivePosts().firstOrNull().orEmpty()
            .filter { it.type == "REEL" && !it.isDeleted && !it.isHidden }
            .associateBy { it.id }

        val eligible = dao.getAllActiveReels().filter { reel ->
            val post = activePosts[reel.postId]
            val audienceOk = when (post?.audience ?: "PUBLIC") {
                "PRIVATE" -> reel.creatorId == userId
                "FOLLOWERS" -> reel.creatorId == userId || reel.creatorId in followingIds
                else -> true
            }
            !reel.isRemoved && audienceOk && reel.creatorId !in blockedIds
        }

        eligible.forEach { recomputeTrendingForReel(it.id) }
        val ranked = scoreAndMix(
            userId = userId,
            eligibleReels = eligible,
            followingIds = followingIds,
            preferredRegion = preferredRegion,
        )
        val now = System.currentTimeMillis()
        dao.insertReelRecommendations(
            ranked.mapIndexed { idx, item ->
                ReelRecommendationEntity(
                    id = "${userId}_${item.reel.id}",
                    userId = userId,
                    reelId = item.reel.id,
                    score = item.score,
                    source = item.source,
                    reason = item.reason,
                    batchCursor = idx,
                    shownAt = 0L,
                    createdAt = now,
                )
            }
        )
        return ranked
    }

    private suspend fun scoreAndMix(
        userId: String,
        eligibleReels: List<ReelEntity>,
        followingIds: Set<String>,
        preferredRegion: String = "Global",
        excludeIds: Set<String> = emptySet(),
    ): List<ReelsRecommendationItem> {
        val interests = dao.getUserInterests(userId).associateBy { it.categoryId }
        val trending = dao.getAllTrendingReels().associateBy { it.reelId }
        val stats = dao.observeAllCreatorStatistics().firstOrNull().orEmpty().associateBy { it.creatorId }
        val history = dao.getWatchHistoryForUser(userId)
        val keywords = prefs.searchHistory.firstOrNull().orEmpty()

        val allLikes = dao.observeAllLikes().firstOrNull().orEmpty().groupingBy { it.postId }.eachCount()
        val allComments = dao.observeAllComments().firstOrNull().orEmpty().groupingBy { it.postId }.eachCount()
        val allSaved = dao.observeAllSavedPosts().firstOrNull().orEmpty().groupingBy { it.postId }.eachCount()
        val shareCountByReel = dao.getAllShareEvents().groupingBy { it.reelId }.eachCount()

        return ReelsRecommendationEngine.buildMixedRecommendations(
            userId = userId,
            eligibleReels = eligibleReels,
            creatorStatsById = stats,
            followingIds = followingIds,
            interestsByCategory = interests,
            trendingByReelId = trending,
            watchHistory = history,
            searchKeywords = keywords,
            likesCountByReel = allLikes,
            commentsCountByReel = allComments,
            sharesCountByReel = shareCountByReel,
            savesCountByReel = allSaved,
            preferredRegion = preferredRegion,
            excludeIds = excludeIds,
        )
    }

    /**
     * Records an authentic watch event (watch duration, completion %, rewatch detection),
     * logs watch history, updates user interests, recomputes trending & creator stats.
     */
    suspend fun recordWatchProgress(
        reelId: String,
        viewerId: String,
        watchDurationMs: Long,
        videoDurationMs: Long,
        source: String = "FOR_YOU",
        rewatched: Boolean = false,
    ): Boolean {
        val reel = dao.getReelById(reelId) ?: return false
        val safeDuration = videoDurationMs.coerceAtLeast(reel.durationMs.coerceAtLeast(1_000L))
        val safeWatch = watchDurationMs.coerceAtLeast(0L)
        val completion = ((safeWatch.toDouble() / safeDuration.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
        val authentic = ReelsRecommendationEngine.isAuthenticView(safeWatch, safeDuration)
        val now = System.currentTimeMillis()

        val existing = dao.getReelView(reelId, viewerId)
        val isNewUniqueAuthentic = authentic && (existing == null || !existing.isAuthentic)
        val isRewatch = rewatched || (existing != null && authentic && (now - existing.viewedAt) > 10_000L)

        dao.upsertReelView(
            ReelViewEntity(
                reelId = reelId,
                viewerId = viewerId,
                watchDurationMs = maxOf(existing?.watchDurationMs ?: 0L, safeWatch),
                videoDurationMs = safeDuration,
                completionPercent = maxOf(existing?.completionPercent ?: 0f, completion),
                rewatchCount = (existing?.rewatchCount ?: 0) + if (isRewatch) 1 else 0,
                totalWatchMs = (existing?.totalWatchMs ?: 0L) + safeWatch,
                isAuthentic = (existing?.isAuthentic == true) || authentic,
                viewedAt = now,
            )
        )

        if (isNewUniqueAuthentic) {
            dao.recordReelView(reel.postId, viewerId, now)
        }

        val feedback = when {
            isRewatch -> "REWATCH"
            !authentic && safeWatch > 0L -> "SKIP"
            else -> "NONE"
        }
        dao.insertWatchHistory(
            ReelWatchHistoryEntity(
                id = SecurityUtils.newId(),
                userId = viewerId,
                reelId = reelId,
                watchDurationMs = safeWatch,
                completionPercent = completion,
                source = source,
                feedback = feedback,
                watchedAt = now,
            )
        )
        dao.markRecommendationShown(viewerId, reelId, now)

        updateInterest(
            userId = viewerId,
            categoryId = reel.categoryId,
            watchTimeMs = safeWatch,
            completionPercent = completion,
            rewatched = isRewatch,
            skipped = feedback == "SKIP",
        )
        recomputeTrendingForReel(reelId, now)
        recomputeCreatorStats(reel.creatorId, now)
        return isNewUniqueAuthentic
    }

    suspend fun recordNotInterested(userId: String, reelId: String) {
        val reel = dao.getReelById(reelId) ?: return
        val now = System.currentTimeMillis()
        dao.insertWatchHistory(
            ReelWatchHistoryEntity(
                id = SecurityUtils.newId(),
                userId = userId,
                reelId = reelId,
                watchDurationMs = 0L,
                completionPercent = 0f,
                source = "FEEDBACK",
                feedback = "NOT_INTERESTED",
                watchedAt = now,
            )
        )
        updateInterest(
            userId = userId,
            categoryId = reel.categoryId,
            notInterested = true,
        )
        recomputeTrendingForReel(reelId, now)
    }

    suspend fun recordEngagementSignal(
        userId: String,
        reelId: String,
        liked: Boolean = false,
        shared: Boolean = false,
        commented: Boolean = false,
        saved: Boolean = false,
    ) {
        val reel = dao.getReelById(reelId) ?: return
        val now = System.currentTimeMillis()
        if (liked) dao.insertReelLike(ReelLikeEntity(reelId = reelId, userId = userId, createdAt = now))
        if (shared || saved) {
            dao.insertWatchHistory(
                ReelWatchHistoryEntity(
                    id = SecurityUtils.newId(),
                    userId = userId,
                    reelId = reelId,
                    source = "ENGAGEMENT",
                    feedback = if (shared) "SHARE" else "SAVE",
                    watchedAt = now,
                )
            )
        }
        updateInterest(
            userId = userId,
            categoryId = reel.categoryId,
            liked = liked,
            shared = shared,
            commented = commented,
            saved = saved,
        )
        recomputeTrendingForReel(reelId, now)
        recomputeCreatorStats(reel.creatorId, now)
    }

    suspend fun removeReelLike(userId: String, reelId: String) {
        val reel = dao.getReelById(reelId) ?: return
        dao.deleteReelLike(reelId, userId)
        recomputeTrendingForReel(reelId)
        recomputeCreatorStats(reel.creatorId)
    }

    private suspend fun updateInterest(
        userId: String,
        categoryId: String,
        watchTimeMs: Long = 0L,
        completionPercent: Float = 0f,
        liked: Boolean = false,
        shared: Boolean = false,
        commented: Boolean = false,
        saved: Boolean = false,
        rewatched: Boolean = false,
        skipped: Boolean = false,
        notInterested: Boolean = false,
    ) {
        val existing = dao.getUserInterest(userId, categoryId)
        val delta = ReelsRecommendationEngine.computeInterestDelta(
            watchDurationMs = watchTimeMs,
            completionPercent = completionPercent,
            liked = liked,
            shared = shared,
            commented = commented,
            saved = saved,
            rewatched = rewatched,
            skipped = skipped,
            notInterested = notInterested,
        )
        dao.upsertUserInterest(
            UserInterestEntity(
                userId = userId,
                categoryId = categoryId,
                score = ((existing?.score ?: 0.0) + delta).coerceIn(-100.0, 500.0),
                watchTimeMs = (existing?.watchTimeMs ?: 0L) + watchTimeMs,
                likeCount = (existing?.likeCount ?: 0) + if (liked) 1 else 0,
                shareCount = (existing?.shareCount ?: 0) + if (shared) 1 else 0,
                commentCount = (existing?.commentCount ?: 0) + if (commented) 1 else 0,
                saveCount = (existing?.saveCount ?: 0) + if (saved) 1 else 0,
                skipCount = (existing?.skipCount ?: 0) + if (skipped) 1 else 0,
                notInterestedCount = (existing?.notInterestedCount ?: 0) + if (notInterested) 1 else 0,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun recomputeTrendingForReel(reelId: String, nowMs: Long = System.currentTimeMillis()) {
        val reel = dao.getReelById(reelId) ?: return
        val existing = dao.getTrendingReel(reelId)
        val views = dao.getViewsForReel(reelId)
        val likes = dao.countReelLikes(reelId)
        val comments = dao.countCommentsForPost(reelId)
        val saves = dao.countSavesForPost(reelId)
        val notInterestedCount = dao.getNotInterestedForReel(reelId).size
        val openReports = dao.getOpenContentReportsForReel(reelId).size
        val shareCount = dao.countSharesForReel(reelId)

        val computed = ReelsRecommendationEngine.computeTrendingScore(
            reel = reel,
            views = views,
            likesCount = likes,
            commentsCount = comments,
            sharesCount = shareCount,
            savesCount = saves,
            notInterestedCount = notInterestedCount,
            openReportsCount = openReports,
            adminBoostScore = existing?.adminBoostScore ?: 0.0,
            isPinned = existing?.isPinnedTrending ?: false,
            nowMs = nowMs,
        )
        dao.upsertTrendingReel(computed)
    }

    suspend fun recomputeCreatorStats(creatorId: String, nowMs: Long = System.currentTimeMillis()) {
        val creatorReels = dao.getReelsByCreator(creatorId).filter { !it.isRemoved }
        val existing = dao.getCreatorStatistics(creatorId)
        if (creatorReels.isEmpty()) {
            dao.upsertCreatorStatistics(
                CreatorStatisticsEntity(
                    creatorId = creatorId,
                    isFeatured = existing?.isFeatured ?: false,
                    updatedAt = nowMs,
                )
            )
            return
        }
        var totalViews = 0
        var totalLikes = 0
        var totalComments = 0
        var totalShares = 0
        var totalSaves = 0
        var totalWatchMs = 0L
        val completionValues = mutableListOf<Float>()

        creatorReels.forEach { reel ->
            val views = dao.getViewsForReel(reel.id).filter { it.isAuthentic }
            totalViews += views.size
            totalWatchMs += views.sumOf { it.totalWatchMs.coerceAtLeast(it.watchDurationMs) }
            completionValues.addAll(views.map { it.completionPercent })
            totalLikes += dao.countReelLikes(reel.id)
            totalComments += dao.countCommentsForPost(reel.id)
            totalShares += dao.countSharesForReel(reel.id)
            totalSaves += dao.countSavesForPost(reel.id)
        }

        val avgCompletion = if (completionValues.isNotEmpty()) completionValues.average().toFloat() else 0f
        val interactions = totalLikes + totalComments + totalShares + totalSaves
        val engagementRate = if (totalViews > 0) ((interactions.toFloat() / totalViews.toFloat()) * 100f) else 0f

        dao.upsertCreatorStatistics(
            CreatorStatisticsEntity(
                creatorId = creatorId,
                totalReels = creatorReels.size,
                totalViews = totalViews,
                totalLikes = totalLikes,
                totalComments = totalComments,
                totalShares = totalShares,
                totalSaves = totalSaves,
                totalWatchTimeMs = totalWatchMs,
                avgCompletionPercent = avgCompletion,
                engagementRate = engagementRate,
                isFeatured = existing?.isFeatured ?: false,
                updatedAt = nowMs,
            )
        )
    }

    // --- CONTENT REPORTS & ADMIN MANAGEMENT ---
    suspend fun submitReelContentReport(
        reporterId: String,
        reelId: String,
        reason: String,
        details: String = "",
    ): Result<ContentReportEntity> = runCatching {
        val cleanReason = reason.trim()
        require(cleanReason.isNotEmpty()) { "Please provide a report reason." }
        val entity = ContentReportEntity(
            id = SecurityUtils.newId(),
            reelId = reelId,
            reporterId = reporterId,
            reason = cleanReason,
            details = details.trim().take(300),
            status = "OPEN",
        )
        dao.insertContentReport(entity)
        recomputeTrendingForReel(reelId)
        entity
    }

    suspend fun adminAddCategory(adminId: String, name: String, icon: String = "🎬"): Result<ReelCategoryEntity> = runCatching {
        val cleanName = name.trim().take(40)
        require(cleanName.length >= 2) { "Enter a category name." }
        val slug = DefaultReelCategories.slugify(cleanName)
        if (dao.getReelCategoryBySlug(slug) != null) {
            throw IllegalStateException("Category \"$cleanName\" already exists.")
        }
        val current = dao.getAllReelCategories()
        val entity = ReelCategoryEntity(
            id = "cat_${slug}_${SecurityUtils.newId().take(6)}",
            name = cleanName,
            slug = slug,
            icon = icon.trim().ifBlank { "🎬" }.take(4),
            sortOrder = (current.maxOfOrNull { it.sortOrder } ?: 0) + 1,
            isActive = true,
            isDefault = false,
            createdByAdminId = adminId,
        )
        dao.upsertReelCategory(entity)
        entity
    }

    suspend fun adminSetCategoryActive(categoryId: String, active: Boolean): Result<Unit> = runCatching {
        dao.setReelCategoryActive(categoryId, active)
    }

    suspend fun adminDeleteCustomCategory(categoryId: String): Result<Unit> = runCatching {
        val cat = dao.getReelCategoryById(categoryId) ?: return@runCatching
        if (cat.isDefault) throw IllegalStateException("Default categories cannot be deleted—disable them instead.")
        dao.deleteCustomReelCategory(categoryId)
    }

    suspend fun adminSetReelFeatured(reelId: String, featured: Boolean): Result<Unit> = runCatching {
        dao.setReelFeatured(reelId, featured)
        recomputeTrendingForReel(reelId)
    }

    suspend fun adminSetReelPinnedTrending(reelId: String, pinned: Boolean, boostScore: Double = 0.0): Result<Unit> = runCatching {
        val existing = dao.getTrendingReel(reelId)
        dao.upsertTrendingReel(
            (existing ?: TrendingReelEntity(reelId = reelId)).copy(
                isPinnedTrending = pinned,
                adminBoostScore = boostScore.coerceIn(0.0, 500.0),
                computedAt = System.currentTimeMillis(),
            )
        )
        recomputeTrendingForReel(reelId)
    }

    suspend fun adminSetReelRemoved(reelId: String, removed: Boolean): Result<Unit> = runCatching {
        dao.setReelRemoved(reelId, removed)
        dao.setPostHidden(reelId, removed)
        dao.getReelById(reelId)?.let { recomputeCreatorStats(it.creatorId) }
    }

    suspend fun adminSetCreatorFeatured(creatorId: String, featured: Boolean): Result<Unit> = runCatching {
        val existing = dao.getCreatorStatistics(creatorId)
        dao.upsertCreatorStatistics(
            (existing ?: CreatorStatisticsEntity(creatorId = creatorId)).copy(
                isFeatured = featured,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun adminResolveContentReport(adminId: String, report: ContentReportEntity, action: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        when (action) {
            "REMOVE" -> {
                dao.setReelRemoved(report.reelId, true, now)
                dao.setPostHidden(report.reelId, true)
                dao.updateContentReportStatus(report.id, "REMOVED", adminId, now)
            }
            "DISMISS" -> dao.updateContentReportStatus(report.id, "DISMISSED", adminId, now)
            else -> dao.updateContentReportStatus(report.id, "REVIEWED", adminId, now)
        }
        recomputeTrendingForReel(report.reelId, now)
        dao.getReelById(report.reelId)?.let { recomputeCreatorStats(it.creatorId, now) }
    }

    private suspend fun collectBlockedIds(userId: String): Set<String> {
        val blocks = dao.observeAllBlocks().firstOrNull().orEmpty()
        return blocks.flatMap { b ->
            when {
                b.blockerId == userId -> listOf(b.blockedId)
                b.blockedId == userId -> listOf(b.blockerId)
                else -> emptyList()
            }
        }.toSet()
    }

    private suspend fun collectFollowingIds(userId: String): Set<String> =
        dao.observeAllFollows().firstOrNull().orEmpty()
            .filter { it.followerId == userId }
            .map { it.followingId }
            .toSet()
}
