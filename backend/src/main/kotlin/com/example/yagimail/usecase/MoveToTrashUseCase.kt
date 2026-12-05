package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class MoveToTrashUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailIds: List<String>,
    ) = mailGateway.moveToTrash(mailboxResolver.resolve(userId, mailboxId), folderId, mailIds)
}
