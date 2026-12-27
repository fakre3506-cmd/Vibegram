package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountSettingsEntity
import com.example.data.PreferencesManager
import com.example.data.VeloDao
import com.example.data.VeloDatabase
import com.example.data.VeloRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class AuthProfileRobolectricTest {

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

    private suspend fun createPrimaryUser(
        username: String = "maya.chen",
        email: String = "maya@example.com",
        password: String = "secret123",
    ) = repo.signUp(
        fullName = "Maya Chen",
        username = username,
        email = email,
        phoneNumber = "+1 555 010 2020",
        password = password,
        confirmPassword = password,
        avatarUri = "",
        dateOfBirth = "1996-04-12",
        gender = "Female",
        acceptedTerms = true,
        rememberMe = true,
    )

    @Test
    fun `signup creates relational records and enforces uniqueness and validation`() = runBlocking {
        val first = createPrimaryUser().getOrThrow()
        assertTrue(first.userHandleId.startsWith("VL-"))
        assertTrue("First user should be admin", first.isAdmin)

        val profile = dao.getProfileByUserId(first.id)
        assertNotNull(profile)
        assertEquals("+1 555 010 2020", profile?.phoneNumber)
        assertEquals("1996-04-12", profile?.dateOfBirth)
        assertEquals("Female", profile?.gender)
        assertTrue((profile?.acceptedTermsAt ?: 0L) > 0L)

        val settings = dao.getAccountSettings(first.id)
        assertNotNull(settings)
        assertFalse(settings?.isPrivate ?: true)
        assertTrue(settings?.notifyLikes ?: false)

        // Duplicate username rejected
        val dupUsername = repo.signUp(
            "Other User", "maya.chen", "other@example.com", "",
            "pass123", "pass123", "", "1995-01-01", "", true, true,
        )
        assertTrue(dupUsername.isFailure)

        // Duplicate email rejected
        val dupEmail = repo.signUp(
            "Other User", "other.user", "maya@example.com", "",
            "pass123", "pass123", "", "1995-01-01", "", true, true,
        )
        assertTrue(dupEmail.isFailure)

        // Invalid email rejected
        val badEmail = repo.signUp(
            "Other User", "other.user", "not-an-email", "",
            "pass123", "pass123", "", "1995-01-01", "", true, true,
        )
        assertTrue(badEmail.isFailure)

        // Invalid phone rejected
        val badPhone = repo.signUp(
            "Other User", "other.user", "other@example.com", "abc!!!",
            "pass123", "pass123", "", "1995-01-01", "", true, true,
        )
        assertTrue(badPhone.isFailure)

        // Underage DOB rejected
        val underage = repo.signUp(
            "Kid User", "kid.user", "kid@example.com", "",
            "pass123", "pass123", "", "2022-01-01", "", true, true,
        )
        assertTrue(underage.isFailure)

        // Password mismatch rejected
        val mismatch = repo.signUp(
            "Other User", "other.user", "other@example.com", "",
            "pass123", "pass999", "", "1995-01-01", "", true, true,
        )
        assertTrue(mismatch.isFailure)

        // Unchecked terms rejected
        val noTerms = repo.signUp(
            "Other User", "other.user", "other@example.com", "",
            "pass123", "pass123", "", "1995-01-01", "", false, true,
        )
        assertTrue(noTerms.isFailure)

        // Valid second user is NOT admin
        val second = repo.signUp(
            "Leo Cruz", "leo.cruz", "leo@example.com", "",
            "pass123", "pass123", "", "1998-09-21", "Male", true, true,
        ).getOrThrow()
        assertFalse(second.isAdmin)
    }

    @Test
    fun `login supports email and username remember me logout and relogin`() = runBlocking {
        val user = createPrimaryUser().getOrThrow()

        // Logout clears session and sets offline
        repo.signOut(user.id)
        assertNull(prefs.currentUserId.first())
        assertFalse(dao.getUserById(user.id)?.isOnline ?: true)

        // Wrong password rejected
        assertTrue(repo.signIn("maya@example.com", "wrongpw", true).isFailure)

        // Login with username and rememberMe = true persists userId
        val byUsername = repo.signIn("maya.chen", "secret123", rememberMe = true).getOrThrow()
        assertEquals(user.id, byUsername.id)
        assertEquals(user.id, prefs.currentUserId.first())
        assertTrue(dao.getUserById(user.id)?.isOnline ?: false)

        // Logout and login with email still persists session until explicit logout (Instagram-style)
        repo.signOut(user.id)
        val byEmail = repo.signIn("maya@example.com", "secret123", rememberMe = false).getOrThrow()
        assertEquals(user.id, byEmail.id)
        assertEquals(user.id, prefs.currentUserId.first())
        assertTrue(prefs.readStoredSession().hasTokens)
    }

    @Test
    fun `forgot password issues hashed token resets password and rejects reuse`() = runBlocking {
        createPrimaryUser(email = "reset@example.com", password = "oldPassword1").getOrThrow()

        // Unknown email rejected
        assertTrue(repo.requestPasswordReset("missing@example.com").isFailure)

        // Valid email generates 6-digit code
        val resetReq = repo.requestPasswordReset("reset@example.com").getOrThrow()
        assertEquals(6, resetReq.localDeliveryPreviewCode.length)
        assertTrue(resetReq.localDeliveryPreviewCode.all { it.isDigit() })

        // Wrong code rejected
        val wrongCode = repo.confirmPasswordReset(
            "reset@example.com",
            "000000".takeIf { it != resetReq.localDeliveryPreviewCode } ?: "111111",
            "newPassword2",
            "newPassword2",
        )
        assertTrue(wrongCode.isFailure)

        // Valid code updates password
        val ok = repo.confirmPasswordReset(
            "reset@example.com",
            resetReq.localDeliveryPreviewCode,
            "newPassword2",
            "newPassword2",
        )
        assertTrue(ok.isSuccess)

        // Old password fails, new password succeeds
        assertTrue(repo.signIn("reset@example.com", "oldPassword1", true).isFailure)
        assertTrue(repo.signIn("reset@example.com", "newPassword2", true).isSuccess)

        // Reusing already-used token fails
        val reuse = repo.confirmPasswordReset(
            "reset@example.com",
            resetReq.localDeliveryPreviewCode,
            "anotherPass3",
            "anotherPass3",
        )
        assertTrue(reuse.isFailure)
    }

    @Test
    fun `profile editing persists updates validates URLs prevents duplicates and enables search`() = runBlocking {
        val user1 = createPrimaryUser("alpha", "alpha@example.com").getOrThrow()
        repo.signUp(
            "Beta User", "beta", "beta@example.com", "",
            "pass123", "pass123", "", "1994-03-03", "", true, true,
        ).getOrThrow()

        // Reject javascript: URL
        val xssUrl = repo.updateProfile(
            userId = user1.id,
            fullName = "Alpha Updated",
            username = "alpha.v2",
            bio = "Hello world",
            website = "javascript:alert(1)",
            email = "alpha@example.com",
            phoneNumber = "",
            dateOfBirth = "1996-04-12",
            gender = "",
            avatarUri = "",
        )
        assertTrue(xssUrl.isFailure)

        // Reject duplicate username
        val dupUser = repo.updateProfile(
            userId = user1.id,
            fullName = "Alpha Updated",
            username = "beta",
            bio = "Hello world",
            website = "example.com",
            email = "alpha@example.com",
            phoneNumber = "",
            dateOfBirth = "1996-04-12",
            gender = "",
            avatarUri = "",
        )
        assertTrue(dupUser.isFailure)

        // Reject duplicate email
        val dupEmail = repo.updateProfile(
            userId = user1.id,
            fullName = "Alpha Updated",
            username = "alpha.v2",
            bio = "Hello world",
            website = "example.com",
            email = "beta@example.com",
            phoneNumber = "",
            dateOfBirth = "1996-04-12",
            gender = "",
            avatarUri = "",
        )
        assertTrue(dupEmail.isFailure)

        // Valid update auto-prepends https://
        repo.updateProfile(
            userId = user1.id,
            fullName = "Maya Updated",
            username = "maya.studio",
            bio = "Product designer & runner",
            website = "mayastudio.dev",
            email = "maya.new@example.com",
            phoneNumber = "+1 555 999 0000",
            dateOfBirth = "1995-08-20",
            gender = "Non-binary",
            avatarUri = "file:///mock/avatar.jpg",
        ).getOrThrow()

        val refreshed = dao.getUserById(user1.id)!!
        val refreshedProfile = dao.getProfileByUserId(user1.id)!!
        assertEquals("Maya Updated", refreshed.displayName)
        assertEquals("maya.studio", refreshed.username)
        assertEquals("maya.new@example.com", refreshed.email)
        assertEquals("Product designer & runner", refreshed.bio)
        assertEquals("file:///mock/avatar.jpg", refreshed.avatarUri)
        assertEquals("https://mayastudio.dev", refreshedProfile.website)
        assertEquals("+1 555 999 0000", refreshedProfile.phoneNumber)
        assertEquals("1995-08-20", refreshedProfile.dateOfBirth)
        assertEquals("Non-binary", refreshedProfile.gender)

        // Username search finds updated user
        val searchHits = repo.searchUsersByUsername("studio")
        assertEquals(1, searchHits.size)
        assertEquals(user1.id, searchHits.first().id)
    }

    @Test
    fun `account settings sync privacy and gate notifications`() = runBlocking {
        val author = createPrimaryUser("creator", "creator@example.com").getOrThrow()
        val liker = repo.signUp(
            "Fan User", "fan", "fan@example.com", "",
            "pass123", "pass123", "", "1999-05-05", "", true, true,
        ).getOrThrow()

        repo.updateAccountSettings(
            AccountSettingsEntity(
                userId = author.id,
                isPrivate = true,
                showOnlineStatus = false,
                notifyLikes = false,
            )
        ).getOrThrow()

        val updatedAuthor = dao.getUserById(author.id)!!
        assertTrue(updatedAuthor.isPrivate)
        assertFalse(updatedAuthor.showOnlineStatus)

        val post = repo.createPost(author.id, "PHOTO", "file:///photo.jpg", "Test post", "").getOrThrow()
        repo.toggleLike(liker.id, post, currentlyLiked = false).getOrThrow()

        val notifications = repo.observeNotifications(author.id).first()
        assertTrue("Expected LIKE notification to be suppressed", notifications.none { it.type == "LIKE" })
    }

    @Test
    fun `change password and account deletion cascade cleanly`() = runBlocking {
        val user = createPrimaryUser(password = "initial123").getOrThrow()

        // Change password validations
        assertTrue(repo.changePassword(user.id, "wrong", "next456", "next456").isFailure)
        assertTrue(repo.changePassword(user.id, "initial123", "next456", "mismatch").isFailure)
        assertTrue(repo.changePassword(user.id, "initial123", "initial123", "initial123").isFailure)

        repo.changePassword(user.id, "initial123", "next456", "next456").getOrThrow()
        assertTrue(repo.signIn(user.email, "next456", true).isSuccess)

        // Delete with wrong password rejected
        assertTrue(repo.deleteAccount(user.id, "initial123").isFailure)
        assertNotNull(dao.getUserById(user.id))

        // Delete with right password cascades profile, settings, and session
        repo.deleteAccount(user.id, "next456").getOrThrow()
        assertNull(dao.getUserById(user.id))
        assertNull(dao.getProfileByUserId(user.id))
        assertNull(dao.getAccountSettings(user.id))
        assertNull(prefs.currentUserId.first())
    }
}
