package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.gateway.MailListSnapshotRepository
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailListSnapshot
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

/**
 * メール一覧を IMAP から取得する。
 *
 * 先頭ページ (offset=0) は保存し、次に開いたときに GetMailListSnapshotUseCase で IMAP を待たずに表示できるようにする。
 */
@Service
class GetMailListUseCase(
    private val mailboxResolver: MailboxResolver,
    private val mailGateway: MailGateway,
    private val snapshotRepository: MailListSnapshotRepository,
) {
    private val logger = LoggerFactory.getLogger(GetMailListUseCase::class.java)

    fun execute(
        userId: UUID,
        mailboxId: UUID,
        folderId: String,
        limit: Int,
        offset: Int,
    ): List<MailItem> {
        val mailbox = mailboxResolver.resolve(userId, mailboxId)
        val mails = mailGateway.getMailList(mailbox, folderId, limit, offset)
        if (offset == 0) {
            // 保存できなくても、取得できた一覧は返す
            try {
                snapshotRepository.save(mailbox.id, folderId, MailListSnapshot(mails, Instant.now()))
            } catch (e: Exception) {
                logger.warn("メール一覧を保存できませんでした: mailboxId=${mailbox.id}, folderId=$folderId", e)
            }
        }
        return mails
    }
}
