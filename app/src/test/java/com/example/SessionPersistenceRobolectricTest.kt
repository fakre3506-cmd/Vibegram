package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
class SessionPersistenceRobolectricTest {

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

    private suspend fun signUpSampleUser(
        username: String = "nina.park",
        email: String = "nina@example.com",
        password: String = "pass1234",
    ) = repo.signUp(
        fullName = "Nina Park",
        username = username,
        email = email,
        phoneNumber = "",
        password = password,
        confirmPassword = password,
        avatarUri = "",
        dateOfBirth = "1997-07-07",
        gender = "",
        acceptedTerms = true,
        rememberMe = true,
    ).getOrThrow()

    @Test
    fun `signup persists hashed session tokens and survives app restart`() = runBlocking {
        val user = signUpSampleUser()
        repo.setLastActiveTab("PROFILE")

        val stored = prefs.readStoredSession()
        assertTrue(stored.hasTokens)
        assertEquals(user.id, stored.userId)

        // Ensure raw tokens are NOT stored in plain text inside SQLite
        val dbSession = dao.getAuthSessionById(stored.sessionId!!)
        assertNotNull(dbSession)
        assertNotEquals(stored.accessToken, dbSession!!.accessTokenHash)
        assertNotEquals(stored.refreshToken, dbSession.refreshTokenHash)
        assertNull(dbSession.revokedAt)

        // Simulate app close & cold reopen with a fresh repository instance reading the same DB & DataStore
        val restartedRepo = VeloRepository(dao, PreferencesManager(context), context)
        val restoredUser = restartedRepo.restoreAndRefreshSession()
        assertNotNull(restoredUser)
        assertEquals(user.id, restoredUser!!.id)
        assertEquals("PROFILE", restartedRepo.lastActiveTab.first())
    }

    @Test
    fun `expired access token automatically rotates using valid refresh token`() = runBlocking {
        val user = signUpSampleUser()
        val before = prefs.readStoredSession()
        val sessionBefore = dao.getAuthSessionById(before.sessionId!!)!!

        // Simulate reopening 2 days later (access token expired at +24h, refresh valid until +180d)
        val twoDaysLater = sessionBefore.createdAt + (2L * 24L * 60L * 60L * 1000L)
        val restored = repo.restoreAndRefreshSession(nowMs = twoDaysLater)
        assertNotNull(restored)
        assertEquals(user.id, restored!!.id)

        val after = prefs.readStoredSession()
        assertEquals(before.sessionId, after.sessionId)
        assertNotEquals("Access token should rotate", before.accessToken, after.accessToken)
        assertNotEquals("Refresh token should rotate", before.refreshToken, after.refreshToken)

        val sessionAfter = dao.getAuthSessionById(after.sessionId!!)!!
        assertTrue(sessionAfter.accessTokenExpiresAt > twoDaysLater)
        assertTrue(sessionAfter.refreshTokenExpiresAt > twoDaysLater)
    }

    @Test
    fun `expired refresh token and revoked session clear storage and require login`() = runBlocking {
        signUpSampleUser()
        val stored = prefs.readStoredSession()
        val dbSession = dao.getAuthSessionById(stored.sessionId!!)!!

        // 200 days later -> both access & refresh tokens expired
        val tooLate = dbSession.createdAt + (200L * 24L * 60L * 60L * 1000L)
        assertNull(repo.restoreAndRefreshSession(nowMs = tooLate))
        assertFalse(prefs.readStoredSession().hasTokens)
        assertNull(prefs.currentUserId.first())
        assertNotNull(dao.getAuthSessionById(stored.sessionId!!)?.revokedAt)
    }

    @Test
    fun `explicit logout revokes session clears tab and prevents auto login`() = runBlocking {
        val user = signUpSampleUser()
        repo.setLastActiveTab("EXPLORE")
        val storedBefore = prefs.readStoredSession()

        repo.signOut(user.id)

        assertNull(prefs.currentUserId.first())
        assertFalse(prefs.readStoredSession().hasTokens)
        assertEquals("HOME", prefs.lastActiveTab.first())
        assertFalse(dao.getUserById(user.id)?.isOnline ?: true)
        assertNotNull(dao.getAuthSessionById(storedBefore.sessionId!!)?.revokedAt)

        // App restart after logout stays logged out
        assertNull(repo.restoreAndRefreshSession())
    }

    @Test
    fun `password change keeps user logged in with new session while reset revokes old sessions`() = runBlocking {
        val user = signUpSampleUser(email = "sec@example.com", password = "oldPassword1")
        val oldSession = prefs.readStoredSession()

        // Active password change revokes old session & issues a fresh one
        repo.changePassword(user.id, "oldPassword1", "newPassword2", "newPassword2").getOrThrow()
        assertNotNull(dao.getAuthSessionById(oldSession.sessionId!!)?.revokedAt)
        val rotatedSession = prefs.readStoredSession()
        assertNotEquals(oldSession.sessionId, rotatedSession.sessionId)
        assertNotNull(repo.restoreAndRefreshSession())

        // Password reset revokes all sessions so old tokens cannot restore access
        val resetReq = repo.requestPasswordReset("sec@example.com").getOrThrow()
        repo.confirmPasswordReset("sec@example.com", resetReq.localDeliveryPreviewCode, "thirdPass3", "thirdPass3").getOrThrow()
        assertNotNull(dao.getAuthSessionById(rotatedSession.sessionId!!)?.revokedAt)
        assertNull(repo.restoreAndRefreshSession())
    }

    @Test
    fun `legacy pre-v4 user with only userId migrates seamlessly to token session`() = runBlocking {
        val user = signUpSampleUser()
        val oldSessionId = prefs.readStoredSession().sessionId!!
        dao.deleteSessionsForUser(user.id)
        prefs.clearSession()

        // Simulate a v3 upgrade where only current_user_id was persisted in DataStore
        prefs.setSession(user.id, rememberMe = true, identifier = user.email)
        assertFalse(prefs.readStoredSession().hasTokens)

        val restored = repo.restoreAndRefreshSession()
        assertNotNull(restored)
        assertEquals(user.id, restored!!.id)

        val upgraded = prefs.readStoredSession()
        assertTrue("Expected real token pair after migration", upgraded.hasTokens)
        assertNotEquals(oldSessionId, upgraded.sessionId)
        assertNotNull(dao.getAuthSessionById(upgraded.sessionId!!))
    }
}
