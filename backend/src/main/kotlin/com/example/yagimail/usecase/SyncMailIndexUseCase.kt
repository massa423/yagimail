package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailIndexFolder
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailIndexSource
import com.example.yagimail.domain.model.MailFlagsChange
import com.example.yagimail.domain.model.Mailbox
import jakarta.mail.MessagingException
import jakarta.mail.StoreClosedException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException

/**
 * メール検索のインデックスを IMAP と同期する。
 *
 * - 毎回、各フォルダーの全メールの UID と既読・スターを取得し、保存しているものと比べる。
 *   削除されたメールは消し、既読・スターの変わったメールは更新する
 * - ヘッダーは新しい UID の分だけ取得する。フォルダーごとに (INBOX など [MailIndexConnection.listFolderIds] の順に)、
 *   UID の大きいもの (後からフォルダーに入ったもの) から [FETCH_BATCH_SIZE] 通ずつ保存するので、
 *   初めての同期の途中でも、先に同期したフォルダーの新しいメールから検索できる
 * - UIDVALIDITY が変わったフォルダー (UID が振り直された) は作り直す。なくなったフォルダーは消す
 *
 * 時間がかかる (初めての同期はメールボックスの全メールのヘッダーを取得する) ので、[MailIndexSyncLauncher] からバックグラウンドで呼ぶ。
 */
@Service
class SyncMailIndexUseCase(
    private val source: MailIndexSource,
    private val repository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(SyncMailIndexUseCase::class.java)

    /**
     * 同期し終えたら、同期し終えた日時を保存する。
     *
     * 開けないフォルダーがあっても他のフォルダーは同期する。開けなかったフォルダーがどれも以前に同期し終えたものなら
     * (保存している分で検索できるので) 同期し終えたことにする。初めてのフォルダーを同期できなかったときや、IMAP との接続が切れたときは
     * 同期し終えた日時を保存せずに例外を投げる。
     *
     * [isCancelled] が true を返したら、インデックスに書き込まずに [CancellationException] を投げる (メールボックスの設定が変わったときなど)。
     */
    fun execute(
        mailbox: Mailbox,
        isCancelled: () -> Boolean = { false },
    ) {
        // 書き込みの直前に確かめる
        fun write(block: () -> Unit) {
            if (isCancelled()) throw CancellationException("Mail index sync cancelled: mailboxId=${mailbox.id}")
            block()
        }

        source.connect(mailbox) { connection ->
            val folderIds = connection.listFolderIds()
            // IMAP では INBOX が必ずあるので、空なら何かがおかしい。インデックスを消さないようにする
            check(folderIds.isNotEmpty()) { "The mail server returned no folders: mailboxId=${mailbox.id}" }
            write { repository.deleteFoldersExcept(mailbox.id, folderIds) }
            val indexed = repository.findFolders(mailbox.id)
            val failed =
                folderIds.filter { folderId ->
                    try {
                        connection.openFolder(folderId) { folder ->
                            syncFolder(mailbox.id, folderId, indexed[folderId]?.uidValidity, folder, ::write)
                        }
                        false
                    } catch (e: StoreClosedException) {
                        // 接続が切れた。残りのフォルダーも同期できない
                        throw e
                    } catch (e: MessagingException) {
                        // 同期の間に削除されたフォルダーなど。他のフォルダーは同期する
                        logger.warn("検索インデックスのフォルダーを同期できませんでした: mailboxId=${mailbox.id}, folderId=$folderId", e)
                        true
                    }
                }
            // どのフォルダーも同期できなければ、サーバーの問題なので同期し終えたことにしない
            check(failed.size < folderIds.size) { "No folder could be synced: mailboxId=${mailbox.id}" }
            // 以前に同期し終えたフォルダーなら、保存している分で検索できる
            val neverCompleted = failed.filterNot { indexed[it]?.isComplete == true }
            check(neverCompleted.isEmpty()) { "Some folders have never been synced: mailboxId=${mailbox.id}, folderIds=$neverCompleted" }
        }
        write { repository.saveSyncedAt(mailbox.id, Instant.now()) }
    }

    private fun syncFolder(
        mailboxId: UUID,
        folderId: String,
        storedUidValidity: Long?,
        folder: MailIndexFolder,
        write: (() -> Unit) -> Unit,
    ) {
        val isReset = storedUidValidity != folder.uidValidity
        if (isReset) {
            // 初めてのフォルダー、または UID が振り直された (保存している UID は別のメールを指すかもしれない)
            write { repository.resetFolder(mailboxId, folderId, folder.uidValidity) }
        }
        // 保存している分を IMAP より先に読む。後に読むと、その間にこの API で既読などにしたメールが、
        // IMAP から読んだ古い値と違って見えて戻されてしまう (updateFlags は保存している値が読んだときのままのものだけを変える)
        val local = if (isReset) emptyMap() else repository.findFlags(mailboxId, folderId)
        val remote = folder.listFlags()

        write { repository.delete(mailboxId, folderId, local.keys - remote.keys) }
        val changes =
            remote
                .mapNotNull { (uid, flags) -> local[uid]?.takeIf { it != flags }?.let { uid to MailFlagsChange(from = it, to = flags) } }
                .toMap()
        write { repository.updateFlags(mailboxId, folderId, changes) }
        (remote.keys - local.keys).sortedDescending().chunked(FETCH_BATCH_SIZE).forEach { uids ->
            val mails = folder.fetchHeaders(uids)
            write { repository.save(mailboxId, folderId, mails) }
        }
        write { repository.markFolderComplete(mailboxId, folderId) }
    }

    companion object {
        /** ヘッダーを 1 往復で取得して保存する通数 */
        const val FETCH_BATCH_SIZE = 500
    }
}
