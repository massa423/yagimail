package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.model.MailDetail
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetMailUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
    private val mailIndexRepository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(GetMailUseCase::class.java)

    /**
     * 本文を取得したメールは既読になる。
     *
     * メールもフォルダーもなければ null。検索結果から古いメールを開いたのかもしれないので、検索インデックスからも消す。
     */
    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        mailId: String,
    ): MailDetail? {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        val uids = listOf(mailId).toUids()
        val detail = mailGateway.getMail(mailbox, folderId, mailId)
        if (detail == null) {
            logger.updateMailIndexQuietly(mailbox.id, folderId, "delete missing uids=$uids") {
                mailIndexRepository.delete(mailbox.id, folderId, uids)
            }
            return null
        }
        logger.updateMailIndexQuietly(mailbox.id, folderId, "markRead opened uids=$uids") {
            mailIndexRepository.markRead(mailbox.id, folderId, uids, isRead = true)
        }
        return detail
    }
}
