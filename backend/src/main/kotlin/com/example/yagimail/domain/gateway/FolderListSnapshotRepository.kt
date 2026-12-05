package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.FolderListSnapshot
import java.util.UUID

/**
 * メールボックスごとに、最後に IMAP から取得したフォルダー一覧を保存する。
 *
 * フォルダー一覧を開いたときに IMAP を待たずに表示するためのもので、件数は保存した時点の値。
 */
interface FolderListSnapshotRepository {
    fun find(mailboxId: UUID): FolderListSnapshot?

    /** 保存済みのものは置き換える。 */
    fun save(
        mailboxId: UUID,
        snapshot: FolderListSnapshot,
    )

    fun delete(mailboxId: UUID)
}
