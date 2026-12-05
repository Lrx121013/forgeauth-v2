package com.lrxstudio.forgeauth.data

import android.content.Context
import android.net.Uri
import com.lrxstudio.forgeauth.core.Backup
import com.lrxstudio.forgeauth.core.BackupBridge
import com.lrxstudio.forgeauth.core.BackupFormat
import com.lrxstudio.forgeauth.core.ImportResult
import com.lrxstudio.forgeauth.core.OtpUri
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.core.VaultData
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.io.File

/**
 * BackupBridge 实装：SAF Uri ↔ bytes（不申请存储权限，§6/§10），编解码全部转调 core.Backup。
 * Aegis/andOTP/2FAS/FreeOTP 的字段差异在本层适配为 OtpAccount（core 只做自有格式）。
 */
class SafBackupGateway(private val context: Context) : BackupBridge {

    override fun encodeVaultExport(data: VaultData, passphrase: String): ByteArray =
        Backup.encode(data, passphrase)

    override fun decodeVaultImport(bytes: ByteArray, passphrase: String, current: VaultData): ImportResult {
        val format = Backup.detectFormat(bytes)
        val incoming: List<OtpAccount> = when (format) {
            BackupFormat.FORGEAUTH -> Backup.decode(bytes, passphrase).accounts
            BackupFormat.GOOGLE_RESTORE -> MigrationAdapter.accountsFromBytes(bytes)
            BackupFormat.AEGIS -> AegisAdapter.parse(bytes)
            BackupFormat.ANDOTP -> AndOtpAdapter.parse(bytes)
            BackupFormat.TFA_AUTHENTICATOR -> TwoFasAdapter.parse(bytes)
            BackupFormat.FREEOTP -> UriListAdapter.parse(bytes)   // FreeOTP yamlio 退化为 URI 集
            BackupFormat.URI_LIST -> UriListAdapter.parse(bytes)
            BackupFormat.UNKNOWN -> throw IllegalArgumentException("backup_format_unknown")
        }
        val merged = Backup.merge(current, incoming)
        return merged.copy(format = format)
    }

    override fun exportOtpauthUris(data: VaultData): String = Backup.exportOtpauthUris(data)

    override fun detectFormat(bytes: ByteArray): BackupFormat = Backup.detectFormat(bytes)

    /** SAF 读写 helpers（调用方持 Uri 权限）。 */
    fun readUri(uri: Uri): ByteArray =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("uri_unreadable")

    fun writeUri(uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
            ?: throw IllegalArgumentException("uri_unwritable")
    }

    /** CrashReporter 同款纪律：本地缓存导入文件，不落外部存储。 */
    fun cacheForReview(bytes: ByteArray): File {
        val f = File(context.cacheDir, "import-preview.bin")
        f.writeBytes(bytes)
        return f
    }
}

// ---- 各备份格式适配器（宽松 JSON；失败逐条跳过而非整体报错）----

private object JsonLoose {
    val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true }
}

internal object MigrationAdapter {
    fun accountsFromBytes(bytes: ByteArray): List<OtpAccount> {
        // 二进制 protobuf（detectFormat 已确认首字节态）——直接走 core 解析器两条路
        val uri = "otpauth-migration://offline?data=" + java.util.Base64.getEncoder().encodeToString(bytes)
        return runCatching { com.lrxstudio.forgeauth.core.MigrationUri.parse(uri) }
            .getOrElse {
                val x = com.lrxstudio.forgeauth.core.MigrationUri.xorMigration(bytes)
                com.lrxstudio.forgeauth.core.MigrationUri.parse(
                    "otpauth-migration://offline?data=" + java.util.Base64.getEncoder().encodeToString(x))
            }
    }
}

internal object AegisAdapter {
    fun parse(bytes: ByteArray): List<OtpAccount> =
        entriesOf(bytes) { o ->
            str(o, "secret")?.let { sec ->
                AccountFactory.from(
                    label = str(o, "name").orEmpty(),
                    issuer = str(o, "issuer").orEmpty(),
                    secret = sec,
                    typeStr = str(o, "type"),
                    digits = intOf(o, "digits") ?: 6,
                    period = intOf(o, "period") ?: 30,
                    algoStr = str(o, "algorithm") ?: str(o, "mode"),
                    counter = longOf(o, "counter") ?: 0L,
                )
            }
        }
}

internal object AndOtpAdapter {
    fun parse(bytes: ByteArray): List<OtpAccount> =
        entriesOf(bytes) { o ->
            str(o, "otpauth")?.let { u -> runCatching { accountFromUri(u) }.getOrNull() }
                ?: str(o, "secret")?.let { sec ->
                    AccountFactory.from(
                        label = str(o, "label").orEmpty(),
                        issuer = str(o, "issuer_name").orEmpty(),
                        secret = sec,
                        typeStr = str(o, "type"),
                        digits = intOf(o, "digits") ?: 6,
                        period = intOf(o, "period") ?: 30,
                        algoStr = str(o, "algorithm"),
                        counter = longOf(o, "counter") ?: 0L,
                    )
                }
        }
}

internal object TwoFasAdapter {
    fun parse(bytes: ByteArray): List<OtpAccount> {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(String(bytes)).jsonObject
        val services = root["services"]?.jsonArray ?: return emptyList()
        return services.mapNotNull { el ->
            val o = el.jsonObject
            str(o, "secret")?.let { sec ->
                AccountFactory.from(
                    label = str(o, "name").orEmpty(),
                    issuer = str(o, "issuer").orEmpty(),
                    secret = sec,
                    typeStr = str(o, "otp_type"),
                    digits = intOf(o, "digits") ?: 6,
                    period = intOf(o, "period") ?: 30,
                    algoStr = str(o, "algorithm"),
                )
            }
        }
    }
}

private fun accountFromUri(uri: String): OtpAccount {
    val p = OtpUri.parse(uri)
    return OtpAccount(
        id = java.util.UUID.randomUUID().toString(),
        label = p.label, issuer = p.issuer, secret = p.secret,
        type = p.type, algorithm = p.algorithm, digits = p.digits,
        period = p.period, counter = p.counter,
        icon = com.lrxstudio.forgeauth.core.Accounts.defaultIcon(p.label),
        createdAt = System.currentTimeMillis(),
    )
}

internal object UriListAdapter {
    fun parse(bytes: ByteArray): List<OtpAccount> =
        String(bytes).lineSequence().mapNotNull { line ->
            val u = OtpUri.findFirst(line) ?: return@mapNotNull null
            runCatching { accountFromUri(u) }.getOrNull()
        }.toList()
}

// ---- JSON 取值 helpers（宽松、类型安全）----

private fun str(o: JsonObject, key: String): String? =
    (o[key] as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content

private fun intOf(o: JsonObject, key: String): Int? = (o[key] as? JsonPrimitive)?.intOrNull

private fun longOf(o: JsonObject, key: String): Long? = (o[key] as? JsonPrimitive)?.longOrNull

/** entries/items 数组或顶层数组 → 逐条 map，坏条目跳过不整体失败。 */
private fun entriesOf(bytes: ByteArray, map: (JsonObject) -> OtpAccount?): List<OtpAccount> {
    val root = kotlinx.serialization.json.Json.parseToJsonElement(String(bytes))
    val arr = when (root) {
        is JsonArray -> root
        is JsonObject -> root["entries"]?.jsonArray ?: root["items"]?.jsonArray ?: return emptyList()
        else -> return emptyList()
    }
    return arr.mapNotNull { el -> runCatching { map(el.jsonObject) }.getOrNull() }
}

private object AccountFactory {
    fun from(label: String, issuer: String, secret: String, typeStr: String?, digits: Int,
             period: Int, algoStr: String?, counter: Long = 0L): OtpAccount {
        val type = when (typeStr?.lowercase()) {
            "hotp" -> com.lrxstudio.forgeauth.core.OtpType.HOTP
            "steam" -> com.lrxstudio.forgeauth.core.OtpType.STEAM
            else -> com.lrxstudio.forgeauth.core.OtpType.TOTP
        }
        val alg = when (algoStr?.uppercase()?.removePrefix("HMAC-")) {
            "SHA256" -> com.lrxstudio.forgeauth.core.OtpAlgorithm.SHA256
            "SHA512" -> com.lrxstudio.forgeauth.core.OtpAlgorithm.SHA512
            else -> com.lrxstudio.forgeauth.core.OtpAlgorithm.SHA1
        }
        return OtpAccount(
            id = java.util.UUID.randomUUID().toString(),
            label = label.ifBlank { issuer }, issuer = issuer,
            secret = secret.uppercase().trimEnd('='),
            type = type, algorithm = alg,
            digits = if (type == com.lrxstudio.forgeauth.core.OtpType.STEAM) 5 else digits.coerceIn(5, 8),
            period = period.coerceIn(10, 120), counter = counter,
            icon = com.lrxstudio.forgeauth.core.Accounts.defaultIcon(label.ifBlank { issuer }),
            createdAt = System.currentTimeMillis(),
        )
    }
}

