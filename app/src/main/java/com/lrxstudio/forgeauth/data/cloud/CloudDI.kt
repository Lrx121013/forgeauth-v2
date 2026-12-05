package com.lrxstudio.forgeauth.data.cloud

import android.content.Context
import kotlinx.coroutines.flow.first

/**
 * 云组合根（Application.onCreate 末位，§2.2 固定顺序）。
 * 未配置时全部惰性禁用：入口可进、按钮置灰、指向教程（§9.3）。
 */
object CloudDI {

    lateinit var prefs: CloudPrefs
        private set
    lateinit var http: SupabaseHttp
        private set
    lateinit var auth: GoTrueAuth
        private set
    lateinit var sync: SupabaseSyncProvider
        private set

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            prefs = CloudPrefs(app)
            http = SupabaseHttp({ endpoint() })
            auth = GoTrueAuth(http, prefs)
            sync = SupabaseSyncProvider(http, auth)
            initialized = true
        }
    }

    /** BuildConfig 默认 + 运行时覆盖的合并端点（覆盖为空则回 BuildConfig）。 */
    private fun endpoint(): Pair<String, String> {
        if (!initialized) return SupabaseConfig.baseUrl to SupabaseConfig.anonKey
        val p = prefs
        return runCatching {
            kotlinx.coroutines.runBlocking {
                val url = p.effectiveUrl.first()
                val key = p.effectiveKey.first()
                url to key
            }
        }.getOrDefault(SupabaseConfig.baseUrl to SupabaseConfig.anonKey)
    }

    /** 惰性禁用总闸。 */
    val enabled: Boolean get() {
        val (u, k) = endpoint()
        return u.startsWith("https://") && k.isNotBlank()
    }
}
