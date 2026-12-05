package com.lrxstudio.forgeauth.data.cloud

import kotlinx.coroutines.flow.first
import org.json.JSONObject

/**
 * GoTrue 认证流（源文档 §9.2），零 SDK：
 *   发码 POST /auth/v1/otp {email}
 *   验证 POST /auth/v1/verify {type:"email", token_string} → access/refresh
 *   刷新 POST /auth/v1/token?grant_type=refresh_token
 *   登出 POST /auth/v1/logout
 * 401 → refresh 一次重试（本层提供 ensureFresh）。
 */
class GoTrueAuth(
    private val http: SupabaseHttp,
    private val prefs: CloudPrefs,
) {

    sealed class Result {
        data object Ok : Result()
        data class Err(val message: String, val code: Int = -1) : Result()
    }

    suspend fun requestOtp(email: String): Result {
        val r = http.post("/auth/v1/otp", JSONObject().put("email", email).toString())
        return if (r.status in 200..299) Result.Ok
        else Result.Err(mapError(r.status, r.body), r.status)
    }

    /** 验证码登录；成功后 session 落盘。 */
    suspend fun verifyEmailOtp(token: String): Result {
        val body = JSONObject().put("type", "email").put("token_string", token).toString()
        val r = http.post("/auth/v1/verify", body)
        return if (r.status in 200..299) storeSession(r.body)
        else Result.Err(mapError(r.status, r.body), r.status)
    }

    suspend fun refreshOnce(): Result {
        val s = currentSession() ?: return Result.Err("cloud_no_session")
        if (s.refreshToken.isBlank()) return Result.Err("cloud_no_refresh")
        val r = http.post(
            "/auth/v1/token?grant_type=refresh_token",
            JSONObject().put("refresh_token", s.refreshToken).toString(),
            bearer = s.accessToken,
        )
        return if (r.status in 200..299) storeSession(r.body)
        else Result.Err(mapError(r.status, r.body), r.status)
    }

    /** 取一个可用 access token（临期自动刷新一次）。 */
    suspend fun accessTokenOrNull(): String? {
        val s = currentSession() ?: return null
        return if (!s.expired) s.accessToken else when (val r = refreshOnce()) {
            is Result.Ok -> currentSession()?.accessToken
            is Result.Err -> null
        }
    }

    suspend fun logout() {
        val s = currentSession()
        if (s != null) runCatching { http.post("/auth/v1/logout", "{}", bearer = s.accessToken) }
        prefs.saveSession(null)
    }

    private suspend fun storeSession(body: String): Result {
        val o = SupabaseHttp.obj(body) ?: return Result.Err("cloud_bad_json")
        val at = o.optString("access_token")
        if (at.isBlank()) return Result.Err("cloud_no_token")
        // expires_in 秒；id_token 忽略（本 App 不用 OIDC）
        val expSec = o.optLong("expires_in", 3600L)
        prefs.saveSession(CloudSession(at, o.optString("refresh_token"), System.currentTimeMillis() / 1000L + expSec))
        return Result.Ok
    }

    private fun mapError(code: Int, body: String): String = when (code) {
        401 -> "cloud_unauthorized"
        403 -> "cloud_forbidden"
        429 -> "cloud_rate_limited"      // Rate Limits 由控制台配置（§9.2）
        in 500..599 -> "cloud_server_error"
        else -> SupabaseHttp.obj(body)?.optString("error_description")?.takeIf { it.isNotBlank() }
            ?: "cloud_http_$code"
    }

    private suspend fun currentSession(): CloudSession? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { prefs.session.first() }.getOrNull()
        }
}
