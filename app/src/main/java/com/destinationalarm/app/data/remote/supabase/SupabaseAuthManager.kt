package com.destinationalarm.app.data.remote.supabase

import android.content.Context
import com.destinationalarm.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class AnonymousSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val expiresAtEpochSec: Long,
)

/**
 * Manages passwordless Supabase Anonymous Auth tokens stored privately on-device.
 * No email, phone number, or personally identifiable account fields are ever collected or transmitted.
 */
@Singleton
class SupabaseAuthManager
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val okHttpClient: OkHttpClient,
    ) {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        private val authMutex = Mutex()

        val baseUrl: String
            get() = BuildConfig.SUPABASE_URL.trimEnd('/')

        val anonKey: String
            get() = BuildConfig.SUPABASE_ANON_KEY

        fun isConfigured(): Boolean = baseUrl.isNotBlank() && anonKey.isNotBlank()

        fun clearSession() {
            prefs.edit().clear().apply()
        }

        suspend fun getOrCreateAnonymousSession(): AnonymousSession? {
            if (!isConfigured()) return null
            return authMutex.withLock {
                val nowSec = System.currentTimeMillis() / 1000L
                val existing = loadSession()
                if (existing != null && existing.expiresAtEpochSec > nowSec + 60L) {
                    return@withLock existing
                }

                if (existing != null && existing.refreshToken.isNotBlank()) {
                    val refreshed = refreshSessionLocked(existing.refreshToken)
                    if (refreshed != null) {
                        saveSession(refreshed)
                        return@withLock refreshed
                    }
                    clearSession()
                }

                val signedUp = signUpAnonymouslyLocked()
                if (signedUp != null) {
                    saveSession(signedUp)
                }
                signedUp
            }
        }

        private suspend fun signUpAnonymouslyLocked(): AnonymousSession? =
            withContext(Dispatchers.IO) {
                val url = "$baseUrl/auth/v1/signup"
                val body = "{}".toRequestBody(JSON_MEDIA_TYPE)
                val request =
                    Request.Builder()
                        .url(url)
                        .post(body)
                        .header("apikey", anonKey)
                        .header("Content-Type", "application/json")
                        .build()

                executeAuthRequest(request)
            }

        private suspend fun refreshSessionLocked(refreshToken: String): AnonymousSession? =
            withContext(Dispatchers.IO) {
                val url = "$baseUrl/auth/v1/token?grant_type=refresh_token"
                val payload = JSONObject().put("refresh_token", refreshToken).toString()
                val request =
                    Request.Builder()
                        .url(url)
                        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                        .header("apikey", anonKey)
                        .header("Content-Type", "application/json")
                        .build()

                executeAuthRequest(request)
            }

        private fun executeAuthRequest(request: Request): AnonymousSession? =
            runCatching {
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val raw = response.body?.string().orEmpty()
                    val json = JSONObject(raw)
                    val access = json.optString("access_token", "")
                    val refresh = json.optString("refresh_token", "")
                    val expiresIn = json.optLong("expires_in", 3600L)
                    val userId =
                        json.optJSONObject("user")?.optString("id", "").orEmpty()
                    if (access.isBlank() || userId.isBlank()) {
                        null
                    } else {
                        AnonymousSession(
                            accessToken = access,
                            refreshToken = refresh,
                            userId = userId,
                            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn,
                        )
                    }
                }
            }.getOrNull()

        private fun loadSession(): AnonymousSession? {
            val access = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
            val refresh = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty()
            val userId = prefs.getString(KEY_USER_ID, null) ?: return null
            val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
            return AnonymousSession(access, refresh, userId, expiresAt)
        }

        private fun saveSession(session: AnonymousSession) {
            prefs.edit()
                .putString(KEY_ACCESS_TOKEN, session.accessToken)
                .putString(KEY_REFRESH_TOKEN, session.refreshToken)
                .putString(KEY_USER_ID, session.userId)
                .putLong(KEY_EXPIRES_AT, session.expiresAtEpochSec)
                .apply()
        }

        companion object {
            private const val PREFS_NAME = "supabase_anon_auth"
            private const val KEY_ACCESS_TOKEN = "access_token"
            private const val KEY_REFRESH_TOKEN = "refresh_token"
            private const val KEY_USER_ID = "user_id"
            private const val KEY_EXPIRES_AT = "expires_at_epoch_sec"
            private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        }
    }
