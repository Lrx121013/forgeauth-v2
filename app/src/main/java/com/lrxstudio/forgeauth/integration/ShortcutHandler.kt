package com.lrxstudio.forgeauth.integration

import android.content.Intent

/** 桌面长按捷径路由（扫码/搜索/锁定，§8）：MainActivity 解析 action 后转给 UI。 */
object ShortcutHandler {
    const val ACTION_SCAN = "com.lrxstudio.forgeauth.SCAN"
    const val ACTION_SEARCH = "com.lrxstudio.forgeauth.SEARCH"
    const val ACTION_LOCK = "com.lrxstudio.forgeauth.LOCK"

    /** @return "scan" | "search" | "lock" | null */
    fun route(intent: Intent?): String? = when (intent?.action) {
        ACTION_SCAN -> "scan"
        ACTION_SEARCH -> "search"
        ACTION_LOCK -> "lock"
        else -> null
    }
}
