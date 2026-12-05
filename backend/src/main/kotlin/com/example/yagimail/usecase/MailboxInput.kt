package com.example.yagimail.usecase

import com.example.yagimail.domain.model.InvalidRequestException
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerSettings
import com.example.yagimail.domain.model.Mailbox
import jakarta.mail.internet.AddressException
import jakarta.mail.internet.InternetAddress
import java.util.UUID

/** メールサーバー 1 台分の入力。password が null または空なら、更新時は現在の値を引き継ぐ。 */
data class MailServerInput(
    val host: String,
    val port: Int,
    val security: MailSecurity,
    val username: String,
    val password: String?,
)

/** サインアップ・設定変更で受け取るメールボックスの設定。 */
data class MailboxInput(
    val displayName: String,
    val emailAddress: String,
    val imap: MailServerInput,
    val smtp: MailServerInput,
    val trashFolder: String,
    val sentFolder: String,
) {
    /**
     * 入力を検証してメールボックスを組み立てる。
     *
     * @param current 更新時の現在の設定。省略されたパスワードはここから引き継ぐ
     * @throws InvalidRequestException 入力が不正な場合
     */
    fun toMailbox(
        id: UUID,
        userId: UUID,
        current: Mailbox?,
    ): Mailbox {
        val displayName = displayName.trim()
        val emailAddress = emailAddress.trim()
        requireValid(displayName.length <= MAX_DISPLAY_NAME_LENGTH, "displayName is too long")
        requireValid(isValidAddress(emailAddress), "emailAddress is invalid")
        requireValid(trashFolder.isNotBlank(), "trashFolder must not be blank")
        requireValid(sentFolder.isNotBlank(), "sentFolder must not be blank")

        return Mailbox(
            id = id,
            userId = userId,
            displayName = displayName,
            emailAddress = emailAddress,
            imap = imap.toSettings("imap", current?.imap),
            smtp = smtp.toSettings("smtp", current?.smtp),
            trashFolder = trashFolder.trim(),
            sentFolder = sentFolder.trim(),
        )
    }

    private fun MailServerInput.toSettings(
        name: String,
        current: MailServerSettings?,
    ): MailServerSettings {
        requireValid(HOST_PATTERN.matches(host.trim()), "$name.host is invalid")
        requireValid(port in 1..65535, "$name.port must be between 1 and 65535")
        requireValid(username.isNotBlank(), "$name.username must not be blank")
        val resolvedPassword =
            password?.takeIf { it.isNotEmpty() }
                ?: current?.password
                ?: throw InvalidRequestException("$name.password must not be blank")
        return MailServerSettings(
            host = host.trim(),
            port = port,
            security = security,
            username = username.trim(),
            password = resolvedPassword,
        )
    }

    private fun requireValid(
        condition: Boolean,
        message: String,
    ) {
        if (!condition) throw InvalidRequestException(message)
    }

    private fun isValidAddress(address: String): Boolean =
        try {
            InternetAddress(address, true)
            address.contains('@')
        } catch (e: AddressException) {
            false
        }

    private companion object {
        const val MAX_DISPLAY_NAME_LENGTH = 100

        // ホスト名 (英数字・ハイフン・ドット) のみ。URL やポート付きの値を弾く
        val HOST_PATTERN = Regex("^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?(\\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)*$")
    }
}
