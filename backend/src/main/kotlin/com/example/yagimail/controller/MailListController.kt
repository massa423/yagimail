package com.example.yagimail.controller

import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.usecase.GetMailListSnapshotUseCase
import com.example.yagimail.usecase.GetMailListUseCase
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.util.UUID

@RestController
class MailListController(
    private val getMailListUseCase: GetMailListUseCase,
    private val getMailListSnapshotUseCase: GetMailListSnapshotUseCase,
) {
    /**
     * cached=true なら IMAP に接続せず、最後に取得した先頭ページ (offset=0) の最初の limit 件を返す。
     * まだ取得したことがなければ 204。保存しているのは先頭ページだけなので、offset は 0 に限る。
     */
    @GetMapping("/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails")
    fun mailList(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @PathVariable folderId: String,
        @RequestParam(defaultValue = "100") limit: Int,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "false") cached: Boolean,
    ): ResponseEntity<List<MailItem>> {
        if (limit < 1 || limit > 300) {
            return ResponseEntity.badRequest().build()
        }
        if (offset < 0 || (cached && offset != 0)) {
            return ResponseEntity.badRequest().build()
        }
        if (cached) {
            val snapshot =
                getMailListSnapshotUseCase.execute(principal.userId(), mailboxId, folderId)
                    ?: return ResponseEntity.noContent().build()
            return ResponseEntity.ok(snapshot.mails.take(limit))
        }
        return ResponseEntity.ok(getMailListUseCase.execute(principal.userId(), mailboxId, folderId, limit, offset))
    }
}
