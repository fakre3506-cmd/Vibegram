package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PostAudience
import com.example.data.PostMediaDraft
import com.example.data.PreferencesManager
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
class Phase5SocialRobolectricTest {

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
    fun followSystemAndPrivateRequestsWorkEndToEnd() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Diaz", "caroldiaz", "carol@vibegram.app")

        // Prevent self-follow
        assertEquals("SELF", repo.toggleFollow(alice.id, alice.id, false).getOrThrow())
        assertTrue(db.veloDao().observeAllFollows().first().isEmpty())

        // Follow public user and ensure no duplicate rows
        assertEquals("FOLLOWED", repo.toggleFollow(alice.id, bob.id, false).getOrThrow())
        assertEquals("FOLLOWED", repo.toggleFollow(alice.id, bob.id, false).getOrThrow())
        val followsAfterDup = db.veloDao().observeAllFollows().first()
        assertEquals(1, followsAfterDup.count { it.followerId == alice.id && it.followingId == bob.id })

        // Unfollow public user
        assertEquals("UNFOLLOWED", repo.toggleFollow(alice.id, bob.id, true).getOrThrow())
        assertTrue(db.veloDao().observeAllFollows().first().isEmpty())

        // Private account follow request lifecycle
        repo.togglePrivateAccount(carol.id, true).getOrThrow()
        assertEquals("REQUESTED", repo.toggleFollow(alice.id, carol.id, false).getOrThrow())
        assertNotNull(db.veloDao().getFollowRequest(alice.id, carol.id))

        val carolNotifs = db.veloDao().observeNotifications(carol.id).first()
        assertTrue(carolNotifs.any { it.type == "FOLLOW_REQUEST" && it.actorId == alice.id })

        // Toggling again cancels pending request
        assertEquals("REQUEST_CANCELLED", repo.toggleFollow(alice.id, carol.id, false).getOrThrow())
        assertNull(db.veloDao().getFollowRequest(alice.id, carol.id))

        // Re-request & accept
        assertEquals("REQUESTED", repo.toggleFollow(alice.id, carol.id, false).getOrThrow())
        repo.acceptFollowRequest(carol.id, alice.id).getOrThrow()
        assertNull(db.veloDao().getFollowRequest(alice.id, carol.id))
        assertTrue(
            db.veloDao().observeAllFollows().first()
                .any { it.followerId == alice.id && it.followingId == carol.id }
        )
        val aliceNotifs = db.veloDao().observeNotifications(alice.id).first()
        assertTrue(aliceNotifs.any { it.type == "FOLLOW_ACCEPTED" && it.actorId == carol.id })

        // Bob requests Carol and Carol rejects
        assertEquals("REQUESTED", repo.toggleFollow(bob.id, carol.id, false).getOrThrow())
        repo.rejectFollowRequest(carol.id, bob.id).getOrThrow()
        assertNull(db.veloDao().getFollowRequest(bob.id, carol.id))
        assertFalse(
            db.veloDao().observeAllFollows().first()
                .any { it.followerId == bob.id && it.followingId == carol.id }
        )
    }

    @Test
    fun likesAndCommentsEnforceDuplicatesOwnershipAndNotifications() = runTest {
        val alice = createUser("Alice One", "aliceone", "a1@vibegram.app")
        val bob = createUser("Bob Two", "bobtwo", "b2@vibegram.app")
        val stranger = createUser("Sam Three", "samthree", "s3@vibegram.app")

        val post = repo.createPostWithMedia(
            authorId = alice.id,
            postType = "PHOTO",
            mediaDrafts = listOf(PostMediaDraft(uri = "file:///p1.jpg", mediaType = "PHOTO")),
            caption = "Hello VibeGram",
            location = "Tokyo",
            altText = "City night",
            audience = PostAudience.PUBLIC,
        ).getOrThrow()

        // Duplicate like guard + notification
        repo.toggleLike(bob.id, post, false).getOrThrow()
        repo.toggleLike(bob.id, post, false).getOrThrow()
        assertEquals(1, db.veloDao().observeAllLikes().first().count { it.postId == post.id && it.userId == bob.id })
        assertTrue(db.veloDao().observeNotifications(alice.id).first().any { it.type == "LIKE" && it.actorId == bob.id })

        // Comment + reply
        repo.addComment(post, bob.id, "Great shot @aliceone!").getOrThrow()
        val comment = db.veloDao().observeAllComments().first().first { it.postId == post.id }
        repo.addComment(post, alice.id, "Thanks @bobtwo!", parentCommentId = comment.id).getOrThrow()
        assertEquals(2, db.veloDao().observeAllComments().first().count { it.postId == post.id })

        // Comment like + duplicate guard + notification
        repo.toggleCommentLike(alice.id, comment.id, false).getOrThrow()
        repo.toggleCommentLike(alice.id, comment.id, false).getOrThrow()
        assertEquals(1, db.veloDao().observeAllCommentLikes().first().count { it.commentId == comment.id && it.userId == alice.id })
        assertTrue(db.veloDao().observeNotifications(bob.id).first().any { it.type == "COMMENT_LIKE" && it.actorId == alice.id })

        // Owner-only edit
        val strangerEdit = repo.editComment(comment.id, stranger.id, "Hacked")
        assertTrue(strangerEdit.isFailure)
        assertTrue(strangerEdit.exceptionOrNull() is SecurityException)

        repo.editComment(comment.id, bob.id, "Updated shot comment").getOrThrow()
        val updatedComment = db.veloDao().getCommentById(comment.id)!!
        assertEquals("Updated shot comment", updatedComment.text)
        assertTrue(updatedComment.updatedAt > 0L)

        // Stranger cannot delete; post owner (Alice) can delete
        val strangerDelete = repo.deleteComment(comment.id, stranger.id)
        assertTrue(strangerDelete.isFailure)
        assertTrue(strangerDelete.exceptionOrNull() is SecurityException)

        repo.deleteComment(comment.id, alice.id).getOrThrow()
        assertTrue(db.veloDao().observeAllComments().first().none { it.id == comment.id })
    }

    @Test
    fun savedCollectionsArePrivateAndPreserveSavedItemsOnDelete() = runTest {
        val alice = createUser("Alice Save", "alicesave", "asave@vibegram.app")
        val bob = createUser("Bob Save", "bobsave", "bsave@vibegram.app")

        val reel = repo.createPostWithMedia(
            authorId = bob.id,
            postType = "REEL",
            mediaDrafts = listOf(PostMediaDraft(uri = "file:///r1.mp4", mediaType = "VIDEO")),
            caption = "Ocean reel",
            location = "",
            altText = "",
            audience = PostAudience.PUBLIC,
        ).getOrThrow()

        repo.toggleSavePost(alice.id, reel.id, false).getOrThrow()
        val travel = repo.createSavedCollection(alice.id, "Travel Inspo").getOrThrow()
        repo.assignPostToCollection(alice.id, reel.id, travel.id).getOrThrow()
        assertEquals(travel.id, db.veloDao().getSavedPost(alice.id, reel.id)?.collectionId)

        // Another user cannot assign to or delete Alice's collection
        val crossAssign = repo.assignPostToCollection(bob.id, reel.id, travel.id)
        assertTrue(crossAssign.isFailure)
        assertTrue(crossAssign.exceptionOrNull() is SecurityException)

        val crossDelete = repo.deleteSavedCollection(bob.id, travel.id)
        assertTrue(crossDelete.isFailure)
        assertTrue(crossDelete.exceptionOrNull() is SecurityException)

        // Deleting collection keeps saved post in All Saved with empty collectionId
        repo.deleteSavedCollection(alice.id, travel.id).getOrThrow()
        val remainingSaved = db.veloDao().getSavedPost(alice.id, reel.id)
        assertNotNull(remainingSaved)
        assertEquals("", remainingSaved?.collectionId)
    }
}
