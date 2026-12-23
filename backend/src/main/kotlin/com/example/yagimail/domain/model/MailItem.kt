package com.example.yagimail.domain.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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

// DateTimeFormatter はスレッドセーフ (SimpleDateFormat と違い共有してよい)
private val receivedDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withZone(ZoneId.systemDefault())

/** [MailItem.receivedDate] などの日時の表示形式 (サーバーのタイムゾーン)。日時がなければ空文字。 */
fun formatReceivedDate(instant: Instant?): String = instant?.let(receivedDateFormatter::format) ?: ""
