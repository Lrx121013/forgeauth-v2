package com.lrxstudio.forgeauth.core

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 加密原语（源文档 §5.1 / §6）：AES-256-GCM + PBKDF2-HMAC-SHA256。
 * 纯 JVM JCA，无 Android 依赖；keystore 侧封装在 app 模块 KeyProvider 实现里。
 */
object Crypto {

    private const val AES = "AES"
    private const val GCM = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128
    const val IV_LEN = 12
    const val KEY_LEN = 32

    /** PBKDF2 迭代次数（§5.1/§5.2/§6 统一 600_000）。 */
    const val PBKDF2_ITER = 600_000

    private val random = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

    /**
     * AES-256-GCM 加密。输出格式：iv(12) || ciphertext || tag(16)（§5.1）。
     */
    fun aesGcmEncrypt(key: ByteArray, plain: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == KEY_LEN) { "key must be $KEY_LEN bytes" }
        val iv = randomBytes(IV_LEN)
        val c = Cipher.getInstance(GCM)
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, AES), GCMParameterSpec(TAG_BITS, iv))
        aad?.let { c.updateAAD(it) }
        val ct = c.doFinal(plain)
        return iv + ct   // ct 已含 tag
    }

    /** 解密 [blob] = iv||ct||tag。失败抛 GeneralSecurityException（口令错/密文被改）。 */
    fun aesGcmDecrypt(key: ByteArray, blob: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == KEY_LEN) { "key must be $KEY_LEN bytes" }
        if (blob.size < IV_LEN + TAG_BITS / 8) throw IllegalArgumentException("ciphertext too short")
        return aesGcmDecryptWithIv(key, blob.copyOfRange(0, IV_LEN), blob.copyOfRange(IV_LEN, blob.size), aad)
    }

    /** iv 与 ct/tag 分离存放时（备份信封格式，§6）直接解密。 */
    fun aesGcmDecryptWithIv(key: ByteArray, iv: ByteArray, ct: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == KEY_LEN) { "key must be $KEY_LEN bytes" }
        require(iv.size == IV_LEN) { "iv must be $IV_LEN bytes" }
        val c = Cipher.getInstance(GCM)
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, AES), GCMParameterSpec(TAG_BITS, iv))
        aad?.let { c.updateAAD(it) }
        return c.doFinal(ct)
    }

    /**
     * PBKDF2-HMAC-SHA256（§5.1 KEK / §5.2 PIN 哈希 / §6 备份口令 KDF 共用）。
     * @param saltLen 默认 16B（PIN 用 16B 随机盐）
     */
    fun pbkdf2Sha256(password: CharArray, salt: ByteArray, iterations: Int = PBKDF2_ITER, keyLenBits: Int = 256): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, keyLenBits)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    /** 便捷：字符串口令版。用完请对返回的 char[] 不做驻留。 */
    fun pbkdf2Sha256(password: String, salt: ByteArray, iterations: Int = PBKDF2_ITER, keyLenBits: Int = 256): ByteArray =
        pbkdf2Sha256(password.toCharArray(), salt, iterations, keyLenBits)

    /** 常量时间比较，防时序侧信道（PIN 校验用）。 */
    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    /** 用完即毁（§5.1「明文只短暂驻内存、用完 fill(0)」）。 */
    fun wipe(bytes: ByteArray) = bytes.fill(0)

    /** 标准 base64（无换行）。信封 wKs/wMn 与云侧 v1 字段共用（§5.1 / §9.3）。 */
    fun toBase64(b: ByteArray): String = java.util.Base64.getEncoder().encodeToString(b)

    fun fromBase64(s: String): ByteArray = java.util.Base64.getDecoder().decode(s)
}
