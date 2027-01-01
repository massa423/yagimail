package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class MoveToTrashUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
    private val mailIndexRepository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(MoveToTrashUseCase::class.java)

    /** ゴミ箱に移したメールは、元のフォルダーの分を検索インデックスから消す (ゴミ箱での UID は次の同期で分かる)。 */
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailIds: List<String>,
    ) {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        mailGateway.moveToTrash(mailbox, folderId, mailIds)
        val uids = mailIds.toUids()
        logger.updateMailIndexQuietly(mailbox.id, folderId, "delete uids=$uids") { mailIndexRepository.delete(mailbox.id, folderId, uids) }
    }
}
