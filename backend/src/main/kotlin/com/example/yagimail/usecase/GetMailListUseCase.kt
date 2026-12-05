package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.model.MailItem
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetMailListUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        limit: Int,
        offset: Int,
    ): List<MailItem> = mailGateway.getMailList(mailboxResolver.resolve(userId, mailboxId), folderId, limit, offset)
}
