package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailIndexConnection
import com.example.yagimail.domain.gateway.MailIndexFolder
import com.example.yagimail.domain.gateway.MailIndexSource
import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.Mailbox
import jakarta.mail.FetchProfile
import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.Message
import jakarta.mail.Store
import jakarta.mail.UIDFolder
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeUtility
import org.eclipse.angus.mail.imap.IMAPFolder
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Instant

/**
 * 検索インデックスの同期のために IMAP からメールを読み取る。
 *
 * フォルダーは読み取り専用 (EXAMINE) で開き、本文は取得しないので、既読にはならない。
 */
@Component
class ImapMailIndexSource(
    private val sessionFactory: MailSessionFactory,
) : MailIndexSource {
    override fun <T> connect(
        mailbox: Mailbox,
        block: (MailIndexConnection) -> T,
    ): T = sessionFactory.connectImap(mailbox.imap).use { store -> block(Connection(store)) }

    private class Connection(
        private val store: Store,
    ) : MailIndexConnection {
        override fun listFolderIds(): List<String> =
            store.defaultFolder
                .list("*")
                .filter { it.type and Folder.HOLDS_MESSAGES != 0 && !isCopyOfOtherFolders(it) }
                .map { it.fullName }
                // 初めての同期で受信トレイから先に検索できるようにする (sortedBy は安定なので残りはサーバーの順)
                .sortedBy { if (it.equals("INBOX", ignoreCase = true)) 0 else 1 }

        // \All (Gmail の「すべてのメール」など) は他のフォルダーのメールの写しなので、検索結果が重複する。
        // \Noselect は開けない
        private fun isCopyOfOtherFolders(folder: Folder): Boolean =
            (folder as? IMAPFolder)?.attributes.orEmpty().any {
                it.equals("\\All", ignoreCase = true) || it.equals("\\Noselect", ignoreCase = true)
            }

        override fun <T> openFolder(
            folderId: String,
            block: (MailIndexFolder) -> T,
        ): T {
            val folder = store.getFolder(folderId)
            folder.open(Folder.READ_ONLY)
            try {
                return block(IndexFolder(folder))
            } finally {
                runCatching { folder.close(false) }
            }
        }
    }

    private class IndexFolder(
        private val folder: Folder,
    ) : MailIndexFolder {
        private val logger = LoggerFactory.getLogger(ImapMailIndexSource::class.java)
        private val uidFolder = folder as UIDFolder
        private var messagesByUid: Map<Long, Message> = emptyMap()

        override val uidValidity: Long = uidFolder.uidValidity

        // FETCH 1:* (FLAGS UID) の 1 往復で、全メールの UID と既読・スターを取る
        override fun listFlags(): Map<Long, MailFlags> {
            val messages = folder.messages
            if (messages.isEmpty()) return emptyMap()
            folder.fetch(
                messages,
                FetchProfile().apply {
                    add(FetchProfile.Item.FLAGS)
                    add(UIDFolder.FetchProfileItem.UID)
                },
            )
            val byUid = HashMap<Long, Message>(messages.size)
            val flags = HashMap<Long, MailFlags>(messages.size)
            for (message in messages) {
                if (message.isExpunged) continue
                val uid = uidFolder.getUID(message)
                if (uid < 0) continue
                byUid[uid] = message
                flags[uid] = message.toMailFlags()
            }
            messagesByUid = byUid
            return flags
        }

        override fun fetchHeaders(uids: List<Long>): List<IndexedMail> {
            val messages = uids.mapNotNull { messagesByUid[it] }.filterNot { it.isExpunged }.toTypedArray()
            if (messages.isEmpty()) return emptyList()
            // ENVELOPE には INTERNALDATE も含まれる
            folder.fetch(messages, FetchProfile().apply { add(FetchProfile.Item.ENVELOPE) })
            return messages.mapNotNull { message ->
                try {
                    toIndexedMail(message)
                } catch (e: Exception) {
                    // 取得の間に削除されたメールや、ヘッダーが壊れたメールは飛ばす (他のメールは保存する)
                    logger.info("メールのヘッダーを読めなかったため検索の対象から外します: folder=${folder.fullName}, ${e.message}")
                    null
                }
            }
        }

        private fun toIndexedMail(message: Message): IndexedMail {
            val from = message.from?.firstOrNull()
            val recipients =
                listOf(Message.RecipientType.TO, Message.RecipientType.CC)
                    .flatMap { message.getRecipients(it)?.toList().orEmpty() }
                    .take(MAX_RECIPIENTS)
                    .map { address ->
                        when (address) {
                            // getPersonal は MIME デコード済み
                            is InternetAddress -> listOfNotNull(address.personal, address.address).joinToString(" ")
                            else -> decodeText(address.toString())
                        }
                    }
            return IndexedMail(
                uid = uidFolder.getUID(message),
                subject = decodeSubject(message),
                fromName = extractDisplayName(from?.toString() ?: "Unknown"),
                fromAddress = (from as? InternetAddress)?.address.orEmpty(),
                recipients = recipients,
                receivedAt = (message.receivedDate ?: message.sentDate)?.toInstant() ?: Instant.EPOCH,
                flags = message.toMailFlags(),
            )
        }

        private fun Message.toMailFlags(): MailFlags {
            val flags = this.flags
            return MailFlags(isRead = flags.contains(Flags.Flag.SEEN), isStarred = flags.contains(Flags.Flag.FLAGGED))
        }

        private fun decodeText(text: String): String =
            try {
                MimeUtility.decodeText(text)
            } catch (e: Exception) {
                text
            }
    }

    private companion object {
        // メーリングリストなどで宛先が多くても、検索に使うのは先頭のこれだけ
        const val MAX_RECIPIENTS = 50
    }
}
