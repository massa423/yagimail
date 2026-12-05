package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailGateway
import com.example.yagimail.domain.model.MailDetail
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.Mailbox
import jakarta.mail.FetchProfile
import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.Message
import jakarta.mail.Part
import jakarta.mail.Session
import jakarta.mail.Store
import jakarta.mail.UIDFolder
import jakarta.mail.internet.MimeMessage
import jakarta.mail.internet.MimeMultipart
import jakarta.mail.internet.MimeUtility
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.io.InputStream
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Properties

@Component
class ImapMailGateway(
    private val sessionFactory: MailSessionFactory,
) : MailGateway {
    private val logger = LoggerFactory.getLogger(ImapMailGateway::class.java)

    // DateTimeFormatter はスレッドセーフ (SimpleDateFormat と違い Bean で共有してよい)
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withZone(ZoneId.systemDefault())

    /** フォルダーを開いて処理し、必ず閉じる。 */
    private fun <T> withFolder(
        mailbox: Mailbox,
        folderId: String,
        mode: Int,
        expungeOnClose: (T) -> Boolean = { false },
        block: (Store, Folder) -> T,
    ): T =
        sessionFactory.connectImap(mailbox.imap).use { store ->
            val folder = store.getFolder(folderId)
            folder.open(mode)
            var expunge = false
            try {
                block(store, folder).also { expunge = expungeOnClose(it) }
            } finally {
                runCatching { folder.close(expunge) }
            }
        }

    override fun getMailList(
        mailbox: Mailbox,
        folderId: String,
        limit: Int,
        offset: Int,
    ): List<MailItem> =
        withFolder(mailbox, folderId, Folder.READ_ONLY) { _, folder ->
            val messageCount = folder.messageCount

            val end = maxOf(0, messageCount - offset)
            val start = maxOf(1, end - limit + 1)
            val messages = if (end > 0) folder.getMessages(start, end) else emptyArray()

            // FetchProfileで必要な情報を一括取得（高速化）
            if (messages.isNotEmpty()) {
                val fetchProfile =
                    FetchProfile().apply {
                        add(FetchProfile.Item.ENVELOPE) // 送信者、件名、日付
                        add(FetchProfile.Item.FLAGS) // 既読、スターなどのフラグ
                        // UID もまとめて取る。取っておかないと getUID がメールごとに 1 往復する
                        add(UIDFolder.FetchProfileItem.UID)
                    }
                folder.fetch(messages, fetchProfile)
            }

            messages
                .mapIndexed { index, message ->
                    val uid =
                        try {
                            if (folder is UIDFolder) folder.getUID(message) else (index + 1).toLong()
                        } catch (e: Exception) {
                            logger.info("UIDが見つからなかったためindexを利用します: ${e.message}", e)
                            (index + 1).toLong()
                        }
                    convertToMailItem(message, uid)
                }.reversed() // 新しいメールを先頭に
        }

    override fun toggleFlag(
        mailbox: Mailbox,
        folderId: String,
        mailId: String,
    ): Boolean =
        withFolder(mailbox, folderId, Folder.READ_WRITE) { _, folder ->
            val message = findByUid(folder, mailId) ?: throw NoSuchElementException("Mail not found: $mailId")

            val isCurrentlyFlagged = message.flags.contains(Flags.Flag.FLAGGED)
            message.setFlag(Flags.Flag.FLAGGED, !isCurrentlyFlagged)
            !isCurrentlyFlagged
        }

    override fun getMail(
        mailbox: Mailbox,
        folderId: String,
        mailId: String,
    ): MailDetail? =
        withFolder(mailbox, folderId, Folder.READ_WRITE) { _, folder ->
            val message = findByUid(folder, mailId) ?: return@withFolder null

            val uid = if (folder is UIDFolder) folder.getUID(message) else mailId.toLong()
            val detail = convertToMailDetail(message, uid)

            // 本文 fetch 後に既読化
            message.setFlag(Flags.Flag.SEEN, true)
            detail
        }

    override fun moveToTrash(
        mailbox: Mailbox,
        folderId: String,
        mailIds: List<String>,
    ) = withFolder(mailbox, folderId, Folder.READ_WRITE, expungeOnClose = { true }) { store, folder ->
        val messages = mailIds.mapNotNull { findByUid(folder, it) }
        if (messages.isEmpty()) throw NoSuchElementException("No mails found: $mailIds")

        val trashFolder = store.getFolder(mailbox.trashFolder)
        folder.copyMessages(messages.toTypedArray(), trashFolder)
        folder.setFlags(messages.toTypedArray(), Flags(Flags.Flag.DELETED), true)
    }

    override fun markRead(
        mailbox: Mailbox,
        folderId: String,
        mailIds: List<String>,
        isRead: Boolean,
    ) = withFolder(mailbox, folderId, Folder.READ_WRITE) { _, folder ->
        val messages = mailIds.mapNotNull { findByUid(folder, it) }
        if (messages.isEmpty()) throw NoSuchElementException("No mails found: $mailIds")

        folder.setFlags(messages.toTypedArray(), Flags(Flags.Flag.SEEN), isRead)
    }

    override fun appendToSent(
        mailbox: Mailbox,
        rawMessage: ByteArray,
    ) {
        sessionFactory.connectImap(mailbox.imap).use { store ->
            val sentFolder = store.getFolder(mailbox.sentFolder)
            if (!sentFolder.exists()) {
                sentFolder.create(Folder.HOLDS_MESSAGES)
            }

            // 送信したバイト列から復元するため、Message-ID を含むヘッダは送信時のまま保たれる
            val message =
                MimeMessage(
                    Session.getInstance(Properties()),
                    rawMessage.inputStream(),
                ).apply {
                    setFlag(Flags.Flag.SEEN, true) // 自分が送ったメールなので既読にする
                }
            sentFolder.appendMessages(arrayOf(message))
        }
    }

    private fun findByUid(
        folder: Folder,
        mailId: String,
    ): Message? {
        val uid = mailId.toLongOrNull() ?: return null
        return (folder as? UIDFolder)?.getMessageByUID(uid)
    }

    private fun formatDate(date: Date?): String = date?.let { dateFormatter.format(it.toInstant()) } ?: ""

    private fun convertToMailDetail(
        message: Message,
        uid: Long,
    ): MailDetail {
        val from = message.from?.firstOrNull()?.toString() ?: "Unknown"
        val to =
            message
                .getRecipients(Message.RecipientType.TO)
                ?.map { extractDisplayName(MimeUtility.decodeText(it.toString())) } ?: emptyList()
        val cc =
            message
                .getRecipients(Message.RecipientType.CC)
                ?.map { extractDisplayName(MimeUtility.decodeText(it.toString())) } ?: emptyList()

        val (bodyText, bodyHtml) = extractBody(message)

        return MailDetail(
            id = uid.toString(),
            subject = decodeSubject(message),
            from = extractDisplayName(MimeUtility.decodeText(from)),
            to = to,
            cc = cc,
            receivedDate = formatDate(message.receivedDate),
            isStarred = message.flags.contains(Flags.Flag.FLAGGED),
            isRead = true, // 取得後に既読化するため常に true
            bodyText = bodyText,
            bodyHtml = bodyHtml,
        )
    }

    private fun extractBody(part: Part): Pair<String?, String?> =
        when {
            part.isMimeType("text/plain") -> Pair(partContentAsString(part), null)
            part.isMimeType("text/html") -> Pair(null, partContentAsString(part))
            part.isMimeType("multipart/*") -> {
                val mp = part.content as MimeMultipart
                var text: String? = null
                var html: String? = null
                for (i in 0 until mp.count) {
                    val (t, h) = extractBody(mp.getBodyPart(i))
                    if (t != null) text = t
                    if (h != null) html = h
                }
                Pair(text, html)
            }
            else -> Pair(null, null)
        }

    private fun partContentAsString(part: Part): String? =
        try {
            when (val content = part.content) {
                is String -> content
                is InputStream -> content.bufferedReader().readText()
                else -> null
            }
        } catch (e: Exception) {
            logger.warn("本文の読み取りに失敗しました: ${e.message}")
            null
        }

    private fun convertToMailItem(
        message: Message,
        uid: Long,
    ): MailItem {
        val from = message.from?.firstOrNull()?.toString() ?: "Unknown"
        val flags = message.flags

        return MailItem(
            id = uid.toString(),
            displayName = extractDisplayName(from),
            subject = decodeSubject(message),
            receivedDate = formatDate(message.receivedDate),
            isStarred = flags.contains(Flags.Flag.FLAGGED),
            isRead = flags.contains(Flags.Flag.SEEN),
            senderIcon = "user",
        )
    }

    private fun decodeSubject(message: Message): String {
        val rawSubject = message.subject ?: "(No Subject)"
        return try {
            MimeUtility.decodeText(rawSubject)
        } catch (e: Exception) {
            rawSubject
        }
    }

    private fun extractDisplayName(from: String): String {
        // MIMEエンコードされた文字列をデコード
        val decoded =
            try {
                MimeUtility.decodeText(from)
            } catch (e: Exception) {
                from
            }

        // "Display Name <email@example.com>" の形式から Display Name を抽出
        val regex = Regex("^(.+?)\\s*<.+>$")
        return regex
            .find(decoded)
            ?.groupValues
            ?.get(1)
            ?.trim() ?: decoded
    }
}
