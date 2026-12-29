package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.model.MailSearchResult
import com.example.yagimail.domain.model.SearchText
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * メールボックスの検索インデックスから、件名・差出人・宛先に検索語をすべて含むメールを新しい順に探す。
 * 対象のフォルダーは [com.example.yagimail.domain.gateway.MailIndexConnection.listFolderIds] のもの
 * (Gmail なら「すべてのメール」とゴミ箱・迷惑メール)。
 *
 * IMAP には接続せず、検索インデックスだけで探すのですぐ返せる。インデックスが古ければ、IMAP との同期をバックグラウンドで始める
 * (結果の syncing が true になり、同期が進むにつれて結果に反映される)。
 * 検索語が空 (空白だけを含む) なら探さずに同期の状態だけを返すので、検索画面を開いたときに呼べば同期を先に始められる。
 */
@Service
class SearchMailsUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailIndexRepository: MailIndexRepository,
    private val mailIndexSyncLauncher: MailIndexSyncLauncher,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        query: String,
        limit: Int,
    ): MailSearchResult {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        val syncedAt = mailIndexRepository.findSyncedAt(mailbox.id)
        mailIndexSyncLauncher.syncIfStale(mailbox, syncedAt)

        val terms = SearchText.terms(query)
        // 1 件多く探して、まだあるかを確かめる
        val hits = if (terms.isEmpty()) emptyList() else mailIndexRepository.search(mailbox.id, terms, limit + 1)
        return MailSearchResult(
            hits = hits.take(limit),
            hasMore = hits.size > limit,
            syncedAt = syncedAt,
            syncing = mailIndexSyncLauncher.isSyncing(mailbox.id),
            syncFailed = mailIndexSyncLauncher.lastSyncFailed(mailbox.id),
        )
    }
}
