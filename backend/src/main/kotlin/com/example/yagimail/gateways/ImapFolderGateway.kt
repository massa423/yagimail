package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.FolderGateway
import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.FolderType
import com.example.yagimail.domain.model.Mailbox
import org.eclipse.angus.mail.imap.IMAPFolder
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import jakarta.mail.Folder as MailFolder

@Component
class ImapFolderGateway(
    private val sessionFactory: MailSessionFactory,
) : FolderGateway {
    private val logger = LoggerFactory.getLogger(ImapFolderGateway::class.java)

    // IMAPフォルダ名（小文字）-> (正規化ID, 表示名) のマッピング
    // Gmail, Yahoo Mail, Outlook 等の主要プロバイダーの標準フォルダ名に対応
    private val systemFolderMap =
        mapOf(
            "inbox" to SystemFolder.INBOX,
            "sent" to SystemFolder.SENT,
            "sent mail" to SystemFolder.SENT,
            "sent items" to SystemFolder.SENT,
            "[gmail]/sent mail" to SystemFolder.SENT,
            "drafts" to SystemFolder.DRAFT,
            "draft" to SystemFolder.DRAFT,
            "[gmail]/drafts" to SystemFolder.DRAFT,
            "trash" to SystemFolder.TRASH,
            "deleted" to SystemFolder.TRASH,
            "deleted items" to SystemFolder.TRASH,
            "deleted messages" to SystemFolder.TRASH,
            "[gmail]/trash" to SystemFolder.TRASH,
            "spam" to SystemFolder.SPAM,
            "junk" to SystemFolder.SPAM,
            "junk e-mail" to SystemFolder.SPAM,
            "junk mail" to SystemFolder.SPAM,
            "bulk mail" to SystemFolder.SPAM,
            "[gmail]/spam" to SystemFolder.SPAM,
            "archive" to SystemFolder.ARCHIVE,
            "[gmail]/all mail" to SystemFolder.ALL_MAIL,
        )

    override fun getFolderList(mailbox: Mailbox): List<Folder> =
        sessionFactory.connectImap(mailbox.imap).use { store ->
            val systemFolders = mutableMapOf<SystemFolder, Folder>()
            val userFolders = mutableListOf<Folder>()

            for (mailFolder in store.defaultFolder.list("*")) {
                // メッセージを保持できないフォルダ（サブフォルダコンテナ等）はスキップ
                if (mailFolder.type and MailFolder.HOLDS_MESSAGES == 0) continue

                val systemFolder = detectSystemFolder(mailFolder, mailbox)
                val (messagesTotal, messagesUnread) = getMessageCounts(mailFolder)
                val folder =
                    Folder(
                        id = mailFolder.fullName,
                        name = systemFolder?.displayName ?: mailFolder.name,
                        type = if (systemFolder != null) FolderType.SYSTEM else FolderType.USER,
                        messagesTotal = messagesTotal,
                        messagesUnread = messagesUnread,
                    )

                if (systemFolder != null) {
                    // 同じカテゴリのシステムフォルダが複数存在する場合は最初に見つかったものを使う
                    systemFolders.putIfAbsent(systemFolder, folder)
                } else {
                    userFolders.add(folder)
                }
            }

            // システムフォルダを定義済みの順序で並べ、続けてユーザーフォルダを追加
            SystemFolder.entries.mapNotNull { systemFolders[it] } + userFolders
        }

    // メールボックスに設定されたゴミ箱・送信済みフォルダーを優先し、
    // それ以外は主要プロバイダーの英語名から判定する。
    // 「すべてのメール」は検索結果のフォルダー名にもなるので、表示言語で名前の変わる Gmail でも \All 属性で見分ける
    private fun detectSystemFolder(
        mailFolder: MailFolder,
        mailbox: Mailbox,
    ): SystemFolder? =
        when (mailFolder.fullName) {
            mailbox.trashFolder -> SystemFolder.TRASH
            mailbox.sentFolder -> SystemFolder.SENT
            else ->
                systemFolderMap[mailFolder.fullName.lowercase()]
                    ?: SystemFolder.ALL_MAIL.takeIf {
                        (mailFolder as? IMAPFolder)?.attributes.orEmpty().any { it.equals("\\All", ignoreCase = true) }
                    }
        }

    // 開かずに数える。開いていないフォルダーの件数は STATUS で取られ、結果が少しの間キャッシュされるので
    // 2 つの件数で 1 往復で済む (開くと EXAMINE・SEARCH UNSEEN・CLOSE の 3 往復)。
    // STATUS が使えないサーバーでは未読数が -1 になるので 0 にする
    private fun getMessageCounts(folder: MailFolder): Pair<Int, Int> =
        try {
            Pair(folder.messageCount, maxOf(0, folder.unreadMessageCount))
        } catch (e: Exception) {
            logger.warn("フォルダ \"${folder.fullName}\" のメッセージ数取得に失敗しました: ${e.message}")
            Pair(0, 0)
        }

    // 宣言順がフォルダ一覧での表示順
    private enum class SystemFolder(
        val displayName: String,
    ) {
        INBOX("受信トレイ"),
        SENT("送信済み"),
        DRAFT("下書き"),
        TRASH("ゴミ箱"),
        SPAM("スパム"),
        ARCHIVE("アーカイブ"),
        ALL_MAIL("すべてのメール"),
    }
}
