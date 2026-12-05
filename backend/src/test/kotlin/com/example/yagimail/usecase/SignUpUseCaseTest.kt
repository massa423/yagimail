package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailConnectionVerifier
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.GoogleIdentity
import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerTarget
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.domain.model.SignupNotAllowedException
import com.example.yagimail.domain.model.User
import com.example.yagimail.domain.model.UserAlreadyExistsException
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.SimpleTransactionStatus
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SignUpUseCaseTest {
    private val userRepository = mock(UserRepository::class.java)
    private val mailboxRepository = mock(MailboxRepository::class.java)
    private val verifier = mock(MailConnectionVerifier::class.java)
    private val transactionManager =
        mock(PlatformTransactionManager::class.java).also {
            given(it.getTransaction(any())).willReturn(SimpleTransactionStatus())
        }
    private val transactionTemplate = TransactionTemplate(transactionManager)

    private fun useCase(allowedEmails: String = "") =
        SignUpUseCase(userRepository, mailboxRepository, verifier, SignupPolicy(allowedEmails), transactionTemplate)

    private val identity = GoogleIdentity(sub = "google-sub-1", email = "taro@example.com", name = "Taro")
    private val input =
        MailboxInput(
            displayName = "Taro",
            emailAddress = "taro@example.com",
            imap = MailServerInput("imap.example.com", 993, MailSecurity.SSL_TLS, "taro@example.com", "imap-pass"),
            smtp = MailServerInput("smtp.example.com", 587, MailSecurity.STARTTLS, "taro@example.com", "smtp-pass"),
            trashFolder = "Trash",
            sentFolder = "Sent",
        )

    @Test
    fun `接続を確認してからユーザーとメールボックスを登録する`() {
        val user = useCase().execute(identity, input)

        assertEquals("google-sub-1", user.googleSub)
        assertEquals("taro@example.com", user.email)
        val mailboxCaptor = ArgumentCaptor.forClass(Mailbox::class.java)
        verify(verifier).verify(any(Mailbox::class.java) ?: dummyMailbox())
        verify(userRepository).create(user)
        verify(mailboxRepository).create(mailboxCaptor.capture() ?: dummyMailbox())
        assertEquals(user.id, mailboxCaptor.value.userId)
        assertEquals("imap-pass", mailboxCaptor.value.imap.password)
    }

    @Test
    fun `許可リストに含まれていなければ登録しない`() {
        assertFailsWith<SignupNotAllowedException> { useCase(allowedEmails = "hanako@example.com").execute(identity, input) }

        verify(userRepository, never()).create(any(User::class.java) ?: dummyUser())
    }

    @Test
    fun `許可リストはメールアドレスの大文字小文字を区別しない`() {
        useCase(allowedEmails = " TARO@example.com , hanako@example.com").execute(identity, input)

        verify(userRepository).create(any(User::class.java) ?: dummyUser())
    }

    @Test
    fun `既に登録済みならエラー`() {
        given(
            userRepository.findByGoogleSub("google-sub-1"),
        ).willReturn(User(UUID.randomUUID(), "google-sub-1", "taro@example.com", "Taro"))

        assertFailsWith<UserAlreadyExistsException> { useCase().execute(identity, input) }

        verify(userRepository, never()).create(any(User::class.java) ?: dummyUser())
    }

    @Test
    fun `接続できなければ何も保存しない`() {
        willThrow(MailConnectionException(MailServerTarget.IMAP, MailConnectionFailure.AUTH))
            .given(verifier)
            .verify(any(Mailbox::class.java) ?: dummyMailbox())

        val e = assertFailsWith<MailConnectionException> { useCase().execute(identity, input) }

        assertEquals(MailConnectionFailure.AUTH, e.reason)
        verify(userRepository, never()).create(any(User::class.java) ?: dummyUser())
        verify(mailboxRepository, never()).create(any(Mailbox::class.java) ?: dummyMailbox())
    }

    // Mockito の any() は null を返すため、Kotlin の非 null 引数に渡すためのダミー
    private fun dummyUser() = User(UUID.randomUUID(), "", "", "")

    private fun dummyMailbox() = com.example.yagimail.testMailbox()
}
