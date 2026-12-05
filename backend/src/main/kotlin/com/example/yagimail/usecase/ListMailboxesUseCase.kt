package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.Mailbox
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ListMailboxesUseCase(
    private val mailboxRepository: MailboxRepository,
) {
    fun execute(userId: UUID): List<Mailbox> = mailboxRepository.findAllByUserId(userId)
}
