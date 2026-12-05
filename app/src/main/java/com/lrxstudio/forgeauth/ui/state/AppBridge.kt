package com.lrxstudio.forgeauth.ui.state

import android.content.Context
import com.lrxstudio.forgeauth.data.VaultDI
import com.lrxstudio.forgeauth.integration.CrashReporter
import com.lrxstudio.forgeauth.integration.GlobalLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application/Activity 桥（§2.2 onCreate 顺序固定）：
 * CrashReporter.install → VaultDI.init → AppBridge.attach → CloudDI.init。
 */
object AppBridge {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun attach(context: Context) {
        ForgeVMHolder.filesDir = context.applicationContext.filesDir
        GlobalLock.bind(VaultDI.settings)
        // 退后台触发锁（§5.2：磁贴/捷径/退后台均可触发）
        ProcessLifecycleObserver.onBackground = { GlobalLock.lock() }
    }

    /** 解锁成功后统一动作：刷新 Widget（§8 updateAll）。 */
    fun onUnlocked(context: Context) {
        scope.launch {
            runCatching { com.lrxstudio.forgeauth.integration.ForgeWidget.refresh(context) }
        }
    }

    fun wipeEverything(context: Context) {
        VaultDI.repo.eraseAll()
        GlobalLock.lock()
    }
}

/** 进程级前后台观察（无 lifecycle 依赖的最小实现：Activity onStart/onStop 计数）。 */
object ProcessLifecycleObserver {
    private var started = 0
    var onBackground: (() -> Unit)? = null

    fun onStart() { started++ }
    fun onStop() {
        if (--started <= 0) { started = maxOf(started, 0); onBackground?.invoke() }
    }
}
