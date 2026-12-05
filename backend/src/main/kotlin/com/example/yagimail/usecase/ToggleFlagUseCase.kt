package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ToggleFlagUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailId: String,
    ): Boolean = mailGateway.toggleFlag(mailboxResolver.resolve(userId, mailboxId), folderId, mailId)
}
