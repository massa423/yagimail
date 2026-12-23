package com.example.yagimail.usecase

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.testMailbox
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.willThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import java.time.Instant
import java.util.concurrent.Executor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MailIndexSyncLauncherTest {
    // 渡された同期を、テストが run するまで溜めておく
    private val pending = ArrayDeque<Runnable>()
    private val executor = Executor { pending.addLast(it) }
    private val syncUseCase = mock(SyncMailIndexUseCase::class.java)
    private val launcher = MailIndexSyncLauncher(syncUseCase, executor)

    private val mailbox = testMailbox()
    private val now = Instant.parse("2026-12-16T10:00:00Z")

    private fun runPending() {
        while (pending.isNotEmpty()) pending.removeFirst().run()
    }

    @Test
    fun `まだ同期し終えたことがなければ同期を始め、終わるまでは同期中になる`() {
        launcher.syncIfStale(mailbox, syncedAt = null, now = now)

        assertTrue(launcher.isSyncing(TEST_MAILBOX_ID))
        runPending()
        verify(syncUseCase).execute(mailbox)
        assertFalse(launcher.isSyncing(TEST_MAILBOX_ID))
    }

    @Test
    fun `同期中は次の同期を始めない`() {
        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        launcher.syncIfStale(mailbox, syncedAt = null, now = now + MailIndexSyncLauncher.SYNC_INTERVAL)

        assertEquals(1, pending.size)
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
    fun `同期に失敗しても同期中のままにならず、間隔が経つまでは再び始めない`() {
        willThrow(IllegalStateException("IMAP is down")).given(syncUseCase).execute(mailbox)

        launcher.syncIfStale(mailbox, syncedAt = null, now = now)
        runPending()
        assertFalse(launcher.isSyncing(TEST_MAILBOX_ID))

        launcher.syncIfStale(mailbox, syncedAt = null, now = now.plusSeconds(1))
        assertTrue(pending.isEmpty())

        launcher.syncIfStale(mailbox, syncedAt = null, now = now + MailIndexSyncLauncher.SYNC_INTERVAL)
        runPending()
        verify(syncUseCase, times(2)).execute(mailbox)
    }
}
