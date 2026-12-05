package com.example.yagimail.usecase

import com.example.yagimail.domain.model.Mailbox
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetMailboxUseCase(
    private val mailboxResolver: MailboxResolver,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
    ): Mailbox = mailboxResolver.resolve(userId, mailboxId)
}
