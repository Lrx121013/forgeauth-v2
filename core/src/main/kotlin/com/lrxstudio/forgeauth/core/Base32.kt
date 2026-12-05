package com.lrxstudio.forgeauth.core

/**
 * RFC 4648 Base32（源文档 §4.5 / §13-12）。
 *
 * 宽松解码规则（逐条实现，勿改）：
 *  - 忽略 空格 / \t / \r / \n / '-'，大小写不敏感，忽略 '=' padding；
 *  - 非法字符抛 IllegalArgumentException，消息必须含「字符 + 位置」；
 *  - 去 padding 后残组长度 ∉ {0,2,4,5,7} → 报错（1/3/6 是 RFC 非法余数）；
 *  - decode("") == 空数组 —— 与 encode 对称，属故意设计；
 *    空 secret 的业务校验在 OtpUri 层做，禁止在这里改（§13-12）。
 */
object Base32 {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private val DECODE = IntArray(128) { -1 }.also { tab ->
        for (i in ALPHABET.indices) tab[ALPHABET[i].code] = i
    }

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        // RFC 4648：每 5 字节一组出 8 字符；尾组按 take→charCount 表输出并补 pad。
        val sb = StringBuilder((data.size + 4) / 5 * 8)
        var i = 0
        while (i < data.size) {
            val take = minOf(5, data.size - i)
            var acc = 0L
            for (k in 0 until take) acc = (acc shl 8) or (data[i + k].toLong() and 0xFF)
            val charCount = intArrayOf(0, 2, 4, 5, 7, 8)[take]
            val shift = charCount * 5 - take * 8      // ≥0，把有效位推到高位
            acc = acc shl shift
            for (c in 0 until charCount) {
                sb.append(ALPHABET[((acc shr ((charCount - 1 - c) * 5)) and 0x1F).toInt()])
            }
            repeat(8 - charCount) { sb.append('=') }
            i += take
        }
        return sb.toString()
    }

    /**
     * 宽松解码。返回 BitArray 语义：按 5bit→8bit 重组，丢弃末尾不足 8bit 的残位。
     * @throws IllegalArgumentException 非法字符（含字符与原始下标位置）或非法残组长度。
     */
    fun decode(text: String): ByteArray {
        // 先剔除被允许的空白/连字符，但保留原始下标用于报错定位。
        val bits = ArrayList<Int>(text.length)          // 有效符号的 5bit 值序列
        var consumed = 0                                // 本组（8 符号）内已消费数
        for (idx in text.indices) {
            val c = text[idx]
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '-' || c == '=') continue
            val up = if (c.code in 'a'.code..'z'.code) c.uppercaseChar() else c
            val v = if (up.code < 128) DECODE[up.code] else -1
            if (v < 0) {
                throw IllegalArgumentException("Base32 illegal char '$c' at index $idx")
            }
            bits.add(v)
            consumed++
            if (consumed == 8) consumed = 0
        }
        // 合法余数集合（按 8 符号一组切分后，尾巴符号数允许 0/2/4/5/7；1/3/6 非法）
        if (consumed == 1 || consumed == 3 || consumed == 6) {
            throw IllegalArgumentException("Base32 incomplete group of $consumed symbol(s); expected 0,2,4,5,7")
        }
        if (bits.isEmpty()) return ByteArray(0)           // §13-12：decode("")==空数组

        // 5bit × n → 字节流，丢弃尾部不足 8bit 残位
        val totalBits = bits.size * 5
        val out = ByteArray(totalBits / 8)
        var acc = 0
        var accBits = 0
        var o = 0
        for (v in bits) {
            acc = (acc shl 5) or v
            accBits += 5
            if (accBits >= 8) {
                out[o++] = ((acc shr (accBits - 8)) and 0xFF).toByte()
                accBits -= 8
                acc = acc and ((1 shl accBits) - 1)
            }
        }
        check(o == out.size)
        return out
    }

    /** 仅判定是否为可解码的非空 secret（供业务层用；不在这里做空值策略）。 */
    fun isValidSecret(text: String): Boolean = try {
        decode(text).isNotEmpty()
    } catch (_: IllegalArgumentException) {
        false
    }
}
