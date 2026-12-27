package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountSettingsEntity
import com.example.data.GroupSettingsEntity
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
class Phase7MessagingRobolectricTest {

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

    private suspend fun mutualFollow(a: String, b: String) {
        repo.toggleFollow(a, b, currentlyFollowing = false).getOrThrow()
        repo.toggleFollow(b, a, currentlyFollowing = false).getOrThrow()
    }

    @Test
    fun textMediaVoiceDedupAndRetryWork() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        mutualFollow(alice.id, bob.id)

        // 1. Text message + clientMessageId deduplication
        val clientId = "cid_text_1"
        val sent1 = repo.sendMessage(
            senderId = alice.id,
            receiverId = bob.id,
            text = "Hey Bob! Coffee later?",
            clientMessageId = clientId,
        ).getOrThrow()
        val dedup = repo.sendMessage(
            senderId = alice.id,
            receiverId = bob.id,
            text = "Hey Bob! Coffee later?",
            clientMessageId = clientId,
        ).getOrThrow()
        assertEquals(sent1.id, dedup.id)
        assertEquals("SENT", sent1.deliveryStatus)

        // Failed message + retry
        val failed = repo.sendMessage(
            senderId = alice.id,
            receiverId = bob.id,
            text = "Retried note",
            clientMessageId = "cid_fail_1",
            simulateFailure = true,
        ).getOrThrow()
        assertEquals("FAILED", failed.deliveryStatus)
        repo.retryFailedMessage(failed.id, alice.id).getOrThrow()
        assertEquals("SENT", db.veloDao().getMessageById(failed.id)?.deliveryStatus)

        // 2. Photo & Video messages with message_media rows
        val photo = repo.sendMessage(
            senderId = alice.id,
            receiverId = bob.id,
            text = "Sunset snap",
            mediaUri = "file:///tmp/sunset.jpg",
            mediaType = "PHOTO",
            mimeType = "image/jpeg",
            fileSizeBytes = 123_456L,
        ).getOrThrow()
        val photoMedia = db.veloDao().getMessageMedia(photo.id)
        assertNotNull(photoMedia)
        assertEquals("PHOTO", photoMedia?.mediaType)

        val video = repo.sendMessage(
            senderId = bob.id,
            receiverId = alice.id,
            text = "Skate clip",
            mediaUri = "file:///tmp/skate.mp4",
            coverUri = "file:///tmp/skate_cover.jpg",
            mediaType = "VIDEO",
            mimeType = "video/mp4",
            audioDurationMs = 12_000L,
            fileSizeBytes = 2_000_000L,
        ).getOrThrow()
        val videoMedia = db.veloDao().getMessageMedia(video.id)
        assertNotNull(videoMedia)
        assertEquals("VIDEO", videoMedia?.mediaType)
        assertEquals("file:///tmp/skate_cover.jpg", videoMedia?.coverUri)

        // 3. Voice message with duration and media row
        val voice = repo.sendMessage(
            senderId = alice.id,
            receiverId = bob.id,
            text = "",
            mediaUri = "file:///tmp/voice_note.m4a",
            mediaType = "VOICE",
            mimeType = "audio/mp4",
            audioDurationMs = 8_500L,
            fileSizeBytes = 48_000L,
        ).getOrThrow()
        assertEquals("VOICE", voice.mediaType)
        assertEquals(8_500L, voice.audioDurationMs)
        assertEquals("VOICE", db.veloDao().getMessageMedia(voice.id)?.mediaType)
    }

    @Test
    fun deliverySeenReceiptsReadReceiptPrivacyAndTypingWork() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        mutualFollow(alice.id, bob.id)

        val m1 = repo.sendMessage(alice.id, bob.id, "Are you online?").getOrThrow()
        assertEquals("SENT", db.veloDao().getMessageById(m1.id)?.deliveryStatus)

        // 4. Delivery status transitions SENT -> DELIVERED
        repo.markPendingMessagesDeliveredForUser(bob.id)
        assertEquals("DELIVERED", db.veloDao().getMessageById(m1.id)?.deliveryStatus)

        // 5a. Seen status with read receipts enabled
        repo.markConversationRead(bob.id, alice.id)
        assertEquals("SEEN", db.veloDao().getMessageById(m1.id)?.deliveryStatus)
        val receipt1 = db.veloDao().getReceipt(m1.id, bob.id)
        assertNotNull(receipt1)
        assertTrue((receipt1?.seenAt ?: 0L) > 0L)

        // 5b. Seen status respects showReadReceipts = false
        val bobSettings = db.veloDao().getAccountSettings(bob.id) ?: AccountSettingsEntity(userId = bob.id)
        repo.updateAccountSettings(bobSettings.copy(showReadReceipts = false)).getOrThrow()

        val m2 = repo.sendMessage(alice.id, bob.id, "Secret read check").getOrThrow()
        repo.markPendingMessagesDeliveredForUser(bob.id)
        repo.markConversationRead(bob.id, alice.id)
        val m2After = db.veloDao().getMessageById(m2.id)
        assertFalse(m2After?.isRead == true)
        assertEquals("DELIVERED", m2After?.deliveryStatus)
        val bobMember = db.veloDao().getConversationMember(m2.conversationId, bob.id)
        assertTrue((bobMember?.lastReadMessageAt ?: 0L) > 0L)
        val receipt2 = db.veloDao().getReceipt(m2.id, bob.id)
        assertEquals(0L, receipt2?.seenAt ?: -1L)

        // 6. Typing indicator updates typingUntilMs and clears when false
        repo.setTyping(m1.conversationId, bob.id, isTyping = true)
        val memberTyping = db.veloDao().getConversationMember(m1.conversationId, bob.id)
        assertTrue((memberTyping?.typingUntilMs ?: 0L) > System.currentTimeMillis())

        repo.setTyping(m1.conversationId, bob.id, isTyping = false)
        val memberStopped = db.veloDao().getConversationMember(m1.conversationId, bob.id)
        assertEquals(0L, memberStopped?.typingUntilMs)
    }

    @Test
    fun reactionsEditDeletePinForwardAndSharedPostEnforceSecurity() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Lee", "carollee", "carol@vibegram.app")
        mutualFollow(alice.id, bob.id)
        mutualFollow(alice.id, carol.id)

        val msg = repo.sendMessage(alice.id, bob.id, "Original text").getOrThrow()

        // 7. Reactions: add, toggle off, and reject non-member
        repo.toggleMessageReaction(msg.id, bob.id, "❤️").getOrThrow()
        assertEquals("❤️", db.veloDao().getMessageReaction(msg.id, bob.id)?.emoji)
        val reactionNotifs = db.veloDao().observeNotifications(alice.id).first()
        assertTrue(reactionNotifs.any { it.type == "MESSAGE_REACTION" && it.actorId == bob.id })

        // Non-member carol cannot react
        val carolReact = repo.toggleMessageReaction(msg.id, carol.id, "🔥")
        assertTrue(carolReact.isFailure)
        assertTrue(carolReact.exceptionOrNull() is SecurityException)

        // Toggle off same reaction
        repo.toggleMessageReaction(msg.id, bob.id, "❤️").getOrThrow()
        assertNull(db.veloDao().getMessageReaction(msg.id, bob.id))

        // 8. Edit & Delete (sender-only)
        val bobEdit = repo.editMessage(msg.id, bob.id, "Hacked")
        assertTrue(bobEdit.isFailure)
        assertTrue(bobEdit.exceptionOrNull() is SecurityException)

        repo.editMessage(msg.id, alice.id, "Edited text").getOrThrow()
        val edited = db.veloDao().getMessageById(msg.id)
        assertEquals("Edited text", edited?.text)
        assertTrue((edited?.editedAt ?: 0L) > 0L)

        // Pin & unpin
        repo.togglePinMessage(msg.conversationId, msg.id, alice.id, currentlyPinned = false).getOrThrow()
        assertTrue(db.veloDao().observeAllPinnedMessages().first().any { it.messageId == msg.id })
        repo.togglePinMessage(msg.conversationId, msg.id, alice.id, currentlyPinned = true).getOrThrow()
        assertFalse(db.veloDao().observeAllPinnedMessages().first().any { it.messageId == msg.id })

        // Forward to carol
        val forwarded = repo.forwardMessage(msg.id, bob.id, carol.id, isGroupTarget = false).getOrThrow()
        assertEquals(alice.id, forwarded.forwardedFromUserId)
        assertEquals("Edited text", forwarded.text)

        // Delete for me vs unsend (for everyone)
        val bobUnsend = repo.deleteMessage(msg.id, bob.id, forEveryone = true)
        assertTrue(bobUnsend.isFailure)
        assertTrue(bobUnsend.exceptionOrNull() is SecurityException)

        repo.deleteMessage(msg.id, bob.id, forEveryone = false).getOrThrow()
        assertTrue(db.veloDao().getMessageById(msg.id)?.deletedForUserIdsCsv?.contains(bob.id) == true)

        repo.deleteMessage(msg.id, alice.id, forEveryone = true).getOrThrow()
        assertTrue(db.veloDao().getMessageById(msg.id)?.isDeleted == true)

        // Post share
        val post = repo.createPost(
            authorId = alice.id,
            type = "PHOTO",
            mediaUri = "file:///tmp/post.jpg",
            caption = "Beach day",
            location = "Malibu",
        ).getOrThrow()
        val sharedMsg = repo.sendMessage(
            senderId = alice.id,
            receiverId = bob.id,
            text = "Check this out",
            mediaType = "POST_SHARE",
            sharedPostId = post.id,
        ).getOrThrow()
        assertEquals("POST_SHARE", sharedMsg.mediaType)
        assertEquals(post.id, sharedMsg.sharedPostId)
    }

    @Test
    fun groupCreationMessagingAdminControlsAndNotificationsWork() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Lee", "carollee", "carol@vibegram.app")
        mutualFollow(alice.id, bob.id)
        mutualFollow(alice.id, carol.id)

        // 9. Create group
        val group = repo.createGroupConversation(
            creatorId = alice.id,
            title = "Weekend Shoot",
            memberIds = listOf(bob.id, carol.id),
            description = "Golden hour planning",
        ).getOrThrow()
        assertTrue(group.id.startsWith("grp_"))
        assertEquals("ADMIN", db.veloDao().getConversationMember(group.id, alice.id)?.role)
        assertEquals("MEMBER", db.veloDao().getConversationMember(group.id, bob.id)?.role)
        assertEquals("Golden hour planning", db.veloDao().getGroupSettings(group.id)?.description)
        assertTrue(db.veloDao().observeNotifications(bob.id).first().any { it.type == "GROUP_INVITE" })

        // 10. Group messaging & admin-only restrictions
        val gMsg = repo.sendGroupMessage(
            senderId = bob.id,
            conversationId = group.id,
            text = "Bringing my 35mm lens!",
        ).getOrThrow()
        assertEquals(group.id, gMsg.conversationId)
        assertTrue(db.veloDao().observeNotifications(alice.id).first().any { it.type == "GROUP_MESSAGE" })

        // Admin enables onlyAdminsCanMessage
        val curSettings = db.veloDao().getGroupSettings(group.id) ?: GroupSettingsEntity(conversationId = group.id)
        repo.updateGroupSettings(alice.id, curSettings.copy(onlyAdminsCanMessage = true)).getOrThrow()

        val bobBlocked = repo.sendGroupMessage(bob.id, group.id, "Can I still send?")
        assertTrue(bobBlocked.isFailure)
        assertTrue(bobBlocked.exceptionOrNull() is SecurityException)

        // Promote bob -> now bob can message
        repo.setGroupMemberRole(alice.id, group.id, bob.id, isAdmin = true).getOrThrow()
        val bobAllowed = repo.sendGroupMessage(bob.id, group.id, "Now I'm admin!")
        assertTrue(bobAllowed.isSuccess)

        // Carol cannot kick bob
        val carolKick = repo.removeGroupMember(carol.id, group.id, bob.id)
        assertTrue(carolKick.isFailure)

        // Carol leaves group -> can no longer send
        repo.removeGroupMember(carol.id, group.id, carol.id).getOrThrow()
        val carolLeftSend = repo.sendGroupMessage(carol.id, group.id, "After leaving")
        assertTrue(carolLeftSend.isFailure)
    }

    @Test
    fun messageRequestsBlockingNotificationsPaginationAndSessionPersistenceWork() = runTest {
        val alice = createUser("Alice Rivera", "alicerivera", "alice@vibegram.app")
        val bob = createUser("Bob Kim", "bobkim", "bob@vibegram.app")
        val carol = createUser("Carol Lee", "carollee", "carol@vibegram.app")

        // 11. Message request from non-followed user bob -> alice
        val reqMsg = repo.sendMessage(bob.id, alice.id, "Hey, love your photos!").getOrThrow()
        val req = db.veloDao().getMessageRequest(reqMsg.conversationId, alice.id)
        assertNotNull(req)
        assertEquals("PENDING", req?.status)
        assertTrue(db.veloDao().observeNotifications(alice.id).first().any { it.type == "MESSAGE_REQUEST" })

        // Accept moves request to normal inbox
        repo.acceptMessageRequest(alice.id, reqMsg.conversationId).getOrThrow()
        assertEquals("ACCEPTED", db.veloDao().getMessageRequest(reqMsg.conversationId, alice.id)?.status)

        // Carol has messagePrivacy = NOBODY -> bob cannot start a new request
        val carolSettings = db.veloDao().getAccountSettings(carol.id) ?: AccountSettingsEntity(userId = carol.id)
        repo.updateAccountSettings(carolSettings.copy(messagePrivacy = "NOBODY")).getOrThrow()
        val blockedByPrivacy = repo.sendMessage(bob.id, carol.id, "Can we chat?")
        assertTrue(blockedByPrivacy.isFailure)
        assertTrue(blockedByPrivacy.exceptionOrNull() is SecurityException)

        // 12. Blocking users syncs blocked_users and blocks messages
        repo.blockUser(alice.id, bob.id, "Spam").getOrThrow()
        assertTrue(db.veloDao().observeAllBlockedUsers().first().any { it.blockerId == alice.id && it.blockedId == bob.id })
        val afterBlockSend = repo.sendMessage(bob.id, alice.id, "Blocked ping")
        assertTrue(afterBlockSend.isFailure)
        assertTrue(afterBlockSend.exceptionOrNull() is SecurityException)

        repo.unblockUser(alice.id, bob.id).getOrThrow()
        assertFalse(db.veloDao().observeAllBlockedUsers().first().any { it.blockerId == alice.id && it.blockedId == bob.id })

        // 13. Real-time sync via Room Flow & pagination
        mutualFollow(alice.id, bob.id)
        repeat(5) { idx ->
            repo.sendMessage(alice.id, bob.id, "Page msg #$idx").getOrThrow()
        }
        val bobStream = db.veloDao().observeMessagesForUser(bob.id).first()
        assertTrue(bobStream.size >= 6)
        val page = repo.getMessagesPageBefore(reqMsg.conversationId, bob.id, Long.MAX_VALUE, limit = 3).getOrThrow()
        assertEquals(3, page.size)

        // 14. Notifications respect mute & AccountSettingsEntity toggles
        val aliceSettings = db.veloDao().getAccountSettings(alice.id) ?: AccountSettingsEntity(userId = alice.id)
        repo.updateAccountSettings(aliceSettings.copy(notifyMessages = false)).getOrThrow()
        val beforeNotifCount = db.veloDao().observeNotifications(alice.id).first().count { it.type == "MESSAGE" }
        repo.sendMessage(bob.id, alice.id, "Muted preference check").getOrThrow()
        val afterNotifCount = db.veloDao().observeNotifications(alice.id).first().count { it.type == "MESSAGE" }
        assertEquals(beforeNotifCount, afterNotifCount)

        // 15. App restart & login persistence preserves session and messages
        val restored = repo.restoreAndRefreshSession()
        assertNotNull(restored)
        assertEquals(carol.id, restored?.id) // last signUp was carol with rememberMe = true
        val bobSignedIn = repo.signIn("bobkim", "password123", rememberMe = true).getOrThrow()
        assertEquals(bob.id, bobSignedIn.id)
        val restoredAgain = repo.restoreAndRefreshSession()
        assertEquals(bob.id, restoredAgain?.id)
        assertTrue(db.veloDao().getMessagesForConversation(reqMsg.conversationId).isNotEmpty())
    }
}
