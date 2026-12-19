package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailDetail
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.dao.DataAccessResourceFailureException
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** IMAP でメールを変える操作が、検索インデックスにも反映されることを確かめる。 */
class MailIndexUpdatesTest {
    private val mailbox = testMailbox()
    private val mailboxRepository =
        mock(MailboxRepository::class.java).also {
            given(it.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(mailbox)
        }
    private val mailGateway = mock(MailGateway::class.java)
    private val mailIndexRepository = mock(MailIndexRepository::class.java)
    private val resolver = MailboxResolver(mailboxRepository)

    @Test
    fun `既読・未読にするとインデックスの既読も変える`() {
        MarkReadUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("1", "2"), false)

        verify(mailGateway).markRead(mailbox, "INBOX", listOf("1", "2"), false)
        verify(mailIndexRepository).markRead(TEST_MAILBOX_ID, "INBOX", listOf(1L, 2L), false)
    }

    @Test
    fun `スターを切り替えるとインデックスのスターも変える`() {
        given(mailGateway.toggleFlag(mailbox, "INBOX", "7")).willReturn(true)

        val isStarred = ToggleFlagUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "7")

        assertTrue(isStarred)
        verify(mailIndexRepository).markStarred(TEST_MAILBOX_ID, "INBOX", 7L, true)
    }

    @Test
    fun `メールを開くとインデックスでも既読にし、見つからなければ何もしない`() {
        val detail = MailDetail("7", "件名", "Alice", emptyList(), emptyList(), "2026/12/16 10:00", false, true, "本文", null)
        given(mailGateway.getMail(mailbox, "INBOX", "7")).willReturn(detail)
        val useCase = GetMailUseCase(resolver, mailGateway, mailIndexRepository)

        assertEquals(detail, useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "7"))
        verify(mailIndexRepository).markRead(TEST_MAILBOX_ID, "INBOX", listOf(7L), true)

        useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "8")
        verify(mailIndexRepository, never()).markRead(TEST_MAILBOX_ID, "INBOX", listOf(8L), true)
    }

    @Test
    fun `ゴミ箱に移すと元のフォルダの分をインデックスから消す`() {
        MoveToTrashUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("3", "x"))

        verify(mailGateway).moveToTrash(mailbox, "INBOX", listOf("3", "x"))
        verify(mailIndexRepository).delete(TEST_MAILBOX_ID, "INBOX", listOf(3L))
    }

    @Test
    fun `インデックスを更新できなくてもIMAPでの操作は成功として返す`() {
        willThrow(DataAccessResourceFailureException("DB is down"))
            .given(mailIndexRepository)
            .markRead(TEST_MAILBOX_ID, "INBOX", listOf(1L), true)

        MarkReadUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("1"), true)

        verify(mailGateway).markRead(mailbox, "INBOX", listOf("1"), true)
    }

    @Test
    fun `IMAPでの操作が失敗したらインデックスは変えない`() {
        willThrow(NoSuchElementException("No mails found"))
            .given(mailGateway)
            .markRead(mailbox, "INBOX", listOf("1"), true)

        runCatching {
            MarkReadUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("1"), true)
        }

        verifyNoInteractions(mailIndexRepository)
    }
}
