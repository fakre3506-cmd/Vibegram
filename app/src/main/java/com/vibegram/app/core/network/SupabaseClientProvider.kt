package com.vibegram.app.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.vibegram.app.core.config.BuildConfigProvider
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor

class SupabaseNotConfiguredException :
    IllegalStateException("Supabase is not configured. Set SUPABASE_URL and SUPABASE_ANON_KEY in local.properties.")

class SupabaseHttpException(
    val statusCode: Int,
    val errorBody: String,
) : IOException("Supabase HTTP $statusCode: ${errorBody.ifBlank { "Request failed" }}")

data class SupabaseAuthUserDto(
    val id: String = "",
    val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null,
)

data class SupabaseAuthTokenResponse(
    @Json(name = "access_token") val accessToken: String = "",
    @Json(name = "refresh_token") val refreshToken: String = "",
    @Json(name = "expires_in") val expiresInSeconds: Long = 3600L,
    @Json(name = "token_type") val tokenType: String = "bearer",
    val user: SupabaseAuthUserDto? = null,
)

/**
 * Lightweight Supabase REST / Auth / Storage client built on the repository's existing
 * OkHttp + Moshi stack so no extra Kotlin serialization or Ktor plugins are required.
 */
class SupabaseClientProvider(
    private val config: BuildConfigProvider = BuildConfigProvider,
    val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
    private val accessTokenProvider: () -> String? = { null },
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

        if (config.isDebug) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("apikey")
            }
            builder.addInterceptor(logging)
        }
        builder.build()
    }

    val isConfigured: Boolean
        get() = config.isSupabaseConfigured

    // ---- Auth endpoints ----

    suspend fun signUp(
        email: String,
        password: String,
        metadata: Map<String, String> = emptyMap(),
    ): Result<SupabaseAuthTokenResponse> {
        val payload = mapOf(
            "email" to email.trim(),
            "password" to password,
            "data" to metadata,
        )
        return postJsonObject(
            url = "${config.authBaseUrl}/signup",
            bodyJson = mapToJson(payload),
            includeBearerIfAvailable = false,
        ).mapCatching { body ->
            val adapter = moshi.adapter(SupabaseAuthTokenResponse::class.java)
            adapter.fromJson(body) ?: throw IOException("Empty sign-up response from Supabase Auth")
        }
    }

    suspend fun signInWithPassword(
        email: String,
        password: String,
    ): Result<SupabaseAuthTokenResponse> {
        val payload = mapOf(
            "email" to email.trim(),
            "password" to password,
        )
        return postJsonObject(
            url = "${config.authBaseUrl}/token?grant_type=password",
            bodyJson = mapToJson(payload),
            includeBearerIfAvailable = false,
        ).mapCatching { body ->
            val adapter = moshi.adapter(SupabaseAuthTokenResponse::class.java)
            adapter.fromJson(body) ?: throw IOException("Empty sign-in response from Supabase Auth")
        }
    }

    suspend fun refreshSession(refreshToken: String): Result<SupabaseAuthTokenResponse> {
        val payload = mapOf("refresh_token" to refreshToken)
        return postJsonObject(
            url = "${config.authBaseUrl}/token?grant_type=refresh_token",
            bodyJson = mapToJson(payload),
            includeBearerIfAvailable = false,
        ).mapCatching { body ->
            val adapter = moshi.adapter(SupabaseAuthTokenResponse::class.java)
            adapter.fromJson(body) ?: throw IOException("Empty token refresh response from Supabase Auth")
        }
    }

    suspend fun signOut(accessToken: String? = accessTokenProvider()): Result<Unit> {
        if (!isConfigured) return Result.success(Unit)
        val url = "${config.authBaseUrl}/logout"
        val request = baseRequestBuilder(url, bearerOverride = accessToken)
            .post("".toRequestBody(jsonMediaType))
            .build()
        return executeString(request).map { Unit }
    }

    // ---- PostgREST endpoints ----

    suspend fun <T> selectList(
        table: String,
        elementClass: Class<T>,
        queryParams: Map<String, String> = emptyMap(),
    ): Result<List<T>> {
        val url = buildRestUrl(table, queryParams)
            ?: return Result.failure(SupabaseNotConfiguredException())
        val request = baseRequestBuilder(url).get().build()
        return executeString(request).mapCatching { body ->
            val listType = Types.newParameterizedType(List::class.java, elementClass)
            val adapter: JsonAdapter<List<T>> = moshi.adapter(listType)
            adapter.fromJson(body).orEmpty()
        }
    }

    suspend fun <T> insert(
        table: String,
        payload: T,
        payloadClass: Class<T>,
        upsert: Boolean = false,
        onConflict: String? = null,
    ): Result<String> {
        val params = buildMap {
            if (upsert && !onConflict.isNullOrBlank()) {
                put("on_conflict", onConflict)
            }
        }
        val url = buildRestUrl(table, params)
            ?: return Result.failure(SupabaseNotConfiguredException())
        val bodyJson = moshi.adapter(payloadClass).toJson(payload)
        val prefer = if (upsert) {
            "resolution=merge-duplicates,return=representation"
        } else {
            "return=representation"
        }
        val request = baseRequestBuilder(url)
            .addHeader("Prefer", prefer)
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()
        return executeString(request)
    }

    suspend fun patch(
        table: String,
        queryParams: Map<String, String>,
        fields: Map<String, Any?>,
    ): Result<String> {
        val url = buildRestUrl(table, queryParams)
            ?: return Result.failure(SupabaseNotConfiguredException())
        val request = baseRequestBuilder(url)
            .addHeader("Prefer", "return=representation")
            .patch(mapToJson(fields).toRequestBody(jsonMediaType))
            .build()
        return executeString(request)
    }

    suspend fun delete(
        table: String,
        queryParams: Map<String, String>,
    ): Result<Unit> {
        val url = buildRestUrl(table, queryParams)
            ?: return Result.failure(SupabaseNotConfiguredException())
        val request = baseRequestBuilder(url)
            .delete()
            .build()
        return executeString(request).map { Unit }
    }

    // ---- Storage endpoints ----

    suspend fun uploadBytes(
        objectPath: String,
        bytes: ByteArray,
        contentType: String,
        bucket: String = config.supabaseStorageBucket,
        upsert: Boolean = true,
    ): Result<String> {
        if (!isConfigured) return Result.failure(SupabaseNotConfiguredException())
        val cleanPath = objectPath.trimStart('/')
        val url = "${config.storageBaseUrl}/object/$bucket/$cleanPath"
        val request = baseRequestBuilder(url)
            .addHeader("x-upsert", upsert.toString())
            .post(bytes.toRequestBody(contentType.toMediaType()))
            .build()
        return executeString(request).map {
            config.publicStorageUrl(cleanPath, bucket)
        }
    }

    // ---- Helpers ----

    private suspend fun postJsonObject(
        url: String,
        bodyJson: String,
        includeBearerIfAvailable: Boolean = true,
    ): Result<String> {
        if (!isConfigured) return Result.failure(SupabaseNotConfiguredException())
        val request = baseRequestBuilder(
            url = url,
            bearerOverride = if (includeBearerIfAvailable) accessTokenProvider() else null,
            forceAnonBearer = !includeBearerIfAvailable,
        )
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()
        return executeString(request)
    }

    private fun buildRestUrl(table: String, queryParams: Map<String, String>): String? {
        if (!isConfigured) return null
        val parsed = "${config.restBaseUrl}/$table".toHttpUrlOrNull() ?: return null
        val builder = parsed.newBuilder()
        queryParams.forEach { (key, value) ->
            builder.addQueryParameter(key, value)
        }
        return builder.build().toString()
    }

    private fun baseRequestBuilder(
        url: String,
        bearerOverride: String? = accessTokenProvider(),
        forceAnonBearer: Boolean = false,
    ): Request.Builder {
        val token = if (forceAnonBearer) {
            config.supabaseAnonKey
        } else {
            bearerOverride?.takeIf { it.isNotBlank() } ?: config.supabaseAnonKey
        }
        return Request.Builder()
            .url(url)
            .addHeader("apikey", config.supabaseAnonKey)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/json")
    }

    private fun mapToJson(map: Map<String, Any?>): String {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        return moshi.adapter<Map<String, Any?>>(type).toJson(map)
    }

    private suspend fun executeString(request: Request): Result<String> {
        if (!isConfigured) return Result.failure(SupabaseNotConfiguredException())
        return suspendCancellableCoroutine { cont ->
            val call = okHttpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) {
                            cont.resume(Result.failure(e))
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            val bodyText = res.body?.string().orEmpty()
                            if (res.isSuccessful) {
                                cont.resume(Result.success(bodyText))
                            } else {
                                cont.resume(
                                    Result.failure(
                                        SupabaseHttpException(
                                            statusCode = res.code,
                                            errorBody = bodyText,
                                        ),
                                    ),
                                )
                            }
                        }
                    }
                },
            )
        }
    }

    companion object {
        @Volatile
        private var instance: SupabaseClientProvider? = null

        fun getInstance(accessTokenProvider: () -> String? = { null }): SupabaseClientProvider {
            return instance ?: synchronized(this) {
                instance ?: SupabaseClientProvider(accessTokenProvider = accessTokenProvider)
                    .also { instance = it }
            }
        }
    }
}
