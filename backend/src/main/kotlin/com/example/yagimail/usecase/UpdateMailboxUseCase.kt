package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.FolderListSnapshotRepository
import com.example.yagimail.domain.gateway.MailConnectionVerifier
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailListSnapshotRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.Mailbox
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/** メールボックスの設定を変更する。接続を確認できた場合だけ保存する。 */
@Service
class UpdateMailboxUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailboxRepository: MailboxRepository,
    private val folderListSnapshotRepository: FolderListSnapshotRepository,
    private val mailListSnapshotRepository: MailListSnapshotRepository,
    private val mailIndexRepository: MailIndexRepository,
    private val mailConnectionVerifier: MailConnectionVerifier,
    private val mailIndexSyncLauncher: MailIndexSyncLauncher,
    private val transactionTemplate: TransactionTemplate,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        input: MailboxInput,
    ): Mailbox {
        val current = mailboxResolver.resolve(userId, mailboxId)
        val updated = input.toMailbox(id = current.id, userId = userId, current = current)
        mailConnectionVerifier.verify(updated)
        transactionTemplate.executeWithoutResult {
            mailboxRepository.update(updated)
            // 保存したフォルダー一覧・メール一覧・検索インデックスは前の設定のもの (サーバーやアカウント、ゴミ箱・送信済みフォルダーが違うかもしれない)
            folderListSnapshotRepository.delete(updated.id)
            mailListSnapshotRepository.deleteAll(updated.id)
            mailIndexRepository.deleteAll(updated.id)
        }
        // 前の設定で走っている同期は、設定の変化に気づいて止まり、書き込んだ分を消す
        mailIndexSyncLauncher.onMailboxUpdated(updated.id)
        return updated
    }
}
