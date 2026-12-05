package com.lrxstudio.forgeauth.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.lrxstudio.forgeauth.core.Crypto
import com.lrxstudio.forgeauth.core.KeyProvider
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * KeyProvider 实装（spec §5 / 源文档 §5.1 wKs 侧）。
 * AES-256-GCM，AndroidKeyStore 不可导出密钥；StrongBox 优先、失败回落普通 Keystore。
 * wrap 输出 = iv(12) || ct||tag。
 */
class AndroidKeystoreProvider : KeyProvider {

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun loadKey(): SecretKey? = keyStore().getKey(KEY_ALIAS, null) as? SecretKey

    private fun ensureKey(strongBox: Boolean): SecretKey {
        loadKey()?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setIsStrongBoxBacked(strongBox)
            .build()
        kg.init(spec)
        return kg.generateKey()
    }

    override fun getOrCreateMasterKey(): ByteArray {
        // 注意：Keystore 密钥不可导出——本方法语义 = 确保主密钥在位并返回其句柄字节
        // （DEK 本身经 wrap/unwrap 进出；返回 SHA-256(key material marker) 仅用于存在性检查）
        ensureKeyCompat()
        return KEY_ALIAS.toByteArray(Charsets.UTF_8)
    }

    override fun deleteMasterKey() {
        keyStore().deleteEntry(KEY_ALIAS)
    }

    override fun wrap(plain: ByteArray): ByteArray {
        val key = ensureKeyCompat()
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun unwrap(wrapped: ByteArray): ByteArray {
        require(wrapped.size > Crypto.IV_LEN) { "wrapped blob too short" }
        val key = ensureKeyCompat()
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(
            Cipher.DECRYPT_MODE, key,
            GCMParameterSpec(128, wrapped, 0, Crypto.IV_LEN),
        )
        return cipher.doFinal(wrapped, Crypto.IV_LEN, wrapped.size - Crypto.IV_LEN)
    }

    /** StrongBox 优先，设备不支持时回落（§5.1）。 */
    private fun ensureKeyCompat(): SecretKey = try {
        ensureKey(true)
    } catch (_: Exception) {
        ensureKey(false)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "forgeauth-master-key"
        private const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
