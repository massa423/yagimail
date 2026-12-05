package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.MailListSnapshot
import java.util.UUID

/**
 * メールボックスのフォルダーごとに、最後に IMAP から取得したメール一覧の先頭ページを保存する。
 *
 * メール一覧を開いたときに IMAP を待たずに表示するためのもので、既読・スターは保存した時点の値。
 */
interface MailListSnapshotRepository {
    fun find(
        mailboxId: UUID,
        folderId: String,
    ): MailListSnapshot?

    /** 保存済みのものは置き換える。 */
    fun save(
        mailboxId: UUID,
        folderId: String,
        snapshot: MailListSnapshot,
    )

    /** メールボックスのすべてのフォルダーの分を削除する。 */
    fun deleteAll(mailboxId: UUID)
}
