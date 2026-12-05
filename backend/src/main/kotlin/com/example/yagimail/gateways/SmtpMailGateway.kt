package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailSenderGateway
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.domain.model.OutgoingMail
import jakarta.mail.Message
import jakarta.mail.Session
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.util.Date

@Component
class SmtpMailGateway(
    private val sessionFactory: MailSessionFactory,
) : MailSenderGateway {
    private val logger = LoggerFactory.getLogger(SmtpMailGateway::class.java)

    override fun send(
        mailbox: Mailbox,
        mail: OutgoingMail,
    ): ByteArray =
        try {
            sessionFactory.connectSmtp(mailbox.smtp).use { connection ->
                val message = buildMimeMessage(connection.session, mailbox, mail)
                // Message-ID は saveChanges で採番されるため、送信したものと同一の内容を得るには
                // 保存後のメッセージを送信し、それをシリアライズする
                message.saveChanges()
                connection.transport.sendMessage(message, message.allRecipients)
                message.toRfc822Bytes()
            }
        } catch (e: Exception) {
            logger.error("メール送信でエラーが発生しました: ${e.message}", e)
            throw e
        }

    private fun buildMimeMessage(
        session: Session,
        mailbox: Mailbox,
        mail: OutgoingMail,
    ): MimeMessage =
        MimeMessage(session).apply {
            setFrom(InternetAddress(mailbox.emailAddress, mailbox.displayName, "UTF-8"))
            setRecipients(Message.RecipientType.TO, parseAddresses(mail.to))
            if (mail.cc.isNotEmpty()) {
                setRecipients(Message.RecipientType.CC, parseAddresses(mail.cc))
            }
            if (mail.bcc.isNotEmpty()) {
                setRecipients(Message.RecipientType.BCC, parseAddresses(mail.bcc))
            }
            setSubject(mail.subject, "UTF-8")
            setText(mail.body, "UTF-8")
            sentDate = Date()
        }

    private fun parseAddresses(addresses: List<String>): Array<InternetAddress> = addresses.map { InternetAddress(it, true) }.toTypedArray()

    // 保存済みのメッセージは writeTo でヘッダが再生成されることはない
    private fun MimeMessage.toRfc822Bytes(): ByteArray = ByteArrayOutputStream().also { writeTo(it) }.toByteArray()
}
