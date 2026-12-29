package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class MarkReadUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
    private val mailIndexRepository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(MarkReadUseCase::class.java)

    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailIds: List<String>,
        isRead: Boolean,
    ) {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        mailGateway.markRead(mailbox, folderId, mailIds, isRead)
        val uids = mailIds.toUids()
        logger.updateMailIndexQuietly(mailbox.id, folderId, "markRead uids=$uids isRead=$isRead") {
            mailIndexRepository.markRead(mailbox.id, folderId, uids, isRead)
        }
    }
}
