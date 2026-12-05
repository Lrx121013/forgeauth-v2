package com.lrxstudio.forgeauth.core

/**
 * otpauth:// URI 双向转换（源文档 §4.6）。
 * percent 编解码自实现，core 保持零 Android 依赖（spec A-08）。
 */
object OtpUri {

    private val UNRESERVED: Set<Char> = (('A'..'Z') + ('a'..'z') + ('0'..'9') + setOf('-', '_', '.', '~')).toSet()

    fun percentEncode(s: String): String = buildString {
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch in UNRESERVED) append(ch) else append("%%%02X".format(c))
        }
    }

    fun percentDecode(s: String): String {
        val bytes = ArrayList<Byte>(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length) {
                val hi = Character.digit(s[i + 1], 16)
                val lo = Character.digit(s[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    bytes.add(((hi shl 4) or lo).toByte())
                    i += 3
                    continue
                }
            }
            // '+' 仅在 query 上下文惯例为空格；本解码器同时用于 base64 段（迁移码 data），
            // percentEncode 从不生成裸 '+'（会编成 %2B），因此保持字面量最安全。
            bytes.add(c.code.toByte())
            i++
        }
        return String(bytes.toByteArray(), Charsets.UTF_8)
    }

    /** 解析结果：字段全部已 percent-decode。 */
    data class Parsed(
        val type: OtpType,
        val label: String,          // 已去掉 "Issuer:" 前缀后的显示名
        val issuer: String,         // issuer 参数优先规则见 parse()
        val secret: String,
        val algorithm: OtpAlgorithm,
        val digits: Int,
        val period: Int,
        val counter: Long,
    )

    class ParseError(message: String) : IllegalArgumentException(message)

    /**
     * 解析 otpauth://totp|hotp|steam/Label?secret=...&issuer=...
     * label 里的 "Issuer:name" 前缀优先 issuer 参数（§4.6 原文）。
     */
    fun parse(uri: String): Parsed {
        val schemeSep = uri.indexOf("://")
        if (!uri.startsWith("otpauth://") || schemeSep < 0) throw ParseError("not an otpauth URI")
        val rest = uri.substringAfter("otpauth://")
        val typeSeg = rest.substringBefore('/').lowercase()
        val type = when (typeSeg) {
            "totp" -> OtpType.TOTP
            "hotp" -> OtpType.HOTP
            "steam" -> OtpType.STEAM
            "template" -> OtpType.TEMPLATE
            else -> throw ParseError("unknown otpauth type '$typeSeg'")
        }
        val pathAndQuery = rest.substringAfter('/', "")
        val pathRaw = pathAndQuery.substringBefore('?')
        val query = pathAndQuery.substringAfter('?', "")

        val labelFull = percentDecode(pathRaw.trimStart('/').substringBeforeLast('/') .ifEmpty { pathRaw.trimStart('/') })
        val params = HashMap<String, String>()
        if (query.isNotEmpty()) {
            for (pair in query.split('&')) {
                if (pair.isEmpty()) continue
                val k = pair.substringBefore('=').lowercase()
                val v = percentDecode(pair.substringAfter('=', ""))
                params[k] = v
            }
        }

        // label 前缀优先 issuer
        val colonIdx = labelFull.indexOf(':')
        val labelIssuerPrefix = if (colonIdx > 0) labelFull.substring(0, colonIdx).trim() else ""
        val labelName = if (colonIdx > 0) labelFull.substring(colonIdx + 1).trim() else labelFull
        val issuer = labelIssuerPrefix.ifEmpty { params["issuer"].orEmpty() }

        val secret = params["secret"] ?: throw ParseError("missing secret parameter")
        // §13-12：空 secret 的业务拦截在这里做，不在 Base32 里改
        if (secret.isBlank()) throw ParseError("empty secret")

        val algorithm = when (params["algorithm"]?.uppercase()) {
            "SHA256" -> OtpAlgorithm.SHA256
            "SHA512" -> OtpAlgorithm.SHA512
            null, "", "SHA1" -> OtpAlgorithm.SHA1
            else -> throw ParseError("unknown algorithm '${params["algorithm"]}'")
        }
        val digits = params["digits"]?.toIntOrNull() ?: 6
        if (digits !in 5..8) throw ParseError("digits must be 5..8")
        val period = params["period"]?.toIntOrNull() ?: 30
        if (period !in 10..120) throw ParseError("period must be 10..120")
        val counter = params["counter"]?.toLongOrNull() ?: 0L

        return Parsed(type, labelName, issuer, secret.uppercase(), algorithm, digits, period, counter)
    }

    /** 生成账户 → otpauth URI（导出批量用）。 */
    fun build(a: OtpAccount): String {
        require(a.secret.isNotBlank()) { "cannot export account ${a.id}: empty secret" }
        val sb = StringBuilder("otpauth://")
        sb.append(
            when (a.type) {
                OtpType.TOTP -> "totp"
                OtpType.HOTP -> "hotp"
                OtpType.STEAM -> "steam"
                OtpType.TEMPLATE -> "template"
            },
        ).append('/')
        val labelPath = if (a.issuer.isNotEmpty()) "${a.issuer}:${a.label}" else a.label
        sb.append(percentEncode(labelPath))
        sb.append("?secret=").append(percentEncode(a.secret))
        if (a.issuer.isNotEmpty()) sb.append("&issuer=").append(percentEncode(a.issuer))
        when (a.type) {
            OtpType.STEAM -> { /* C-14: 恒 5 位 SHA1，不写 digits/algorithm */ }
            OtpType.HOTP -> {
                sb.append("&algorithm=").append(a.algorithm.name)
                sb.append("&digits=").append(a.digits)
                sb.append("&counter=").append(a.counter)
            }
            OtpType.TOTP -> {
                if (a.algorithm != OtpAlgorithm.SHA1) sb.append("&algorithm=").append(a.algorithm.name)
                if (a.digits != 6) sb.append("&digits=").append(a.digits)
                if (a.period != 30) sb.append("&period=").append(a.period)
            }
            OtpType.TEMPLATE -> {
                a.template?.let {
                    sb.append("&kind=").append(it.kind.name)
                    sb.append("&pattern=").append(percentEncode(it.pattern))
                }
            }
        }
        return sb.toString()
    }

    /** 从任意文本里嗅探第一条 otpauth URI（粘贴自动识别，§7.3 添加页）。 */
    fun findFirst(text: String): String? =
        Regex("otpauth://[A-Za-z0-9._~:/?%=&+@\\[\\]!$'*(),;-]+")
            .find(text)?.value?.trimEnd('"', '\'', ' ', ',', ';')
}
