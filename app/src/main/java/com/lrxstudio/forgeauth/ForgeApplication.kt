package com.lrxstudio.forgeauth

import android.app.Application
import com.lrxstudio.forgeauth.data.VaultDI
import com.lrxstudio.forgeauth.data.cloud.CloudDI
import com.lrxstudio.forgeauth.integration.CrashReporter
import com.lrxstudio.forgeauth.ui.state.AppBridge

/**
 * 启动顺序固定（源文档 §2.2）：
 * CrashReporter.install → VaultDI.init → AppBridge.attach → CloudDI.init。
 */
class ForgeApplication : Application() {
    override fun onCreate() {
        CrashReporter.install(this)          // 第一行（§8）
        super.onCreate()
        VaultDI.init(this)
        AppBridge.attach(this)
        CloudDI.init(this)
    }
}
