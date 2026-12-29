package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.Mailbox
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * メール検索のインデックスの同期 ([SyncMailIndexUseCase]) をバックグラウンドで始める。
 *
 * 同期中・失敗などの状態はこのプロセスのメモリーにだけ持つ。
 * - 1 つのメールボックスで同時に走る同期は 1 つまで
 * - 前の同期を始めてから [SYNC_INTERVAL] が経つまでは、失敗していても次の同期を始めない (検索のたびに IMAP に接続しないように)
 * - 同期の間にメールボックスの IMAP の設定が変わったら、同期を止め、それまでに書き込んだ分を消す
 */
@Component
class MailIndexSyncLauncher(
    private val syncMailIndexUseCase: SyncMailIndexUseCase,
    private val mailboxRepository: MailboxRepository,
    private val mailIndexRepository: MailIndexRepository,
    private val executor: Executor,
) : DisposableBean {
    // テストでは、同期をテストが好きなときに走らせる Executor を渡す
    @Autowired
    constructor(
        syncMailIndexUseCase: SyncMailIndexUseCase,
        mailboxRepository: MailboxRepository,
        mailIndexRepository: MailIndexRepository,
    ) : this(
        syncMailIndexUseCase,
        mailboxRepository,
        mailIndexRepository,
        Executors.newFixedThreadPool(MAX_CONCURRENT_SYNCS) { runnable ->
            Thread(runnable, "mail-index-sync").apply { isDaemon = true }
        },
    )

    private val logger = LoggerFactory.getLogger(MailIndexSyncLauncher::class.java)

    // 待っているものも含めて、同期中のメールボックス
    private val syncing: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val lastStartedAt = ConcurrentHashMap<UUID, Instant>()

    // 直前の同期が失敗したメールボックス
    private val failed: MutableSet<UUID> = ConcurrentHashMap.newKeySet()

    fun isSyncing(mailboxId: UUID): Boolean = mailboxId in syncing

    /** このプロセスでの直前の同期が失敗した (IMAP に接続できないなど)。次の同期が成功するか、設定が変わるまで true */
    fun lastSyncFailed(mailboxId: UUID): Boolean = mailboxId in failed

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
            executor.execute { sync(mailbox) }
        } catch (e: RejectedExecutionException) {
            syncing.remove(mailbox.id)
            logger.warn("検索インデックスの同期を始められませんでした: mailboxId=${mailbox.id}", e)
        }
    }

    /**
     * メールボックスの設定が変わり、インデックスを消した。前の設定での失敗を忘れ、次の検索ですぐに同期を始められるようにする。
     *
     * 前の設定で走っている同期は、自分で設定の変化に気づいて止まる ([sync])。止まるまでは同期中のままなので、新しい設定での同期はその後に始まる。
     */
    fun onMailboxUpdated(mailboxId: UUID) {
        lastStartedAt.remove(mailboxId)
        failed.remove(mailboxId)
    }

    private fun sync(mailbox: Mailbox) {
        // 書き込みの前と終わった後に、保存されている IMAP の設定がこの同期を始めたときのままかを確かめる (削除されていれば null)。
        // 終わった後にも確かめるので、確かめてから書き込むまでの間に設定が変わっても、古い設定で書き込んだ分は消える
        val isStale = { mailboxRepository.findByIdAndUserId(mailbox.id, mailbox.userId)?.imap != mailbox.imap }
        try {
            syncMailIndexUseCase.execute(mailbox, isCancelled = isStale)
            failed.remove(mailbox.id)
        } catch (e: CancellationException) {
            logger.info("メールボックスの設定が変わったので、検索インデックスの同期を止めました: mailboxId=${mailbox.id}")
        } catch (e: Exception) {
            // 設定が変わったための失敗なら、新しい設定での失敗ではない
            if (!runCatching(isStale).getOrDefault(false)) failed.add(mailbox.id)
            logger.warn("検索インデックスを同期できませんでした: mailboxId=${mailbox.id}", e)
        } finally {
            try {
                // 同期中に設定が変わっていれば、古い設定で書き込んだ分が残っているかもしれない。
                // 同期中のまま消すので、新しい設定での同期と重ならない
                if (isStale()) mailIndexRepository.deleteAll(mailbox.id)
            } catch (e: Exception) {
                logger.warn("設定が変わる前の検索インデックスを消せませんでした: mailboxId=${mailbox.id}", e)
            } finally {
                syncing.remove(mailbox.id)
            }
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
