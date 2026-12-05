package com.example.yagimail.controller

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.asTestUser
import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.FolderListSnapshot
import com.example.yagimail.domain.model.FolderType
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.usecase.GetFolderListSnapshotUseCase
import com.example.yagimail.usecase.GetFolderListUseCase
import jakarta.mail.MessagingException
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant

@WebMvcTest(FolderController::class)
class FolderControllerTest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var getFolderListUseCase: GetFolderListUseCase

    @MockitoBean
    private lateinit var getFolderListSnapshotUseCase: GetFolderListSnapshotUseCase

    private val syncedAt = Instant.parse("2026-12-05T01:02:03Z")

    @Test
    fun `GET api v1 mailboxes mailboxId folders はフォルダ一覧をJSON形式で返す`() {
        val mockFolders =
            listOf(
                Folder(id = "INBOX", name = "受信トレイ", type = FolderType.SYSTEM, messagesTotal = 100, messagesUnread = 15),
                Folder(id = "SENT", name = "送信済み", type = FolderType.SYSTEM, messagesTotal = 50, messagesUnread = 0),
                Folder(id = "MyFolder", name = "MyFolder", type = FolderType.USER, messagesTotal = 10, messagesUnread = 2),
            )
        given(getFolderListUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID)).willReturn(FolderListSnapshot(mockFolders, syncedAt))

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders").asTestUser())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.folders").isArray())
            .andExpect(jsonPath("$.folders.length()").value(3))
            .andExpect(jsonPath("$.folders[0].id").value("INBOX"))
            .andExpect(jsonPath("$.folders[0].name").value("受信トレイ"))
            .andExpect(jsonPath("$.folders[0].type").value("system"))
            .andExpect(jsonPath("$.folders[0].messagesTotal").value(100))
            .andExpect(jsonPath("$.folders[0].messagesUnread").value(15))
            .andExpect(jsonPath("$.folders[1].id").value("SENT"))
            .andExpect(jsonPath("$.folders[1].type").value("system"))
            .andExpect(jsonPath("$.folders[2].id").value("MyFolder"))
            .andExpect(jsonPath("$.folders[2].type").value("user"))
            .andExpect(jsonPath("$.syncedAt").value("2026-12-05T01:02:03Z"))
    }

    @Test
    fun `GET api v1 mailboxes mailboxId folders はフォルダが空の場合に空配列を返す`() {
        given(getFolderListUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID)).willReturn(FolderListSnapshot(emptyList(), syncedAt))

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders").asTestUser())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.folders").isArray())
            .andExpect(jsonPath("$.folders.length()").value(0))
    }

    @Test
    fun `GET api v1 mailboxes mailboxId folders は他人のメールボックスに対して404を返す`() {
        given(getFolderListUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID))
            .willThrow(MailboxNotFoundException(TEST_MAILBOX_ID))

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders").asTestUser())
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("mailbox_not_found"))
    }

    @Test
    fun `GET api v1 mailboxes mailboxId folders はIMAPのエラーに対して502を返す`() {
        given(getFolderListUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID))
            .willAnswer { throw MessagingException("connection reset") }

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders").asTestUser())
            .andExpect(status().isBadGateway())
            .andExpect(jsonPath("$.error").value("mail_server_error"))
    }

    @Test
    fun `GET api v1 mailboxes mailboxId folders はUUIDでないmailboxIdに対して400を返す`() {
        mockMvc
            .perform(get("/api/v1/mailboxes/not-a-uuid/folders").asTestUser())
            .andExpect(status().isBadRequest())
    }

    @Test
    fun `cached=trueでは保存済みのフォルダ一覧を返し、IMAPから取得しない`() {
        val folders = listOf(Folder("INBOX", "受信トレイ", FolderType.SYSTEM, messagesTotal = 100, messagesUnread = 15))
        given(getFolderListSnapshotUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID)).willReturn(FolderListSnapshot(folders, syncedAt))

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders?cached=true").asTestUser())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.folders.length()").value(1))
            .andExpect(jsonPath("$.folders[0].id").value("INBOX"))
            .andExpect(jsonPath("$.folders[0].type").value("system"))
            .andExpect(jsonPath("$.folders[0].messagesUnread").value(15))
            .andExpect(jsonPath("$.syncedAt").value("2026-12-05T01:02:03Z"))

        verifyNoInteractions(getFolderListUseCase)
    }

    @Test
    fun `cached=trueでまだ保存したフォルダ一覧がなければ204を返す`() {
        given(getFolderListSnapshotUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID)).willReturn(null)

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders?cached=true").asTestUser())
            .andExpect(status().isNoContent())
            .andExpect(content().string(""))
    }

    @Test
    fun `cached=trueでも他人のメールボックスに対して404を返す`() {
        given(getFolderListSnapshotUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID))
            .willThrow(MailboxNotFoundException(TEST_MAILBOX_ID))

        mockMvc
            .perform(get("/api/v1/mailboxes/$TEST_MAILBOX_ID/folders?cached=true").asTestUser())
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("mailbox_not_found"))
    }
}
