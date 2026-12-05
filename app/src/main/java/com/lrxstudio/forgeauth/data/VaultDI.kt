package com.lrxstudio.forgeauth.data

import android.content.Context

/**
 * 组合根（源文档 §2.2）：属性式单例；未 init 访问抛 IllegalStateException。
 * Application.onCreate 顺序固定：CrashReporter.install → VaultDI.init → AppBridge.attach → CloudDI.init。
 */
object VaultDI {

    lateinit var repo: VaultFileStore
        private set
    lateinit var settings: SettingsStore
        private set
    lateinit var lock: PinLock
        private set
    lateinit var gateway: SafBackupGateway
        private set
    lateinit var keyProvider: AndroidKeystoreProvider
        private set

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            keyProvider = AndroidKeystoreProvider()
            repo = VaultFileStore(app, keyProvider)
            settings = SettingsStore(app)
            lock = PinLock(settings, repo)
            gateway = SafBackupGateway(app)
            initialized = true
        }
    }

    private fun requireInit() {
        check(initialized) { "VaultDI not initialized — call VaultDI.init in Application.onCreate" }
    }

    fun repoChecked(): VaultFileStore { requireInit(); return repo }
    fun settingsChecked(): SettingsStore { requireInit(); return settings }
    fun lockChecked(): PinLock { requireInit(); return lock }
    fun gatewayChecked(): SafBackupGateway { requireInit(); return gateway }
}
