package com.example.yagimail.domain.model

import java.time.Instant

data class MailItem(
    val id: String,
    val displayName: String,
    val subject: String,
    val receivedDate: String,
    val isStarred: Boolean,
    val isRead: Boolean,
    val senderIcon: String,
)

/** IMAP から取得したメール一覧の先頭ページ (新しい順) と、取得した日時。 */
data class MailListSnapshot(
    val mails: List<MailItem>,
    val syncedAt: Instant,
)
