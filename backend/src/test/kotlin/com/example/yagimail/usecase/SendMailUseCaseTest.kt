package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailSenderGateway
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.domain.model.OutgoingMail
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willThrow
import org.mockito.InOrder
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.util.UUID
import kotlin.test.assertFailsWith

class SendMailUseCaseTest {
    private val mailboxRepository = mock(MailboxRepository::class.java)
    private val mailSenderGateway = mock(MailSenderGateway::class.java)
    private val mailGateway = mock(MailGateway::class.java)
    private val sendMailUseCase = SendMailUseCase(MailboxResolver(mailboxRepository), mailSenderGateway, mailGateway)

    private val mailbox = testMailbox()
    private val mail =
        OutgoingMail(
            to = listOf("a@example.com"),
            cc = emptyList(),
            bcc = emptyList(),
            subject = "テスト件名",
            body = "テスト本文です。",
        )
    private val sentMessage = "Message-ID: <test@example.com>\r\n\r\nテスト本文です。".toByteArray()

    init {
        given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(mailbox)
    }

    @Test
    fun `送信したメッセージをそのまま送信済みフォルダへ保存する`() {
        given(mailSenderGateway.send(mailbox, mail)).willReturn(sentMessage)

        sendMailUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, mail)

        val order: InOrder = inOrder(mailSenderGateway, mailGateway)
        order.verify(mailSenderGateway).send(mailbox, mail)
        // Message-ID を保つため、送信時のバイト列がそのまま渡ること
        order.verify(mailGateway).appendToSent(mailbox, sentMessage)
    }

    @Test
    fun `送信済みフォルダへの保存に失敗しても例外を投げない`() {
        given(mailSenderGateway.send(mailbox, mail)).willReturn(sentMessage)
        willThrow(RuntimeException("IMAP append failed"))
            .given(mailGateway)
            .appendToSent(mailbox, sentMessage)

        sendMailUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, mail)

        verify(mailSenderGateway).send(mailbox, mail)
    }

    @Test
    fun `送信に失敗した場合は送信済みフォルダへ保存しない`() {
        willThrow(RuntimeException("SMTP error")).given(mailSenderGateway).send(mailbox, mail)

        assertFailsWith<RuntimeException> { sendMailUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, mail) }

        verify(mailGateway, never()).appendToSent(mailbox, sentMessage)
    }

    @Test
    fun `他人のメールボックスからは送信しない`() {
        val otherUserId = UUID.randomUUID()

        assertFailsWith<MailboxNotFoundException> { sendMailUseCase.execute(otherUserId, TEST_MAILBOX_ID, mail) }

        verifyNoInteractions(mailSenderGateway, mailGateway)
    }
}
