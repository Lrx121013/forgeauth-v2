package com.lrxstudio.forgeauth.integration

import android.view.Window
import android.view.WindowManager

/** 防截屏/录屏（源文档 §5.2）：FLAG_SECURE 全局开关，关闭入口在设置页且带警告。 */
object Dlp {
    fun apply(window: Window, enabled: Boolean) {
        if (enabled) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
