package com.example.yagimail.domain.model

import java.time.Instant

enum class FolderType {
    SYSTEM,
    USER,
}

data class Folder(
    val id: String,
    val name: String,
    val type: FolderType,
    val messagesTotal: Int,
    val messagesUnread: Int,
)

/** IMAP から取得したフォルダー一覧と、取得した日時。 */
data class FolderListSnapshot(
    val folders: List<Folder>,
    val syncedAt: Instant,
)
