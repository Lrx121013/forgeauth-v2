package com.lrxstudio.forgeauth.data.cloud

import com.lrxstudio.forgeauth.BuildConfig

/**
 * 云配置（源文档 §9 / spec D-13）：URL+key 来自 BuildConfig（CI secrets 注入），
 * 默认空串 → 云模块惰性禁用。⚠️ §13-10：service_role key 绝不出现于客户端代码。
 */
object SupabaseConfig {

    val baseUrl: String get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    val anonKey: String get() = BuildConfig.SUPABASE_ANON_KEY

    /** 未配置 = 整体禁用（§9.3）。 */
    val configured: Boolean get() = baseUrl.startsWith("https://") && anonKey.isNotBlank()

    val authUrl: String get() = "$baseUrl/auth/v1"
    val restUrl: String get() = "$baseUrl/rest/v1"
}
