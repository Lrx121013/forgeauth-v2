package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** §12：AES-GCM / PBKDF2 往返；备份 encode/decode 口令正误两路。 */
class CryptoBackupTest {

    @Test fun `aes gcm roundtrip with aad`() {
        val key = Crypto.randomBytes(32)
        val plain = "vault-json-payload".toByteArray()
        val blob = Crypto.aesGcmEncrypt(key, plain, aad = "ctx".toByteArray())
        assertEquals(Crypto.IV_LEN + plain.size + 16, blob.size)
        assertArrayEquals(plain, Crypto.aesGcmDecrypt(key, blob, aad = "ctx".toByteArray()))
    }

    @Test fun `gcm tamper detected`() {
        val key = Crypto.randomBytes(32)
        val blob = Crypto.aesGcmEncrypt(key, "abc".toByteArray())
        blob[blob.size - 1] = (blob[blob.size - 1].toInt() xor 1).toByte()
        assertThrows<java.security.GeneralSecurityException> { Crypto.aesGcmDecrypt(key, blob) }
    }

    @Test fun `pbkdf2 deterministic and salt sensitive`() {
        val s1 = Crypto.pbkdf2Sha256("pw", ByteArray(16) { 1 }, iterations = 1000)
        val s2 = Crypto.pbkdf2Sha256("pw", ByteArray(16) { 1 }, iterations = 1000)
        val s3 = Crypto.pbkdf2Sha256("pw", ByteArray(16) { 2 }, iterations = 1000)
        assertEquals(32, s1.size)
        assertArrayEquals(s1, s2)
        assertTrue(!s1.contentEquals(s3))
    }

    @Test fun `backup passphrase correct path roundtrip`() {
        val v = VaultData(accounts = listOf(OtpAccount(id = "a", label = "L", secret = "JBSWY3DPEHPK3PXP")),
            groups = listOf(VaultGroup("g1", "工作")), updatedAt = 123)
        val bytes = Backup.encode(v, "correct horse")
        assertEquals(BackupFormat.FORGEAUTH, Backup.detectFormat(bytes))
        val back = Backup.decode(bytes, "correct horse")
        assertEquals(v.accounts.size, back.accounts.size)
        assertEquals("工作", back.groups.first().name)
    }

    @Test fun `backup wrong passphrase fails loudly`() {
        val v = VaultData(accounts = listOf(OtpAccount(id = "a", label = "L", secret = "JBSWY3DPEHPK3PXP")))
        val bytes = Backup.encode(v, "right")
        org.junit.jupiter.api.assertThrows<IllegalStateException> { Backup.decode(bytes, "wrong") }
    }

    @Test fun `plaintext backup when passphrase empty`() {
        val v = VaultData(accounts = listOf(OtpAccount(id = "a", label = "L", secret = "JBSWY3DPEHPK3PXP")))
        val bytes = Backup.encode(v, "")
        // 明文形态是 VaultData 对象（含 schema/accounts），非加密信封
        val back = Backup.decode(bytes, "")
        assertEquals(1, back.accounts.size)
        assertEquals("a", back.accounts[0].id)
    }

    @Test fun `merge keeps local and continues sortOrder`() {
        val cur = VaultData(accounts = listOf(
            OtpAccount(id = "1", label = "GitHub", secret = "AAAAAAAA", sortOrder = 5),
            OtpAccount(id = "2", label = "dup", secret = "BBBBBBBB", sortOrder = 7)))
        val incoming = listOf(
            OtpAccount(id = "9", label = "DUP", secret = "CCCCCCCC"),   // label 忽略大小写判重 → skip
            OtpAccount(id = "1", label = "other", secret = "DDDDDDDD"), // id 判重 → skip
            OtpAccount(id = "10", label = "New", secret = "EEEEEEEE"))
        val r = Backup.merge(cur, incoming)
        assertEquals(1, r.added); assertEquals(2, r.skipped)
        val added = r.vault.accounts.last()
        assertEquals("New", added.label)
        assertEquals(8, added.sortOrder, "sortOrder 续排 max+1")
    }

    @Test fun `otpauth batch export skips trashed`() {
        val v = VaultData(accounts = listOf(
            OtpAccount(id = "1", label = "ok", secret = "JBSWY3DPEHPK3PXP"),
            OtpAccount(id = "2", label = "gone", secret = "JBSWY3DPEHPK3PXP", deletedAt = 1)))
        val lines = Backup.exportOtpauthUris(v).lines()
        assertEquals(1, lines.size)
        assertTrue(lines[0].startsWith("otpauth://totp/ok?secret="))
    }
}
