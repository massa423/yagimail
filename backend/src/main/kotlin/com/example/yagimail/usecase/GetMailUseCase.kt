package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.model.MailDetail
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetMailUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
    private val mailIndexRepository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(GetMailUseCase::class.java)

    /** 本文を取得したメールは既読になる。 */
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailId: String,
    ): MailDetail? {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        val detail = mailGateway.getMail(mailbox, folderId, mailId) ?: return null
        logger.updateMailIndexQuietly(mailbox.id) {
            mailIndexRepository.markRead(mailbox.id, folderId, listOf(mailId).toUids(), isRead = true)
        }
        return detail
    }
}
