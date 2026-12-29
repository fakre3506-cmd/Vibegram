package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DefaultReelCategories
import com.example.data.PostAudience
import com.example.data.PostMediaDraft
import com.example.data.PreferencesManager
import com.example.data.ReelQualityMode
import com.example.data.ReelsCursor
import com.example.data.ReelsRecommendationEngine
import com.example.data.VeloDatabase
import com.example.data.VeloRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8ReelsEngineRobolectricTest {

    private lateinit var db: VeloDatabase
    private lateinit var prefs: PreferencesManager
    private lateinit var repo: VeloRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, VeloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesManager(context)
        repo = VeloRepository(
            dao = db.veloDao(),
            prefs = prefs,
            appContext = context,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun createUser(name: String, username: String, email: String) =
        repo.signUp(
            fullName = name,
            username = username,
            email = email,
            phoneNumber = "",
            password = "password123",
            confirmPassword = "password123",
            avatarUri = "",
            dateOfBirth = "1998-05-10",
            gender = "",
            acceptedTerms = true,
            rememberMe = true,
        ).getOrThrow()

    private suspend fun publishReel(
        authorId: String,
        caption: String,
        categoryId: String,
        region: String = "Global",
        durationMs: Long = 15_000L,
        audience: PostAudience = PostAudience.PUBLIC,
        mediaIndex: Int = 1,
    ) = repo.createPostWithMedia(
        authorId = authorId,
        postType = "REEL",
        mediaDrafts = listOf(
            PostMediaDraft(
                uri = "file:///tmp/reel_$mediaIndex.mp4",
                mediaType = "VIDEO",
            )
        ),
        caption = caption,
        location = region,
        altText = caption,
        audience = audience,
        musicTitle = "Original Audio",
        categoryId = categoryId,
        region = region,
        durationMs = durationMs,
    ).getOrThrow()

    @Test
    fun defaultCategoriesSeededAndAdminDynamicCategoryManagementWorks() = runTest {
        val admin = createUser("Alice Admin", "aliceadmin", "alice@vibegram.app")
        repo.initializeDefaults()

        val seeded = db.veloDao().getAllReelCategories()
        assertEquals(47, DefaultReelCategories.all.size)
        assertTrue(seeded.size >= 47)
        assertTrue(seeded.any { it.name == "Comedy" })
        assertTrue(seeded.any { it.name == "Sad Shayari" })
        assertTrue(seeded.any { it.name == "AI Videos" })
        assertTrue(seeded.any { it.name == "Indian Culture" })
        assertTrue(seeded.any { it.name == "Viral Trends" })

        // Default categories cannot be deleted
        val deleteDefault = repo.reelsEngine.adminDeleteCustomCategory("cat_comedy")
        assertTrue(deleteDefault.isFailure)

        // Admin adds dynamic custom category
        val custom = repo.reelsEngine.adminAddCategory(admin.id, "Street Food Tours", "🍜").getOrThrow()
        assertFalse(custom.isDefault)
        assertTrue(custom.isActive)

        // Duplicate slug rejected
        assertTrue(repo.reelsEngine.adminAddCategory(admin.id, "street food tours", "🍲").isFailure)

        // Toggle active off & back on
        repo.reelsEngine.adminSetCategoryActive(custom.id, false).getOrThrow()
        assertFalse(db.veloDao().getReelCategoryById(custom.id)!!.isActive)
        repo.reelsEngine.adminSetCategoryActive(custom.id, true).getOrThrow()
        assertTrue(db.veloDao().getReelCategoryById(custom.id)!!.isActive)

        // Delete custom category succeeds
        repo.reelsEngine.adminDeleteCustomCategory(custom.id).getOrThrow()
        assertEquals(null, db.veloDao().getReelCategoryById(custom.id))
    }

    @Test
    fun emptyDatabaseReturnsZeroReelsNeverFakeVideos() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        repo.initializeDefaults()

        val (batch, _) = repo.reelsEngine.loadNextReelsBatch(
            userId = alice.id,
            cursor = ReelsCursor(pageSize = 6),
        )
        assertTrue(batch.isEmpty())

        val refreshed = repo.reelsEngine.refreshRecommendations(alice.id)
        assertTrue(refreshed.isEmpty())
    }

    @Test
    fun cursorPaginationLoadsMultipleBatchesWithoutDuplicatesAndRespectsBlocks() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Patel", "carolpatel", "carol@vibegram.app")
        repo.initializeDefaults()

        val cats = listOf("cat_comedy", "cat_dance", "cat_technology", "cat_food", "cat_travel")
        val createdIds = mutableListOf<String>()
        for (i in 1..10) {
            val author = if (i % 2 == 0) bob else carol
            val post = publishReel(
                authorId = author.id,
                caption = "Real Reel #$i #vibe",
                categoryId = cats[i % cats.size],
                mediaIndex = i,
            )
            createdIds.add(post.id)
        }

        // Batch 1 (page size 4)
        val (batch1, cursor1) = repo.reelsEngine.loadNextReelsBatch(
            userId = alice.id,
            cursor = ReelsCursor(pageSize = 4),
            alreadyLoadedIds = emptySet(),
        )
        assertEquals(4, batch1.size)

        // Batch 2 continuing from cursor1
        val loadedAfter1 = batch1.map { it.reel.id }.toSet()
        val (batch2, cursor2) = repo.reelsEngine.loadNextReelsBatch(
            userId = alice.id,
            cursor = cursor1,
            alreadyLoadedIds = loadedAfter1,
        )
        assertTrue(batch2.isNotEmpty())
        val loadedAfter2 = loadedAfter1 + batch2.map { it.reel.id }
        assertEquals(batch1.size + batch2.size, loadedAfter2.size) // No duplicates!

        // Block Carol -> her reels must never appear in fresh batch/refresh
        repo.blockUser(alice.id, carol.id).getOrThrow()
        val afterBlock = repo.reelsEngine.refreshRecommendations(alice.id)
        assertTrue(afterBlock.isNotEmpty())
        assertTrue(afterBlock.none { it.reel.creatorId == carol.id })

        // Verify cursor advanced
        assertTrue(cursor2.offset >= cursor1.offset)
    }

    @Test
    fun authenticViewsRewatchesCrossUserSharesSavesAndCreatorStatsWork() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Patel", "carolpatel", "carol@vibegram.app")
        repo.initializeDefaults()

        val reelPost = publishReel(
            authorId = bob.id,
            caption = "Tech teardown #ai",
            categoryId = "cat_technology",
            durationMs = 10_000L,
        )

        // Short skip (<1.5s) is rejected as non-authentic view
        val shortSkipAccepted = repo.reelsEngine.recordWatchProgress(
            reelId = reelPost.id,
            viewerId = alice.id,
            watchDurationMs = 800L,
            videoDurationMs = 10_000L,
        )
        assertFalse(shortSkipAccepted)
        assertEquals(0, db.veloDao().getCreatorStatistics(bob.id)?.totalViews ?: 0)

        // Authentic view by Alice (80% completion)
        val firstAuthentic = repo.reelsEngine.recordWatchProgress(
            reelId = reelPost.id,
            viewerId = alice.id,
            watchDurationMs = 8_000L,
            videoDurationMs = 10_000L,
        )
        assertTrue(firstAuthentic)

        // Repeat view by Alice counts as rewatch, not a second unique authentic view
        val duplicateUnique = repo.reelsEngine.recordWatchProgress(
            reelId = reelPost.id,
            viewerId = alice.id,
            watchDurationMs = 10_000L,
            videoDurationMs = 10_000L,
            rewatched = true,
        )
        assertFalse(duplicateUnique)
        assertTrue((db.veloDao().getReelView(reelPost.id, alice.id)?.rewatchCount ?: 0) >= 1)

        // Carol views, likes, comments, saves, and shares
        assertTrue(
            repo.reelsEngine.recordWatchProgress(
                reelId = reelPost.id,
                viewerId = carol.id,
                watchDurationMs = 10_000L,
                videoDurationMs = 10_000L,
            )
        )
        repo.toggleLike(carol.id, reelPost, currentlyLiked = false).getOrThrow()
        repo.toggleSavePost(carol.id, reelPost.id, currentlySaved = false).getOrThrow()
        repo.addComment(reelPost, carol.id, "Super helpful breakdown!").getOrThrow()
        repo.reelsEngine.recordEngagementSignal(carol.id, reelPost.id, shared = true)

        val stats = db.veloDao().getCreatorStatistics(bob.id)
        assertNotNull(stats)
        assertEquals(1, stats!!.totalReels)
        assertEquals(2, stats.totalViews) // Alice + Carol unique authentic views
        assertEquals(1, stats.totalLikes)
        assertEquals(1, stats.totalComments)
        assertEquals(1, stats.totalShares)
        assertEquals(1, stats.totalSaves)
        assertTrue(stats.avgCompletionPercent >= 80f)
        assertTrue(stats.engagementRate > 0f)
    }

    @Test
    fun personalizationNotInterestedSearchHistoryDiversityAndTrendingPinWork() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Patel", "carolpatel", "carol@vibegram.app")
        repo.initializeDefaults()

        val comedy1 = publishReel(bob.id, "Standup punchline", "cat_comedy", mediaIndex = 1)
        val comedy2 = publishReel(bob.id, "Office joke skit", "cat_comedy", mediaIndex = 2)
        val comedy3 = publishReel(bob.id, "Weekend comedy roast", "cat_comedy", mediaIndex = 3)
        val tech = publishReel(carol.id, "Kotlin Compose animation tips", "cat_technology", mediaIndex = 4)
        val travel = publishReel(carol.id, "Sunrise in Ladakh mountains", "cat_travel", region = "India", mediaIndex = 5)
        val horror = publishReel(bob.id, "Creepy cabin mystery", "cat_horror", mediaIndex = 6)

        // Alice follows Carol, searches "compose", likes tech reel, marks horror Not Interested
        repo.toggleFollow(alice.id, carol.id, currentlyFollowing = false).getOrThrow()
        repo.reelsEngine.recordSearchKeyword("compose")
        repo.toggleLike(alice.id, tech, currentlyLiked = false).getOrThrow()
        repo.reelsEngine.recordNotInterested(alice.id, horror.id)

        val ranked = repo.reelsEngine.refreshRecommendations(alice.id, preferredRegion = "India")
        // Not Interested reel must be excluded
        assertTrue(ranked.none { it.reel.id == horror.id })
        // Top recommendation should favor followed creator + search match + liked category (tech)
        assertTrue(ranked.first().reel.id == tech.id || ranked.first().reel.id == travel.id)

        // Category diversity: never 3 consecutive items in same category when other categories exist
        var maxRun = 1
        var run = 1
        for (i in 1 until ranked.size) {
            if (ranked[i].reel.categoryId == ranked[i - 1].reel.categoryId) {
                run++
                maxRun = maxOf(maxRun, run)
            } else {
                run = 1
            }
        }
        assertTrue("Expected max consecutive same-category run <= 2, got $maxRun", maxRun <= 2)

        // Verify trending pin boosts a reel cleanly to the top of trending
        repo.reelsEngine.adminSetReelPinnedTrending(comedy3.id, pinned = true, boostScore = 250.0).getOrThrow()
        val pinnedTrending = db.veloDao().getTrendingReel(comedy3.id)!!
        val normalTrending = db.veloDao().getTrendingReel(comedy1.id)!!
        assertTrue(pinnedTrending.isPinnedTrending)
        assertTrue(pinnedTrending.trendingScore > normalTrending.trendingScore)

        // Verify pure engine diversity helper directly on 3 same-category + 2 different-category reels
        val allReels = listOf(comedy1, comedy2, comedy3, tech, travel)
            .mapNotNull { db.veloDao().getReelById(it.id) }
            .map { r ->
                com.example.data.ReelsRecommendationItem(
                    reel = r,
                    score = if (r.categoryId == "cat_comedy") 90.0 else 50.0,
                    source = if (r.categoryId == "cat_comedy") "TRENDING" else "DISCOVERY",
                    reason = "test",
                )
            }
        val mixed = ReelsRecommendationEngine.diversifyAndMix(allReels)
        for (i in 2 until mixed.size) {
            val allSame = mixed[i].reel.categoryId == mixed[i - 1].reel.categoryId &&
                mixed[i].reel.categoryId == mixed[i - 2].reel.categoryId
            assertFalse("Three consecutive items share category ${mixed[i].reel.categoryId}", allSame)
        }
    }

    @Test
    fun contentReportsAdminModerationAndQualityPreferencesPersist() = runTest {
        val admin = createUser("Alice Admin", "aliceadmin", "alice@vibegram.app")
        val bob = createUser("Bob Creator", "bobcreator", "bob@vibegram.app")
        val carol = createUser("Carol Viewer", "carolviewer", "carol@vibegram.app")
        repo.initializeDefaults()

        val reel = publishReel(bob.id, "Reported video demo", "cat_memes")

        // Feature creator & reel
        repo.reelsEngine.adminSetCreatorFeatured(bob.id, true).getOrThrow()
        repo.reelsEngine.adminSetReelFeatured(reel.id, true).getOrThrow()
        assertTrue(db.veloDao().getCreatorStatistics(bob.id)!!.isFeatured)
        assertTrue(db.veloDao().getReelById(reel.id)!!.isFeatured)

        // Carol submits a content report
        val report = repo.reelsEngine.submitReelContentReport(
            reporterId = carol.id,
            reelId = reel.id,
            reason = "Misleading content",
        ).getOrThrow()
        assertEquals("OPEN", report.status)

        // Admin removes the reported reel
        repo.reelsEngine.adminResolveContentReport(admin.id, report, "REMOVE").getOrThrow()
        assertTrue(db.veloDao().getReelById(reel.id)!!.isRemoved)
        assertEquals("REMOVED", db.veloDao().observeAllContentReports().first().first { it.id == report.id }.status)
        // Removed reel must not show up in recommendations
        assertTrue(repo.reelsEngine.refreshRecommendations(carol.id).isEmpty())

        // Admin restores the reel
        repo.reelsEngine.adminSetReelRemoved(reel.id, false).getOrThrow()
        assertFalse(db.veloDao().getReelById(reel.id)!!.isRemoved)
        assertEquals(1, repo.reelsEngine.refreshRecommendations(carol.id).size)

        // Adaptive quality & mute settings persist in DataStore
        repo.reelsEngine.setQualityMode(ReelQualityMode.DATA_SAVER)
        repo.reelsEngine.setReelsMuted(true)
        assertEquals(ReelQualityMode.DATA_SAVER, prefs.reelQualityMode.first())
        assertTrue(prefs.reelsMuted.first())
        repo.reelsEngine.setQualityMode(ReelQualityMode.HIGH)
        assertEquals(ReelQualityMode.HIGH, prefs.reelQualityMode.first())
    }

    @Test
    fun cursorPaginationDoesNotStopEarlyWhenNotInterestedOrBlockedReelsAppear() = runTest {
        val viewer = createUser("Viewer One", "viewerone", "viewer1@vibegram.app")
        val bob = createUser("Bob Creator", "bobcreator", "bob@vibegram.app")
        val carol = createUser("Carol Creator", "carolcreator", "carol@vibegram.app")
        repo.initializeDefaults()

        val allIds = mutableListOf<String>()
        for (i in 1..12) {
            val author = if (i <= 5) bob else carol
            val post = publishReel(
                authorId = author.id,
                caption = "Infinite Reel #$i",
                categoryId = if (i % 2 == 0) "cat_comedy" else "cat_travel",
                mediaIndex = i,
            )
            allIds.add(post.id)
            // Ensure strictly distinct timestamps for deterministic cursor ordering
            kotlinx.coroutines.delay(5)
        }

        // Mark 3 newest reels Not Interested so they fall inside the first cursor page
        val newest3 = allIds.takeLast(3)
        newest3.forEach { repo.reelsEngine.recordNotInterested(viewer.id, it) }

        val firstBatch = repo.reelsEngine.loadNextReelsBatchWithMeta(
            userId = viewer.id,
            cursor = ReelsCursor(pageSize = 4),
            alreadyLoadedIds = emptySet(),
        )
        assertEquals(4, firstBatch.items.size)
        assertTrue("Expected hasMore=true when eligible DB rows remain", firstBatch.hasMore)
        assertTrue(firstBatch.items.none { it.reel.id in newest3 })

        val seen = firstBatch.items.map { it.reel.id }.toMutableSet()
        val secondBatch = repo.reelsEngine.loadNextReelsBatchWithMeta(
            userId = viewer.id,
            cursor = firstBatch.nextCursor,
            alreadyLoadedIds = seen,
        )
        assertTrue(secondBatch.items.isNotEmpty())
        assertTrue(secondBatch.items.none { it.reel.id in seen })
        seen.addAll(secondBatch.items.map { it.reel.id })

        val thirdBatch = repo.reelsEngine.loadNextReelsBatchWithMeta(
            userId = viewer.id,
            cursor = secondBatch.nextCursor,
            alreadyLoadedIds = seen,
        )
        assertTrue(thirdBatch.items.none { it.reel.id in seen })
        seen.addAll(thirdBatch.items.map { it.reel.id })
        assertEquals(9, seen.size) // 12 total - 3 Not Interested = 9 unique eligible reels
        assertFalse("Expected hasMore=false once real DB is exhausted", thirdBatch.hasMore)
    }

    @Test
    fun newlyPublishedPublicReelsDiscoveredWithoutFullReload() = runTest {
        val viewer = createUser("Viewer One", "viewerone", "viewer1@vibegram.app")
        val bob = createUser("Bob Creator", "bobcreator", "bob@vibegram.app")
        val carol = createUser("Carol Creator", "carolcreator", "carol@vibegram.app")
        repo.initializeDefaults()

        val initialPost = publishReel(bob.id, "Initial Reel", "cat_music", mediaIndex = 1)
        val initialTime = initialPost.createdAt
        kotlinx.coroutines.delay(10)

        val freshPublic = publishReel(bob.id, "Brand New Public Reel", "cat_dance", audience = PostAudience.PUBLIC, mediaIndex = 2)
        val freshPrivate = publishReel(carol.id, "Private Reel", "cat_lifestyle", audience = PostAudience.PRIVATE, mediaIndex = 3)

        val discovered = repo.reelsEngine.checkForNewPublicReels(
            userId = viewer.id,
            sinceCreatedAt = initialTime,
            alreadyLoadedIds = setOf(initialPost.id),
        )
        assertEquals(1, discovered.size)
        assertEquals(freshPublic.id, discovered.first().reel.id)
        assertTrue(discovered.none { it.reel.id == freshPrivate.id })
    }

    @Test
    fun creatorDiversityPreventsThreeConsecutiveReelsFromSameCreator() = runTest {
        val bob = createUser("Bob Creator", "bobcreator", "bob@vibegram.app")
        val carol = createUser("Carol Creator", "carolcreator", "carol@vibegram.app")
        repo.initializeDefaults()

        val b1 = publishReel(bob.id, "Bob 1", "cat_comedy", mediaIndex = 1)
        val b2 = publishReel(bob.id, "Bob 2", "cat_dance", mediaIndex = 2)
        val b3 = publishReel(bob.id, "Bob 3", "cat_food", mediaIndex = 3)
        val b4 = publishReel(bob.id, "Bob 4", "cat_travel", mediaIndex = 4)
        val c1 = publishReel(carol.id, "Carol 1", "cat_technology", mediaIndex = 5)
        val c2 = publishReel(carol.id, "Carol 2", "cat_music", mediaIndex = 6)

        val items = listOf(b1, b2, b3, b4, c1, c2).mapIndexed { idx, post ->
            val reel = db.veloDao().getReelById(post.id)!!
            com.example.data.ReelsRecommendationItem(
                reel = reel,
                score = 100.0 - idx,
                source = if (idx < 4) "TRENDING" else "DISCOVERY",
                reason = "test",
            )
        }
        val mixed = ReelsRecommendationEngine.diversifyAndMix(items)
        for (i in 2 until mixed.size) {
            val sameCreator = mixed[i].reel.creatorId == mixed[i - 1].reel.creatorId &&
                mixed[i].reel.creatorId == mixed[i - 2].reel.creatorId
            assertFalse("Three consecutive items share creator ${mixed[i].reel.creatorId}", sameCreator)
        }
    }

    @Test
    fun adaptiveQualitySelectorHandlesAutoMeteredDataSaverAndFallback() {
        val hd = "https://cdn.example.com/reel_hd.mp4"
        val sd = "https://cdn.example.com/reel_sd.mp4"

        assertEquals(hd, ReelsRecommendationEngine.resolveEffectiveReelUri(hd, sd, ReelQualityMode.AUTO, isMeteredNetwork = false))
        assertEquals(sd, ReelsRecommendationEngine.resolveEffectiveReelUri(hd, sd, ReelQualityMode.AUTO, isMeteredNetwork = true))
        assertEquals(sd, ReelsRecommendationEngine.resolveEffectiveReelUri(hd, sd, ReelQualityMode.DATA_SAVER, isMeteredNetwork = false))
        assertEquals(hd, ReelsRecommendationEngine.resolveEffectiveReelUri(hd, sd, ReelQualityMode.HIGH, isMeteredNetwork = true))
        assertEquals(sd, ReelsRecommendationEngine.resolveEffectiveReelUri(hd, sd, ReelQualityMode.HIGH, forceLowQuality = true))
        assertEquals(hd, ReelsRecommendationEngine.resolveEffectiveReelUri(hd, "", ReelQualityMode.DATA_SAVER, isMeteredNetwork = true))
    }

    @Test
    fun supabaseSchemaContainsAllTenReelsTablesAndAllFortySevenCategories() {
        val candidates = listOf(
            java.io.File("src/main/java/com/vibegram/app/supabase/schema.sql"),
            java.io.File("app/src/main/java/com/vibegram/app/supabase/schema.sql"),
        )
        val schemaFile = candidates.firstOrNull { it.isFile }
        assertNotNull("Expected schema.sql to exist", schemaFile)
        val sql = schemaFile!!.readText()

        val requiredTables = listOf(
            "reels",
            "reel_views",
            "reel_watch_history",
            "reel_likes",
            "reel_categories",
            "user_interests",
            "reel_recommendations",
            "trending_reels",
            "creator_statistics",
            "content_reports",
        )
        requiredTables.forEach { table ->
            assertTrue("Missing table public.$table in schema.sql", sql.contains("create table if not exists public.$table"))
        }
        assertTrue("Missing get_reels_page RPC", sql.contains("function public.get_reels_page"))

        DefaultReelCategories.all.forEach { (id, _, _) ->
            assertTrue("Missing seeded category '$id' in schema.sql", sql.contains("'$id'"))
        }
    }
}
