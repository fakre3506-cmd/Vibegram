package com.vibegram.app

import android.app.Application
import com.example.data.VeloDatabase
import com.vibegram.app.core.config.BuildConfigProvider
import com.vibegram.app.core.network.SupabaseClientProvider
import com.vibegram.app.core.session.SessionManager
import com.vibegram.app.data.repository.FeedAndReelsRepository

/**
 * Application entrypoint wiring the hybrid Room + Supabase stack lazily so startup stays fast
 * and tests/CI builds without Supabase credentials run cleanly in local Room mode.
 */
class VibeGramApp : Application() {
    val sessionManager: SessionManager by lazy {
        SessionManager.getInstance(this)
    }

    val supabaseClient: SupabaseClientProvider by lazy {
        SupabaseClientProvider.getInstance(
            accessTokenProvider = { sessionManager.getCachedAccessToken() },
        )
    }

    val feedAndReelsRepository: FeedAndReelsRepository by lazy {
        FeedAndReelsRepository(
            dao = VeloDatabase.getInstance(this).veloDao(),
            supabase = supabaseClient,
            sessionManager = sessionManager,
        )
    }

    val isSupabaseConfigured: Boolean
        get() = BuildConfigProvider.isSupabaseConfigured

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        @Volatile
        var instance: VibeGramApp? = null
            private set
    }
}
