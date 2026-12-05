package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.FolderGateway
import com.example.yagimail.domain.gateway.FolderListSnapshotRepository
import com.example.yagimail.domain.model.FolderListSnapshot
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

/**
 * フォルダー一覧を IMAP から取得する。
 *
 * 取得した一覧は保存し、次に開いたときに GetFolderListSnapshotUseCase で IMAP を待たずに表示できるようにする。
 */
@Service
class GetFolderListUseCase(
    private val mailboxResolver: MailboxResolver,
    private val folderGateway: FolderGateway,
    private val snapshotRepository: FolderListSnapshotRepository,
) {
    private val logger = LoggerFactory.getLogger(GetFolderListUseCase::class.java)

    fun execute(
        userId: UUID,
        mailboxId: UUID,
    ): FolderListSnapshot {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        val snapshot = FolderListSnapshot(folderGateway.getFolderList(mailbox), Instant.now())
        // 保存できなくても、取得できた一覧は返す
        try {
            snapshotRepository.save(mailbox.id, snapshot)
        } catch (e: Exception) {
            logger.warn("フォルダー一覧を保存できませんでした: mailboxId=${mailbox.id}", e)
        }
        return snapshot
    }
}
