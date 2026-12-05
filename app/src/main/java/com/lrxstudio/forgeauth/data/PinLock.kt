package com.lrxstudio.forgeauth.data

import com.lrxstudio.forgeauth.core.Crypto
import com.lrxstudio.forgeauth.core.LockPolicy
import com.lrxstudio.forgeauth.core.MnemonicRecovery
import com.lrxstudio.forgeauth.core.PinOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * LockPolicy 实装（源文档 §5.2）。
 * 真/假 PIN 各自 PBKDF2(600k, 16B salt)；verifyPin 必须走 Default 线程（主线程 = ANR）。
 * 冷却：5 次起 30s×2^(n-4)，10 次后仅重置入口。
 */
class PinLock(private val settings: SettingsStore, private val vault: VaultFileStore) : LockPolicy {

    override suspend fun verifyPin(pin: String): PinOutcome = withContext(Dispatchers.Default) {
        val prefs = settings.pinPrefs().first()
        val realHash = prefs[SettingsStore.Keys.realPin] ?: return@withContext PinOutcome.WRONG
        val realSalt = decode(prefs[SettingsStore.Keys.pinSaltReal]) ?: return@withContext PinOutcome.WRONG
        val candidate = Crypto.pbkdf2Sha256(pin, realSalt)
        if (Crypto.constantTimeEquals(candidate, decode(realHash) ?: return@withContext PinOutcome.WRONG)) {
            return@withContext PinOutcome.REAL
        }
        val fakeHash = prefs[SettingsStore.Keys.fakePin]
        val fakeSalt = prefs[SettingsStore.Keys.pinSaltFake]
        if (fakeHash != null && fakeSalt != null) {
            val f = Crypto.pbkdf2Sha256(pin, decode(fakeSalt) ?: return@withContext PinOutcome.WRONG)
            if (Crypto.constantTimeEquals(f, decode(fakeHash) ?: return@withContext PinOutcome.WRONG)) {
                return@withContext PinOutcome.FAKE
            }
        }
        PinOutcome.WRONG
    }

    /** 设置 PIN（向导/设置页用；hash+salt 存 hex）。 */
    suspend fun setPins(real: String?, fake: String?) = withContext(Dispatchers.Default) {
        val rh: String; val rs: String
        if (real != null) {
            val salt = Crypto.randomBytes(16)
            rh = hex(Crypto.pbkdf2Sha256(real, salt)); rs = hex(salt)
        } else {
            val prefs = settings.pinPrefs().first()
            rh = prefs[SettingsStore.Keys.realPin] ?: return@withContext
            rs = prefs[SettingsStore.Keys.pinSaltReal] ?: return@withContext
        }
        var fh: String? = null; var fs: String? = null
        if (fake != null) {
            val salt = Crypto.randomBytes(16)
            fh = hex(Crypto.pbkdf2Sha256(fake, salt)); fs = hex(salt)
        }
        settings.writePinHashes(rh, rs, fh, fs)
    }

    override suspend fun recordFailure() {
        val prefs = settings.pinPrefs().first()
        val n = (prefs[SettingsStore.Keys.failCount] ?: 0) + 1
        val cooldownMs = if (n >= 5) 30_000L shl (n - 4).coerceAtMost(16) else 0L
        settings.recordFailureSync(n, if (cooldownMs > 0) System.currentTimeMillis() + cooldownMs else 0L)
    }

    override suspend fun cooldownRemainingMs(): Long {
        val until = settings.pinPrefs().first()[SettingsStore.Keys.cooldownUntil] ?: 0L
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    override suspend fun isResetAllowed(): Boolean {
        val count = settings.pinPrefs().first()[SettingsStore.Keys.failCount] ?: 0
        return count >= MAX_BEFORE_RESET_ONLY || cooldownRemainingMs() == 0L
    }

    override suspend fun recoverWithMnemonic(words: String): MnemonicRecovery {
        val mode = settings.pinMode.first()
        if (mode != "mnemonic") return MnemonicRecovery.NO_MNEMONIC_COPY
        val ok = vault.recoverWithMnemonic(words)
        return if (ok) MnemonicRecovery.OK else MnemonicRecovery.BAD_WORDS
    }

    suspend fun resetFailureState() = settings.clearFailures()

    companion object {
        const val MAX_BEFORE_RESET_ONLY = 10
        private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        private fun decode(h: String?): ByteArray? = h?.chunked(2)?.map { it.toInt(16).toByte() }?.toByteArray()
    }
}
