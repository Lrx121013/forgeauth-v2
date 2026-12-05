package com.lrxstudio.forgeauth.core

import java.security.MessageDigest

/**
 * BIP39 助记词（源文档 §5.1）。
 * 标准英文词表 + SHA256 校验位；entropy(128bit) → 12 词。
 * KEK = PBKDF2-HMAC-SHA256(entropy, salt="forgeauth-mnemonic-v1", 600_000, 32B)。
 *
 * 词表以 core 资源文件 `english.txt`（官方 bitcoin/bips，sha256 见测试）随 jar 分发，
 * 由 [Companion.ENGLISH] 从 classloader 加载 —— app 与 JVM 单测共用同一份（spec A-05）。
 */
class Mnemonic(private val words: List<String>) {

    init {
        require(words.size == WORDLIST_SIZE) { "bip39 english wordlist must have $WORDLIST_SIZE words" }
    }

    /** entropy → 助记词（12 词 = 128bit）。 */
    fun toMnemonic(entropy: ByteArray): String {
        require(entropy.size == ENTROPY_BYTES) { "only 128-bit entropy supported for 12-word phrase" }
        val bits = StringBuilder()
        for (b in entropy) bits.append(String.format("%8s", Integer.toBinaryString(b.toInt() and 0xFF)).replace(' ', '0'))
        val checksumBits = MessageDigest.getInstance("SHA-256").digest(entropy)[0].toInt() and 0xFF
        val csLen = ENTROPY_BYTES * 8 / 32   // 128/32 = 4，CS = ENT/32
        val cs = String.format("%8s", Integer.toBinaryString(checksumBits)).replace(' ', '0').substring(0, csLen)
        bits.append(cs)
        return bits.toString().chunkExact(11).joinToString(" ") { idx -> words[idx.toInt(2)] }
    }

    /** 助记词 → entropy；校验位不符返回 null（§12 篡改单词→null）。 */
    fun toEntropy(phrase: String): ByteArray? {
        val list = phrase.trim().lowercase().split(Regex("\\s+"))
        if (list.size != 12) return null
        val bits = StringBuilder()
        for (w in list) {
            val idx = words.indexOf(w)
            if (idx < 0) return null
            bits.append(String.format("%11s", Integer.toBinaryString(idx)).replace(' ', '0'))
        }
        val entLen = bits.length - CS_BITS
        val entropy = ByteArray(entLen / 8)
        for (i in entropy.indices) entropy[i] = bits.substring(i * 8, i * 8 + 8).toInt(2).toByte()
        val givenCs = bits.substring(entLen)
        val expectCs = String.format(
            "%8s",
            Integer.toBinaryString(MessageDigest.getInstance("SHA-256").digest(entropy)[0].toInt() and 0xFF),
        ).replace(' ', '0').substring(0, CS_BITS)
        return if (givenCs == expectCs) entropy else null
    }

    /** 助记词短语是否全部合法（UI 实时校验用，不做熵校验）。 */
    fun isValidPhraseFormat(phrase: String): Boolean =
        phrase.trim().lowercase().split(Regex("\\s+")).all { it in words }

    companion object {
        const val WORDLIST_SIZE = 2048
        const val ENTROPY_BYTES = 16
        private const val CS_BITS = 4

        /** 官方英文词表（core/resources 加载，进程内缓存）。 */
        val ENGLISH: Mnemonic by lazy { loadEnglish() }

        private fun loadEnglish(): Mnemonic {
            val stream = Mnemonic::class.java.classLoader
                ?.getResourceAsStream("com/lrxstudio/forgeauth/core/english.txt")
                ?: error("bip39 english.txt resource missing from core jar")
            val list = stream.bufferedReader(Charsets.UTF_8).use { r ->
                r.readLines().map { it.trim() }.filter { it.isNotEmpty() }
            }
            return Mnemonic(list)
        }

        /**
         * KEK 派生（§5.1）：PBKDF2-HMAC-SHA256(entropy, salt="forgeauth-mnemonic-v1", 600k, 32B)。
         * password 取 entropy 的十六进制文本 —— 纯 ASCII，避免 char 转换篡改高位字节。
         */
        const val KEK_SALT = "forgeauth-mnemonic-v1"

        fun deriveKek(entropy: ByteArray): ByteArray {
            val pass = entropy.joinToString("") { "%02x".format(it.toInt() and 0xFF) }.toCharArray()
            try {
                return Crypto.pbkdf2Sha256(
                    password = pass,
                    salt = KEK_SALT.toByteArray(Charsets.UTF_8),
                    iterations = Crypto.PBKDF2_ITER,
                    keyLenBits = Crypto.KEY_LEN * 8,
                )
            } finally {
                java.util.Arrays.fill(pass, ' ')
            }
        }

        private fun String.chunkExact(size: Int): List<String> =
            chunked(size).also { require(it.last().length == size) }
    }
}
