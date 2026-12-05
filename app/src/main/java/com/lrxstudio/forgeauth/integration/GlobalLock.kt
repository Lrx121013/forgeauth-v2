package com.lrxstudio.forgeauth.integration

import com.lrxstudio.forgeauth.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 全局锁标记（源文档 §5.2）：内存 StateFlow + DataStore `forge_lock` 持久化，冷启动也锁。
 * 磁贴 / 捷径 / App 退后台均可触发 lock()。
 */
object GlobalLock {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _locked = MutableStateFlow(true)          // 默认锁（§5.2 冷启动也锁）
    val state: StateFlow<Boolean> = _locked.asStateFlow()

    /** SettingsStore.locked 流接入点（VaultDI.init 后调用一次）。 */
    fun bind(settings: SettingsStore) {
        scope.launch { settings.locked.collect { _locked.value = it } }
    }

    fun lock() {
        _locked.value = true
        scope.launch { runCatching { boundSettings?.setLocked(true) } }
    }

    fun unlock() {
        _locked.value = false
        scope.launch { runCatching { boundSettings?.setLocked(false) } }
    }

    @Volatile
    var boundSettings: SettingsStore? = null
}
