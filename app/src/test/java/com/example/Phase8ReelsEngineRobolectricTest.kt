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
}
