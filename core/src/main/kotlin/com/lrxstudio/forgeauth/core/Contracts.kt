package com.lrxstudio.forgeauth.core

/**
 * core 对外契约（源文档 §3 接口契约 / §2.1 模块划分）。
 * app 模块提供 Android 实现；core 单测用内存 Fake。
 */

/** 保险库读写：vault.json(DEK 密文) + vault.key(信封)。 */
interface VaultRepository {
    suspend fun load(): VaultData?
    suspend fun save(data: VaultData)
    /** 变更快照流（订阅即得当前值）。 */
    fun observe(): kotlinx.coroutines.flow.Flow<VaultData?>
}

/** 备份格式嗅探结果（源文档 §6，八态含 unknown）。 */
enum class BackupFormat { FORGEAUTH, AEGIS, ANDOTP, TFA_AUTHENTICATOR, FREEOTP, GOOGLE_RESTORE, URI_LIST, UNKNOWN }

/** 导入合并结果：只返回数据，由调用方落盘（§6 红线）。 */
data class ImportResult(
    val vault: VaultData,
    val added: Int,
    val skipped: Int,
    val format: BackupFormat,
)

interface BackupBridge {
    /** bytes → 加密/明文备份文本；口令为空 = 明文 JSON（UI 先警告）。 */
    fun encodeVaultExport(data: VaultData, passphrase: String): ByteArray

    /** SAF Uri 读回的字节 → 合并后的库（本地优先）。 */
    fun decodeVaultImport(bytes: ByteArray, passphrase: String, current: VaultData): ImportResult

    fun exportOtpauthUris(data: VaultData): String

    fun detectFormat(bytes: ByteArray): BackupFormat
}

/** 锁策略返回值：verifyPin 区分真 PIN / 假 PIN / 错误。 */
enum class PinOutcome { REAL, FAKE, WRONG }

/** 冷却与重置语义见源文档 §5.2。 */
interface LockPolicy {
    /** 必须 withContext(Dispatchers.Default)（600k 迭代主线程 = ANR）。 */
    suspend fun verifyPin(pin: String): PinOutcome

    /** 失败计数同步落盘（防杀进程绕过）。 */
    suspend fun recordFailure()

    /** >0 = 还需等待的毫秒数。 */
    suspend fun cooldownRemainingMs(): Long

    /** 10 次后仅允许重置入口。 */
    suspend fun isResetAllowed(): Boolean

    /** BIP39 助记词恢复委派（12 词 → entropy → KEK → wMn）。 */
    suspend fun recoverWithMnemonic(words: String): MnemonicRecovery
}

enum class MnemonicRecovery { OK, BAD_WORDS, NO_MNEMONIC_COPY, VAULT_UNREADABLE }

/** 云同步提供方：Noop（惰性禁用）+ Supabase 实装（§9）。 */
interface SyncProvider {
    suspend fun push(vaultCiphertextBase64: String, updatedAt: Long): SyncOutcome
    suspend fun pull(): PullOutcome
}

enum class SyncConflict { NONE, LOCAL_NEWER, CLOUD_NEWER, EQUAL }

data class SyncOutcome(val ok: Boolean, val error: String? = null)

data class PullOutcome(
    val ok: Boolean,
    /** v1 = vault.json 密文原文 base64，本机 DEK 解密后才可见明文。 */
    val cloudCipherBase64: String? = null,
    val cloudUpdatedAt: Long = 0,
    val conflict: SyncConflict = SyncConflict.NONE,
    val error: String? = null,
)

/** AndroidKeyStore 主密钥封装（§5.1）。 */
interface KeyProvider {
    /** StrongBox 优先，失败回落软件 Keystore。 */
    fun getOrCreateMasterKey(): ByteArray
    fun deleteMasterKey()
    fun wrap(plain: ByteArray): ByteArray
    fun unwrap(wrapped: ByteArray): ByteArray
}
