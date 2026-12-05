package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** §12：迁移码自造 protobuf 二进制（XOR 开/关）往返 + detectFormat 两态。 */
class MigrationTest {

    private val sample = listOf(
        OtpAccount(id = "m1", label = "alice", issuer = "GitHub", secret = "JBSWY3DPEHPK3PXP",
            type = OtpType.TOTP, algorithm = OtpAlgorithm.SHA256, digits = 7, period = 30),
        OtpAccount(id = "m2", label = "bob", issuer = "AWS", secret = "KRSXG5BAMFWWK4Q=",
            type = OtpType.HOTP, counter = 42),
    )

    @Test fun `plain payload roundtrip`() {
        val uri = MigrationUri.buildForTest(sample, useXor = false)
        val out = MigrationUri.parse(uri)
        assertEquals(2, out.size)
        assertEquals("GitHub", out[0].issuer)
        assertEquals("alice", out[0].label)
        // 规范化后 Base32 无 padding
        assertEquals("JBSWY3DPEHPK3PXP", out[0].secret)
        assertEquals(OtpAlgorithm.SHA256, out[0].algorithm)
        assertEquals(7, out[0].digits)
        assertEquals(OtpType.HOTP, out[1].type)
        assertEquals(42L, out[1].counter)
    }

    @Test fun `xor wrapped payload roundtrip - migration key`() {
        val uri = MigrationUri.buildForTest(sample, useXor = true)
        val out = MigrationUri.parse(uri)
        assertEquals(2, out.size)
        assertEquals("alice", out[0].label)
        assertArrayEquals(Base32.decode("JBSWY3DPEHPK3PXP"), Base32.decode(out[0].secret))
    }

    @Test fun `detect format recognizes both first-byte states per 13-11`() {
        val plain = java.util.Base64.getDecoder().decode(
            MigrationUri.buildForTest(sample, false).substringAfter("data=").let { OtpUri.percentDecode(it) })
        val xored = MigrationUri.xorMigration(plain)
        // 明文首字节 0x0A，XOR 'm'(0x6D) → 0x67
        assertEquals(0x0A, plain[0].toInt() and 0xFF)
        assertEquals(0x67, xored[0].toInt() and 0xFF)
        assertEquals(BackupFormat.GOOGLE_RESTORE, Backup.detectFormat(plain))
        assertEquals(BackupFormat.GOOGLE_RESTORE, Backup.detectFormat(xored))
    }

    @Test fun `rejects non migration uri`() {
        assertThrows<IllegalArgumentException> { MigrationUri.parse("otpauth://totp/x?secret=A") }
    }
}
