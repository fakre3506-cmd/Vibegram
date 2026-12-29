package com.vibegram.app.core.config

import com.example.BuildConfig

/**
 * Central provider for runtime configuration injected from Gradle BuildConfig.
 *
 * Supabase keys are read from git-ignored `local.properties` (or environment variables)
 * during build time in `app/build.gradle.kts`, with empty-string defaults so CI builds
 * succeed even when remote credentials are not configured.
 */
object BuildConfigProvider {
    val applicationId: String
        get() = BuildConfig.APPLICATION_ID

    val versionName: String
        get() = BuildConfig.VERSION_NAME

    val versionCode: Int
        get() = BuildConfig.VERSION_CODE

    val isDebug: Boolean
        get() = BuildConfig.DEBUG

    val supabaseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val supabaseAnonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val supabaseStorageBucket: String
        get() = BuildConfig.SUPABASE_STORAGE_BUCKET.trim().ifBlank { "vibegram-media" }

    val isSupabaseConfigured: Boolean
        get() = supabaseUrl.startsWith("https://") && supabaseAnonKey.isNotBlank()

    val restBaseUrl: String
        get() = "$supabaseUrl/rest/v1"

    val authBaseUrl: String
        get() = "$supabaseUrl/auth/v1"

    val storageBaseUrl: String
        get() = "$supabaseUrl/storage/v1"

    fun publicStorageUrl(objectPath: String, bucket: String = supabaseStorageBucket): String {
        val cleanPath = objectPath.trimStart('/')
        return "$storageBaseUrl/object/public/$bucket/$cleanPath"
    }
}
