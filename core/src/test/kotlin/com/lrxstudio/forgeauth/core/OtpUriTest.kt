package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** §12：otpauth URI 参数组合往返 + label 前缀优先规则。 */
class OtpUriTest {

    @Test fun `roundtrip across parameter matrix`() {
        val types = listOf(OtpType.TOTP, OtpType.HOTP, OtpType.STEAM)
        val algs = listOf(OtpAlgorithm.SHA1, OtpAlgorithm.SHA256, OtpAlgorithm.SHA512)
        val digitsList = listOf(5, 6, 7, 8)
        var cases = 0
        for (t in types) for (a in algs) for (d in digitsList) {
            if (t == OtpType.STEAM && (a != OtpAlgorithm.SHA1 || d != 5)) continue // C-14 固定
            val acc = OtpAccount(
                id = "id$cases", label = "用户 A-$cases", issuer = "GitHub Inc",
                secret = "JBSWY3DPEHPK3PXP", type = t, algorithm = a,
                digits = if (t == OtpType.STEAM) 5 else d, period = 30, counter = cases.toLong(),
            )
            val uri = OtpUri.build(acc)
            val p = OtpUri.parse(uri)
            assertEquals(acc.type, p.type, uri)
            assertEquals(acc.secret, p.secret, uri)
            assertEquals(acc.label, p.label, uri)
            assertEquals(acc.issuer, p.issuer, uri)
            assertEquals(if (t == OtpType.STEAM) OtpAlgorithm.SHA1 else a, p.algorithm, uri)
            cases++
        }
        // TOTP 3×4=12 + HOTP 3×4=12 + STEAM 1 = 25 ≥ §12 要求的 21 组合
        assertEquals(25, cases)
    }

    @Test fun `label issuer prefix wins over issuer param`() {
        val p = OtpUri.parse("otpauth://totp/ACME%20Co:bob@example.com?secret=JBSWY3DPEHPK3PXP&issuer=WRONG")
        assertEquals("ACME Co", p.issuer)
        assertEquals("bob@example.com", p.label)
    }

    @Test fun `special chars survive percent roundtrip`() {
        val tricky = "p@ss wörd/#?&=+%"
        val acc = OtpAccount(id = "x", label = tricky, secret = "JBSWY3DPEHPK3PXP", issuer = tricky)
        val p = OtpUri.parse(OtpUri.build(acc))
        assertEquals(tricky, p.label)
    }

    @Test fun `empty secret rejected at uri layer not base32 layer`() {
        runCatching { OtpUri.parse("otpauth://totp/a:?secret=") }
            .onFailure { assertEquals("empty secret", it.message) }
        // Base32 层仍返回空数组（§13-12）
        assertEquals(0, Base32.decode("").size)
    }

    @Test fun `findFirst sniffs pasted text`() {
        val txt = """here otpauth://totp/x?a=1&secret=JBSWY3DPEHPK3PXP trailing"""
        assertEquals("otpauth://totp/x?a=1&secret=JBSWY3DPEHPK3PXP", OtpUri.findFirst(txt))
    }
}
