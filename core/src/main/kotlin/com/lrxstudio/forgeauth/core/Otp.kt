package com.lrxstudio.forgeauth.core

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * OTP 引擎（源文档 §4.1–§4.4）。纯函数、无 Android 依赖，CI `:core:test` 直接跑官方向量。
 */
object Otp {

    /** Steam 字母表：20 字符，去掉了易混的 0/1/L/O/U/S/A/E/I/G 等（§4.3 原文顺序）。 */
    const val STEAM_ALPHABET = "23456789BCDFGHJKMNPQRTVWXY"

    private fun mac(alg: OtpAlgorithm, key: ByteArray): Mac =
        Mac.getInstance("Hmac"+ (if(alg==OtpAlgorithm.SHA1) "SHA1" else if(alg==OtpAlgorithm.SHA256) "SHA256" else "SHA512")).apply { init(SecretKeySpec(key, "Hmac"+ (if(alg==OtpAlgorithm.SHA1) "SHA1" else if(alg==OtpAlgorithm.SHA256) "SHA256" else "SHA512"))) }

    /** 8 字节大端 counter（RFC 4226 §5.2 / RFC 6238 输入格式）。 */
    private fun counterBytes(counter: Long): ByteArray = ByteArray(8).also { b ->
        var c = counter
        for (i in 7 downTo 0) {
            b[i] = (c and 0xFF).toByte()
            c = c ushr 8
        }
    }

    /**
     * RFC 4226 动态截断：offset = hash[len-1] & 0x0F；取 4 字节 & 0x7FFFFFFF。
     * 返回截断后的 4 字节整数值（Steam 也用它，只是不进 mod 10^digits）。
     */
    private fun truncate(hash: ByteArray): Int {
        val off = hash[hash.size - 1].toInt() and 0x0F
        return ((hash[off].toInt() and 0x7F) shl 24) or
            ((hash[off + 1].toInt() and 0xFF) shl 16) or
            ((hash[off + 2].toInt() and 0xFF) shl 8) or
            (hash[off + 3].toInt() and 0xFF)
    }

    /** HOTP（§4.2）：digits ∈ [5,8]。 */
    fun hotp(secret: ByteArray, counter: Long, digits: Int, algorithm: OtpAlgorithm = OtpAlgorithm.SHA1): String {
        require(digits in 5..8) { "digits must be 5..8, got $digits" }
        val h = truncate(mac(algorithm, secret).doFinal(counterBytes(counter)))
        return (h % pow10(digits)).toString().padStart(digits, '0')
    }

    /** TOTP（§4.1）：period 秒步进，T 单位秒。官方向量均为 8 位码。 */
    fun totp(
        secret: ByteArray,
        timeSeconds: Long,
        period: Int = 30,
        digits: Int = 8,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    ): String {
        require(period in 10..120) { "period must be 10..120, got $period" }
        val counter = Math.floorDiv(timeSeconds, period.toLong())
        return hotp(secret, counter, digits, algorithm)
    }

    /**
     * Steam Guard（§4.3）：TOTP 输入 → 截断值 → 反复 `%字母表长度` 取字符，恒 5 位。
     * ⚠️ 文档原文「20 字符 / %20」与逐字给出的字母表（实测 26 字符）自相矛盾；
     *    按逐字复制优先原则用实际长度取模（见 spec §4 O-09）。digits 参数忽略（C-14 恒 5）。
     */
    fun steam(secret: ByteArray, timeSeconds: Long, period: Int = 30): String {
        require(period in 10..120) { "period must be 10..120, got $period" }
        val counter = Math.floorDiv(timeSeconds, period.toLong())
        val h = truncate(mac(OtpAlgorithm.SHA1, secret).doFinal(counterBytes(counter)))
        val sb = StringBuilder(5)
        var x = h
        repeat(5) {
            sb.append(STEAM_ALPHABET[x % STEAM_ALPHABET.length])
            x /= STEAM_ALPHABET.length
        }
        return sb.toString()
    }

    /**
     * 统一入口：按账目类型生成当前码（HOTP 用账户 counter，+1 由 UI 调 next 落盘）。
     * TEMPLATE 类型不在这里出码（要 pattern 渲染），走 [renderTemplate]。
     */
    fun codeFor(account: OtpAccount, timeSeconds: Long = System.currentTimeMillis() / 1000L): String =
        when (account.type) {
            OtpType.TOTP -> totp(
                Base32.decode(account.secret), timeSeconds, account.period,
                account.digits, account.algorithm,
            )
            OtpType.HOTP -> hotp(
                Base32.decode(account.secret), account.counter,
                account.digits, account.algorithm,
            )
            OtpType.STEAM -> steam(Base32.decode(account.secret), timeSeconds, account.period)
            OtpType.TEMPLATE -> error("TEMPLATE has no raw code; use renderTemplate()")
        }

    /** 剩余有效秒数（倒计时环用）。 */
    fun secondsRemaining(account: OtpAccount, nowMillis: Long = System.currentTimeMillis()): Int {
        if (account.type == OtpType.HOTP) return Int.MAX_VALUE
        val p = account.period.coerceIn(10, 120)
        return p - ((nowMillis / 1000L) % p).toInt()
    }

    // ---- 模板码（§4.4）----

    /**
     * 渲染模板输出。占位符：{code} 真 TOTP 码、{otp} 同 {code}、{time} 剩余秒、
     * {label} 账目标签、{counter} HOTP 计数、{secret} 原始 Base32。
     * MD5 型先替换 md5Input 再取 hex 截 outLength。
     */
    fun renderTemplate(account: OtpAccount, timeSeconds: Long = System.currentTimeMillis() / 1000L): String {
        val t = account.template ?: error("account ${account.id} has no template config")
        val code = try {
            when (account.type) {
                OtpType.STEAM -> steam(Base32.decode(account.secret), timeSeconds, account.period)
                OtpType.HOTP -> hotp(Base32.decode(account.secret), account.counter, account.digits, account.algorithm)
                else -> totp(Base32.decode(account.secret), timeSeconds, account.period, account.digits, account.algorithm)
            }
        } catch (_: IllegalArgumentException) {
            ""
        }
        val base = when (t.kind) {
            TemplateKind.URL, TemplateKind.TEXT -> fill(t.pattern, account, code, timeSeconds)
            TemplateKind.MD5 -> {
                val input = fill(t.md5Input, account, code, timeSeconds)
                md5Hex(input).take(t.outLength.coerceAtLeast(1))
            }
        }
        return if (t.kind == TemplateKind.MD5) base else fill(base, account, code, timeSeconds)
    }

    private fun fill(s: String, a: OtpAccount, code: String, timeSeconds: Long): String = s
        .replace("{code}", code)
        .replace("{otp}", code)
        .replace("{time}", timeSeconds.toString())
        .replace("{label}", a.label)
        .replace("{counter}", a.counter.toString())
        .replace("{secret}", a.secret)

    fun md5Hex(input: String): String =
        MessageDigest.getInstance("MD5").digest(input.encodeToByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun pow10(n: Int): Int {
        var r = 1
        repeat(n) { r *= 10 }
        return r
    }
}
