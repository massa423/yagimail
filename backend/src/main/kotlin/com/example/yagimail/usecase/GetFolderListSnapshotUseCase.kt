package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.FolderListSnapshotRepository
import com.example.yagimail.domain.model.FolderListSnapshot
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * 最後に IMAP から取得したフォルダー一覧を返す。まだ取得したことがなければ null。
 *
 * IMAP に接続しないのですぐ返せるが、件数は取得した時点の値。
 */
@Service
class GetFolderListSnapshotUseCase(
    private val mailboxResolver: MailboxResolver,
    private val snapshotRepository: FolderListSnapshotRepository,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
    ): FolderListSnapshot? = snapshotRepository.find(mailboxResolver.resolve(userId, mailboxId).id)
}
