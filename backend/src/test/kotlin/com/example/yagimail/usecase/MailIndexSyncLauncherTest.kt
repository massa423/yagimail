package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers
import org.mockito.BDDMockito.given
import org.mockito.BDDMockito.willAnswer
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.Executor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MailIndexSyncLauncherTest {
    // 渡された同期を、テストが run するまで溜めておく
    private val pending = ArrayDeque<Runnable>()
    private val executor = Executor { pending.addLast(it) }
    private val syncUseCase = mock(SyncMailIndexUseCase::class.java)
    private val mailboxRepository = mock(MailboxRepository::class.java)
    private val mailIndexRepository = mock(MailIndexRepository::class.java)
    private val launcher = MailIndexSyncLauncher(syncUseCase, mailboxRepository, mailIndexRepository, executor)

    private val mailbox = testMailbox()
    private val now = Instant.parse("2026-12-16T10:00:00Z")

    init {
        given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(mailbox)
    }

    private fun runPending() {
        while (pending.isNotEmpty()) pending.removeFirst().run()
    }

    // Kotlin の null にならない引数に Mockito の any() を渡すため
    private fun anyCancelCheck(): () -> Boolean = ArgumentMatchers.any() ?: { false }

    private fun eqMailbox() = ArgumentMatchers.eq(mailbox) ?: mailbox

    @Test
    fun `まだ同期し終えたことがなければ同期を始め、終わるまでは同期中になる`() {
        launcher.syncIfStale(mailbox, syncedAt = null, now = now)

        assertTrue(launcher.isSyncing(TEST_MAILBOX_ID))
        runPending()
        verify(syncUseCase).execute(eqMailbox(), anyCancelCheck())
        assertFalse(launcher.isSyncing(TEST_MAILBOX_ID))
        assertFalse(launcher.lastSyncFailed(TEST_MAILBOX_ID))
        // 設定は変わっていないので、同期した分は消さない
        verify(mailIndexRepository, never()).deleteAll(TEST_MAILBOX_ID)
    }

    @Test
    fun `同期中は次の同期を始めない`() {
        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        launcher.syncIfStale(mailbox, syncedAt = null, now = now + MailIndexSyncLauncher.SYNC_INTERVAL)

        assertEquals(1, pending.size)
    }

    @Test
    fun `別のメールボックスは同期中でも同期を始める`() {
        val other = testMailbox(id = UUID.randomUUID())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        launcher.syncIfStale(other, syncedAt = null, now = now)

        assertEquals(2, pending.size)
        assertTrue(launcher.isSyncing(TEST_MAILBOX_ID))
        assertTrue(launcher.isSyncing(other.id))
    }

    @Test
    fun `最後に同期し終えてから間隔が経っていなければ同期しない`() {
        val syncedAt = now - MailIndexSyncLauncher.SYNC_INTERVAL

        launcher.syncIfStale(mailbox, syncedAt = syncedAt.plusSeconds(1), now = now)
        assertTrue(pending.isEmpty())

        launcher.syncIfStale(mailbox, syncedAt = syncedAt, now = now)
        assertEquals(1, pending.size)
    }

    @Test
    fun `同期に失敗しても同期中のままにならず、間隔が経つまでは再び始めず、失敗したことを返す`() {
        willThrow(IllegalStateException("IMAP is down")).given(syncUseCase).execute(eqMailbox(), anyCancelCheck())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        runPending()
        assertFalse(launcher.isSyncing(TEST_MAILBOX_ID))
        assertTrue(launcher.lastSyncFailed(TEST_MAILBOX_ID))

        launcher.syncIfStale(mailbox, syncedAt = null, now = now.plusSeconds(1))
        assertTrue(pending.isEmpty())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now + MailIndexSyncLauncher.SYNC_INTERVAL)
        runPending()
        verify(syncUseCase, times(2)).execute(eqMailbox(), anyCancelCheck())
    }

    @Test
    fun `失敗の後に同期が成功すると、失敗したことを返さない`() {
        willThrow(IllegalStateException("IMAP is down")).willDoNothing().given(syncUseCase).execute(eqMailbox(), anyCancelCheck())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        runPending()
        assertTrue(launcher.lastSyncFailed(TEST_MAILBOX_ID))

        launcher.syncIfStale(mailbox, syncedAt = null, now = now + MailIndexSyncLauncher.SYNC_INTERVAL)
        runPending()
        assertFalse(launcher.lastSyncFailed(TEST_MAILBOX_ID))
    }

    @Test
    fun `メールボックスの設定を変えると、前の設定での失敗を忘れ、間隔を待たずに同期を始める`() {
        willThrow(IllegalStateException("Wrong password")).given(syncUseCase).execute(eqMailbox(), anyCancelCheck())
        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        runPending()

        launcher.onMailboxUpdated(TEST_MAILBOX_ID)

        assertFalse(launcher.lastSyncFailed(TEST_MAILBOX_ID))
        launcher.syncIfStale(mailbox, syncedAt = null, now = now.plusSeconds(1))
        assertEquals(1, pending.size)
    }

    @Test
    fun `同期の間にIMAPの設定が変わったら、同期は止まり、書き込んだ分を消してから同期中でなくなる`() {
        val updated = testMailbox(imapPassword = "new-password")
        var cancelCheck: () -> Boolean = { false }
        willAnswer { invocation ->
            cancelCheck = invocation.getArgument(1)
            assertFalse(cancelCheck())
            // 同期の途中で設定が変わった
            given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(updated)
            assertTrue(launcher.isSyncing(TEST_MAILBOX_ID))
            if (cancelCheck()) throw CancellationException("cancelled")
        }.given(syncUseCase).execute(eqMailbox(), anyCancelCheck())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        runPending()

        verify(mailIndexRepository).deleteAll(TEST_MAILBOX_ID)
        assertFalse(launcher.isSyncing(TEST_MAILBOX_ID))
        // 新しい設定での失敗ではない
        assertFalse(launcher.lastSyncFailed(TEST_MAILBOX_ID))
    }

    @Test
    fun `書き込みの前に確かめた後で設定が変わっても、同期し終えたときに古い設定で書き込んだ分を消す`() {
        willAnswer {
            // 最後の書き込みの前に確かめた後、同期し終える前に設定が変わった
            given(mailboxRepository.findByIdAndUserId(TEST_MAILBOX_ID, TEST_USER_ID)).willReturn(testMailbox(imapPassword = "new-password"))
        }.given(syncUseCase).execute(eqMailbox(), anyCancelCheck())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        runPending()

        verify(mailIndexRepository).deleteAll(TEST_MAILBOX_ID)
    }
}
