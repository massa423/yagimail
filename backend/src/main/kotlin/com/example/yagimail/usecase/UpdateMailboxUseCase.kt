package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailConnectionVerifier
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.Mailbox
import org.springframework.stereotype.Service
import java.util.UUID

/** メールボックスの設定を変更する。接続を確認できた場合だけ保存する。 */
@Service
class UpdateMailboxUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailboxRepository: MailboxRepository,
    private val mailConnectionVerifier: MailConnectionVerifier,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        input: MailboxInput,
    ): Mailbox {
        val current = mailboxResolver.resolve(userId, mailboxId)
        val updated = input.toMailbox(id = current.id, userId = userId, current = current)
        mailConnectionVerifier.verify(updated)
        mailboxRepository.update(updated)
        return updated
    }
}
