package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PostAudience
import com.example.data.PostEntity
import com.example.data.PostMediaDraft
import com.example.data.PostUiModel
import com.example.data.PreferencesManager
import com.example.data.UserEntity
import com.example.data.VeloDatabase
import com.example.data.VeloRepository
import com.example.ui.screens.HomeFeedMode
import com.example.ui.screens.ReelsFeedTab
import com.example.ui.screens.selectHomeFeedPosts
import com.example.ui.screens.selectReelsForTab
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VibeGramUpgradeRobolectricTest {

    private lateinit var db: VeloDatabase
    private lateinit var repo: VeloRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, VeloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = VeloRepository(
            dao = db.veloDao(),
            prefs = PreferencesManager(context),
            appContext = context,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun reelMusicTitleAndDeduplicatedViewCountsPersistInDatabase() = runTest {
        val creator = repo.signUp(
            fullName = "Maya Chen",
            username = "mayachen",
            email = "maya@vibegram.app",
            phoneNumber = "",
            password = "password123",
            confirmPassword = "password123",
            avatarUri = "",
            dateOfBirth = "1998-04-12",
            gender = "",
            acceptedTerms = true,
            rememberMe = true,
        ).getOrThrow()

        val viewer = repo.signUp(
            fullName = "Liam Torres",
            username = "liamtorres",
            email = "liam@vibegram.app",
            phoneNumber = "",
            password = "password123",
            confirmPassword = "password123",
            avatarUri = "",
            dateOfBirth = "1997-09-20",
            gender = "",
            acceptedTerms = true,
            rememberMe = true,
        ).getOrThrow()

        val reel = repo.createPostWithMedia(
            authorId = creator.id,
            postType = "REEL",
            mediaDrafts = listOf(PostMediaDraft(uri = "file:///reel1.mp4", mediaType = "VIDEO")),
            caption = "Sunset vibes #travel",
            location = "",
            altText = "",
            audience = PostAudience.PUBLIC,
            musicTitle = "Golden Hour Lo-Fi",
        ).getOrThrow()

        assertEquals("Golden Hour Lo-Fi", reel.musicTitle)
        assertEquals(0, reel.viewCount)

        // Same viewer watching twice only increments once
        assertTrue(repo.recordReelView(reel.id, viewer.id))
        assertEquals(false, repo.recordReelView(reel.id, viewer.id))
        // Creator viewing counts as second distinct viewer
        assertTrue(repo.recordReelView(reel.id, creator.id))

        val reloaded = db.veloDao().getPostById(reel.id)!!
        assertEquals(2, reloaded.viewCount)
    }

    @Test
    fun homeFeedModesRankAndDeduplicateCorrectly() {
        val now = 1_800_000_000_000L
        val author = UserEntity(
            id = "u1",
            userHandleId = "VG-1",
            email = "a@b.com",
            username = "alex",
            displayName = "Alex",
            passwordHash = "h",
            passwordSalt = "s",
        )
        val olderPopular = PostUiModel(
            post = PostEntity(id = "p1", authorId = "u1", type = "PHOTO", mediaUri = "u1", createdAt = now - 3_600_000L * 10),
            author = author,
            likesCount = 50,
            commentsCount = 12,
            isLiked = false,
            isSaved = false,
            isFollowingAuthor = false,
            hashtags = emptyList(),
        )
        val newestPost = PostUiModel(
            post = PostEntity(id = "p2", authorId = "u1", type = "PHOTO", mediaUri = "u2", createdAt = now - 10_000L),
            author = author,
            likesCount = 1,
            commentsCount = 0,
            isLiked = false,
            isSaved = false,
            isFollowingAuthor = true,
            hashtags = emptyList(),
        )
        val reelItem = PostUiModel(
            post = PostEntity(id = "r1", authorId = "u1", type = "REEL", mediaUri = "r1", createdAt = now),
            author = author,
            likesCount = 100,
            commentsCount = 20,
            isLiked = false,
            isSaved = false,
            isFollowingAuthor = true,
            hashtags = emptyList(),
        )

        val publicWithDuplicates = listOf(olderPopular, newestPost, olderPopular, reelItem)

        val latest = selectHomeFeedPosts(HomeFeedMode.LATEST, listOf(newestPost), publicWithDuplicates, now)
        assertEquals(listOf("p2", "p1"), latest.map { it.post.id })

        val recommended = selectHomeFeedPosts(HomeFeedMode.RECOMMENDED, listOf(newestPost), publicWithDuplicates, now)
        assertEquals(listOf("p1", "p2"), recommended.map { it.post.id })

        val following = selectHomeFeedPosts(HomeFeedMode.FOLLOWING, listOf(newestPost, newestPost), publicWithDuplicates, now)
        assertEquals(listOf("p2"), following.map { it.post.id })
    }

    @Test
    fun reelsFeedTabsRespectFollowingAndTrendingOrder() {
        val now = 1_800_000_000_000L
        val followed = UserEntity(id = "u1", userHandleId = "VG-1", email = "a@b.com", username = "maya", displayName = "Maya", passwordHash = "h", passwordSalt = "s")
        val other = UserEntity(id = "u2", userHandleId = "VG-2", email = "c@d.com", username = "leo", displayName = "Leo", passwordHash = "h", passwordSalt = "s")

        val reelFollowed = PostUiModel(
            post = PostEntity(id = "r1", authorId = "u1", type = "REEL", mediaUri = "r1", viewCount = 10, createdAt = now - 60_000L),
            author = followed, likesCount = 2, commentsCount = 1, isLiked = false, isSaved = false, isFollowingAuthor = true, hashtags = emptyList(),
        )
        val reelViral = PostUiModel(
            post = PostEntity(id = "r2", authorId = "u2", type = "REEL", mediaUri = "r2", viewCount = 500, createdAt = now - 3_600_000L),
            author = other, likesCount = 120, commentsCount = 18, isLiked = false, isSaved = false, isFollowingAuthor = false, hashtags = emptyList(),
        )

        val trending = selectReelsForTab(ReelsFeedTab.TRENDING, listOf(reelFollowed, reelViral, reelFollowed), setOf("u1"), "me", now)
        assertEquals(listOf("r2", "r1"), trending.map { it.post.id })

        val following = selectReelsForTab(ReelsFeedTab.FOLLOWING, listOf(reelFollowed, reelViral), setOf("u1"), "me", now)
        assertEquals(listOf("r1"), following.map { it.post.id })
    }
}
