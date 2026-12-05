package com.lrxstudio.forgeauth.data

import android.content.Context
import com.lrxstudio.forgeauth.core.Backup
import com.lrxstudio.forgeauth.core.Crypto
import com.lrxstudio.forgeauth.core.Mnemonic
import com.lrxstudio.forgeauth.core.VaultData
import com.lrxstudio.forgeauth.core.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * VaultRepository 实装（源文档 §5.1 信封 / §2.2）。
 * vault.json = AES-256-GCM(DEK, VaultData JSON)；vault.key = 明文信封 {v,wKs,wMn?}。
 * tmp + ATOMIC_MOVE 原子写；StateFlow 快照；多订阅共享同一把内存 DEK。
 */
class VaultFileStore(
    context: Context,
    private val keyProvider: AndroidKeystoreProvider,
) : VaultRepository {

    @Serializable
    private data class Envelope(
        val v: Int = 1,
        val wKs: String,
        val wMn: String? = null,
    )

    private val dir: File = context.filesDir
    private val vaultFile = File(dir, "vault.json")
    private val keyFile = File(dir, "vault.key")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow<VaultData?>(null)
    private var dek: ByteArray? = null

    fun observe2(): StateFlow<VaultData?> = _snapshot.asStateFlow()

    override fun observe() = _snapshot.asStateFlow()

    override suspend fun load(): VaultData? {
        if (!vaultFile.exists() || !keyFile.exists()) return null
        val d = obtainDek() ?: return null
        val plain = Crypto.aesGcmDecrypt(d, vaultFile.readBytes())
        val data = json.decodeFromString<VaultData>(plain.decodeToString())
        _snapshot.value = data
        return data
    }

    override suspend fun save(data: VaultData) {
        val d = obtainDek() ?: newDek()
        val withStamp = data.copy(updatedAt = System.currentTimeMillis())
        val cipher = Crypto.aesGcmEncrypt(d, json.encodeToString(withStamp).encodeToByteArray())
        atomicWrite(vaultFile, cipher)
        _snapshot.value = withStamp
    }

    /** 助记词开关：写入/删除 wMn（§5.1「关闭助记词 = 删除 wMn」）。 */
    suspend fun setMnemonicCopy(enabled: Boolean, entropyHexWords: String? = null): Boolean {
        if (!keyFile.exists()) return false
        val env = readEnvelope() ?: return false
        val d = obtainDek() ?: return false
        val newEnv = if (enabled) {
            val entropy = Mnemonic.ENGLISH.toEntropy(entropyHexWords ?: return false) ?: return false
            val kek = Mnemonic.deriveKek(entropy)
            env.copy(wMn = b64(Crypto.aesGcmEncrypt(kek, d)))
        } else {
            env.copy(wMn = null)
        }
        writeEnvelope(newEnv)
        return true
    }

    /** 新设备恢复路径：wMn → DEK → 重包 wKs 写回（§5.1）。 */
    suspend fun recoverWithMnemonic(words: String): Boolean {
        val env = readEnvelope() ?: return false
        val wMn = env.wMn ?: return false
        val entropy = Mnemonic.ENGLISH.toEntropy(words) ?: return false
        val kek = Mnemonic.deriveKek(entropy)
        val d = runCatching { Crypto.aesGcmDecrypt(kek, un64(wMn)) }.getOrNull() ?: return false
        dek = d
        vaultFile.takeIf { it.exists() }?.let { f ->
            val plain = runCatching { Crypto.aesGcmDecrypt(d, f.readBytes()) }.getOrNull() ?: return false
            _snapshot.value = json.decodeFromString(plain.decodeToString())
        }
        writeEnvelope(env.copy(wKs = b64(keyProvider.wrap(d))))
        return true
    }

    /** 当前 DEK（云 push/pull 需要它做加解密；未解锁返回 null）。 */
    fun currentDek(): ByteArray? = dek

    private fun obtainDek(): ByteArray? {
        dek?.let { return it }
        val env = readEnvelope() ?: return null
        val d = runCatching { keyProvider.unwrap(un64(env.wKs)) }.getOrNull() ?: return null
        dek = d
        return d
    }

    private fun newDek(): ByteArray {
        val d = Crypto.randomBytes(Crypto.KEY_LEN)
        dek = d
        writeEnvelope(Envelope(wKs = b64(keyProvider.wrap(d)), wMn = readEnvelope()?.wMn))
        return d
    }

    private fun readEnvelope(): Envelope? =
        if (keyFile.exists()) runCatching { json.decodeFromString<Envelope>(keyFile.readText()) }.getOrNull() else null

    private fun writeEnvelope(env: Envelope) = atomicWrite(keyFile, json.encodeToString(env).encodeToByteArray())

    private fun atomicWrite(target: File, bytes: ByteArray) {
        val tmp = Path.of(target.absolutePath + ".tmp-" + UUID.randomUUID())
        Files.write(tmp, bytes)
        Files.move(tmp, target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    /** 冷启动 wipe：抹 vault 两文件 + Keystore 主密钥（重置入口用）。 */
    fun eraseAll() {
        vaultFile.delete(); keyFile.delete()
        runCatching { keyProvider.deleteMasterKey() }
        dek = null
        _snapshot.value = null
    }

    private fun b64(b: ByteArray) = java.util.Base64.getEncoder().encodeToString(b)
    private fun un64(s: String) = java.util.Base64.getDecoder().decode(s)
}
