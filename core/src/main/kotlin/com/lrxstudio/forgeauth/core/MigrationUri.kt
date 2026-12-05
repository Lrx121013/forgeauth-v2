package com.lrxstudio.forgeauth.core

/**
 * Google Authenticator 迁移码（源文档 §4.7）。
 * otpauth-migration://offline?data=base64(protobuf)
 *
 * protobuf 结构（手写 varint，不引库）：
 *   顶层 field1 = entry (repeated, wire type 2)
 *   entry: 1 issuer(str) 2 label(str) 3 secret(bytes→Base32) 4 algorithm(enum 1/2/3)
 *          5 digits(enum) 6 period(enum→秒) 7 type(enum 1 TOTP / 2 HOTP) 8 counter(int64)
 *
 * data 若整体 XOR 9 字节密钥 "migration" 需先还原：先按明文解，失败再 XOR。
 */
object MigrationUri {

    private val XOR_KEY = "migration".toByteArray(Charsets.UTF_8)

    class MigrationError(message: String) : IllegalArgumentException(message)

    /** 从 URI 提取并解码 entries；自动处理 XOR 两态（§13-11）。 */
    fun parse(uri: String): List<OtpAccount> {
        if (!uri.startsWith("otpauth-migration://")) throw MigrationError("not a migration URI")
        val query = uri.substringAfter('?', "")
        val dataParam = query.split('&').firstOrNull { it.startsWith("data=", true) }
            ?: throw MigrationError("missing data param")
        val rawB64 = OtpUri.percentDecode(dataParam.substringAfter('='))
        val cleaned = rawB64.filterNot { it == '\n' || it == '\r' || it == ' ' }
        val bytes = try {
            java.util.Base64.getMimeDecoder().decode(cleaned)
        } catch (e: IllegalArgumentException) {
            try { java.util.Base64.getUrlDecoder().decode(cleaned) }
            catch (_: IllegalArgumentException) { throw MigrationError("data is not valid base64") }
        }
        if (bytes.isEmpty()) throw MigrationError("empty migration payload")

        // 两态尝试：明文优先，失败再 XOR（§4.7 / §13-11）
        return tryParseProtobuf(bytes)
            ?: tryParseProtobuf(xor(bytes, XOR_KEY))
            ?: throw MigrationError("payload is neither plain nor XOR-wrapped protobuf")
    }

    private fun xor(data: ByteArray, key: ByteArray): ByteArray =
        ByteArray(data.size) { i -> (data[i].toInt() xor key[i % key.size].toInt()).toByte() }

    /** 供 Backup.detectFormat 使用：首字节是否像 protobuf field1(len-delim)（§13-11 两态）。 */
    internal fun looksLikePayload(bytes: ByteArray): Boolean =
        bytes.isNotEmpty() && (bytes[0].toInt() and 0xFF) == 0x0A

    /** 顶层解析：期望首个字段是 field1/wire2(entry)。返回 null = 不是合法明文 protobuf。 */
    private fun tryParseProtobuf(payload: ByteArray): List<OtpAccount>? {
        return try {
            val out = ArrayList<OtpAccount>()
            var pos = 0
            while (pos < payload.size) {
                val (tag, np) = readVarint(payload, pos); pos = np
                val field = tag ushr 3
                val wire = (tag and 0x07).toInt()
                if (field != 1L || wire != 2) {
                    // 顶层未知字段：跳过（wire 类型决定跳法）
                    pos = skipField(payload, pos, wire)
                    continue
                }
                val (len, lp) = readVarint(payload, pos); pos = lp
                val entry = payload.copyOfRange(pos, pos + len.toInt())
                pos += len.toInt()
                out.add(parseEntry(entry))
            }
            if (out.isEmpty() || pos != payload.size) null else out
        } catch (_: Exception) {
            null
        }
    }

    private fun parseEntry(e: ByteArray): OtpAccount {
        var issuer = ""; var label = ""; var secretBytes = ByteArray(0)
        var alg = OtpAlgorithm.SHA1; var digits = 6; var period = 30
        var type = OtpType.TOTP; var counter = 0L
        var pos = 0
        while (pos < e.size) {
            val (tag, np) = readVarint(e, pos); pos = np
            val field = tag ushr 3
            val wire = (tag and 0x07).toInt()
            when {
                field == 1L && wire == 2 -> { val (s, p) = readLenDelimStr(e, pos); issuer = s; pos = p }
                field == 2L && wire == 2 -> { val (s, p) = readLenDelimStr(e, pos); label = s; pos = p }
                field == 3L && wire == 2 -> { val (b, p) = readLenDelimBytes(e, pos); secretBytes = b; pos = p }
                field == 4L && wire == 0 -> { val (v, p) = readVarint(e, pos); pos = p
                    alg = when (v.toInt()) { 1 -> OtpAlgorithm.SHA1; 2 -> OtpAlgorithm.SHA256; 3 -> OtpAlgorithm.SHA512; else -> OtpAlgorithm.SHA1 } }
                field == 5L && wire == 0 -> { val (v, p) = readVarint(e, pos); pos = p
                    digits = v.toInt().takeIf { it in 5..8 } ?: 6 }
                field == 6L && wire == 0 -> { val (v, p) = readVarint(e, pos); pos = p
                    period = v.toInt().takeIf { it >= 10 } ?: 30 }
                field == 7L && wire == 0 -> { val (v, p) = readVarint(e, pos); pos = p
                    type = if (v.toInt() == 2) OtpType.HOTP else OtpType.TOTP }
                field == 8L && wire == 0 -> { val (v, p) = readVarint(e, pos); pos = p; counter = v }
                else -> pos = skipField(e, pos, wire)
            }
        }
        val secret = Base32.encode(secretBytes)
        if (secret.isEmpty()) throw MigrationError("entry has empty secret")
        return OtpAccount(
            id = java.util.UUID.randomUUID().toString(),
            label = label.ifBlank { issuer },
            issuer = issuer,
            secret = secret,
            type = type,
            algorithm = alg,
            digits = digits,
            period = period,
            counter = counter,
        )
    }

    // ---- varint / wire helpers ----

    private fun readVarint(buf: ByteArray, from: Int): Pair<Long, Int> {
        var result = 0L
        var shift = 0
        var i = from
        while (true) {
            if (i >= buf.size) throw MigrationError("varint truncated")
            val b = buf[i].toInt() and 0xFF
            i++
            result = result or ((b and 0x7F).toLong() shl shift)
            if (b and 0x80 == 0) break
            shift += 7
            if (shift > 63) throw MigrationError("varint too long")
        }
        return result to i
    }

    private fun readLenDelimBytes(buf: ByteArray, from: Int): Pair<ByteArray, Int> {
        val (len, p) = readVarint(buf, from)
        val end = p + len.toInt()
        if (end > buf.size) throw MigrationError("length-delimited field overruns buffer")
        return buf.copyOfRange(p, end) to end
    }

    private fun readLenDelimStr(buf: ByteArray, from: Int): Pair<String, Int> {
        val (b, p) = readLenDelimBytes(buf, from)
        return String(b, Charsets.UTF_8) to p
    }

    private fun skipField(buf: ByteArray, from: Int, wire: Int): Int = when (wire) {
        0 -> readVarint(buf, from).second
        1 -> from + 8
        2 -> readLenDelimBytes(buf, from).second
        5 -> from + 4
        3, 4 -> throw MigrationError("group wire types unsupported")
        else -> throw MigrationError("bad wire type $wire")
    }

    /** 生成迁移 URI（测试往返用）。 */
    fun buildForTest(accounts: List<OtpAccount>, useXor: Boolean): String {
        val payload = ArrayList<Byte>()
        // 顶层每个 entry 必须包成 field1(wire2)+len，与 parse 侧对称
        for (a in accounts) {
            val entry = encodeEntry(a)
            payload.add(0x0A)                          // tag = field1<<3 | 2
            payload.addAll(writeVarint(entry.size.toLong()))
            payload.addAll(entry)
        }
        val bytes = if (useXor) xor(payload.toByteArray(), XOR_KEY) else payload.toByteArray()
        val b64 = java.util.Base64.getEncoder().encodeToString(bytes)
        return "otpauth-migration://offline?data=${OtpUri.percentEncode(b64)}"
    }

    /** 供 detectFormat 复用 XOR 逻辑（§13-11）。 */
    internal fun xorMigration(d: ByteArray): ByteArray = xor(d, XOR_KEY)

    private fun encodeEntry(a: OtpAccount): List<Byte> {
        val out = ArrayList<Byte>()
        fun tag(field: Long, wire: Int) = writeVarint((field shl 3) or wire.toLong())
        fun str(field: Int, s: String) {
            if (s.isEmpty()) return
            out.addAll(tag(field.toLong(), 2)); out.addAll(writeVarint(s.length.toLong())); out.addAll(s.toByteArray().toList())
        }
        fun varintField(field: Int, v: Long) {
            if (v == 0L) return
            out.addAll(tag(field.toLong(), 0)); out.addAll(writeVarint(v))
        }
        str(1, a.issuer); str(2, a.label)
        val sb = Base32.decode(a.secret)
        if (sb.isNotEmpty()) { out.addAll(tag(3L, 2)); out.addAll(writeVarint(sb.size.toLong())); out.addAll(sb.toList()) }
        varintField(4, when (a.algorithm) { OtpAlgorithm.SHA1 -> 1L; OtpAlgorithm.SHA256 -> 2L; OtpAlgorithm.SHA512 -> 3L })
        varintField(5, a.digits.toLong())
        varintField(6, a.period.toLong())
        varintField(7, if (a.type == OtpType.HOTP) 2L else 1L)
        varintField(8, a.counter)
        // 注意：field4/5/6 的枚举值 1 在 writeVarint 里非零会写出；digits 默认 6 也要写出来才能测往返
        return out
    }
}

// ---- protobuf 编码辅助（文件级，encodeEntry 内嵌 fun 调用之）----
private fun writeVarint(v: Long): List<Byte> {
    var x = v; val r = ArrayList<Byte>(); do {
        var b = (x and 0x7F).toInt(); x = x ushr 7
        if (x != 0L) b = b or 0x80
        r.add(b.toByte())
    } while (x != 0L); return r
}
