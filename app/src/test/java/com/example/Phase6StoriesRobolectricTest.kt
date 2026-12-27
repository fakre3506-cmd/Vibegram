package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LicensedMusicCatalog
import com.example.data.PreferencesManager
import com.example.data.SecurityUtils
import com.example.data.StoryAudience
import com.example.data.StoryDraft
import com.example.data.StoryDrawPath
import com.example.data.StoryDrawPoint
import com.example.data.StoryEntity
import com.example.data.StoryOverlays
import com.example.data.StoryReplyPermission
import com.example.data.StoryStickerOverlay
import com.example.data.StoryTextOverlay
import com.example.data.VeloDatabase
import com.example.data.VeloRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6StoriesRobolectricTest {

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

    @Test
    fun createMultiFormatStoriesWithOverlaysAndMusic() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")

        val track = LicensedMusicCatalog.tracks.first()
        val overlays = StoryOverlays(
            texts = listOf(
                StoryTextOverlay(
                    id = "t1",
                    text = "Sunset vibe with @bobkim",
                    colorHex = "#FFFFFF",
                    sizeSp = 24f,
                    xFraction = 0.5f,
                    yFraction = 0.35f,
                    hasBackground = true,
                )
            ),
            stickers = listOf(
                StoryStickerOverlay(
                    id = "s1",
                    content = "🔥",
                    kind = "EMOJI",
                    xFraction = 0.7f,
                    yFraction = 0.6f,
                )
            ),
            paths = listOf(
                StoryDrawPath(
                    colorHex = "#FF5733",
                    strokeWidth = 10f,
                    points = listOf(StoryDrawPoint(0.1f, 0.2f), StoryDrawPoint(0.4f, 0.5f)),
                )
            ),
        )

        val progressEvents = mutableListOf<Float>()
        val created = repo.createStoriesBatch(
            authorId = alice.id,
            drafts = listOf(
                StoryDraft(
                    mediaUri = "file:///fake/photo.jpg",
                    mediaType = "PHOTO",
                    caption = "Photo check-in",
                    overlays = overlays,
                    musicTrackId = track.id,
                    musicTitle = track.title,
                    musicArtist = track.artist,
                    musicStartMs = 4_000L,
                    musicVolume = 0.8f,
                ),
                StoryDraft(
                    mediaUri = "file:///fake/clip.mp4",
                    mediaType = "VIDEO",
                    durationMs = 12_000L,
                    caption = "Short clip",
                ),
                StoryDraft(
                    mediaType = "TEXT",
                    backgroundColorHex = "#FF5733",
                    caption = "Good morning VibeGram!",
                ),
            ),
            onProgress = { progressEvents.add(it) },
        ).getOrThrow()

        assertEquals(3, created.size)
        assertEquals(1f, progressEvents.last(), 0.001f)

        val allMedia = db.veloDao().observeAllStoryMedia().first()
        assertEquals(3, allMedia.size)
        assertEquals(12_000L, allMedia.first { it.mediaType == "VIDEO" }.durationMs)

        val archive = db.veloDao().observeAllStoryArchive().first()
        assertEquals(3, archive.size)

        val photoStory = created[0]
        assertEquals(track.id, photoStory.musicTrackId)
        assertEquals(track.title, photoStory.musicTitle)
        assertEquals(4_000L, photoStory.musicStartMs)
        val decoded = StoryOverlays.fromJson(photoStory.overlaysJson)
        assertEquals(1, decoded.texts.size)
        assertEquals("Sunset vibe with @bobkim", decoded.texts[0].text)
        assertEquals(1, decoded.stickers.size)
        assertEquals(1, decoded.paths.size)

        val bobNotifs = db.veloDao().observeNotifications(bob.id).first()
        assertTrue(bobNotifs.any { it.type == "MENTION" && it.referenceId == photoStory.id })
    }

    @Test
    fun viewsUniquenessLikesReactionsRepliesAndPermissions() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Diaz", "caroldiaz", "carol@vibegram.app")

        val story = repo.createStoriesBatch(
            authorId = alice.id,
            drafts = listOf(
                StoryDraft(
                    mediaType = "TEXT",
                    caption = "Ask me anything!",
                    replyPermission = StoryReplyPermission.EVERYONE,
                )
            ),
        ).getOrThrow().first()

        // Duplicate view by same user only records once
        repo.markStoryViewed(story.id, bob.id)
        repo.markStoryViewed(story.id, bob.id)
        repo.markStoryViewed(story.id, carol.id)

        val viewers = repo.getStoryViewersForOwner(story.id, alice.id).getOrThrow()
        assertEquals(2, viewers.size)
        assertTrue(viewers.any { it.id == bob.id })
        assertTrue(viewers.any { it.id == carol.id })

        // Non-owner cannot read viewer list
        val viewerAttempt = repo.getStoryViewersForOwner(story.id, bob.id)
        assertTrue(viewerAttempt.isFailure)
        assertTrue(viewerAttempt.exceptionOrNull() is SecurityException)

        // Like toggle on/off & notification
        assertTrue(repo.toggleStoryLike(story, bob.id).getOrThrow())
        assertNotNull(db.veloDao().getStoryLike(story.id, bob.id))
        assertTrue(
            db.veloDao().observeNotifications(alice.id).first()
                .any { it.type == "STORY_LIKE" && it.actorId == bob.id && it.referenceId == story.id }
        )
        assertFalse(repo.toggleStoryLike(story, bob.id).getOrThrow())
        assertNull(db.veloDao().getStoryLike(story.id, bob.id))

        // Emoji reaction + notification
        repo.reactOrReplyToStory(story, bob.id, "🔥", "").getOrThrow()
        assertTrue(
            db.veloDao().observeAllStoryReactions().first()
                .any { it.storyId == story.id && it.senderId == bob.id && it.reaction == "🔥" && it.reactionType == "EMOJI" }
        )
        assertTrue(
            db.veloDao().observeNotifications(alice.id).first()
                .any { it.type == "STORY_REACTION" && it.actorId == bob.id }
        )

        // Story reply creates story_replies row linked to messages DM + STORY_REPLY notification
        repo.reactOrReplyToStory(story, carol.id, "", "Love this! @alicerivera").getOrThrow()
        val replies = db.veloDao().observeAllStoryReplies().first()
        assertEquals(1, replies.size)
        assertEquals("Love this! @alicerivera", replies[0].text)
        assertTrue(replies[0].messageId.isNotBlank())

        val convMessages = db.veloDao().observeMessagesForUser(alice.id).first()
        assertTrue(convMessages.any { it.id == replies[0].messageId && it.senderId == carol.id })
        assertTrue(
            db.veloDao().observeNotifications(alice.id).first()
                .any { it.type == "STORY_REPLY" && it.actorId == carol.id }
        )

        // Reply permission OFF blocks replies
        val noReplyStory = repo.createStoriesBatch(
            authorId = alice.id,
            drafts = listOf(
                StoryDraft(
                    mediaType = "TEXT",
                    caption = "No replies please",
                    replyPermission = StoryReplyPermission.OFF,
                )
            ),
        ).getOrThrow().first()
        val blockedReply = repo.reactOrReplyToStory(noReplyStory, bob.id, "", "Hey!")
        assertTrue(blockedReply.isFailure)
        assertTrue(blockedReply.exceptionOrNull() is SecurityException)
    }

    @Test
    fun expirationArchiveHighlightsAndOwnership() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")

        val now = System.currentTimeMillis()
        val archivedExpired = StoryEntity(
            id = SecurityUtils.newId(),
            authorId = alice.id,
            mediaUri = "",
            mediaType = "TEXT",
            caption = "Archived memory",
            isArchived = true,
            createdAt = now - StoryEntity.STORY_TTL_MS - 10_000L,
            expiresAt = now - 5_000L,
        )
        val unarchivedExpired = StoryEntity(
            id = SecurityUtils.newId(),
            authorId = alice.id,
            mediaUri = "",
            mediaType = "TEXT",
            caption = "Should purge",
            isArchived = false,
            createdAt = now - StoryEntity.STORY_TTL_MS - 10_000L,
            expiresAt = now - 5_000L,
        )
        db.veloDao().insertStory(archivedExpired)
        db.veloDao().insertStory(unarchivedExpired)

        // Expired stories do not appear in active stories flow
        val activeBefore = db.veloDao().observeActiveStories(now).first()
        assertFalse(activeBefore.any { it.id == archivedExpired.id })
        assertFalse(activeBefore.any { it.id == unarchivedExpired.id })

        // Purge deletes only unarchived non-highlighted expired story
        db.veloDao().purgeExpiredStories(now)
        assertNotNull(db.veloDao().getStoryById(archivedExpired.id))
        assertNull(db.veloDao().getStoryById(unarchivedExpired.id))

        // Highlight lifecycle & owner-only checks
        val highlight = repo.createHighlight(alice.id, "Trips", listOf(archivedExpired.id)).getOrThrow()
        assertEquals("Trips", highlight.title)
        assertEquals(1, db.veloDao().observeAllStoryHighlightItems().first().count { it.highlightId == highlight.id })

        val badUpdate = repo.updateHighlight(bob.id, highlight.id, "Hacked", "")
        assertTrue(badUpdate.isFailure)
        assertTrue(badUpdate.exceptionOrNull() is SecurityException)

        repo.updateHighlight(alice.id, highlight.id, "Best Trips", "file:///cover.jpg").getOrThrow()
        val updated = db.veloDao().getStoryHighlightById(highlight.id)
        assertEquals("Best Trips", updated?.title)
        assertEquals("file:///cover.jpg", updated?.coverUri)

        // Non-owner cannot delete Alice's story or highlight
        assertTrue(repo.deleteStory(archivedExpired.id, bob.id).exceptionOrNull() is SecurityException)
        assertTrue(repo.deleteHighlight(bob.id, highlight.id).exceptionOrNull() is SecurityException)

        // Owner removes story from highlight & deletes highlight and story
        repo.removeStoryFromHighlight(alice.id, highlight.id, archivedExpired.id).getOrThrow()
        assertEquals(0, db.veloDao().observeAllStoryHighlightItems().first().count { it.highlightId == highlight.id })
        repo.deleteHighlight(alice.id, highlight.id).getOrThrow()
        assertNull(db.veloDao().getStoryHighlightById(highlight.id))
        repo.deleteStory(archivedExpired.id, alice.id).getOrThrow()
        assertNull(db.veloDao().getStoryById(archivedExpired.id))
    }

    @Test
    fun privacyRestrictionsPrivateCloseFriendsAndHidden() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Diaz", "caroldiaz", "carol@vibegram.app")

        // Switch Alice to private account and make Bob an approved follower
        repo.togglePrivateAccount(alice.id, true).getOrThrow()
        repo.toggleFollow(bob.id, alice.id, false).getOrThrow()
        repo.acceptFollowRequest(alice.id, bob.id).getOrThrow()

        // Private account selecting EVERYONE is automatically downgraded to FOLLOWERS
        val followersStory = repo.createStoriesBatch(
            authorId = alice.id,
            drafts = listOf(
                StoryDraft(
                    mediaType = "TEXT",
                    caption = "Private followers only",
                    audience = StoryAudience.EVERYONE,
                )
            ),
        ).getOrThrow().first()
        assertEquals(StoryAudience.FOLLOWERS.key, followersStory.audience)
        assertTrue(repo.canUserViewStoryBackend(followersStory.id, alice.id))
        assertTrue(repo.canUserViewStoryBackend(followersStory.id, bob.id))
        assertFalse(repo.canUserViewStoryBackend(followersStory.id, carol.id))

        // Close Friends story only visible to Alice & Close Friends (add Carol as follower + non-CF first)
        repo.toggleFollow(carol.id, alice.id, false).getOrThrow()
        repo.acceptFollowRequest(alice.id, carol.id).getOrThrow()
        repo.setCloseFriend(alice.id, bob.id, true).getOrThrow()

        val cfStory = repo.createStoriesBatch(
            authorId = alice.id,
            drafts = listOf(
                StoryDraft(
                    mediaType = "TEXT",
                    caption = "Close friends secret",
                    audience = StoryAudience.CLOSE_FRIENDS,
                )
            ),
        ).getOrThrow().first()
        assertTrue(repo.canUserViewStoryBackend(cfStory.id, alice.id))
        assertTrue(repo.canUserViewStoryBackend(cfStory.id, bob.id))
        assertFalse(repo.canUserViewStoryBackend(cfStory.id, carol.id))

        // Hide stories from Bob overrides follower & close friend access
        repo.setStoryHiddenFrom(alice.id, bob.id, true).getOrThrow()
        assertFalse(repo.canUserViewStoryBackend(followersStory.id, bob.id))
        assertFalse(repo.canUserViewStoryBackend(cfStory.id, bob.id))
        assertTrue(repo.canUserViewStoryBackend(followersStory.id, carol.id))

        // Un-hiding restores access
        repo.setStoryHiddenFrom(alice.id, bob.id, false).getOrThrow()
        assertTrue(repo.canUserViewStoryBackend(followersStory.id, bob.id))
    }
}
