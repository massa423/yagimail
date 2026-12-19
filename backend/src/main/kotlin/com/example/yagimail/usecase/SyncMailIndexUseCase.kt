package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailIndexFolder
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailIndexSource
import com.example.yagimail.domain.model.Mailbox
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

/**
 * メール検索のインデックスを IMAP と同期する。差分だけを取得する。
 *
 * - 新しく届いたメールはヘッダーを取得して追加する (新しいものから、[FETCH_BATCH_SIZE] 通ずつ保存するので、初めての同期の途中でも新しいメールから検索できる)
 * - 削除されたメールは消し、既読・スターの変わったメールは更新する
 * - UIDVALIDITY が変わったフォルダー (UID が振り直された) は作り直す。なくなったフォルダーは消す
 *
 * 時間がかかる (初めての同期は数千通のヘッダーを取得する) ので、[MailIndexSyncLauncher] からバックグラウンドで呼ぶ。
 */
@Service
class SyncMailIndexUseCase(
    private val source: MailIndexSource,
    private val repository: MailIndexRepository,
) {
    private val logger = LoggerFactory.getLogger(SyncMailIndexUseCase::class.java)

    fun execute(mailbox: Mailbox) {
        source.connect(mailbox) { connection ->
            val folderIds = connection.listFolderIds()
            repository.deleteFoldersExcept(mailbox.id, folderIds)
            val uidValidities = repository.findFolders(mailbox.id)
            val failed =
                folderIds.count { folderId ->
                    try {
                        connection.openFolder(folderId) { folder -> syncFolder(mailbox.id, folderId, uidValidities[folderId], folder) }
                        false
                    } catch (e: Exception) {
                        // 同期の間に削除されたフォルダーなど。他のフォルダーは同期する
                        logger.warn("検索インデックスのフォルダーを同期できませんでした: mailboxId=${mailbox.id}, folderId=$folderId", e)
                        true
                    }
                }
            // どのフォルダーも同期できなければ接続が切れたなどの問題なので、同期し終えたことにしない
            check(folderIds.isEmpty() || failed < folderIds.size) { "No folder could be synced: mailboxId=${mailbox.id}" }
        }
        repository.saveSyncedAt(mailbox.id, Instant.now())
    }

    private fun syncFolder(
        mailboxId: UUID,
        folderId: String,
        storedUidValidity: Long?,
        folder: MailIndexFolder,
    ) {
        val isReset = storedUidValidity != folder.uidValidity
        if (isReset) {
            // 初めてのフォルダー、または UID が振り直された (保存している UID は別のメールを指すかもしれない)
            repository.resetFolder(mailboxId, folderId, folder.uidValidity)
        }
        val remote = folder.listFlags()
        val local = if (isReset) emptyMap() else repository.findFlags(mailboxId, folderId)

        repository.delete(mailboxId, folderId, local.keys - remote.keys)
        repository.updateFlags(mailboxId, folderId, remote.filter { (uid, flags) -> local[uid].let { it != null && it != flags } })
        (remote.keys - local.keys).sortedDescending().chunked(FETCH_BATCH_SIZE).forEach { uids ->
            repository.save(mailboxId, folderId, folder.fetchHeaders(uids))
        }
    }

    companion object {
        /** ヘッダーを 1 往復で取得して保存する通数 */
        const val FETCH_BATCH_SIZE = 500
    }
}
