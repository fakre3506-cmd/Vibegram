package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CropPreset
import com.example.data.MediaStorageHelper
import com.example.data.PhotoEditParams
import com.example.data.PhotoEditorHelper
import com.example.data.PhotoFilterPreset
import com.example.data.PostAudience
import com.example.data.PostMediaDraft
import com.example.data.PreferencesManager
import com.example.data.VeloDao
import com.example.data.VeloDatabase
import com.example.data.VeloRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PostUploadRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: VeloDatabase
    private lateinit var dao: VeloDao
    private lateinit var prefs: PreferencesManager
    private lateinit var repo: VeloRepository

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VeloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.veloDao()
        prefs = PreferencesManager(context)
        repo = VeloRepository(dao, prefs, context)
        repo.initializeDefaults()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun createUser(username: String, email: String, isAdminExpected: Boolean = false) =
        repo.signUp(
            fullName = username.replaceFirstChar { it.uppercase() },
            username = username,
            email = email,
            phoneNumber = "",
            password = "password123",
            confirmPassword = "password123",
            avatarUri = "",
            dateOfBirth = "1995-05-05",
            gender = "",
            acceptedTerms = true,
            rememberMe = true,
        ).getOrThrow().also {
            assertEquals(isAdminExpected, it.isAdmin)
        }

    @Test
    fun `multi photo post creates post_media hashtags crossrefs and mentions`() = runBlocking {
        val author = createUser("photographer", "photo@example.com", isAdminExpected = true)
        val friend = createUser("alex", "alex@example.com")

        val progressEvents = mutableListOf<Float>()
        val post = repo.createPostWithMedia(
            authorId = author.id,
            postType = "PHOTO",
            mediaDrafts = listOf(
                PostMediaDraft(uri = "file:///p1.jpg", mediaType = "PHOTO", width = 1080, height = 1080, fileSizeBytes = 250_000),
                PostMediaDraft(uri = "file:///p2.jpg", mediaType = "PHOTO", width = 1080, height = 1350, fileSizeBytes = 310_000),
                PostMediaDraft(uri = "file:///p3.jpg", mediaType = "PHOTO", width = 1920, height = 1080, fileSizeBytes = 420_000),
            ),
            caption = "Golden hour with @alex #sunset #travel",
            location = "Big Sur",
            altText = "Three coastal sunset frames",
            audience = PostAudience.FOLLOWERS,
            onProgress = { progressEvents.add(it) },
        ).getOrThrow()

        assertEquals("PHOTO", post.type)
        assertEquals("FOLLOWERS", post.audience)
        assertEquals("Big Sur", post.location)
        assertEquals("Three coastal sunset frames", post.altText)
        assertTrue(progressEvents.isNotEmpty())
        assertEquals(1f, progressEvents.last(), 0.001f)

        val mediaRows = dao.getMediaForPost(post.id)
        assertEquals(3, mediaRows.size)
        assertEquals(listOf(0, 1, 2), mediaRows.map { it.orderIndex })
        assertEquals("file:///p2.jpg", mediaRows[1].mediaUri)

        val tags = dao.getTagsForPost(post.id).toSet()
        assertEquals(setOf("sunset", "travel"), tags)
        assertEquals(1, dao.getHashtag("sunset")?.postCount)

        val mentionNotifs = repo.observeNotifications(friend.id).first()
        assertTrue(mentionNotifs.any { it.type == "MENTION" && it.referenceId == post.id })
    }

    @Test
    fun `video post saves cover image and metadata and rejects empty media`() = runBlocking {
        val author = createUser("filmmaker", "film@example.com", isAdminExpected = true)

        val emptyRes = repo.createPostWithMedia(
            authorId = author.id,
            postType = "VIDEO",
            mediaDrafts = emptyList(),
            caption = "No video",
            location = "",
            altText = "",
            audience = PostAudience.PUBLIC,
        )
        assertTrue(emptyRes.isFailure)

        val videoPost = repo.createPostWithMedia(
            authorId = author.id,
            postType = "VIDEO",
            mediaDrafts = listOf(
                PostMediaDraft(
                    uri = "file:///clip.mp4",
                    coverUri = "file:///cover.jpg",
                    mediaType = "VIDEO",
                    mimeType = "video/mp4",
                    width = 1080,
                    height = 1920,
                    fileSizeBytes = 4_200_000L,
                )
            ),
            caption = "Behind the scenes #cinema",
            location = "Studio B",
            altText = "Vertical camera dolly shot",
            audience = PostAudience.PUBLIC,
        ).getOrThrow()

        assertEquals("VIDEO", videoPost.type)
        assertEquals("file:///cover.jpg", videoPost.coverUri)
        val savedMedia = dao.getMediaForPost(videoPost.id).single()
        assertEquals("file:///cover.jpg", savedMedia.coverUri)
        assertEquals("video/mp4", savedMedia.mimeType)
        assertEquals(1080, savedMedia.width)
        assertEquals(1920, savedMedia.height)
    }

    @Test
    fun `ownership enforced for edit and delete and hashtag counts stay accurate`() = runBlocking {
        val owner = createUser("owner", "owner@example.com", isAdminExpected = true)
        val stranger = createUser("stranger", "stranger@example.com")

        val post = repo.createPostWithMedia(
            authorId = owner.id,
            postType = "PHOTO",
            mediaDrafts = listOf(PostMediaDraft(uri = "file:///img.jpg", mediaType = "PHOTO")),
            caption = "Initial #alpha #beta",
            location = "NYC",
            altText = "Old alt",
            audience = PostAudience.PUBLIC,
        ).getOrThrow()

        // Stranger cannot edit or delete
        val unauthorizedEdit = repo.updatePostDetails(
            postId = post.id,
            requesterId = stranger.id,
            caption = "Hacked",
            location = "",
            altText = "",
            audience = PostAudience.PRIVATE,
        )
        assertTrue(unauthorizedEdit.isFailure)
        val unauthorizedDelete = repo.deletePost(post.id, requesterId = stranger.id)
        assertTrue(unauthorizedDelete.isFailure)

        // Owner edits caption/location/alt/audience -> hashtags updated
        repo.updatePostDetails(
            postId = post.id,
            requesterId = owner.id,
            caption = "Updated #beta #gamma",
            location = "Tokyo",
            altText = "New alt",
            audience = PostAudience.PRIVATE,
        ).getOrThrow()

        val updated = dao.getPostById(post.id)!!
        assertEquals("Updated #beta #gamma", updated.caption)
        assertEquals("Tokyo", updated.location)
        assertEquals("New alt", updated.altText)
        assertEquals("PRIVATE", updated.audience)
        assertEquals(setOf("beta", "gamma"), dao.getTagsForPost(post.id).toSet())
        assertEquals(null, dao.getHashtag("alpha")) // pruned!
        assertEquals(1, dao.getHashtag("gamma")?.postCount)

        // Private account forces PUBLIC -> FOLLOWERS
        repo.togglePrivateAccount(owner.id, true).getOrThrow()
        repo.updatePostDetails(
            postId = post.id,
            requesterId = owner.id,
            caption = "Updated #beta #gamma",
            location = "Tokyo",
            altText = "New alt",
            audience = PostAudience.PUBLIC,
        ).getOrThrow()
        assertEquals("FOLLOWERS", dao.getPostById(post.id)?.audience)

        // Owner delete prunes hashtag counts
        repo.deletePost(post.id, requesterId = owner.id).getOrThrow()
        assertEquals(null, dao.getHashtag("beta"))
        assertEquals(null, dao.getHashtag("gamma"))
    }

    @Test
    fun `post interactions like comment save work cleanly`() = runBlocking {
        val author = createUser("author", "author@example.com", isAdminExpected = true)
        val reader = createUser("reader", "reader@example.com")

        val post = repo.createPost(author.id, "PHOTO", "file:///a.jpg", "Hello #velo", "").getOrThrow()

        repo.toggleLike(reader.id, post, currentlyLiked = false).getOrThrow()
        assertEquals(1, repo.allLikes.first().count { it.postId == post.id })
        repo.toggleLike(reader.id, post, currentlyLiked = true).getOrThrow()
        assertEquals(0, repo.allLikes.first().count { it.postId == post.id })

        repo.addComment(post, reader.id, "Great shot!").getOrThrow()
        val comments = repo.allComments.first().filter { it.postId == post.id }
        assertEquals(1, comments.size)

        repo.toggleSavePost(reader.id, post.id, currentlySaved = false).getOrThrow()
        assertEquals(1, repo.observeSavedPosts(reader.id).first().size)
        repo.toggleSavePost(reader.id, post.id, currentlySaved = true).getOrThrow()
        assertEquals(0, repo.observeSavedPosts(reader.id).first().size)
    }

    @Test
    fun `media validation and photo editor matrix helpers work accurately`() {
        assertTrue(MediaStorageHelper.isAllowedMimeType("image/jpeg"))
        assertTrue(MediaStorageHelper.isAllowedMimeType("video/mp4"))
        assertFalse(MediaStorageHelper.isAllowedMimeType("application/pdf"))
        assertFalse(MediaStorageHelper.isAllowedMimeType("text/html"))

        assertEquals("500 B", MediaStorageHelper.formatFileSize(500L))
        assertEquals("2.0 MB", MediaStorageHelper.formatFileSize(2L * 1024L * 1024L))

        val original = PhotoEditorHelper.buildColorMatrixValues(PhotoFilterPreset.ORIGINAL, 0f, 1f)
        val vivid = PhotoEditorHelper.buildColorMatrixValues(PhotoFilterPreset.VIVID, 0.1f, 1.2f)
        assertNotEquals(original.toList(), vivid.toList())

        assertFalse(PhotoEditParams().isModified)
        assertTrue(PhotoEditParams(cropPreset = CropPreset.SQUARE).isModified)
        assertTrue(PhotoEditParams(rotationDegrees = 90).isModified)
        assertTrue(PhotoEditParams(zoom = 1.5f).isModified)
        assertEquals(1, PhotoEditorHelper.calculateInSampleSize(1024, 1024, 2048))
        assertEquals(2, PhotoEditorHelper.calculateInSampleSize(5000, 4000, 2048))
    }
}
