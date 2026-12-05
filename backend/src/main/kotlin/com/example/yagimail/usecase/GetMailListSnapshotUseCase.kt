package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailListSnapshotRepository
import com.example.yagimail.domain.model.MailListSnapshot
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * 最後に IMAP から取得したメール一覧の先頭ページを返す。まだ取得したことがなければ null。
 *
 * IMAP に接続しないのですぐ返せるが、既読・スターは取得した時点の値で、その後に届いたメールは含まない。
 */
@Service
class GetMailListSnapshotUseCase(
    private val mailboxResolver: MailboxResolver,
    private val snapshotRepository: MailListSnapshotRepository,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
    ): MailListSnapshot? = snapshotRepository.find(mailboxResolver.resolve(userId, mailboxId).id, folderId)
}
