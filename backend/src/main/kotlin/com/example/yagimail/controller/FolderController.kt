package com.example.yagimail.controller

import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.FolderListSnapshot
import com.example.yagimail.usecase.GetFolderListSnapshotUseCase
import com.example.yagimail.usecase.GetFolderListUseCase
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.time.Instant
import java.util.UUID

data class FolderResponse(
    val id: String,
    val name: String,
    val type: String,
    val messagesTotal: Int,
    val messagesUnread: Int,
)

data class FolderListResponse(
    val folders: List<FolderResponse>,
    /** IMAP から取得した日時 */
    val syncedAt: Instant,
)

@RestController
class FolderController(
    private val getFolderListUseCase: GetFolderListUseCase,
    private val getFolderListSnapshotUseCase: GetFolderListSnapshotUseCase,
) {
    /** cached=true なら IMAP に接続せず、最後に取得した一覧を返す。まだ取得したことがなければ 204。 */
    @GetMapping("/api/v1/mailboxes/{mailboxId}/folders")
    fun folderList(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @RequestParam(defaultValue = "false") cached: Boolean,
    ): ResponseEntity<FolderListResponse> {
        if (cached) {
            val snapshot =
                getFolderListSnapshotUseCase.execute(principal.userId(), mailboxId)
                    ?: return ResponseEntity.noContent().build()
            return ResponseEntity.ok(snapshot.toResponse())
        }
        return ResponseEntity.ok(getFolderListUseCase.execute(principal.userId(), mailboxId).toResponse())
    }

    private fun FolderListSnapshot.toResponse() =
        FolderListResponse(
            folders = folders.map { it.toResponse() },
            syncedAt = syncedAt,
        )

    private fun Folder.toResponse() =
        FolderResponse(
            id = id,
            name = name,
            type = type.name.lowercase(),
            messagesTotal = messagesTotal,
            messagesUnread = messagesUnread,
        )
}
