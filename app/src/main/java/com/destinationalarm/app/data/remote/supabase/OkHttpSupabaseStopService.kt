package com.destinationalarm.app.data.remote.supabase

import com.destinationalarm.app.domain.community.BoundingBox
import com.destinationalarm.app.domain.community.CommunityStop
import com.destinationalarm.app.domain.community.CommunityStopStatus
import com.destinationalarm.app.domain.community.StopReportReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OkHttpSupabaseStopService
    @Inject
    constructor(
        private val okHttpClient: OkHttpClient,
        private val authManager: SupabaseAuthManager,
    ) : SupabaseStopService {
        override fun isConfigured(): Boolean = authManager.isConfigured()

        override suspend fun fetchStopsInBbox(
            bbox: BoundingBox,
            sinceUpdatedAtIso: String?,
            includePending: Boolean,
        ): Result<List<CommunityStop>> =
            withContext(Dispatchers.IO) {
                runCatching {
                    requireConfigured()
                    val session = authManager.getOrCreateAnonymousSession()
                    val bearer = session?.accessToken ?: authManager.anonKey
                    val payload =
                        JSONObject().apply {
                            put("min_lng", bbox.minLng)
                            put("min_lat", bbox.minLat)
                            put("max_lng", bbox.maxLng)
                            put("max_lat", bbox.maxLat)
                            if (!sinceUpdatedAtIso.isNullOrBlank()) {
                                put("since_updated_at", sinceUpdatedAtIso)
                            }
                            put("include_pending", includePending && session != null)
                        }

                    val request =
                        Request.Builder()
                            .url("${authManager.baseUrl}/rest/v1/rpc/stops_in_bbox")
                            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                            .header("apikey", authManager.anonKey)
                            .header("Authorization", "Bearer $bearer")
                            .header("Content-Type", "application/json")
                            .build()

                    okHttpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw mapHttpError(response.code, raw)
                        }
                        parseStopsArray(raw)
                    }
                }
            }

        override suspend fun submitStop(
            nameBn: String,
            nameEn: String,
            latitude: Double,
            longitude: Double,
        ): Result<CommunityStop> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session = requireSession()
                    val payload =
                        JSONObject().apply {
                            put("p_name_bn", nameBn.trim())
                            put("p_name_en", nameEn.trim())
                            put("p_lat", latitude)
                            put("p_lng", longitude)
                        }

                    val request =
                        Request.Builder()
                            .url("${authManager.baseUrl}/rest/v1/rpc/submit_community_stop")
                            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                            .header("apikey", authManager.anonKey)
                            .header("Authorization", "Bearer ${session.accessToken}")
                            .header("Content-Type", "application/json")
                            .build()

                    okHttpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw mapHttpError(response.code, raw)
                        }
                        val list = parseStopsArray(raw)
                        list.firstOrNull()?.copy(userVote = 1)
                            ?: error("Supabase returned empty stop row on submission")
                    }
                }
            }

        override suspend fun upsertConfirmation(
            stopId: String,
            vote: Int,
        ): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session = requireSession()
                    val clampedVote = if (vote >= 0) 1 else -1
                    val payload =
                        JSONObject().apply {
                            put("stop_id", stopId)
                            put("user_id", session.userId)
                            put("vote", clampedVote)
                        }

                    val request =
                        Request.Builder()
                            .url("${authManager.baseUrl}/rest/v1/stop_confirmations?on_conflict=stop_id,user_id")
                            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                            .header("apikey", authManager.anonKey)
                            .header("Authorization", "Bearer ${session.accessToken}")
                            .header("Prefer", "resolution=merge-duplicates,return=minimal")
                            .header("Content-Type", "application/json")
                            .build()

                    okHttpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw mapHttpError(response.code, raw)
                        }
                    }
                }
            }

        override suspend fun submitReport(
            stopId: String,
            reason: StopReportReason,
        ): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session = requireSession()
                    val payload =
                        JSONObject().apply {
                            put("stop_id", stopId)
                            put("user_id", session.userId)
                            put("reason", reason.wireValue)
                        }

                    val request =
                        Request.Builder()
                            .url("${authManager.baseUrl}/rest/v1/reports?on_conflict=stop_id,user_id")
                            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                            .header("apikey", authManager.anonKey)
                            .header("Authorization", "Bearer ${session.accessToken}")
                            .header("Prefer", "resolution=ignore-duplicates,return=minimal")
                            .header("Content-Type", "application/json")
                            .build()

                    okHttpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw mapHttpError(response.code, raw)
                        }
                    }
                }
            }

        override suspend fun fetchContributionCount(): Result<Int> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session = requireSession()
                    val request =
                        Request.Builder()
                            .url("${authManager.baseUrl}/rest/v1/rpc/get_my_contribution_stats")
                            .post("{}".toRequestBody(JSON_MEDIA_TYPE))
                            .header("apikey", authManager.anonKey)
                            .header("Authorization", "Bearer ${session.accessToken}")
                            .header("Content-Type", "application/json")
                            .build()

                    okHttpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw mapHttpError(response.code, raw)
                        }
                        val arr = JSONArray(raw)
                        if (arr.length() == 0) {
                            0
                        } else {
                            val obj = arr.getJSONObject(0)
                            obj.optInt("stops_submitted", 0) +
                                obj.optInt("confirmations_cast", 0) +
                                obj.optInt("reports_filed", 0)
                        }
                    }
                }
            }

        private fun requireConfigured() {
            if (!isConfigured()) {
                throw SupabaseHttpException(
                    statusCode = 0,
                    message = "Supabase URL or anon key is not configured.",
                    isPermanentRejection = false,
                )
            }
        }

        private suspend fun requireSession(): AnonymousSession {
            requireConfigured()
            return authManager.getOrCreateAnonymousSession()
                ?: throw SupabaseHttpException(
                    statusCode = 401,
                    message = "Unable to authenticate anonymously with Supabase.",
                )
        }

        private fun parseStopsArray(raw: String): List<CommunityStop> {
            val array = JSONArray(raw)
            val result = ArrayList<CommunityStop>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result +=
                    CommunityStop(
                        id = obj.getString("id"),
                        nameBn = obj.optString("name_bn", ""),
                        nameEn = obj.optString("name_en", ""),
                        latitude = obj.getDouble("lat"),
                        longitude = obj.getDouble("lng"),
                        status = CommunityStopStatus.fromRemote(obj.optString("status", "pending")),
                        confirmCount = obj.optInt("confirm_count", 0),
                        reportCount = obj.optInt("report_count", 0),
                        updatedAtIso = obj.optString("updated_at", ""),
                    )
            }
            return result
        }

        private fun mapHttpError(
            statusCode: Int,
            body: String,
        ): SupabaseHttpException {
            val isDup = body.contains("DUPLICATE_STOP", ignoreCase = true) || statusCode == 409
            val isRateLimited = body.contains("RATE_LIMIT_EXCEEDED", ignoreCase = true) || statusCode == 429
            val isPermanent =
                isDup ||
                    (statusCode in 400..499 && statusCode != 401 && statusCode != 408 && !isRateLimited)
            return SupabaseHttpException(
                statusCode = statusCode,
                message = body.ifBlank { "HTTP $statusCode" },
                isDuplicateError = isDup,
                isPermanentRejection = isPermanent,
            )
        }

        companion object {
            private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        }
    }
