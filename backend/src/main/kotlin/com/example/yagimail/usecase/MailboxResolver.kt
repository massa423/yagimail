package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.domain.model.MailboxNotFoundException
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * ユーザーが所有するメールボックスを取得する。
 *
 * メールボックスを扱うユースケースは必ずここを通し、他人のメールボックスを操作できないようにする。
 * 存在を推測されないよう、他人のメールボックスも「存在しない」として扱う。
 */
@Component
class MailboxResolver(
    private val mailboxRepository: MailboxRepository,
) {
    fun resolve(
        userId: UUID,
        mailboxId: UUID,
    ): Mailbox = mailboxRepository.findByIdAndUserId(mailboxId, userId) ?: throw MailboxNotFoundException(mailboxId)
}
