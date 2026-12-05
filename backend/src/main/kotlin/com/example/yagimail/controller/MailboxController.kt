package com.example.yagimail.controller

import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerSettings
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.usecase.GetMailboxUseCase
import com.example.yagimail.usecase.ListMailboxesUseCase
import com.example.yagimail.usecase.MailServerInput
import com.example.yagimail.usecase.MailboxInput
import com.example.yagimail.usecase.UpdateMailboxUseCase
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.util.UUID

data class MailServerRequest(
    val host: String,
    val port: Int,
    val security: MailSecurity,
    val username: String,
    /** 更新時は省略すると現在のパスワードを引き継ぐ */
    val password: String? = null,
) {
    fun toInput() = MailServerInput(host, port, security, username, password)
}

data class MailboxRequest(
    val displayName: String = "",
    val emailAddress: String,
    val imap: MailServerRequest,
    val smtp: MailServerRequest,
    val trashFolder: String,
    val sentFolder: String,
) {
    fun toInput() = MailboxInput(displayName, emailAddress, imap.toInput(), smtp.toInput(), trashFolder, sentFolder)
}

/** パスワードは返さない */
data class MailServerResponse(
    val host: String,
    val port: Int,
    val security: MailSecurity,
    val username: String,
)

data class MailboxResponse(
    val id: UUID,
    val displayName: String,
    val emailAddress: String,
    val imap: MailServerResponse,
    val smtp: MailServerResponse,
    val trashFolder: String,
    val sentFolder: String,
)

data class MailboxListResponse(
    val mailboxes: List<MailboxResponse>,
)

fun Mailbox.toResponse() =
    MailboxResponse(
        id = id,
        displayName = displayName,
        emailAddress = emailAddress,
        imap = imap.toResponse(),
        smtp = smtp.toResponse(),
        trashFolder = trashFolder,
        sentFolder = sentFolder,
    )

private fun MailServerSettings.toResponse() = MailServerResponse(host, port, security, username)

@RestController
@RequestMapping("/api/v1/mailboxes")
class MailboxController(
    private val listMailboxesUseCase: ListMailboxesUseCase,
    private val getMailboxUseCase: GetMailboxUseCase,
    private val updateMailboxUseCase: UpdateMailboxUseCase,
) {
    @GetMapping
    fun list(principal: Principal): MailboxListResponse =
        MailboxListResponse(listMailboxesUseCase.execute(principal.userId()).map { it.toResponse() })

    @GetMapping("/{mailboxId}")
    fun get(
        principal: Principal,
        @PathVariable mailboxId: UUID,
    ): MailboxResponse = getMailboxUseCase.execute(principal.userId(), mailboxId).toResponse()

    @PutMapping("/{mailboxId}")
    fun update(
        principal: Principal,
        @PathVariable mailboxId: UUID,
        @RequestBody request: MailboxRequest,
    ): MailboxResponse = updateMailboxUseCase.execute(principal.userId(), mailboxId, request.toInput()).toResponse()
}
