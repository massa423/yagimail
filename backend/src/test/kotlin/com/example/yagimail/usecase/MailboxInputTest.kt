package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.model.InvalidRequestException
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MailboxInputTest {
    private fun input(
        emailAddress: String = "taro@example.com",
        imapHost: String = "imap.example.com",
        imapPort: Int = 993,
        imapPassword: String? = "new-imap",
        smtpPassword: String? = "new-smtp",
    ) = MailboxInput(
        displayName = " Taro ",
        emailAddress = emailAddress,
        imap = MailServerInput(imapHost, imapPort, MailSecurity.SSL_TLS, "taro@example.com", imapPassword),
        smtp = MailServerInput("smtp.example.com", 587, MailSecurity.STARTTLS, "taro@example.com", smtpPassword),
        trashFolder = "[Gmail]/Trash",
        sentFolder = "[Gmail]/Sent Mail",
    )

    @Test
    fun `入力からメールボックスを組み立てる`() {
        val mailbox = input().toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current = null)

        assertEquals("Taro", mailbox.displayName)
        assertEquals("new-imap", mailbox.imap.password)
        assertEquals("new-smtp", mailbox.smtp.password)
        assertEquals("[Gmail]/Sent Mail", mailbox.sentFolder)
    }

    @Test
    fun `更新時にパスワードを省略すると現在の値を引き継ぐ`() {
        val current = testMailbox(imapPassword = "old-imap", smtpPassword = "old-smtp")

        val mailbox = input(imapPassword = null, smtpPassword = "").toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current)

        assertEquals("old-imap", mailbox.imap.password)
        assertEquals("old-smtp", mailbox.smtp.password)
    }

    @Test
    fun `新規登録でパスワードがなければエラー`() {
        assertFailsWith<InvalidRequestException> {
            input(imapPassword = null).toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current = null)
        }
    }

    @Test
    fun `不正なメールアドレスはエラー`() {
        assertFailsWith<InvalidRequestException> {
            input(emailAddress = "not-an-email").toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current = null)
        }
    }

    @Test
    fun `URLやポート付きのホストはエラー`() {
        for (host in listOf("https://imap.example.com", "imap.example.com:993", "", "imap example.com")) {
            assertFailsWith<InvalidRequestException>(host) {
                input(imapHost = host).toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current = null)
            }
        }
    }

    @Test
    fun `範囲外のポートはエラー`() {
        assertFailsWith<InvalidRequestException> {
            input(imapPort = 70000).toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current = null)
        }
    }
}
