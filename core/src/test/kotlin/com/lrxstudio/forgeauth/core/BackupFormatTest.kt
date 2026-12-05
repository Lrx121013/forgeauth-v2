package com.lrxstudio.forgeauth.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** §12：Aegis / andOTP / 2FAS fixture 解析。 */
class BackupFormatTest {

    private val aegis = """
        {"version":4,"metadata":{"name":"aegis","previousFileName":"aegis.json",
        "encryption":{"uuid":"x","scheme":"aes-gcm","password_nonce":0}},
        "entries":[{"type":"totp","name":"GitHub","issuer":"github.com","note":"",
        "mode":"sha1","algorithm":"sha1","digits":6,"period":30,"algo":"sha1",
        "secret":"JBSWY3DPEHPK3PXP","slots":[],"icon":null,"sortOrder":0,
        "uuid":"9f1c8e10-0000-0000-0000-000000000000","x2":"abc","kdf_params":null}]}
    """.trimIndent()

    private val andotp = """
        [{"otp_type":"totp","secret":"JBSWY3DPEHPK3PXP","issuer_name":"AWS",
          "label":"root","algorithm":"SHA1","digits":6,"period":30}]
    """.trimIndent()

    private val twofas = """
        {"services":[{"name":"Google","secret":"JBSWY3DPEHPK3PXP","otp_type":"totp",
        "digits":6,"algorithm":"sha1","period":30,"issuer":"google.com"}],
        "meta":{"version":2}}
    """.trimIndent()

    @Test fun `detects aegis`() {
        assertEquals(BackupFormat.AEGIS, Backup.detectFormat(aegis.toByteArray()))
    }

    @Test fun `detects andotp`() {
        assertEquals(BackupFormat.ANDOTP, Backup.detectFormat(andotp.toByteArray()))
    }

    @Test fun `detects 2fas`() {
        assertEquals(BackupFormat.TFA_AUTHENTICATOR, Backup.detectFormat(twofas.toByteArray()))
    }

    @Test fun `detects uri list`() {
        val s = "otpauth://totp/A:b?secret=JBSWY3DPEHPK3PXP\notpauth://hotp/C?secret=AAAAAAAA&counter=1"
        assertEquals(BackupFormat.URI_LIST, Backup.detectFormat(s.toByteArray()))
    }

    @Test fun `unknown for garbage`() {
        assertEquals(BackupFormat.UNKNOWN, Backup.detectFormat("hello".toByteArray()))
    }

    @Test fun `andotp plaintext parses to accounts`() {
        val v = Backup.decode(andotp.toByteArray(), "")
        assertEquals(1, v.accounts.size)
        assertEquals("JBSWY3DPEHPK3PXP", v.accounts[0].secret)
        // andOTP 的 otp_type 不在自有 schema 字段表内，宽松解码取默认 TOTP
        assertEquals(OtpType.TOTP, v.accounts[0].type)
    }
}
