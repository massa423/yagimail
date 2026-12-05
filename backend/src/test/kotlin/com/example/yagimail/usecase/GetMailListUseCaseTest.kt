package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailListSnapshotRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailListSnapshot
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.testMailbox
import jakarta.mail.MessagingException
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GetMailListUseCaseTest {
    private val mailboxRepository = mock(MailboxRepository::class.java)
    private val mailGateway = mock(MailGateway::class.java)
    private val snapshotRepository = mock(MailListSnapshotRepository::class.java)
    private val useCase = GetMailListUseCase(MailboxResolver(mailboxRepository), mailGateway, snapshotRepository)

    private val mailbox = testMailbox()
    private val mails =
        listOf(
            MailItem("42", "Alice", "Hello", "2026/12/05 10:00", isStarred = true, isRead = false, senderIcon = "user"),
        )

    init {
        given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(mailbox)
    }

    @Test
    fun `先頭ページはIMAPから取得した一覧を保存して返す`() {
        given(mailGateway.getMailList(mailbox, "INBOX", 100, 0)).willReturn(mails)
        val saved = mutableListOf<Triple<UUID, String, MailListSnapshot>>()
        val recordingRepository =
            object : MailListSnapshotRepository {
                override fun find(
                    mailboxId: UUID,
                    folderId: String,
                ): MailListSnapshot? = null

                override fun save(
                    mailboxId: UUID,
                    folderId: String,
                    snapshot: MailListSnapshot,
                ) {
                    saved += Triple(mailboxId, folderId, snapshot)
                }

                override fun deleteAll(mailboxId: UUID) = Unit
            }

        val result =
            GetMailListUseCase(MailboxResolver(mailboxRepository), mailGateway, recordingRepository)
                .execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", 100, 0)

        assertEquals(mails, result)
        assertEquals(listOf(TEST_MAILBOX_ID to "INBOX"), saved.map { it.first to it.second })
        assertEquals(mails, saved.single().third.mails)
    }

    @Test
    fun `2ページ目以降は保存しない`() {
        given(mailGateway.getMailList(mailbox, "INBOX", 100, 100)).willReturn(mails)

        assertEquals(mails, useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", 100, 100))

        verifyNoInteractions(snapshotRepository)
    }

    @Test
    fun `保存に失敗しても取得したメール一覧は返す`() {
        given(mailGateway.getMailList(mailbox, "INBOX", 100, 0)).willReturn(mails)
        val failingRepository =
            object : MailListSnapshotRepository {
                override fun find(
                    mailboxId: UUID,
                    folderId: String,
                ): MailListSnapshot? = null

                override fun save(
                    mailboxId: UUID,
                    folderId: String,
                    snapshot: MailListSnapshot,
                ): Unit = throw IllegalStateException("db down")

                override fun deleteAll(mailboxId: UUID) = Unit
            }

        val result =
            GetMailListUseCase(MailboxResolver(mailboxRepository), mailGateway, failingRepository)
                .execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", 100, 0)

        assertEquals(mails, result)
    }

    @Test
    fun `IMAPから取得できなければ保存しない`() {
        given(mailGateway.getMailList(mailbox, "INBOX", 100, 0)).willAnswer { throw MessagingException("connection reset") }

        assertFailsWith<MessagingException> { useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "INBOX", 100, 0) }

        verifyNoInteractions(snapshotRepository)
    }

    @Test
    fun `他人のメールボックスはIMAPに接続しない`() {
        assertFailsWith<MailboxNotFoundException> {
            useCase.execute(UUID.randomUUID(), TEST_MAILBOX_ID, "INBOX", 100, 0)
        }

        verifyNoInteractions(mailGateway, snapshotRepository)
    }
}
