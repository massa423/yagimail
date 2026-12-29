package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailIndexConnection
import com.example.yagimail.domain.gateway.MailIndexFolder
import com.example.yagimail.domain.gateway.MailIndexSource
import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.Mailbox
import jakarta.mail.Address
import jakarta.mail.FetchProfile
import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.FolderClosedException
import jakarta.mail.Message
import jakarta.mail.MessageRemovedException
import jakarta.mail.MessagingException
import jakarta.mail.Store
import jakarta.mail.StoreClosedException
import jakarta.mail.UIDFolder
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeUtility
import org.eclipse.angus.mail.imap.IMAPFolder
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/** LIST で返ったフォルダー。[attributes] は LIST の属性 (\All・\Trash など) */
internal data class ListedFolder(
    val fullName: String,
    val attributes: Set<String>,
    val holdsMessages: Boolean,
) {
    fun has(attribute: String): Boolean = attributes.any { it.equals(attribute, ignoreCase = true) }
}

/**
 * 検索の対象にするフォルダー。
 *
 * - \All のフォルダー (Gmail の「すべてのメール」) があれば、それとゴミ箱 (\Trash)・迷惑メール (\Junk) だけ。
 *   Gmail ではラベル・スター付き・重要のフォルダーは「すべてのメール」のメールの写しで、
 *   アーカイブしたメールは「すべてのメール」にしかないので、こうすれば重複も漏れもない。\All を先頭にする
 * - なければメールを保持できるフォルダーすべて。ただし \Flagged・\Important (他のフォルダーのメールを集めた仮想フォルダー) は除き、INBOX を先頭にする
 *
 * 名前ではなく属性で見分ける (Gmail のフォルダー名はアカウントの表示言語で変わる)。
 * \Noselect のフォルダーは holdsMessages が false なので除かれる。
 */
internal fun selectIndexFolders(folders: List<ListedFolder>): List<String> {
    val selectable = folders.filter { it.holdsMessages }
    val allMail = selectable.filter { it.has("\\All") }
    val selected =
        if (allMail.isNotEmpty()) {
            allMail + selectable.filter { it.has("\\Trash") || it.has("\\Junk") }
        } else {
            // sortedBy は安定なので、INBOX 以外はサーバーの順のまま
            selectable
                .filterNot { it.has("\\Flagged") || it.has("\\Important") }
                .sortedBy { if (it.fullName.equals("INBOX", ignoreCase = true)) 0 else 1 }
        }
    return selected.map { it.fullName }.distinct()
}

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
            selectIndexFolders(
                store.defaultFolder.list("*").map { folder ->
                    ListedFolder(
                        fullName = folder.fullName,
                        attributes = (folder as? IMAPFolder)?.attributes.orEmpty().toSet(),
                        holdsMessages = folder.type and Folder.HOLDS_MESSAGES != 0,
                    )
                },
            )

        override fun <T> openFolder(
            folderId: String,
            block: (MailIndexFolder) -> T,
        ): T {
            val folder = store.getFolder(folderId)
            folder.open(Folder.READ_ONLY)
            try {
                return block(IndexFolder(folder))
            } finally {
                try {
                    folder.close(false)
                } catch (e: MessagingException) {
                    // 読み取り専用なので閉じられなくても失うものはない。元の例外を隠さないように投げない
                    logger.debug("検索インデックスの同期で開いたフォルダーを閉じられませんでした: folder=$folderId, ${e.message}")
                }
            }
        }
    }

    private class IndexFolder(
        private val folder: Folder,
    ) : MailIndexFolder {
        private val uidFolder = folder as UIDFolder

        // listFlags で取得したメール。fetchHeaders はこの中からヘッダーを取得する
        private var messagesByUid: Map<Long, Message>? = null

        override val uidValidity: Long = uidFolder.uidValidity

        // FETCH 1:* (FLAGS UID) の 1 往復で、全メールの UID と既読・スターを取る。
        // 削除済みの印 (\Deleted) が付いたメールは、消える途中か、削除の印を付けるだけのクライアントが消したものなので含めない
        override fun listFlags(): Map<Long, MailFlags> {
            val messages = folder.messages
            if (messages.isNotEmpty()) {
                folder.fetch(
                    messages,
                    FetchProfile().apply {
                        add(FetchProfile.Item.FLAGS)
                        add(UIDFolder.FetchProfileItem.UID)
                    },
                )
            }
            val byUid = HashMap<Long, Message>(messages.size)
            val flags = HashMap<Long, MailFlags>(messages.size)
            for (message in messages) {
                if (message.isExpunged) continue
                val uid = uidFolder.getUID(message)
                val messageFlags = message.flags
                if (uid < 0 || messageFlags.contains(Flags.Flag.DELETED)) continue
                byUid[uid] = message
                flags[uid] = messageFlags.toMailFlags()
            }
            messagesByUid = byUid
            return flags
        }

        override fun fetchHeaders(uids: List<Long>): List<IndexedMail> {
            val byUid = checkNotNull(messagesByUid) { "listFlags must be called before fetchHeaders: folder=${folder.fullName}" }
            val targets = uids.mapNotNull { uid -> byUid[uid]?.takeUnless { it.isExpunged }?.let { uid to it } }
            if (targets.isEmpty()) return emptyList()
            // Angus Mail の FetchProfile.Item.ENVELOPE は、IMAP の ENVELOPE と一緒に INTERNALDATE も取得する
            folder.fetch(targets.map { it.second }.toTypedArray(), FetchProfile().apply { add(FetchProfile.Item.ENVELOPE) })
            return targets.mapNotNull { (uid, message) ->
                try {
                    toIndexedMail(uid, message)
                } catch (e: MessageRemovedException) {
                    // 取得の間に削除された
                    null
                } catch (e: FolderClosedException) {
                    throw e
                } catch (e: StoreClosedException) {
                    throw e
                } catch (e: Exception) {
                    // ヘッダーが壊れたメールは飛ばす (他のメールは保存する)。次の同期でも取得し直す
                    logger.warn("メールのヘッダーを読めなかったため検索の対象から外します: folder=${folder.fullName}, uid=$uid", e)
                    null
                }
            }
        }

        private fun toIndexedMail(
            uid: Long,
            message: Message,
        ): IndexedMail {
            val from = readAddresses(uid, "From") { message.from }.firstOrNull()
            val recipients =
                listOf(Message.RecipientType.TO, Message.RecipientType.CC)
                    .flatMap { type -> readAddresses(uid, type.toString()) { message.getRecipients(type) } }
                    .take(MAX_RECIPIENTS)
                    .map { address ->
                        when (address) {
                            // getPersonal は MIME デコード済み
                            is InternetAddress -> listOfNotNull(address.personal, address.address).joinToString(" ")
                            else -> decodeText(address.toString())
                        }
                    }
            return IndexedMail(
                uid = uid,
                // 件名・差出人がなければ空にする (表示では一覧と同じく "(No Subject)"・"Unknown" にする)。
                // 表示用の文字を保存すると、"unknown" などの検索語でそれらのメールが見つかってしまう
                subject = decodeSubjectOrNull(message).orEmpty(),
                fromName = from?.let { extractDisplayName(it.toString()) }.orEmpty(),
                fromAddress = (from as? InternetAddress)?.address.orEmpty(),
                recipients = recipients,
                receivedAt = (message.receivedDate ?: message.sentDate)?.toInstant(),
                flags = message.flags.toMailFlags(),
            )
        }

        // 差出人・宛先のヘッダーが壊れていても、他の項目で検索できるように空として扱う
        private fun readAddresses(
            uid: Long,
            header: String,
            read: () -> Array<Address>?,
        ): List<Address> =
            try {
                read()?.toList().orEmpty()
            } catch (e: MessageRemovedException) {
                throw e
            } catch (e: MessagingException) {
                logger.debug("メールの $header を読めませんでした: folder=${folder.fullName}, uid=$uid, ${e.message}")
                emptyList()
            }

        private fun Flags.toMailFlags(): MailFlags = MailFlags(isRead = contains(Flags.Flag.SEEN), isStarred = contains(Flags.Flag.FLAGGED))

        private fun decodeText(text: String): String =
            try {
                MimeUtility.decodeText(text)
            } catch (e: Exception) {
                text
            }
    }

    private companion object {
        val logger = LoggerFactory.getLogger(ImapMailIndexSource::class.java)

        // メーリングリストなどで宛先が多くても、検索に使うのは先頭のこれだけ
        const val MAX_RECIPIENTS = 50
    }
}
