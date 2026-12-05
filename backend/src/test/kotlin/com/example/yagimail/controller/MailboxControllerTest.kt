package com.example.yagimail.controller

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.asTestUser
import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerTarget
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.testMailbox
import com.example.yagimail.usecase.GetMailboxUseCase
import com.example.yagimail.usecase.ListMailboxesUseCase
import com.example.yagimail.usecase.MailServerInput
import com.example.yagimail.usecase.MailboxInput
import com.example.yagimail.usecase.UpdateMailboxUseCase
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(MailboxController::class)
class MailboxControllerTest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var listMailboxesUseCase: ListMailboxesUseCase

    @MockitoBean
    private lateinit var getMailboxUseCase: GetMailboxUseCase

    @MockitoBean
    private lateinit var updateMailboxUseCase: UpdateMailboxUseCase

    private val mailbox = testMailbox(imapPassword = "imap-secret", smtpPassword = "smtp-secret")

    private val updateBody =
        """
        {"displayName":"Taro Yamada","emailAddress":"taro@example.com",
         "imap":{"host":"imap.example.com","port":993,"security":"SSL_TLS","username":"taro@example.com"},
         "smtp":{"host":"smtp.example.com","port":587,"security":"STARTTLS","username":"taro@example.com","password":"new"},
         "trashFolder":"Trash","sentFolder":"Sent"}
        """.trimIndent()

    private val expectedInput =
        MailboxInput(
            displayName = "Taro Yamada",
            emailAddress = "taro@example.com",
            imap = MailServerInput("imap.example.com", 993, MailSecurity.SSL_TLS, "taro@example.com", null),
            smtp = MailServerInput("smtp.example.com", 587, MailSecurity.STARTTLS, "taro@example.com", "new"),
            trashFolder = "Trash",
            sentFolder = "Sent",
        )

    @Test
    fun `GET api v1 mailboxes はメールボックス一覧をパスワードなしで返す`() {
        given(listMailboxesUseCase.execute(TEST_USER_ID)).willReturn(listOf(mailbox))

        mockMvc
            .perform(get("/api/v1/mailboxes").asTestUser())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mailboxes.length()").value(1))
            .andExpect(jsonPath("$.mailboxes[0].id").value(TEST_MAILBOX_ID.toString()))
            .andExpect(jsonPath("$.mailboxes[0].imap.host").value("imap.example.com"))
            .andExpect(jsonPath("$.mailboxes[0].imap.security").value("SSL_TLS"))
            .andExpect(jsonPath("$.mailboxes[0].imap.password").doesNotExist())
            .andExpect(content().string(not(containsString("secret"))))
    }

    @Test
    fun `GET api v1 mailboxes mailboxId は他人のメールボックスに対して404を返す`() {
        given(getMailboxUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID)).willThrow(MailboxNotFoundException(TEST_MAILBOX_ID))

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID").asTestUser())
            .andExpect(status().isNotFound())
    }

    @Test
    fun `PUT api v1 mailboxes mailboxId は設定を更新して返す`() {
        given(updateMailboxUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, expectedInput)).willReturn(mailbox)

        mockMvc
            .perform(
                put("/api/v1/mailboxes/$TEST_MAILBOX_ID")
                    .asTestUser()
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(updateBody),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.emailAddress").value("taro@example.com"))
            .andExpect(content().string(not(containsString("secret"))))
    }

    @Test
    fun `PUT api v1 mailboxes mailboxId は接続できなければ422を返す`() {
        given(updateMailboxUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, expectedInput))
            .willThrow(MailConnectionException(MailServerTarget.SMTP, MailConnectionFailure.AUTH))

        mockMvc
            .perform(
                put("/api/v1/mailboxes/$TEST_MAILBOX_ID")
                    .asTestUser()
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(updateBody),
            ).andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.target").value("smtp"))
            .andExpect(jsonPath("$.reason").value("auth"))
    }

    @Test
    fun `PUT api v1 mailboxes mailboxId は不正なsecurityに400を返す`() {
        mockMvc
            .perform(
                put("/api/v1/mailboxes/$TEST_MAILBOX_ID")
                    .asTestUser()
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(updateBody.replace("\"SSL_TLS\"", "\"PLAIN\"")),
            ).andExpect(status().isBadRequest())
    }
}
