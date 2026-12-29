package com.example.yagimail.gateways

import jakarta.mail.Session
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.Test
import java.util.Properties
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessageHeadersTest {
    private fun message(headers: String): MimeMessage =
        MimeMessage(Session.getInstance(Properties()), "$headers\r\n\r\nbody\r\n".byteInputStream(Charsets.US_ASCII))

    @Test
    fun `ISO-2022-JPやUTF-8でエンコードされた件名と差出人名をデコードする`() {
        val mail =
            message(
                "Subject: =?ISO-2022-JP?B?GyRCQEE1YT1xGyhC?=\r\n" +
                    "From: =?UTF-8?B?5bGx55Sw?= <yamada@example.com>",
            )

        assertEquals("請求書", decodeSubject(mail))
        assertEquals("山田", extractDisplayName(mail.getHeader("From", null)))
    }

    @Test
    fun `件名がなければ一覧ではNo Subjectとし、インデックス用にはnullを返す。表示名がなければアドレスを返す`() {
        val mail = message("From: yamada@example.com")

        assertEquals(NO_SUBJECT, decodeSubject(mail))
        assertNull(decodeSubjectOrNull(mail))
        assertEquals("yamada@example.com", extractDisplayName(mail.getHeader("From", null)))
    }
}
