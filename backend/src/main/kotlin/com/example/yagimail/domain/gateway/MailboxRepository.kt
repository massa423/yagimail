package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.Mailbox
import java.util.UUID

interface MailboxRepository {
    /** ユーザーのメールボックスを表示順で返す。 */
    fun findAllByUserId(userId: UUID): List<Mailbox>

    /** 他のユーザーのメールボックスは null を返す。 */
    fun findByIdAndUserId(
        id: UUID,
        userId: UUID,
    ): Mailbox?

    fun create(mailbox: Mailbox)

    fun update(mailbox: Mailbox)
}
