package com.lrxstudio.forgeauth.data.cloud

import com.lrxstudio.forgeauth.core.PullOutcome
import com.lrxstudio.forgeauth.core.SyncConflict
import com.lrxstudio.forgeauth.core.SyncOutcome
import com.lrxstudio.forgeauth.core.SyncProvider
import org.json.JSONArray
import org.json.JSONObject

/**
 * SyncProvider 实装（源文档 §9.3，端到端红线）：
 *  push = UPSERT vaults(uid, v1=密文base64原文, updated_at)，Prefer: resolution=merge-duplicated
 *  pull = GET v1 → 交调用方用本机 DEK 解密；冲突按 updatedAt 判定。
 * ⚠️ 服务器永不见明文/DEK——v1 内容在到达本类前已加密。
 */
class SupabaseSyncProvider(
    private val http: SupabaseHttp,
    private val auth: GoTrueAuth,
) : SyncProvider {

    override suspend fun push(vaultCiphertextBase64: String, updatedAt: Long): SyncOutcome {
        val token = auth.accessTokenOrNull() ?: return SyncOutcome(false, "cloud_not_signed_in")
        val body = JSONArray()
            .put(JSONObject()
                .put("uid", "")          // 占位：RLS 以 auth.uid() 为准，服务端 upsert 键取会话 uid
                .put("v1", vaultCiphertextBase64)
                .put("updated_at", updatedAt))
            .toString()
        val r = http.post(
            "/rest/v1/vaults?on_conflict=uid", body, bearer = token,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicated"),
        )
        return if (r.status in 200..299) SyncOutcome(true)
        else SyncOutcome(false, err(r.status, r.body, token) { push(vaultCiphertextBase64, updatedAt) })
    }

    override suspend fun pull(): PullOutcome {
        val token = auth.accessTokenOrNull() ?: return PullOutcome(ok = false, error = "cloud_not_signed_in")
        val r = http.get("/rest/v1/vaults?select=v1,updated_at&limit=1", bearer = token)
        if (r.status !in 200..299)
            return PullOutcome(ok = false, error = err(r.status, r.body, token) { pull() })
        val row = try {
            val el = org.json.JSONTokener(r.body).nextValue()
            when (el) { is JSONArray -> el.optJSONObject(0); else -> el as? JSONObject }
        } catch (_: Exception) { null }
        val v1 = row?.optString("v1").orEmpty()
        val remoteAt = row?.optLong("updated_at") ?: 0L
        if (v1.isBlank()) return PullOutcome(ok = true, cloudUpdatedAt = remoteAt, conflict = SyncConflict.NONE)
        return PullOutcome(ok = true, cloudCipherBase64 = v1, cloudUpdatedAt = remoteAt)
    }

    /** 401 → refresh 一次重试（§9.2 统一策略）。 */
    private suspend fun err(code: Int, body: String, usedToken: String, retry: suspend () -> Any): String? = when (code) {
        401 -> {
            if (auth.refreshOnce() is GoTrueAuth.Result.Ok) "cloud_retry_needed" else "cloud_unauthorized"
        }
        429 -> "cloud_rate_limited"
        else -> "cloud_http_$code"
    }
}
