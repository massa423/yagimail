package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.FolderGateway
import com.example.yagimail.domain.gateway.FolderListSnapshotRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.FolderListSnapshot
import com.example.yagimail.domain.model.FolderType
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.testMailbox
import jakarta.mail.MessagingException
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GetFolderListUseCaseTest {
    private val mailboxRepository = mock(MailboxRepository::class.java)
    private val folderGateway = mock(FolderGateway::class.java)
    private val snapshotRepository = mock(FolderListSnapshotRepository::class.java)
    private val useCase = GetFolderListUseCase(MailboxResolver(mailboxRepository), folderGateway, snapshotRepository)

    private val mailbox = testMailbox()
    private val folders = listOf(Folder("INBOX", "受信トレイ", FolderType.SYSTEM, messagesTotal = 10, messagesUnread = 3))

    init {
        given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(mailbox)
    }

    @Test
    fun `IMAPから取得したフォルダ一覧を保存して返す`() {
        given(folderGateway.getFolderList(mailbox)).willReturn(folders)

        val snapshot = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID)

        assertEquals(folders, snapshot.folders)
        verify(snapshotRepository).save(TEST_MAILBOX_ID, snapshot)
    }

    @Test
    fun `保存に失敗しても取得したフォルダ一覧は返す`() {
        given(folderGateway.getFolderList(mailbox)).willReturn(folders)
        val failingRepository =
            object : FolderListSnapshotRepository {
                override fun find(mailboxId: UUID): FolderListSnapshot? = null

                override fun save(
                    mailboxId: UUID,
                    snapshot: FolderListSnapshot,
                ): Unit = throw IllegalStateException("db down")

                override fun delete(mailboxId: UUID) = Unit
            }

        val snapshot =
            GetFolderListUseCase(MailboxResolver(mailboxRepository), folderGateway, failingRepository)
                .execute(TEST_USER_ID, TEST_MAILBOX_ID)

        assertEquals(folders, snapshot.folders)
    }

    @Test
    fun `IMAPから取得できなければ保存しない`() {
        given(folderGateway.getFolderList(mailbox)).willAnswer { throw MessagingException("connection reset") }

        assertFailsWith<MessagingException> { useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID) }

        verifyNoInteractions(snapshotRepository)
    }

    @Test
    fun `他人のメールボックスはIMAPに接続しない`() {
        assertFailsWith<MailboxNotFoundException> { useCase.execute(UUID.randomUUID(), TEST_MAILBOX_ID) }

        verifyNoInteractions(folderGateway, snapshotRepository)
    }
}
