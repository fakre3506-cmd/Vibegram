package com.vibegram.app.data.repository

import com.example.data.ContentReportEntity
import com.example.data.FollowEntity
import com.example.data.LikeEntity
import com.example.data.PostEntity
import com.example.data.ReelCategoryEntity
import com.example.data.ReelEntity
import com.example.data.ReelLikeEntity
import com.example.data.ReelViewEntity
import com.example.data.ReelWatchHistoryEntity
import com.example.data.SavedPostEntity
import com.example.data.UserEntity
import com.example.data.VeloDao
import com.vibegram.app.core.network.SupabaseClientProvider
import com.vibegram.app.core.session.SessionManager
import com.vibegram.app.core.session.SyncBackendMode
import com.vibegram.app.data.model.ContentReportDto
import com.vibegram.app.data.model.CreatorStatisticsDto
import com.vibegram.app.data.model.FollowDto
import com.vibegram.app.data.model.PostDto
import com.vibegram.app.data.model.PostLikeDto
import com.vibegram.app.data.model.ProfileDto
import com.vibegram.app.data.model.ReelCategoryDto
import com.vibegram.app.data.model.ReelDto
import com.vibegram.app.data.model.ReelLikeDto
import com.vibegram.app.data.model.ReelViewDto
import com.vibegram.app.data.model.ReelWatchHistoryDto
import com.vibegram.app.data.model.SavedPostDto
import com.vibegram.app.data.model.SyncResult
import com.vibegram.app.data.model.TrendingReelDto
import com.vibegram.app.data.model.toDto
import com.vibegram.app.data.model.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Hybrid offline-first repository that keeps Room (`VeloDao`) as the local source of truth
 * while synchronizing Feed, Reels, Likes, Saves, Follows, and Media with Supabase when
 * credentials are configured in `local.properties`.
 */
class FeedAndReelsRepository(
    private val dao: VeloDao,
    private val supabase: SupabaseClientProvider,
    private val sessionManager: SessionManager,
) {
    // ---- Offline-first local streams (Room) ----

    fun observeActivePosts(): Flow<List<PostEntity>> = dao.observeAllActivePosts()

    fun observeActiveReels(): Flow<List<ReelEntity>> = dao.observeAllActiveReels()

    fun observeReelCategories(): Flow<List<ReelCategoryEntity>> = dao.observeActiveReelCategories()

    fun observeAllUsers(): Flow<List<UserEntity>> = dao.observeAllUsers()

    // ---- Remote -> Local sync (Supabase -> Room) ----

    suspend fun syncFeedFromRemote(limit: Int = 50): SyncResult {
        if (!canUseRemote()) {
            return SyncResult.OfflineFallback(
                if (!supabase.isConfigured) "Supabase credentials not set; serving local Room cache"
                else "Local-only mode selected; serving Room cache",
            )
        }
        refreshSessionIfNeeded()

        return try {
            val profilesResult = supabase.selectList(
                table = "profiles",
                elementClass = ProfileDto::class.java,
                queryParams = mapOf("select" to "*", "limit" to "100"),
            )
            val profiles = profilesResult.getOrElse {
                return SyncResult.Error("Failed to sync profiles: ${it.message}", it)
            }
            profiles.forEach { dto ->
                val existing = dao.getUserById(dto.id)
                if (existing == null) {
                    dao.insertUser(dto.toEntity())
                } else {
                    dao.updateUser(
                        existing.copy(
                            displayName = dto.displayName.ifBlank { existing.displayName },
                            bio = dto.bio,
                            avatarUri = dto.avatarUrl.ifBlank { existing.avatarUri },
                            isPrivate = dto.isPrivate,
                            isVerified = dto.isVerified,
                            isSuspended = dto.isSuspended,
                        ),
                    )
                }
            }

            val postsResult = supabase.selectList(
                table = "posts",
                elementClass = PostDto::class.java,
                queryParams = mapOf(
                    "select" to "*",
                    "is_deleted" to "eq.false",
                    "order" to "created_at_ms.desc",
                    "limit" to limit.toString(),
                ),
            )
            val posts = postsResult.getOrElse {
                return SyncResult.Error("Failed to sync posts: ${it.message}", it)
            }
            posts.forEach { dto ->
                dao.insertPost(dto.toEntity())
            }

            SyncResult.Synced(
                profilesCount = profiles.size,
                postsCount = posts.size,
            )
        } catch (t: Throwable) {
            SyncResult.Error("Feed sync error: ${t.message}", t)
        }
    }

    suspend fun syncReelsFromRemote(limit: Int = 40): SyncResult {
        if (!canUseRemote()) {
            return SyncResult.OfflineFallback(
                if (!supabase.isConfigured) "Supabase credentials not set; serving local Room reels"
                else "Local-only mode selected; serving Room reels",
            )
        }
        refreshSessionIfNeeded()

        return try {
            val categories = supabase.selectList(
                table = "reel_categories",
                elementClass = ReelCategoryDto::class.java,
                queryParams = mapOf("select" to "*", "order" to "sort_order.asc"),
            ).getOrDefault(emptyList())
            if (categories.isNotEmpty()) {
                dao.insertReelCategoriesIfAbsent(categories.map { it.toEntity() })
            }

            val reelsResult = supabase.selectList(
                table = "reels",
                elementClass = ReelDto::class.java,
                queryParams = mapOf(
                    "select" to "*",
                    "is_removed" to "eq.false",
                    "order" to "created_at_ms.desc",
                    "limit" to limit.toString(),
                ),
            )
            val reels = reelsResult.getOrElse {
                return SyncResult.Error("Failed to sync reels: ${it.message}", it)
            }

            // Ensure referenced creators exist locally to satisfy Room FK constraints.
            var syncedCount = 0
            reels.forEach { dto ->
                if (dao.getUserById(dto.creatorId) != null) {
                    dao.upsertReel(dto.toEntity())
                    syncedCount++
                }
            }

            SyncResult.Synced(
                reelsCount = syncedCount,
                categoriesCount = categories.size,
            )
        } catch (t: Throwable) {
            SyncResult.Error("Reels sync error: ${t.message}", t)
        }
    }

    suspend fun syncAll(limit: Int = 50): SyncResult {
        val feedResult = syncFeedFromRemote(limit)
        if (feedResult is SyncResult.OfflineFallback || feedResult is SyncResult.Error) {
            return feedResult
        }
        val reelsResult = syncReelsFromRemote(limit)
        return when {
            feedResult is SyncResult.Synced && reelsResult is SyncResult.Synced -> SyncResult.Synced(
                profilesCount = feedResult.profilesCount,
                postsCount = feedResult.postsCount,
                reelsCount = reelsResult.reelsCount,
                categoriesCount = reelsResult.categoriesCount,
            )
            else -> reelsResult
        }
    }

    // ---- Write-through hybrid mutations (Room first, then Supabase) ----

    suspend fun publishPostHybrid(post: PostEntity): Result<PostEntity> {
        dao.insertPost(post)
        if (!canUseRemote()) return Result.success(post)

        refreshSessionIfNeeded()
        return supabase.insert(
            table = "posts",
            payload = post.toDto(),
            payloadClass = PostDto::class.java,
            upsert = true,
            onConflict = "id",
        ).map { post }
    }

    suspend fun publishReelHybrid(reel: ReelEntity): Result<ReelEntity> {
        dao.upsertReel(reel)
        if (!canUseRemote()) return Result.success(reel)

        refreshSessionIfNeeded()
        return supabase.insert(
            table = "reels",
            payload = reel.toDto(),
            payloadClass = ReelDto::class.java,
            upsert = true,
            onConflict = "id",
        ).map { reel }
    }

    suspend fun toggleLikeHybrid(userId: String, postId: String, shouldLike: Boolean): Result<Unit> {
        if (shouldLike) {
            dao.insertLike(LikeEntity(userId = userId, postId = postId))
        } else {
            dao.deleteLike(userId = userId, postId = postId)
        }
        if (!canUseRemote()) return Result.success(Unit)

        refreshSessionIfNeeded()
        return if (shouldLike) {
            supabase.insert(
                table = "post_likes",
                payload = PostLikeDto(userId = userId, postId = postId),
                payloadClass = PostLikeDto::class.java,
                upsert = true,
                onConflict = "user_id,post_id",
            ).map { Unit }
        } else {
            supabase.delete(
                table = "post_likes",
                queryParams = mapOf(
                    "user_id" to "eq.$userId",
                    "post_id" to "eq.$postId",
                ),
            )
        }
    }

    suspend fun toggleSaveHybrid(userId: String, postId: String, shouldSave: Boolean): Result<Unit> {
        if (shouldSave) {
            dao.insertSavedPost(SavedPostEntity(userId = userId, postId = postId))
        } else {
            dao.deleteSavedPost(userId = userId, postId = postId)
        }
        if (!canUseRemote()) return Result.success(Unit)

        refreshSessionIfNeeded()
        return if (shouldSave) {
            supabase.insert(
                table = "saved_posts",
                payload = SavedPostDto(userId = userId, postId = postId),
                payloadClass = SavedPostDto::class.java,
                upsert = true,
                onConflict = "user_id,post_id",
            ).map { Unit }
        } else {
            supabase.delete(
                table = "saved_posts",
                queryParams = mapOf(
                    "user_id" to "eq.$userId",
                    "post_id" to "eq.$postId",
                ),
            )
        }
    }

    suspend fun toggleFollowHybrid(followerId: String, followingId: String, shouldFollow: Boolean): Result<Unit> {
        if (shouldFollow) {
            dao.insertFollow(FollowEntity(followerId = followerId, followingId = followingId))
        } else {
            dao.deleteFollow(followerId = followerId, followingId = followingId)
        }
        if (!canUseRemote()) return Result.success(Unit)

        refreshSessionIfNeeded()
        return if (shouldFollow) {
            supabase.insert(
                table = "follows",
                payload = FollowDto(followerId = followerId, followingId = followingId),
                payloadClass = FollowDto::class.java,
                upsert = true,
                onConflict = "follower_id,following_id",
            ).map { Unit }
        } else {
            supabase.delete(
                table = "follows",
                queryParams = mapOf(
                    "follower_id" to "eq.$followerId",
                    "following_id" to "eq.$followingId",
                ),
            )
        }
    }

    /**
     * Cursor-paginated remote Reels fetch honoring category filter and caching valid rows into Room.
     */
    suspend fun fetchReelsPage(
        lastCreatedAtMs: Long = Long.MAX_VALUE,
        lastReelId: String = "",
        categoryId: String? = null,
        pageSize: Int = 6,
    ): Result<List<ReelEntity>> {
        if (!canUseRemote()) {
            val local = if (!categoryId.isNullOrBlank()) {
                dao.getReelsPageByCategory(categoryId, lastCreatedAtMs, lastReelId, pageSize)
            } else {
                dao.getReelsPage(lastCreatedAtMs, lastReelId, pageSize)
            }
            return Result.success(local)
        }
        refreshSessionIfNeeded()

        val params = buildMap {
            put("select", "*")
            put("is_removed", "eq.false")
            if (!categoryId.isNullOrBlank()) put("category_id", "eq.$categoryId")
            if (lastCreatedAtMs < Long.MAX_VALUE) {
                if (lastReelId.isNotBlank()) {
                    put("or", "(created_at_ms.lt.$lastCreatedAtMs,and(created_at_ms.eq.$lastCreatedAtMs,id.lt.$lastReelId))")
                } else {
                    put("created_at_ms", "lt.$lastCreatedAtMs")
                }
            }
            put("order", "created_at_ms.desc,id.desc")
            put("limit", pageSize.coerceIn(1, 50).toString())
        }

        return supabase.selectList(
            table = "reels",
            elementClass = ReelDto::class.java,
            queryParams = params,
        ).map { dtos ->
            val entities = mutableListOf<ReelEntity>()
            dtos.forEach { dto ->
                if (dao.getUserById(dto.creatorId) != null) {
                    val entity = dto.toEntity()
                    dao.upsertReel(entity)
                    entities.add(entity)
                }
            }
            entities
        }
    }

    suspend fun syncTrendingFromRemote(limit: Int = 50): Result<Int> {
        if (!canUseRemote()) return Result.success(0)
        refreshSessionIfNeeded()
        return supabase.selectList(
            table = "trending_reels",
            elementClass = TrendingReelDto::class.java,
            queryParams = mapOf(
                "select" to "*",
                "order" to "is_pinned_trending.desc,trending_score.desc",
                "limit" to limit.toString(),
            ),
        ).map { items ->
            var synced = 0
            items.forEach { dto ->
                if (dao.getReelById(dto.reelId) != null) {
                    dao.upsertTrendingReel(dto.toEntity())
                    synced++
                }
            }
            synced
        }
    }

    suspend fun syncCreatorStatsFromRemote(limit: Int = 100): Result<Int> {
        if (!canUseRemote()) return Result.success(0)
        refreshSessionIfNeeded()
        return supabase.selectList(
            table = "creator_statistics",
            elementClass = CreatorStatisticsDto::class.java,
            queryParams = mapOf(
                "select" to "*",
                "order" to "is_featured.desc,total_views.desc",
                "limit" to limit.toString(),
            ),
        ).map { items ->
            var synced = 0
            items.forEach { dto ->
                if (dao.getUserById(dto.creatorId) != null) {
                    dao.upsertCreatorStatistics(dto.toEntity())
                    synced++
                }
            }
            synced
        }
    }

    suspend fun syncReelViewHybrid(view: ReelViewEntity): Result<Unit> {
        dao.upsertReelView(view)
        if (!canUseRemote()) return Result.success(Unit)
        refreshSessionIfNeeded()
        return supabase.insert(
            table = "reel_views",
            payload = view.toDto(),
            payloadClass = ReelViewDto::class.java,
            upsert = true,
            onConflict = "reel_id,viewer_id",
        ).map { Unit }
    }

    suspend fun syncWatchHistoryHybrid(entry: ReelWatchHistoryEntity): Result<Unit> {
        dao.insertWatchHistory(entry)
        if (!canUseRemote()) return Result.success(Unit)
        refreshSessionIfNeeded()
        return supabase.insert(
            table = "reel_watch_history",
            payload = entry.toDto(),
            payloadClass = ReelWatchHistoryDto::class.java,
            upsert = true,
            onConflict = "id",
        ).map { Unit }
    }

    suspend fun syncReelLikeHybrid(reelId: String, userId: String, shouldLike: Boolean): Result<Unit> {
        if (shouldLike) {
            dao.insertReelLike(ReelLikeEntity(reelId = reelId, userId = userId))
        } else {
            dao.deleteReelLike(reelId = reelId, userId = userId)
        }
        if (!canUseRemote()) return Result.success(Unit)
        refreshSessionIfNeeded()
        return if (shouldLike) {
            supabase.insert(
                table = "reel_likes",
                payload = ReelLikeDto(reelId = reelId, userId = userId),
                payloadClass = ReelLikeDto::class.java,
                upsert = true,
                onConflict = "reel_id,user_id",
            ).map { Unit }
        } else {
            supabase.delete(
                table = "reel_likes",
                queryParams = mapOf(
                    "reel_id" to "eq.$reelId",
                    "user_id" to "eq.$userId",
                ),
            )
        }
    }

    suspend fun syncContentReportHybrid(report: ContentReportEntity): Result<Unit> {
        dao.insertContentReport(report)
        if (!canUseRemote()) return Result.success(Unit)
        refreshSessionIfNeeded()
        return supabase.insert(
            table = "content_reports",
            payload = report.toDto(),
            payloadClass = ContentReportDto::class.java,
            upsert = true,
            onConflict = "id",
        ).map { Unit }
    }

    suspend fun uploadMediaToSupabase(
        userId: String,
        fileName: String,
        bytes: ByteArray,
        contentType: String,
    ): Result<String> {
        val objectPath = "$userId/${System.currentTimeMillis()}_${fileName.replace(" ", "_")}"
        return supabase.uploadBytes(
            objectPath = objectPath,
            bytes = bytes,
            contentType = contentType,
        )
    }

    private suspend fun canUseRemote(): Boolean {
        if (!supabase.isConfigured) return false
        return sessionManager.backendModeFlow.first() == SyncBackendMode.HYBRID_SUPABASE
    }

    private suspend fun refreshSessionIfNeeded() {
        val session = sessionManager.currentSession() ?: return
        if (!session.isExpired()) return
        supabase.refreshSession(session.refreshToken).onSuccess { refreshed ->
            sessionManager.saveAuthResponse(
                response = refreshed,
                fallbackUserId = session.userId,
                fallbackEmail = session.email,
            )
        }
    }
}
