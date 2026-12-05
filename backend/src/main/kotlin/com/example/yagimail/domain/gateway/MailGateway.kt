package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.MailDetail
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.Mailbox

interface MailGateway {
    fun getMailList(
        mailbox: Mailbox,
        folderId: String,
        limit: Int,
        offset: Int,
    ): List<MailItem>

    fun getMail(
        mailbox: Mailbox,
        folderId: String,
        mailId: String,
    ): MailDetail?

    fun toggleFlag(
        mailbox: Mailbox,
        folderId: String,
        mailId: String,
    ): Boolean

    fun moveToTrash(
        mailbox: Mailbox,
        folderId: String,
        mailIds: List<String>,
    )

    fun markRead(
        mailbox: Mailbox,
        folderId: String,
        mailIds: List<String>,
        isRead: Boolean,
    )

    /** 送信済みメールの RFC822 表現を Sent フォルダへ既読状態で保存する。 */
    fun appendToSent(
        mailbox: Mailbox,
        rawMessage: ByteArray,
    )
}
