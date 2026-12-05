package com.example.yagimail

import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerSettings
import com.example.yagimail.domain.model.Mailbox
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import java.security.Principal
import java.util.UUID

val TEST_USER_ID: UUID = UUID.fromString("11111111-1111-1111-1111-111111111111")
val TEST_MAILBOX_ID: UUID = UUID.fromString("22222222-2222-2222-2222-222222222222")

/** JwtCookieFilter で認証済みのリクエストと同じく、principal の name にユーザー ID を設定する。 */
fun MockHttpServletRequestBuilder.asTestUser(userId: UUID = TEST_USER_ID): MockHttpServletRequestBuilder =
    principal(Principal { userId.toString() })

fun testMailbox(
    id: UUID = TEST_MAILBOX_ID,
    userId: UUID = TEST_USER_ID,
    imapPassword: String = "imap-secret",
    smtpPassword: String = "smtp-secret",
) = Mailbox(
    id = id,
    userId = userId,
    displayName = "Taro Yamada",
    emailAddress = "taro@example.com",
    imap = MailServerSettings("imap.example.com", 993, MailSecurity.SSL_TLS, "taro@example.com", imapPassword),
    smtp = MailServerSettings("smtp.example.com", 587, MailSecurity.STARTTLS, "taro@example.com", smtpPassword),
    trashFolder = "Trash",
    sentFolder = "Sent",
)
