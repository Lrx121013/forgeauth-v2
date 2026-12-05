package com.lrxstudio.forgeauth.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.util.Base64

/**
 * 备份格式（源文档 §6）。core 侧编解码；SAF Uri↔bytes 由 app 的 SafBackupGateway 负责。
 *
 * 自有格式 JSON：
 *   {magic:"forgeauth-backup", schema, kdf:"pbkdf2", salt, iv, data(base64 AES-GCM(PBKDF2(口令,600k)))}
 * 口令为空 = 明文 accounts 数组（UI 先警告）。
 */
object Backup {

    const val MAGIC = "forgeauth-backup"
    const val SCHEMA = 1

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    @Serializable
    private data class EncryptedEnvelope(
        @SerialName("magic") val magic: String = MAGIC,
        @SerialName("schema") val schema: Int = SCHEMA,
        @SerialName("kdf") val kdf: String = "pbkdf2",
        @SerialName("salt") val salt: String,
        @SerialName("iv") val iv: String,
        @SerialName("data") val data: String,
    )

    /** 明文导出 / andOTP 风格数组的宽松 DTO（未知键忽略，缺省值兜底）。 */
    @Serializable
    private data class PlainAccount(
        val label: String = "",
        val issuer: String = "",
        val secret: String = "",
        val type: String? = null,
        val digits: Int = 6,
        val period: Int = 30,
        val counter: Long = 0,
    )

    // ---- 导出 ----

    /**
     * VaultData → 备份字节。passphrase 空 = 明文 JSON 数组（调用方须先弹警告，§6）。
     */
    fun encode(data: VaultData, passphrase: String): ByteArray {
        return if (passphrase.isEmpty()) {
            json.encodeToString(data).toByteArray(Charsets.UTF_8)
        } else {
            val salt = Crypto.randomBytes(16)
            val key = Crypto.pbkdf2Sha256(passphrase, salt)
            val plain = json.encodeToString(data).toByteArray(Charsets.UTF_8)
            val blob = Crypto.aesGcmEncrypt(key, plain)
            // aesGcmEncrypt 自带随机 iv 前缀；拆出来放进信封字段
            val iv = blob.copyOfRange(0, Crypto.IV_LEN)
            val ct = blob.copyOfRange(Crypto.IV_LEN, blob.size)
            wipeKey(key)
            val env = EncryptedEnvelope(
                salt = b64(salt), iv = b64(iv), data = b64(ct),
            )
            json.encodeToString(env).toByteArray(Charsets.UTF_8)
        }
    }

    /**
     * 备份字节 → VaultData。加密态口令错误时抛 IllegalStateException（GCM tag 校验失败）。
     * 同时接受自有格式（含 groups）与明文 accounts 数组两种形态。
     */
    fun decode(bytes: ByteArray, passphrase: String): VaultData {
        val text = bytes.toString(Charsets.UTF_8).trim()
        return when {
            text.startsWith("{") && MAGIC in text -> decodeEncrypted(text, passphrase)
            text.startsWith("[") -> VaultData(accounts = decodePlainArray(text))
            text.startsWith("{") -> json.decodeFromString<VaultData>(text)
            else -> throw IllegalArgumentException("unrecognized backup payload")
        }
    }

    /** 明文数组宽松解码：ForgeAuth 自有字段优先，缺失键走默认值。 */
    private fun decodePlainArray(text: String): List<OtpAccount> =
        json.decodeFromString<List<PlainAccount>>(text).map { p ->
            OtpAccount(
                id = java.util.UUID.randomUUID().toString(),
                label = p.label.ifBlank { p.issuer },
                issuer = p.issuer,
                secret = p.secret.uppercase().trimEnd('='),
                type = when (p.type?.uppercase()) { "HOTP" -> OtpType.HOTP; else -> OtpType.TOTP },
                digits = p.digits.coerceIn(5, 8),
                period = p.period.coerceIn(10, 120),
                counter = p.counter,
                icon = Accounts.defaultIcon(p.label.ifBlank { p.issuer }),
                createdAt = System.currentTimeMillis(),
            )
        }

    private fun decodeEncrypted(text: String, passphrase: String): VaultData {        val env = json.decodeFromString<EncryptedEnvelope>(text)
        require(env.magic == MAGIC) { "bad magic ${env.magic}" }
        val salt = un64(env.salt); val iv = un64(env.iv); val ct = un64(env.data)
        val key = Crypto.pbkdf2Sha256(passphrase, salt)
        try {
            val plain = runCatching { Crypto.aesGcmDecryptWithIv(key, iv, ct) }
                .getOrElse { throw IllegalStateException("wrong passphrase or corrupted backup", it) }
            return json.decodeFromString(plain.toString(Charsets.UTF_8))
        } finally {
            wipeKey(key)
        }
    }

    /** otpauth URI 批量导出（每行一条，§1.1 导出能力）。 */
    fun exportOtpauthUris(data: VaultData): String =
        data.accounts.filter { it.deletedAt == 0L }.joinToString("\n") { OtpUri.build(it) }

    // ---- 嗅探（§6 detectFormat 八态；迁移码两态见 §13-11）----

    fun detectFormat(bytes: ByteArray): BackupFormat {
        if (bytes.isEmpty()) return BackupFormat.UNKNOWN
        // 迁移码：protobuf 顶层 field1 → 首字节 0x0A；XOR 'm'(0x6D) 后为 0x67
        val b0 = bytes[0].toInt() and 0xFF
        if (b0 == 0x0A || b0 == 0x67) {
            val looksMigration = MigrationUri.looksLikePayload(bytes) ||
                MigrationUri.looksLikePayload(MigrationUri.xorMigration(bytes))
            if (looksMigration) return BackupFormat.GOOGLE_RESTORE
        }
        val head = bytes.copyOf(minOf(bytes.size, 512)).toString(Charsets.UTF_8).trimStart()
        return when {
            MAGIC in head.take(120) -> BackupFormat.FORGEAUTH
            // Aegis db.json：加密态含 "vaults"+x2，明文态 entries[].uuid / mode 字段
            (head.contains("\"vaults\"") && head.contains("x2")) ||
                (head.contains("\"entries\"") && (head.contains("\"uuid\"") || head.contains("\"slots\""))) -> BackupFormat.AEGIS
            // andOTP：otpauth 数组（issuer_name / otp_type + secret）
            head.contains("\"otpauth\"") || head.contains("\"issuer_name\"") ||
                (head.startsWith("[") && head.contains("\"secret\"")) -> BackupFormat.ANDOTP
            head.contains("\"services\"") && head.contains("\"totp\"") -> BackupFormat.TFA_AUTHENTICATOR
            head.contains("\"otp_type\"") && !head.startsWith("[") -> BackupFormat.FREEOTP
            Regex("otpauth://").containsMatchIn(head) -> BackupFormat.URI_LIST
            else -> BackupFormat.UNKNOWN
        }
    }

    // ---- 导入合并（§6：本地优先、sortOrder 续排、只返回不落盘）----

    fun merge(current: VaultData, incoming: List<OtpAccount>): ImportResult {
        val byId = current.accounts.mapTo(HashSet()) { it.id }
        val byLabel = current.accounts.mapTo(HashSet()) { it.label.lowercase() }
        var maxOrder = current.accounts.maxOfOrNull { it.sortOrder } ?: -1
        val added = ArrayList<OtpAccount>()
        var skipped = 0
        for (a in incoming) {
            if (a.id in byId || a.label.lowercase() in byLabel) { skipped++; continue }
            added.add(a.copy(sortOrder = ++maxOrder))
            byId.add(a.id); byLabel.add(a.label.lowercase())
        }
        val merged = current.copy(
            accounts = current.accounts + added,
            updatedAt = System.currentTimeMillis(),
        )
        return ImportResult(merged, added.size, skipped, BackupFormat.FORGEAUTH)
    }

    // ---- helpers ----

    private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
    private fun un64(s: String) = Base64.getDecoder().decode(s)
    private fun wipeKey(k: ByteArray) { Crypto.wipe(k) }
}
