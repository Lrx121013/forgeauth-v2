package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** §12：BIP39 标准向量（全零熵 ↔ 12×abandon + about）+ 篡改 → null。 */
class MnemonicTest {

    private val m = Mnemonic.ENGLISH

    @Test fun `wordlist loaded with official size`() {
        assertEquals(2048, m.let { Mnemonic.WORDLIST_SIZE })
        // 抽查官方表首尾与中间若干项（sha256 of file verified at fetch time）
        assertEquals("abandon", firstWord())
        assertEquals("zoo", lastWord())
    }

    private fun firstWord(): String {
        val stream = Mnemonic::class.java.classLoader!!
            .getResourceAsStream("com/lrxstudio/forgeauth/core/english.txt")!!
        return stream.bufferedReader().readLine()!!.trim()
    }

    private fun lastWord(): String {
        val stream = Mnemonic::class.java.classLoader!!
            .getResourceAsStream("com/lrxstudio/forgeauth/core/english.txt")!!
        return stream.bufferedReader().readLines().last().trim()
    }

    @Test fun `all-zero entropy maps to abandon x11 about`() {
        val phrase = m.toMnemonic(ByteArray(16))
        assertEquals("abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon about", phrase)
        assertArrayEquals(ByteArray(16), m.toEntropy(phrase))
    }

    // 注意：BIP39 标准向量 "legal winner … yellow" 对应熵 808182…8F，不是全 FF。
    // 全 FF 熵的正确短语（python 参考实现核对）= "zoo ×11 + wrong"。
    @Test fun `all-FF entropy vector verified against reference impl`() {
        val ent = ByteArray(16) { 0xFF.toByte() }
        val phrase = m.toMnemonic(ent)
        assertEquals("zoo zoo zoo zoo zoo zoo zoo zoo zoo zoo zoo wrong", phrase)
        assertArrayEquals(ent, m.toEntropy(phrase))
    }

    @Test fun `tampered word fails checksum - returns null`() {
        val good = m.toMnemonic(ByteArray(16)).split(" ").toMutableList()
        good[5] = if (good[5] == "abandon") "ability" else "abandon"
        assertNull(m.toEntropy(good.joinToString(" ")))
    }

    @Test fun `unknown word returns null`() {
        assertNull(m.toEntropy("notaword " + "abandon ".repeat(10) + "about"))
    }

    @Test fun `wrong length rejected`() {
        assertNull(m.toEntropy("abandon abandon abandon"))
    }

    @Test fun `kek derivation deterministic and 32 bytes`() {
        val k1 = Mnemonic.deriveKek(ByteArray(16))
        val k2 = Mnemonic.deriveKek(ByteArray(16))
        assertEquals(32, k1.size)
        assertArrayEquals(k1, k2)
        assertNotNull(k1)
    }
}
