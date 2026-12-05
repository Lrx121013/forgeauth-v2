package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** §12：Base32 往返 / 非法字符 / padding / 残组矩阵。 */
class Base32Test {

    @Test fun `rfc4648 known encodings`() {
        assertEquals("MY======", Base32.encode("f".toByteArray()))
        assertEquals("MZXQ====", Base32.encode("fo".toByteArray()))
        assertEquals("MZXW6===", Base32.encode("foo".toByteArray()))
        assertEquals("MZXW6YQ=", Base32.encode("foob".toByteArray()))
        assertEquals("MZXW6YTB", Base32.encode("fooba".toByteArray()))
        assertEquals("MZXW6YTBOI======", Base32.encode("foobar".toByteArray()))
    }

    @Test fun `roundtrip binary`() {
        for (len in 0..40) {
            val b = ByteArray(len) { (it * 7 + 3).toByte() }
            assertArrayEquals(b, Base32.decode(Base32.encode(b)), "len=$len")
        }
    }

    @Test fun `decode empty is empty array - deliberate symmetry per 13-12`() {
        assertEquals(0, Base32.decode("").size)
        assertEquals("", Base32.encode(ByteArray(0)))
    }

    @Test fun `lenient decoding ignores spaces dashes case padding`() {
        val expect = "foobar".toByteArray()
        assertArrayEquals(expect, Base32.decode("mzxw6ytboi"))
        assertArrayEquals(expect, Base32.decode("MZXW 6YTB OI=="))
        assertArrayEquals(expect, Base32.decode("MZXW-6YTB\nOI=\r"))
    }

    @Test fun `illegal char message contains char and index`() {
        val e = assertThrows<IllegalArgumentException> { Base32.decode("AB!DE") }.message ?: ""
        assert('!' in e && "2" in e) { "expected char+index in: $e" }
    }

    @Test fun `remainder group sizes matrix illegal one three six legal zero two four five seven`() {
        // 尾部符号数 n（mod 8）决定合法性
        val legal = intArrayOf(0, 2, 4, 5, 7)
        val illegal = intArrayOf(1, 3, 6)
        for (n in legal) {
            // 8 的整数倍前缀 + n 个尾巴符号；encode 实际只会产生这些余数
            val s = "GEZTFOOB" + "A".repeat(n)
            runCatching { Base32.decode(s) }.onFailure { throw AssertionError("tail=$n should be legal: ${it.message}") }
        }
        for (n in illegal) {
            val s = "GEZTFOOB" + "A".repeat(n)
            assertThrows<IllegalArgumentException> { Base32.decode(s) }
        }
    }
}
