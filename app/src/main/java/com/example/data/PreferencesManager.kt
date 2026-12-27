package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.veloDataStore by preferencesDataStore(name = "velo_preferences")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class StoredSession(
    val userId: String?,
    val sessionId: String?,
    val accessToken: String?,
    val refreshToken: String?,
) {
    val hasTokens: Boolean
        get() = !sessionId.isNullOrBlank() && !accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()
}

class PreferencesManager(private val context: Context) {
    private val keyCurrentUserId = stringPreferencesKey("current_user_id")
    private val keySessionId = stringPreferencesKey("auth_session_id")
    private val keyAccessToken = stringPreferencesKey("auth_access_token")
    private val keyRefreshToken = stringPreferencesKey("auth_refresh_token")
    private val keyRememberMe = booleanPreferencesKey("remember_me")
    private val keyLastIdentifier = stringPreferencesKey("last_login_identifier")
    private val keyLastActiveTab = stringPreferencesKey("last_active_tab")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyReelQualityMode = stringPreferencesKey("reel_quality_mode")
    private val keyReelsMuted = booleanPreferencesKey("reels_muted")
    private val keySearchHistory = stringPreferencesKey("search_history_csv")

    // Always restore persisted user ID until explicitly cleared via logout or session revocation
    val currentUserId: Flow<String?> = context.veloDataStore.data.map { prefs ->
        prefs[keyCurrentUserId]?.takeIf { it.isNotBlank() }
    }

    val rememberMe: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[keyRememberMe] ?: true
    }

    val lastIdentifier: Flow<String> = context.veloDataStore.data.map { prefs ->
        prefs[keyLastIdentifier].orEmpty()
    }

    val lastActiveTab: Flow<String> = context.veloDataStore.data.map { prefs ->
        prefs[keyLastActiveTab]?.takeIf { it.isNotBlank() } ?: "HOME"
    }

    val themeMode: Flow<ThemeMode> = context.veloDataStore.data.map { prefs ->
        val raw = prefs[keyThemeMode]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val reelQualityMode: Flow<ReelQualityMode> = context.veloDataStore.data.map { prefs ->
        ReelQualityMode.fromKey(prefs[keyReelQualityMode] ?: "AUTO")
    }

    val reelsMuted: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[keyReelsMuted] ?: false
    }

    val searchHistory: Flow<List<String>> = context.veloDataStore.data.map { prefs ->
        prefs[keySearchHistory].orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    suspend fun readStoredSession(): StoredSession {
        val prefs = context.veloDataStore.data.first()
        return StoredSession(
            userId = prefs[keyCurrentUserId]?.takeIf { it.isNotBlank() },
            sessionId = prefs[keySessionId]?.takeIf { it.isNotBlank() },
            accessToken = prefs[keyAccessToken]?.takeIf { it.isNotBlank() },
            refreshToken = prefs[keyRefreshToken]?.takeIf { it.isNotBlank() },
        )
    }

    suspend fun saveSessionTokens(
        userId: String,
        sessionId: String,
        accessToken: String,
        refreshToken: String,
        identifier: String? = null,
    ) {
        context.veloDataStore.edit { prefs ->
            prefs[keyCurrentUserId] = userId
            prefs[keySessionId] = sessionId
            prefs[keyAccessToken] = accessToken
            prefs[keyRefreshToken] = refreshToken
            prefs[keyRememberMe] = true
            if (!identifier.isNullOrBlank()) {
                prefs[keyLastIdentifier] = identifier.trim()
            }
        }
    }

    suspend fun setSession(userId: String?, rememberMe: Boolean, identifier: String? = null) {
        context.veloDataStore.edit { prefs ->
            prefs[keyRememberMe] = true
            if (userId.isNullOrBlank()) {
                prefs.remove(keyCurrentUserId)
            } else {
                prefs[keyCurrentUserId] = userId
            }
            if (!identifier.isNullOrBlank()) {
                prefs[keyLastIdentifier] = identifier.trim()
            }
        }
    }

    suspend fun setLastActiveTab(route: String) {
        context.veloDataStore.edit { prefs ->
            prefs[keyLastActiveTab] = route
        }
    }

    suspend fun clearSession() {
        context.veloDataStore.edit { prefs ->
            prefs.remove(keyCurrentUserId)
            prefs.remove(keySessionId)
            prefs.remove(keyAccessToken)
            prefs.remove(keyRefreshToken)
            prefs.remove(keyLastActiveTab)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.veloDataStore.edit { prefs ->
            prefs[keyThemeMode] = mode.name
        }
    }

    suspend fun setReelQualityMode(mode: ReelQualityMode) {
        context.veloDataStore.edit { prefs ->
            prefs[keyReelQualityMode] = mode.key
        }
    }

    suspend fun setReelsMuted(muted: Boolean) {
        context.veloDataStore.edit { prefs ->
            prefs[keyReelsMuted] = muted
        }
    }

    suspend fun recordSearchQuery(query: String) {
        val clean = query.trim().replace("|", " ").take(40)
        if (clean.length < 2) return
        context.veloDataStore.edit { prefs ->
            val current = prefs[keySearchHistory].orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            prefs[keySearchHistory] = (listOf(clean) + current).take(20).joinToString("|")
        }
    }
}
