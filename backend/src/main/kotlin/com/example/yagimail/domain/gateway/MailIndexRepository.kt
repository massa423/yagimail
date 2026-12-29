package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.IndexedFolder
import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.MailFlagsChange
import com.example.yagimail.domain.model.MailSearchHit
import java.time.Instant
import java.util.UUID

/**
 * メール検索のインデックス。メールボックスのフォルダーごとに、IMAP から取得したメールのヘッダーと既読・スターを保存する。
 *
 * IMAP に接続せずに検索するためのもので、内容は最後の同期と、その後にこの API で行った操作 (既読・スター・ゴミ箱) を反映したもの。
 */
interface MailIndexRepository {
    /**
     * [terms] をすべて含むメールを、新しい順 (受信日時の降順、日時のないものは最後、同じなら UID の降順) に最大 [limit] 件返す。
     *
     * [terms] は [com.example.yagimail.domain.model.SearchText.terms] で正規化したもので、空でないこと。
     */
    fun search(
        mailboxId: UUID,
        terms: List<String>,
        limit: Int,
    ): List<MailSearchHit>

    /** 最後に同期し終えた日時。まだなら null */
    fun findSyncedAt(mailboxId: UUID): Instant?

    fun saveSyncedAt(
        mailboxId: UUID,
        syncedAt: Instant,
    )

    /** 保存しているフォルダーの UIDVALIDITY と、同期し終えたことがあるか */
    fun findFolders(mailboxId: UUID): Map<String, IndexedFolder>

    /** フォルダーのメールをすべて削除し、これから保存する UID の UIDVALIDITY を記録する (まだ同期し終えていないことにする)。 */
    fun resetFolder(
        mailboxId: UUID,
        folderId: String,
        uidValidity: Long,
    )

    /** フォルダーの全メールを同期し終えたことを記録する。 */
    fun markFolderComplete(
        mailboxId: UUID,
        folderId: String,
    )

    /** 指定したもの以外のフォルダーを、メールごと削除する。 */
    fun deleteFoldersExcept(
        mailboxId: UUID,
        folderIds: Collection<String>,
    )

    /** フォルダーのすべてのメールの UID と既読・スター */
    fun findFlags(
        mailboxId: UUID,
        folderId: String,
    ): Map<Long, MailFlags>

    /** 保存済みの UID は置き換える。 */
    fun save(
        mailboxId: UUID,
        folderId: String,
        mails: List<IndexedMail>,
    )

    /**
     * 既読・スターを [MailFlagsChange.to] にする。いまの値が [MailFlagsChange.from] のままのメールだけを変える
     * (同期の間にこの API で既読などにしたメールを、同期の初めの値で戻さないように)。
     */
    fun updateFlags(
        mailboxId: UUID,
        folderId: String,
        changes: Map<Long, MailFlagsChange>,
    )

    fun markRead(
        mailboxId: UUID,
        folderId: String,
        uids: Collection<Long>,
        isRead: Boolean,
    )

    fun markStarred(
        mailboxId: UUID,
        folderId: String,
        uid: Long,
        isStarred: Boolean,
    )

    fun delete(
        mailboxId: UUID,
        folderId: String,
        uids: Collection<Long>,
    )

    /** メールボックスの分をすべて (同期の記録も) 削除する。 */
    fun deleteAll(mailboxId: UUID)
}
