package com.vibegram.app.core.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vibegram.app.core.config.BuildConfigProvider
import com.vibegram.app.core.network.SupabaseAuthTokenResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vibeGramSessionStore by preferencesDataStore(name = "vibegram_supabase_session")

enum class SyncBackendMode(val label: String) {
    LOCAL_ROOM("Local Room"),
    HYBRID_SUPABASE("Hybrid (Room + Supabase)"),
}

data class SupabaseSession(
    val userId: String,
    val email: String = "",
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
) {
    fun isExpired(
        nowEpochMs: Long = System.currentTimeMillis(),
        skewBufferMs: Long = 60_000L,
    ): Boolean = nowEpochMs + skewBufferMs >= expiresAtEpochMs

    val isValid: Boolean
        get() = userId.isNotBlank() && accessToken.isNotBlank() && refreshToken.isNotBlank()
}

/**
 * Manages persisted Supabase auth tokens alongside the existing Room-based
 * `com.example.data.PreferencesManager` without sharing keys or files.
 */
class SessionManager(private val context: Context) {
    private val keyUserId = stringPreferencesKey("supabase_user_id")
    private val keyEmail = stringPreferencesKey("supabase_email")
    private val keyAccessToken = stringPreferencesKey("supabase_access_token")
    private val keyRefreshToken = stringPreferencesKey("supabase_refresh_token")
    private val keyExpiresAt = longPreferencesKey("supabase_expires_at_ms")
    private val keyBackendMode = stringPreferencesKey("sync_backend_mode")

    @Volatile
    private var cachedAccessToken: String? = null

    val sessionFlow: Flow<SupabaseSession?> = context.vibeGramSessionStore.data.map { prefs ->
        val userId = prefs[keyUserId].orEmpty()
        val access = prefs[keyAccessToken].orEmpty()
        val refresh = prefs[keyRefreshToken].orEmpty()
        val expiresAt = prefs[keyExpiresAt] ?: 0L
        if (userId.isBlank() || access.isBlank() || refresh.isBlank()) {
            cachedAccessToken = null
            null
        } else {
            cachedAccessToken = access
            SupabaseSession(
                userId = userId,
                email = prefs[keyEmail].orEmpty(),
                accessToken = access,
                refreshToken = refresh,
                expiresAtEpochMs = expiresAt,
            )
        }
    }

    val backendModeFlow: Flow<SyncBackendMode> = context.vibeGramSessionStore.data.map { prefs ->
        val saved = prefs[keyBackendMode]
        val parsed = SyncBackendMode.entries.firstOrNull { it.name == saved }
        when {
            !BuildConfigProvider.isSupabaseConfigured -> SyncBackendMode.LOCAL_ROOM
            parsed != null -> parsed
            else -> SyncBackendMode.HYBRID_SUPABASE
        }
    }

    fun getCachedAccessToken(): String? = cachedAccessToken

    suspend fun currentSession(): SupabaseSession? = sessionFlow.first()

    suspend fun saveAuthResponse(
        response: SupabaseAuthTokenResponse,
        fallbackUserId: String = "",
        fallbackEmail: String = "",
    ) {
        val userId = response.user?.id?.takeIf { it.isNotBlank() } ?: fallbackUserId
        val email = response.user?.email?.takeIf { it.isNotBlank() } ?: fallbackEmail
        val expiresAt = System.currentTimeMillis() + (response.expiresInSeconds.coerceAtLeast(60L) * 1000L)
        saveSession(
            SupabaseSession(
                userId = userId,
                email = email,
                accessToken = response.accessToken,
                refreshToken = response.refreshToken,
                expiresAtEpochMs = expiresAt,
            ),
        )
    }

    suspend fun saveSession(session: SupabaseSession) {
        cachedAccessToken = session.accessToken
        context.vibeGramSessionStore.edit { prefs ->
            prefs[keyUserId] = session.userId
            prefs[keyEmail] = session.email
            prefs[keyAccessToken] = session.accessToken
            prefs[keyRefreshToken] = session.refreshToken
            prefs[keyExpiresAt] = session.expiresAtEpochMs
        }
    }

    suspend fun setBackendMode(mode: SyncBackendMode) {
        context.vibeGramSessionStore.edit { prefs ->
            prefs[keyBackendMode] = mode.name
        }
    }

    suspend fun clearSession() {
        cachedAccessToken = null
        context.vibeGramSessionStore.edit { prefs ->
            prefs.remove(keyUserId)
            prefs.remove(keyEmail)
            prefs.remove(keyAccessToken)
            prefs.remove(keyRefreshToken)
            prefs.remove(keyExpiresAt)
        }
    }

    companion object {
        @Volatile
        private var instance: SessionManager? = null

        fun getInstance(context: Context): SessionManager {
            return instance ?: synchronized(this) {
                instance ?: SessionManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
