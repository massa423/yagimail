package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.MailSearchHit
import java.time.Instant
import java.util.UUID

/**
 * メール検索のインデックス。メールボックスのフォルダーごとに、IMAP から取得したメールのヘッダーと既読・スターを保存する。
 *
 * IMAP に接続せずに検索するためのもので、内容は最後に同期した時点のもの。
 */
interface MailIndexRepository {
    fun search(
        mailboxId: UUID,
        /** [com.example.yagimail.domain.model.SearchText.terms] で正規化したもの。すべてを含むメールを探す */
        terms: List<String>,
        limit: Int,
    ): List<MailSearchHit>

    /** 全フォルダーを最後に同期し終えた日時。まだなら null */
    fun findSyncedAt(mailboxId: UUID): Instant?

    fun saveSyncedAt(
        mailboxId: UUID,
        syncedAt: Instant,
    )

    /** 保存しているフォルダーと、その UID の UIDVALIDITY */
    fun findFolders(mailboxId: UUID): Map<String, Long>

    /** フォルダーのメールをすべて削除し、これから保存する UID の UIDVALIDITY を記録する。 */
    fun resetFolder(
        mailboxId: UUID,
        folderId: String,
        uidValidity: Long,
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

    fun updateFlags(
        mailboxId: UUID,
        folderId: String,
        flags: Map<Long, MailFlags>,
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
