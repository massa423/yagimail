package com.example.yagimail.controller

import com.example.yagimail.TEST_MAILBOX_ID
import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.asTestUser
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailSearchHit
import com.example.yagimail.domain.model.MailSearchResult
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.usecase.SearchMailsUseCase
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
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

@WebMvcTest(MailSearchController::class)
class MailSearchControllerTest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var searchMailsUseCase: SearchMailsUseCase

    private val searchPath = "/api/v1/mailboxes/$TEST_MAILBOX_ID/mails/search"

    @Test
    fun `見つかったメールをフォルダと一緒に返し、同期の状態も返す`() {
        val mail = MailItem("42", "Alice", "請求書のお知らせ", "2026/12/01 10:00", isStarred = true, isRead = false, senderIcon = "user")
        given(searchMailsUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "請求書", 50))
            .willReturn(
                MailSearchResult(
                    hits = listOf(MailSearchHit("仕事/2026", mail)),
                    hasMore = true,
                    syncedAt = Instant.parse("2026-12-16T01:02:03Z"),
                    syncing = false,
                    syncFailed = true,
                ),
            )

        mockMvc
            .perform(get(searchPath).param("q", "請求書").asTestUser())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mails.length()").value(1))
            .andExpect(jsonPath("$.mails[0].folderId").value("仕事/2026"))
            .andExpect(jsonPath("$.mails[0].id").value("42"))
            .andExpect(jsonPath("$.mails[0].displayName").value("Alice"))
            .andExpect(jsonPath("$.mails[0].subject").value("請求書のお知らせ"))
            .andExpect(jsonPath("$.mails[0].receivedDate").value("2026/12/01 10:00"))
            .andExpect(jsonPath("$.mails[0].isStarred").value(true))
            .andExpect(jsonPath("$.mails[0].isRead").value(false))
            .andExpect(jsonPath("$.mails[0].senderIcon").value("user"))
            .andExpect(jsonPath("$.hasMore").value(true))
            .andExpect(jsonPath("$.syncedAt").value("2026-12-16T01:02:03Z"))
            .andExpect(jsonPath("$.syncing").value(false))
            .andExpect(jsonPath("$.syncFailed").value(true))
    }

    @Test
    fun `qを省略すると空の検索語として扱い、まだ同期し終えていなければsyncedAtはnullを返す`() {
        given(searchMailsUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "", 50))
            .willReturn(MailSearchResult(emptyList(), hasMore = false, syncedAt = null, syncing = true, syncFailed = false))

        mockMvc
            .perform(get(searchPath).asTestUser())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mails.length()").value(0))
            // 省略ではなく null を返す (フロントエンドは null かどうかで見分ける)
            .andExpect(content().string(containsString("\"syncedAt\":null")))
            .andExpect(jsonPath("$.syncing").value(true))
            .andExpect(jsonPath("$.syncFailed").value(false))
    }

    @Test
    fun `limitが1から200の範囲外か、qが200文字を超えると400を返す`() {
        for (query in listOf("limit=0", "limit=201", "q=${"a".repeat(201)}")) {
            mockMvc
                .perform(get("$searchPath?$query").asTestUser())
                .andExpect(status().isBadRequest())
        }
        verifyNoInteractions(searchMailsUseCase)
    }

    @Test
    fun `limitが1と200、qがちょうど200文字なら受け付ける`() {
        given(
            searchMailsUseCase.execute(
                eq(TEST_USER_ID) ?: TEST_USER_ID,
                eq(TEST_MAILBOX_ID) ?: TEST_MAILBOX_ID,
                anyString() ?: "",
                anyInt(),
            ),
        ).willReturn(MailSearchResult(emptyList(), hasMore = false, syncedAt = null, syncing = false, syncFailed = false))

        for (query in listOf("limit=1", "limit=200", "q=${"a".repeat(200)}")) {
            mockMvc
                .perform(get("$searchPath?$query").asTestUser())
                .andExpect(status().isOk())
        }
    }

    @Test
    fun `他人のメールボックスは404を返す`() {
        given(searchMailsUseCase.execute(TEST_USER_ID, TEST_MAILBOX_ID, "x", 50)).willThrow(MailboxNotFoundException(TEST_MAILBOX_ID))

        mockMvc
            .perform(get(searchPath).param("q", "x").asTestUser())
            .andExpect(status().isNotFound())
    }
}
