package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailConnectionVerifier
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerTarget
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UpdateMailboxUseCaseTest {
    private val mailboxRepository = mock(MailboxRepository::class.java)
    private val verifier = mock(MailConnectionVerifier::class.java)
    private val useCase = UpdateMailboxUseCase(MailboxResolver(mailboxRepository), mailboxRepository, verifier)

    private val current = testMailbox(imapPassword = "old-imap", smtpPassword = "old-smtp")
    private val input =
        MailboxInput(
            displayName = "Taro Yamada",
            emailAddress = "taro@example.com",
            imap = MailServerInput("imap.example.net", 993, MailSecurity.SSL_TLS, "taro", null),
            smtp = MailServerInput("smtp.example.net", 465, MailSecurity.SSL_TLS, "taro", "new-smtp"),
            trashFolder = "Trash",
            sentFolder = "Sent",
        )

    init {
        given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(current)
    }

    @Test
    fun `接続を確認してから保存し、省略されたパスワードは引き継ぐ`() {
        val updated = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, input)

        assertEquals("imap.example.net", updated.imap.host)
        assertEquals("old-imap", updated.imap.password)
        assertEquals("new-smtp", updated.smtp.password)
        verify(verifier).verify(updated)
        verify(mailboxRepository).update(updated)
    }

    @Test
    fun `接続できなければ保存しない`() {
        willThrow(MailConnectionException(MailServerTarget.SMTP, MailConnectionFailure.TLS))
            .given(verifier)
            .verify(input.toMailbox(TEST_MAILBOX_ID, TEST_USER_ID, current))

        assertFailsWith<MailConnectionException> { useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, input) }

        verify(mailboxRepository, never()).update(any(Mailbox::class.java) ?: current)
    }

    @Test
    fun `他人のメールボックスは更新できない`() {
        assertFailsWith<MailboxNotFoundException> { useCase.execute(UUID.randomUUID(), TEST_MAILBOX_ID, input) }

        verifyNoInteractions(verifier)
    }
}
