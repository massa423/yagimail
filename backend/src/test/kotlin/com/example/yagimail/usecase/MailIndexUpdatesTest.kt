package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailDetail
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyCollection
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.dao.DataAccessResourceFailureException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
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

    private val detail = MailDetail("7", "件名", "Alice", emptyList(), emptyList(), "2026/12/16 10:00", false, true, "本文", null)

    @Test
    fun `既読・未読にするとインデックスの既読も変える`() {
        MarkReadUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("1", "2"), false)

        verify(mailGateway).markRead(mailbox, "INBOX", listOf("1", "2"), false)
        verify(mailIndexRepository).markRead(TEST_MAILBOX_ID, "INBOX", listOf(1L, 2L), false)
    }

    @Test
    fun `スターを切り替えるとインデックスのスターも変え、数値でないメールIDならインデックスは変えない`() {
        given(mailGateway.toggleFlag(mailbox, "INBOX", "7")).willReturn(true)
        val useCase = ToggleFlagUseCase(resolver, mailGateway, mailIndexRepository)

        assertTrue(useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "7"))
        verify(mailIndexRepository).markStarred(TEST_MAILBOX_ID, "INBOX", 7L, true)

        useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "x")
        verify(mailIndexRepository, never()).markStarred(eq(TEST_MAILBOX_ID) ?: TEST_MAILBOX_ID, anyString() ?: "", anyLong(), eq(false))
    }

    @Test
    fun `メールを開くとインデックスでも既読にする`() {
        given(mailGateway.getMail(mailbox, "INBOX", "7")).willReturn(detail)

        assertEquals(
            detail,
            GetMailUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "7"),
        )

        verify(mailIndexRepository).markRead(TEST_MAILBOX_ID, "INBOX", listOf(7L), true)
    }

    @Test
    fun `開こうとしたメールがなければ、検索結果に古いメールが残っているかもしれないのでインデックスから消す`() {
        assertNull(GetMailUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "8"))

        verify(mailIndexRepository).delete(TEST_MAILBOX_ID, "INBOX", listOf(8L))
        verify(
            mailIndexRepository,
            never(),
        ).markRead(eq(TEST_MAILBOX_ID) ?: TEST_MAILBOX_ID, anyString() ?: "", anyCollection(), anyBoolean())
    }

    @Test
    fun `ゴミ箱に移すと元のフォルダの分をインデックスから消す`() {
        MoveToTrashUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("3", "x"))

        verify(mailGateway).moveToTrash(mailbox, "INBOX", listOf("3", "x"))
        verify(mailIndexRepository).delete(TEST_MAILBOX_ID, "INBOX", listOf(3L))
    }

    @Test
    fun `インデックスを更新できなくてもIMAPでの操作は成功として返す`() {
        val dbDown = DataAccessResourceFailureException("DB is down")
        willThrow(dbDown).given(mailIndexRepository).markRead(TEST_MAILBOX_ID, "INBOX", listOf(1L), true)
        willThrow(dbDown).given(mailIndexRepository).markRead(TEST_MAILBOX_ID, "INBOX", listOf(7L), true)
        willThrow(dbDown).given(mailIndexRepository).markStarred(TEST_MAILBOX_ID, "INBOX", 7L, true)
        willThrow(dbDown).given(mailIndexRepository).delete(TEST_MAILBOX_ID, "INBOX", listOf(3L))
        given(mailGateway.toggleFlag(mailbox, "INBOX", "7")).willReturn(true)
        given(mailGateway.getMail(mailbox, "INBOX", "7")).willReturn(detail)

        MarkReadUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("1"), true)
        assertTrue(ToggleFlagUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "7"))
        MoveToTrashUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("3"))
        assertEquals(
            detail,
            GetMailUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", "7"),
        )

        verify(mailGateway).markRead(mailbox, "INBOX", listOf("1"), true)
        verify(mailGateway).moveToTrash(mailbox, "INBOX", listOf("3"))
    }

    @Test
    fun `IMAPでの操作が失敗したら、その失敗を返してインデックスは変えない`() {
        willThrow(NoSuchElementException("No mails found"))
            .given(mailGateway)
            .markRead(mailbox, "INBOX", listOf("1"), true)

        assertFailsWith<NoSuchElementException> {
            MarkReadUseCase(resolver, mailGateway, mailIndexRepository).execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", listOf("1"), true)
        }

        verifyNoInteractions(mailIndexRepository)
    }
}
