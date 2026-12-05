package com.example.yagimail.controller

import com.example.yagimail.domain.model.MailDetail
import com.example.yagimail.usecase.GetMailUseCase
import com.example.yagimail.usecase.MarkReadUseCase
import com.example.yagimail.usecase.MoveToTrashUseCase
import com.example.yagimail.usecase.ToggleFlagUseCase
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.util.UUID

data class FlagResponse(
    val isStarred: Boolean,
)

data class MoveToTrashRequest(
    val mailIds: List<String>,
)

data class MarkReadRequest(
    val mailIds: List<String>,
    val isRead: Boolean,
)

@RestController
@RequestMapping("/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails")
class MailController(
    private val getMailUseCase: GetMailUseCase,
    private val toggleFlagUseCase: ToggleFlagUseCase,
    private val moveToTrashUseCase: MoveToTrashUseCase,
    private val markReadUseCase: MarkReadUseCase,
) {
    @GetMapping("/{mailId}")
    fun mailDetail(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @PathVariable folderId: String,
        @PathVariable mailId: String,
    ): ResponseEntity<MailDetail> {
        val detail =
            getMailUseCase.execute(principal.userId(), mailboxId, folderId, mailId)
                ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(detail)
    }

    @PatchMapping("/{mailId}/flag")
    fun toggleFlag(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @PathVariable folderId: String,
        @PathVariable mailId: String,
    ): ResponseEntity<FlagResponse> =
        try {
            val isStarred = toggleFlagUseCase.execute(principal.userId(), mailboxId, folderId, mailId)
            ResponseEntity.ok(FlagResponse(isStarred))
        } catch (e: NoSuchElementException) {
            ResponseEntity.notFound().build()
        }

    @PatchMapping("/read")
    fun markRead(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @PathVariable folderId: String,
        @RequestBody request: MarkReadRequest,
    ): ResponseEntity<Void> {
        if (request.mailIds.isEmpty()) {
            return ResponseEntity.badRequest().build()
        }
        return try {
            markReadUseCase.execute(principal.userId(), mailboxId, folderId, request.mailIds, request.isRead)
            ResponseEntity.noContent().build()
        } catch (e: NoSuchElementException) {
            ResponseEntity.notFound().build()
        }
    }

    @PostMapping("/trash")
    fun moveToTrash(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @PathVariable folderId: String,
        @RequestBody request: MoveToTrashRequest,
    ): ResponseEntity<Void> =
        try {
            moveToTrashUseCase.execute(principal.userId(), mailboxId, folderId, request.mailIds)
            ResponseEntity.noContent().build()
        } catch (e: NoSuchElementException) {
            ResponseEntity.notFound().build()
        }
}
