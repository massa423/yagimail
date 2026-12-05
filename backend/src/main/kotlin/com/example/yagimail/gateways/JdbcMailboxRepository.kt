package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerSettings
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.security.CredentialCipher
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID

/** パスワードは保存時に暗号化し、読み込み時に復号する。ドメイン側は平文だけを扱う。 */
@Repository
class JdbcMailboxRepository(
    private val jdbcClient: JdbcClient,
    private val cipher: CredentialCipher,
) : MailboxRepository {
    override fun findAllByUserId(userId: UUID): List<Mailbox> =
        jdbcClient
            .sql("$SELECT WHERE user_id = :userId ORDER BY sort_order, created_at")
            .param("userId", userId)
            .query { rs, _ -> rs.toMailbox() }
            .list()

    override fun findByIdAndUserId(
        id: UUID,
        userId: UUID,
    ): Mailbox? =
        jdbcClient
            .sql("$SELECT WHERE id = :id AND user_id = :userId")
            .param("id", id)
            .param("userId", userId)
            .query { rs, _ -> rs.toMailbox() }
            .optional()
            .orElse(null)

    override fun create(mailbox: Mailbox) {
        jdbcClient
            .sql(
                """
                INSERT INTO mailboxes (
                    id, user_id, display_name, email_address,
                    imap_host, imap_port, imap_security, imap_username, imap_password_encrypted,
                    smtp_host, smtp_port, smtp_security, smtp_username, smtp_password_encrypted,
                    trash_folder, sent_folder, sort_order
                ) VALUES (
                    :id, :userId, :displayName, :emailAddress,
                    :imapHost, :imapPort, :imapSecurity, :imapUsername, :imapPassword,
                    :smtpHost, :smtpPort, :smtpSecurity, :smtpUsername, :smtpPassword,
                    :trashFolder, :sentFolder,
                    (SELECT COALESCE(MAX(sort_order) + 1, 0) FROM mailboxes WHERE user_id = :userId)
                )
                """.trimIndent(),
            ).params(mailbox.toParams())
            .update()
    }

    override fun update(mailbox: Mailbox) {
        jdbcClient
            .sql(
                """
                UPDATE mailboxes SET
                    display_name = :displayName,
                    email_address = :emailAddress,
                    imap_host = :imapHost,
                    imap_port = :imapPort,
                    imap_security = :imapSecurity,
                    imap_username = :imapUsername,
                    imap_password_encrypted = :imapPassword,
                    smtp_host = :smtpHost,
                    smtp_port = :smtpPort,
                    smtp_security = :smtpSecurity,
                    smtp_username = :smtpUsername,
                    smtp_password_encrypted = :smtpPassword,
                    trash_folder = :trashFolder,
                    sent_folder = :sentFolder,
                    updated_at = now()
                WHERE id = :id AND user_id = :userId
                """.trimIndent(),
            ).params(mailbox.toParams())
            .update()
    }

    private fun Mailbox.toParams(): Map<String, Any> =
        mapOf(
            "id" to id,
            "userId" to userId,
            "displayName" to displayName,
            "emailAddress" to emailAddress,
            "imapHost" to imap.host,
            "imapPort" to imap.port,
            "imapSecurity" to imap.security.name,
            "imapUsername" to imap.username,
            "imapPassword" to cipher.encrypt(imap.password),
            "smtpHost" to smtp.host,
            "smtpPort" to smtp.port,
            "smtpSecurity" to smtp.security.name,
            "smtpUsername" to smtp.username,
            "smtpPassword" to cipher.encrypt(smtp.password),
            "trashFolder" to trashFolder,
            "sentFolder" to sentFolder,
        )

    private fun ResultSet.toMailbox() =
        Mailbox(
            id = getObject("id", UUID::class.java),
            userId = getObject("user_id", UUID::class.java),
            displayName = getString("display_name"),
            emailAddress = getString("email_address"),
            imap = toServerSettings("imap"),
            smtp = toServerSettings("smtp"),
            trashFolder = getString("trash_folder"),
            sentFolder = getString("sent_folder"),
        )

    private fun ResultSet.toServerSettings(prefix: String) =
        MailServerSettings(
            host = getString("${prefix}_host"),
            port = getInt("${prefix}_port"),
            security = MailSecurity.valueOf(getString("${prefix}_security")),
            username = getString("${prefix}_username"),
            password = cipher.decrypt(getString("${prefix}_password_encrypted")),
        )

    private companion object {
        const val SELECT = """
            SELECT id, user_id, display_name, email_address,
                   imap_host, imap_port, imap_security, imap_username, imap_password_encrypted,
                   smtp_host, smtp_port, smtp_security, smtp_username, smtp_password_encrypted,
                   trash_folder, sent_folder
            FROM mailboxes
        """
    }
}
