package com.lrxstudio.forgeauth.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lrxstudio.forgeauth.core.ImportResult
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.core.VaultData
import com.lrxstudio.forgeauth.core.VaultGroup
import com.lrxstudio.forgeauth.data.PinLock
import com.lrxstudio.forgeauth.data.SettingsStore
import com.lrxstudio.forgeauth.data.VaultDI
import com.lrxstudio.forgeauth.data.WidgetMode
import com.lrxstudio.forgeauth.integration.ClipboardGuardService
import com.lrxstudio.forgeauth.integration.GlobalLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 单一 VM + 数据类快照流（spec A-03：规避 §13-8 combine 五参上限）。
 * 伪装模式（fakeView）只改 UI 投影，不动落盘数据。
 */
class ForgeViewModel : ViewModel() {

    enum class Phase { LOADING, LOCKED, WIZARD, HOME }

    data class UiSnapshot(
        val vault: VaultData = VaultData(),
        val settings: SettingsUi = SettingsUi(),
        val locked: Boolean = true,
        /** 假 PIN 进入的视图：账目仅显示 decoyVisible=true 的条目 */
        val fakeView: Boolean = false,
        val query: String = "",
        val selected: Set<String> = emptySet(),
        val cooldownMs: Long = 0L,
        val failCount: Int = 0,
    )

    data class SettingsUi(
        val maskCodes: Boolean = true,
        val revealOnTap: Boolean = false,
        val autoCopy: Boolean = true,
        val clipboardTimeout: Int = 60,
        val decoyEnabled: Boolean = false,
        val pinMode: String = "reset",
        val widgetMode: WidgetMode = WidgetMode.PLAIN,
        val biometricEnabled: Boolean = false,
        val wizardDone: Boolean = false,
        val perAccountLockDefault: Boolean = false,
    )

    private val repo get() = VaultDI.repo
    private val settings get() = VaultDI.settings

    private val _snapshot = MutableStateFlow(UiSnapshot())
    val snapshot: StateFlow<UiSnapshot> = _snapshot.asStateFlow()

    val codeEngine = CodeEngine()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        // 三路合流 → 单快照（combine 恰用 3 ≤5，§13-8）
        viewModelScope.launch {
            combine(repo.observe(), lockFlow(), settingsPulse()) { v, lk, su ->
                _snapshot.value.copy(
                    vault = v ?: VaultData(), locked = lk, settings = su,
                ).also { snap ->
                    _snapshot.value = snap
                    if (!lk) codeEngine.refresh(snap.vault.accounts)
                }
            }.collect { }
        }
        // 秒级 ticker：刷新码与倒计时
        viewModelScope.launch {
            while (true) {
                val s = _snapshot.value
                if (!s.locked) codeEngine.refresh(s.vault.accounts)
                delay(1000)
            }
        }
    }

    private fun lockFlow() = GlobalLock.state
    private fun settingsPulse() = combine(settings.maskCodes, settings.clipboardTimeout, settings.decoyEnabled) { m, c, d ->
        SettingsUi(maskCodes = m, clipboardTimeout = c, decoyEnabled = d)
    }.combine(combine(settings.autoCopy, settings.widgetMode, settings.biometricEnabled) { a, w, b -> Triple(a, w, b) }) { base, t ->
        base.copy(autoCopy = t.first, widgetMode = t.second, biometricEnabled = t.third)
    }.combine(combine(settings.wizardDone, settings.perAccountLockDefault, settings.pinMode) { w, p, pm ->
        Triple(w, p, pm)
    }) { base, t -> base.copy(wizardDone = t.first, perAccountLockDefault = t.second, pinMode = t.third) }

    // ---- 锁 ----

    fun submitPin(pin: String, onResult: (com.lrxstudio.forgeauth.core.PinOutcome) -> Unit) {
        viewModelScope.launch {
            val out = VaultDI.lock.verifyPin(pin)
            when (out) {
                com.lrxstudio.forgeauth.core.PinOutcome.REAL -> {
                    VaultDI.lock.resetFailureState()
                    _snapshot.value = _snapshot.value.copy(fakeView = false, failCount = 0, cooldownMs = 0)
                    GlobalLock.unlock()
                }
                com.lrxstudio.forgeauth.core.PinOutcome.FAKE -> {
                    VaultDI.lock.resetFailureState()
                    _snapshot.value = _snapshot.value.copy(fakeView = true, failCount = 0, cooldownMs = 0)
                    GlobalLock.unlock()   // 同一锁屏零露馅差异（§5.2）
                }
                com.lrxstudio.forgeauth.core.PinOutcome.WRONG -> {
                    VaultDI.lock.recordFailure()
                    _snapshot.value = _snapshot.value.copy(
                        failCount = (_snapshot.value.failCount + 1),
                        cooldownMs = VaultDI.lock.cooldownRemainingMs())
                }
            }
            onResult(out)
        }
    }

    fun setInitialPins(real: String, fake: String?) {
        viewModelScope.launch {
            (VaultDI.lock as PinLock).setPins(real, fake)
            GlobalLock.unlock()
        }
    }

    fun refreshCooldown() = viewModelScope.launch {
        _snapshot.value = _snapshot.value.copy(cooldownMs = VaultDI.lock.cooldownRemainingMs())
    }

    // ---- 账目 CRUD ----

    fun upsert(account: OtpAccount) = viewModelScope.launch {
        val cur = repo.load() ?: VaultData()
        val exists = cur.accounts.any { it.id == account.id }
        val nextOrder = (cur.accounts.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val list = if (exists) cur.accounts.map { if (it.id == account.id) account else it }
        else cur.accounts + account.copy(sortOrder = account.sortOrder.takeIf { exists || account.sortOrder != 0 } ?: nextOrder)
        repo.save(cur.copy(accounts = list))
    }

    fun softDelete(ids: Set<String>) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        val now = System.currentTimeMillis()
        repo.save(cur.copy(accounts = cur.accounts.map { if (it.id in ids) it.copy(deletedAt = now) else it }))
    }

    fun restore(id: String) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        repo.save(cur.copy(accounts = cur.accounts.map { if (it.id == id) it.copy(deletedAt = 0L) else it }))
    }

    fun purgeForever(id: String) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        repo.save(cur.copy(accounts = cur.accounts.filterNot { it.id == id }))
    }

    /** 回收站 30 天到期清理（启动时调用一次即可）。 */
    fun sweepExpiredTrash() = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        val cutoff = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
        val kept = cur.accounts.filterNot { it.deletedAt in 1 until cutoff }
        if (kept.size != cur.accounts.size) repo.save(cur.copy(accounts = kept))
    }

    fun reorder(movedId: String, toIndex: Int) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        val live = cur.accounts.filter { it.deletedAt == 0L }.sortedBy { it.sortOrder }.toMutableList()
        val idx = live.indexOfFirst { it.id == movedId }
        if (idx < 0) return@launch
        val item = live.removeAt(idx); live.add(toIndex.coerceIn(0, live.size), item)
        val reindexed = live.mapIndexed { i, a -> a.copy(sortOrder = i) }
        val trashed = cur.accounts.filter { it.deletedAt != 0L }
        repo.save(cur.copy(accounts = reindexed + trashed))
    }

    fun togglePin(id: String) = mutate(id) { it.copy(pinned = !it.pinned) }
    fun patch(id: String, f: (OtpAccount) -> OtpAccount) = mutate(id, f)

    private fun mutate(id: String, f: (OtpAccount) -> OtpAccount) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        repo.save(cur.copy(accounts = cur.accounts.map { if (it.id == id) f(it) else it }))
    }

    // ---- 分组 ----

    fun addGroup(name: String) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        val g = VaultGroup(java.util.UUID.randomUUID().toString(), name,
            (cur.groups.maxOfOrNull { it.order } ?: -1) + 1)
        repo.save(cur.copy(groups = cur.groups + g))
    }

    fun removeGroup(id: String) = viewModelScope.launch {
        val cur = repo.load() ?: return@launch
        repo.save(cur.copy(
            groups = cur.groups.filterNot { it.id == id },
            accounts = cur.accounts.map { if (it.groupId == id) it.copy(groupId = "") else it }))
    }

    // ---- 使用统计 / 复制 ----

    fun copyCode(context: android.content.Context, a: OtpAccount) = viewModelScope.launch {
        val snap = codeEngine.current(a) ?: return@launch
        ClipboardGuardService.copyCode(context, a.label, snap.code, _snapshot.value.settings.clipboardTimeout)
        val cur = repo.load() ?: return@launch
        repo.save(cur.copy(accounts = cur.accounts.map {
            if (it.id == a.id) it.copy(copyCount = it.copyCount + 1, lastUsedAt = System.currentTimeMillis()) else it
        }))
    }

    fun stepHotp(a: OtpAccount) = patch(a.id) { codeEngine.stepHotp(it) }

    // ---- 多选 ----

    fun select(id: String, on: Boolean) {
        val s = _snapshot.value.selected.toMutableSet()
        if (on) s.add(id) else s.remove(id)
        _snapshot.value = _snapshot.value.copy(selected = s)
    }

    fun clearSelection() { _snapshot.value = _snapshot.value.copy(selected = emptySet()) }

    fun setSearch(q: String) { _snapshot.value = _snapshot.value.copy(query = q) }

    // ---- 导入导出结果 ----

    fun applyImport(result: ImportResult) = viewModelScope.launch {
        repo.save(result.vault)
        _events.emit("import_done:${result.added}:${result.skipped}")
    }

    // ---- 设置直通 ----

    fun setMaskCodes(v: Boolean) = viewModelScope.launch { settings.setMaskCodes(v) }
    fun setRevealOnTap(v: Boolean) = viewModelScope.launch { settings.setRevealOnTap(v) }
    fun setAutoCopy(v: Boolean) = viewModelScope.launch { settings.setAutoCopy(v) }
    fun setClipboardTimeout(v: Int) = viewModelScope.launch { settings.setClipboardTimeout(v) }
    fun setFlagSecure(v: Boolean) = viewModelScope.launch { settings.setFlagSecure(v) }
    fun setDecoyEnabled(v: Boolean) = viewModelScope.launch { settings.setDecoyEnabled(v) }
    fun setPinMode(v: String) = viewModelScope.launch { settings.setPinMode(v) }
    fun setWidgetMode(v: WidgetMode) = viewModelScope.launch { settings.setWidgetMode(v) }
    fun setBiometric(v: Boolean) = viewModelScope.launch { settings.setBiometricEnabled(v) }
    fun setWizardDone() = viewModelScope.launch { settings.setWizardDone(true) }
    fun setPerAccountDefault(v: Boolean) = viewModelScope.launch { settings.setPerAccountLockDefault(v) }

    // ---- 云桥接（端到端红线：v1 = vault.json 密文原文 base64，服务器零明文）----

    suspend fun repoLoad(): VaultData? = repo.load()

    /** 把当前库落盘并返回其磁盘密文的 base64（即 vault.json 原文）。 */
    suspend fun encryptForCloud(data: VaultData): String {
        repo.save(data)
        val cipherBytes = java.io.File(ForgeVMHolder.filesDir, "vault.json").readBytes()
        return android.util.Base64.encodeToString(cipherBytes, android.util.Base64.NO_WRAP)
    }

    /** pull 回来的密文：本机 DEK 解密合并落盘；失败返回 false。 */
    suspend fun applyCloudCipher(b64: String): Boolean {
        val dek = repo.currentDek() ?: return false
        val remote = try {
            val plain = com.lrxstudio.forgeauth.core.Crypto.aesGcmDecrypt(dek, android.util.Base64.decode(b64, android.util.Base64.NO_WRAP))
            kotlinx.serialization.json.Json.decodeFromString<VaultData>(plain.decodeToString())
        } catch (_: Exception) { return false }
        val local = repo.load() ?: return false
        val merged = com.lrxstudio.forgeauth.core.Backup.merge(remote, local.accounts).vault
        repo.save(merged)
        return true
    }


    /** 向导语言步：0=跟随系统 1=zh 2=en（§5.3 langOverride）。 */
    fun setLangFromWizard(idx: Int) = viewModelScope.launch {
        settings.setLangOverride(when (idx) { 1 -> "zh"; 2 -> "en"; else -> "" })
    }
    fun finishWizard(pinReal: String, pinFake: String?, bio: Boolean) {
        setInitialPins(pinReal, pinFake)
        viewModelScope.launch { settings.setBiometricEnabled(bio); settings.setWizardDone(true) }
    }

    /** 助记词导出（§5.1）：生成 16B 熵 → 12 词，并把 wMn 写进信封、pinMode=mnemonic。 */
    suspend fun exportMnemonic(): Pair<String, Boolean> {
        val entropy = com.lrxstudio.forgeauth.core.Crypto.randomBytes(16)
        val words = com.lrxstudio.forgeauth.core.Mnemonic.ENGLISH.toMnemonic(entropy)
        val ok = repo.setMnemonicCopy(true, words)
        if (ok) settings.setPinMode("mnemonic")
        return words to ok
    }

    suspend fun disableMnemonic() {
        repo.setMnemonicCopy(false)
        settings.setPinMode("reset")
    }

    /** 恢复模式登录委派（锁屏「用助记词恢复」入口）。 */
    fun recover(words: String, onResult: (com.lrxstudio.forgeauth.core.MnemonicRecovery) -> Unit) =
        viewModelScope.launch { onResult(VaultDI.lock.recoverWithMnemonic(words)) }

    companion object {
        const val TRASH_DAYS = 30L
    }
}

/** Application 注入的文件目录持有器（云 push 读密文原文用）。 */
object ForgeVMHolder {
    @Volatile var filesDir: java.io.File = java.io.File("/tmp")
}
