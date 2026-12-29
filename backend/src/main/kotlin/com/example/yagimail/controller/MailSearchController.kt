package com.example.yagimail.controller

import com.example.yagimail.domain.model.MailSearchResult
import com.example.yagimail.usecase.SearchMailsUseCase
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.time.Instant
import java.util.UUID

/** 一覧のメール (MailItem) に、メールのあるフォルダーを加えたもの */
data class MailSearchHitResponse(
    val folderId: String,
    val id: String,
    val displayName: String,
    val subject: String,
    val receivedDate: String,
    val isStarred: Boolean,
    val isRead: Boolean,
    val senderIcon: String,
)

data class MailSearchResponse(
    val mails: List<MailSearchHitResponse>,
    val hasMore: Boolean,
    /** 最後に IMAP と同期し終えた日時。null ならまだで、一部のメールしか検索できない */
    val syncedAt: Instant?,
    /** IMAP と同期中 (このプロセスで) */
    val syncing: Boolean,
    /** 直前の同期が失敗した。結果は syncedAt の時点のもの */
    val syncFailed: Boolean,
)

@RestController
class MailSearchController(
    private val searchMailsUseCase: SearchMailsUseCase,
) {
    /** IMAP に接続せず、検索インデックスから探す。q が空 (空白だけを含む) なら探さずに同期の状態だけを返す。 */
    @GetMapping("/api/v1/mailboxes/{mailboxId}/mails/search")
    fun search(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @RequestParam(defaultValue = "") q: String,
        @RequestParam(defaultValue = "50") limit: Int,
    ): ResponseEntity<MailSearchResponse> {
        if (limit < 1 || limit > MAX_LIMIT || q.length > MAX_QUERY_LENGTH) {
            return ResponseEntity.badRequest().build()
        }
        return ResponseEntity.ok(searchMailsUseCase.execute(principal.userId(), mailboxId, q, limit).toResponse())
    }

    private fun MailSearchResult.toResponse() =
        MailSearchResponse(
            mails =
                hits.map { (folderId, mail) ->
                    MailSearchHitResponse(
                        folderId = folderId,
                        id = mail.id,
                        displayName = mail.displayName,
                        subject = mail.subject,
                        receivedDate = mail.receivedDate,
                        isStarred = mail.isStarred,
                        isRead = mail.isRead,
                        senderIcon = mail.senderIcon,
                    )
                },
            hasMore = hasMore,
            syncedAt = syncedAt,
            syncing = syncing,
            syncFailed = syncFailed,
        )

    private companion object {
        const val MAX_LIMIT = 200
        const val MAX_QUERY_LENGTH = 200
    }
}
