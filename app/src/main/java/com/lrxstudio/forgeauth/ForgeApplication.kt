package com.lrxstudio.forgeauth

import android.app.Application

/** 骨架：里程碑③起按 §2.2 固定顺序装 CrashReporter → VaultDI → AppBridge → CloudDI。 */
class ForgeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
