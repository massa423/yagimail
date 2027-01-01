package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailSearchHit
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoMoreInteractions
import java.time.Instant
import java.util.concurrent.Executor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchMailsUseCaseTest {
    private val mailbox = testMailbox()
    private val mailboxRepository =
        mock(MailboxRepository::class.java).also {
            given(it.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(mailbox)
        }
    private val mailIndexRepository = mock(MailIndexRepository::class.java)
    private val syncUseCase = mock(SyncMailIndexUseCase::class.java)

    // 同期は、テストが run するまで溜めておく
    private val pending = ArrayDeque<Runnable>()
    private val launcher = MailIndexSyncLauncher(syncUseCase, mailboxRepository, mailIndexRepository, Executor { pending.addLast(it) })
    private val useCase = SearchMailsUseCase(MailboxResolver(mailboxRepository), mailIndexRepository, launcher)

    private fun hits(vararg uids: Long) =
        uids.map {
            MailSearchHit(
                "INBOX",
                MailItem(it.toString(), "Alice", "請求書 $it", "", isStarred = false, isRead = true, senderIcon = "user"),
            )
        }

    @Test
    fun `インデックスが古ければ同期を始め、最初の結果からsyncingをtrueで返す`() {
        given(mailIndexRepository.search(TEST_MAILBOX_ID, listOf("請求書"), 51)).willReturn(hits(2, 1))

        val result = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "請求書", 50)

        // フロントエンドは syncing が true の間だけ結果を取り直すので、最初の結果で true でなければならない
        assertTrue(result.syncing)
        assertEquals(listOf("2", "1"), result.hits.map { it.mail.id })
        assertEquals(1, pending.size)
    }

    @Test
    fun `ちょうどlimit件見つかればhasMoreはfalseを、それより多ければtrueを返す`() {
        given(mailIndexRepository.findSyncedAt(TEST_MAILBOX_ID)).willReturn(Instant.now())
        given(mailIndexRepository.search(TEST_MAILBOX_ID, listOf("請求書"), 3)).willReturn(hits(2, 1))
        given(mailIndexRepository.search(TEST_MAILBOX_ID, listOf("請求書"), 2)).willReturn(hits(3, 2))

        val exact = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "請求書", 2)
        assertFalse(exact.hasMore)
        assertEquals(2, exact.hits.size)

        val more = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "請求書", 1)
        assertTrue(more.hasMore)
        assertEquals(listOf("3"), more.hits.map { it.mail.id })
    }

    @Test
    fun `検索語が空白だけならインデックスを検索せず、同期の状態だけを返す`() {
        val result = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, " 　\t", 50)

        assertEquals(emptyList(), result.hits)
        assertTrue(result.syncing)
        verify(mailIndexRepository).findSyncedAt(TEST_MAILBOX_ID)
        verifyNoMoreInteractions(mailIndexRepository)
    }

    @Test
    fun `直前の同期が失敗していればsyncFailedをtrueで返す`() {
        willThrow(IllegalStateException("IMAP is down"))
            .given(syncUseCase)
            .execute(ArgumentMatchers.eq(mailbox) ?: mailbox, ArgumentMatchers.any() ?: { false })
        useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "", 50)
        while (pending.isNotEmpty()) pending.removeFirst().run()

        val result = useCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "", 50)

        assertTrue(result.syncFailed)
        assertFalse(result.syncing)
    }
}
