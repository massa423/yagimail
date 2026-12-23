package com.example.yagimail.usecase

import com.example.yagimail.domain.model.Mailbox
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * メール検索のインデックスの同期 ([SyncMailIndexUseCase]) をバックグラウンドで始める。
 *
 * 1 つのメールボックスで同時に走る同期は 1 つまで (このプロセスの中で)。
 * 前の同期から [SYNC_INTERVAL] が経つまでは、失敗していても次の同期を始めない (検索のたびに IMAP に接続しないように)。
 */
@Component
class MailIndexSyncLauncher(
    private val syncMailIndexUseCase: SyncMailIndexUseCase,
    private val executor: Executor,
) : DisposableBean {
    @Autowired
    constructor(syncMailIndexUseCase: SyncMailIndexUseCase) : this(
        syncMailIndexUseCase,
        Executors.newFixedThreadPool(MAX_CONCURRENT_SYNCS) { runnable ->
            Thread(runnable, "mail-index-sync").apply { isDaemon = true }
        },
    )

    private val logger = LoggerFactory.getLogger(MailIndexSyncLauncher::class.java)

    // 待っているものも含めて、同期中のメールボックス
    private val syncing: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val lastStartedAt = ConcurrentHashMap<UUID, Instant>()

    fun isSyncing(mailboxId: UUID): Boolean = mailboxId in syncing

    /**
     * 最後に同期し終えた日時 ([syncedAt]) と、このプロセスで最後に同期を始めた日時のどちらからも [SYNC_INTERVAL] が経っていれば、
     * バックグラウンドで同期を始める。同期中なら何もしない。
     */
    fun syncIfStale(
        mailbox: Mailbox,
        syncedAt: Instant?,
        now: Instant = Instant.now(),
    ) {
        val last = listOfNotNull(syncedAt, lastStartedAt[mailbox.id]).maxOrNull()
        if (last != null && now < last + SYNC_INTERVAL) return
        if (!syncing.add(mailbox.id)) return
        lastStartedAt[mailbox.id] = now
        try {
            executor.execute {
                try {
                    syncMailIndexUseCase.execute(mailbox)
                } catch (e: Exception) {
                    logger.warn("検索インデックスを同期できませんでした: mailboxId=${mailbox.id}", e)
                } finally {
                    syncing.remove(mailbox.id)
                }
            }
        } catch (e: RejectedExecutionException) {
            syncing.remove(mailbox.id)
            logger.warn("検索インデックスの同期を始められませんでした: mailboxId=${mailbox.id}", e)
        }
    }

    override fun destroy() {
        (executor as? ExecutorService)?.shutdownNow()
    }

    companion object {
        val SYNC_INTERVAL: Duration = Duration.ofMinutes(1)

        // 同時に IMAP に接続して同期するメールボックスの数
        private const val MAX_CONCURRENT_SYNCS = 2
    }
}
