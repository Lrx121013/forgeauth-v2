package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * §12 门槛：RFC 6238 / RFC 4226 官方向量逐位断言（源文档 §4.1/§4.2）。
 */
class OtpTest {

    private val seed1 = "12345678901234567890".toByteArray(Charsets.US_ASCII)          // SHA1
    private val seed2 = "12345678901234567890123456789012".toByteArray(Charsets.US_ASCII) // SHA256 (32B)
    private val seed3 = ("12345678901234567890123456789012" + "34567890123456789012345678901234")
        .toByteArray(Charsets.US_ASCII)                                                  // SHA512 (64B)

    @Test fun `rfc6238 sha1 vectors`() {
        assertEquals("94287082", Otp.totp(seed1, 59, algorithm = OtpAlgorithm.SHA1))
        assertEquals("07081804", Otp.totp(seed1, 1_111_111_109, algorithm = OtpAlgorithm.SHA1))
        assertEquals("14050471", Otp.totp(seed1, 1_111_111_111, algorithm = OtpAlgorithm.SHA1))
        assertEquals("89005924", Otp.totp(seed1, 1_234_567_890, algorithm = OtpAlgorithm.SHA1))
        assertEquals("69279037", Otp.totp(seed1, 2_000_000_000, algorithm = OtpAlgorithm.SHA1))
        assertEquals("65353130", Otp.totp(seed1, 20_000_000_000, algorithm = OtpAlgorithm.SHA1))
    }

    @Test fun `rfc6238 sha256 vectors`() {
        assertEquals("46119246", Otp.totp(seed2, 59, algorithm = OtpAlgorithm.SHA256))
        assertEquals("68084774", Otp.totp(seed2, 1_111_111_109, algorithm = OtpAlgorithm.SHA256))
        assertEquals("67062674", Otp.totp(seed2, 1_111_111_111, algorithm = OtpAlgorithm.SHA256))
        assertEquals("91819424", Otp.totp(seed2, 1_234_567_890, algorithm = OtpAlgorithm.SHA256))
        assertEquals("90698825", Otp.totp(seed2, 2_000_000_000, algorithm = OtpAlgorithm.SHA256))
        assertEquals("77737706", Otp.totp(seed2, 20_000_000_000, algorithm = OtpAlgorithm.SHA256))
    }

    @Test fun `rfc6238 sha512 vectors`() {
        assertEquals("90693936", Otp.totp(seed3, 59, algorithm = OtpAlgorithm.SHA512))
        assertEquals("25091201", Otp.totp(seed3, 1_111_111_109, algorithm = OtpAlgorithm.SHA512))
        assertEquals("99943326", Otp.totp(seed3, 1_111_111_111, algorithm = OtpAlgorithm.SHA512))
        assertEquals("93441116", Otp.totp(seed3, 1_234_567_890, algorithm = OtpAlgorithm.SHA512))
        assertEquals("38618901", Otp.totp(seed3, 2_000_000_000, algorithm = OtpAlgorithm.SHA512))
        assertEquals("47863826", Otp.totp(seed3, 20_000_000_000, algorithm = OtpAlgorithm.SHA512))
    }

    @Test fun `rfc4226 hotp vectors counter zero through nine`() {
        val expect = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489",
        )
        for (i in 0..9) assertEquals(expect[i], Otp.hotp(seed1, i.toLong(), 6), "counter=$i")
    }

    @Test fun `steam alphabet and fixed length`() {
        // 源文档 §4.3 原文串实测 26 字符（其「20 字符」为笔误，取逐字复制的字母表为准）；
        // 算法约束不变：反复 %len(字母表) 取字符、恒输出 5 位。
        assertEquals("23456789BCDFGHJKMNPQRTVWXY", Otp.STEAM_ALPHABET)
        val code = Otp.steam(seed1, 1_700_000_000)
        assertEquals(5, code.length, "Steam 恒 5 位（C-14）")
        assert(code.all { it in Otp.STEAM_ALPHABET }) { "code $code must use steam alphabet only" }
        assert(!code.contains(' ')) { "no grouping" }
    }

    @Test fun `digits range enforced`() {
        assertThrows<IllegalArgumentException> { Otp.hotp(seed1, 0, 4) }
        assertThrows<IllegalArgumentException> { Otp.hotp(seed1, 0, 9) }
    }

    @Test fun `template md5 truncation`() {
        val a = Accounts.new(
            label = "demo", secret = "JBSWY3DPEHPK3PXP", type = OtpType.TEMPLATE,
            template = TemplateConfig(TemplateKind.MD5, md5Input = "{secret}{time}", outLength = 8),
        ).getOrThrow().copy()
        val rendered = Otp.renderTemplate(a.copy(), 1_700_000_000)
        assertEquals(8, rendered.length)
        assert(rendered.all { it in "0123456789abcdef" }) { "md5 hex expected, got $rendered" }
    }

    @Test fun `template url pattern substitution`() {
        val t = TemplateConfig(TemplateKind.URL, pattern = "https://x.example/c?o={code}&l={label}")
        val acc = OtpAccount(id = "i", label = "mail", secret = "JBSWY3DPEHPK3PXP",
            type = OtpType.TOTP, template = t)
        val out = Otp.renderTemplate(acc, 1_700_000_000)
        assert(out.startsWith("https://x.example/c?o=")) { out }
        assert("&l=mail" in out) { out }
    }
}
