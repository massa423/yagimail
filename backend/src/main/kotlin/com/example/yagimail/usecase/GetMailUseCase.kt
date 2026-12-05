package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.model.MailDetail
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetMailUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailId: String,
    ): MailDetail? = mailGateway.getMail(mailboxResolver.resolve(userId, mailboxId), folderId, mailId)
}
