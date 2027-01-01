package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ToggleFlagUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
    private val mailIndexRepository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(ToggleFlagUseCase::class.java)

    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailId: String,
    ): Boolean {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        val isStarred = mailGateway.toggleFlag(mailbox, folderId, mailId)
        mailId.toLongOrNull()?.let { uid ->
            logger.updateMailIndexQuietly(mailbox.id, folderId, "markStarred uid=$uid isStarred=$isStarred") {
                mailIndexRepository.markStarred(mailbox.id, folderId, uid, isStarred)
            }
        }
        return isStarred
    }
}
