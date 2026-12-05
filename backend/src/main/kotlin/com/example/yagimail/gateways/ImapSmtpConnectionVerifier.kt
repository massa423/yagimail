package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailConnectionVerifier
import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailServerTarget
import com.example.yagimail.domain.model.Mailbox
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class ImapSmtpConnectionVerifier(
    private val sessionFactory: MailSessionFactory,
) : MailConnectionVerifier {
    private val logger = LoggerFactory.getLogger(ImapSmtpConnectionVerifier::class.java)

    override fun verify(mailbox: Mailbox) {
        verifyStep(MailServerTarget.IMAP) {
            sessionFactory.connectImap(mailbox.imap).use { store ->
                for (folderName in listOf(mailbox.trashFolder, mailbox.sentFolder).distinct()) {
                    if (!store.getFolder(folderName).exists()) {
                        throw MailConnectionException(
                            MailServerTarget.IMAP,
                            MailConnectionFailure.FOLDER_NOT_FOUND,
                            folderName,
                        )
                    }
                }
            }
        }
        verifyStep(MailServerTarget.SMTP) {
            sessionFactory.connectSmtp(mailbox.smtp).use { }
        }
    }

    private fun verifyStep(
        target: MailServerTarget,
        block: () -> Unit,
    ) {
        try {
            block()
        } catch (e: MailConnectionException) {
            throw e
        } catch (e: Exception) {
            val reason = classifyConnectionFailure(e)
            logger.info("$target の接続確認に失敗しました ($reason): ${e.message}")
            throw MailConnectionException(target, reason, cause = e)
        }
    }
}
