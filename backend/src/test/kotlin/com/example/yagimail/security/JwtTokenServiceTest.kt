package com.example.yagimail.security

import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.model.GoogleIdentity
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JwtTokenServiceTest {
    private val secret = Base64.getEncoder().encodeToString(ByteArray(32) { 1 })
    private val service = JwtTokenService(secret, 3600)
    private val identity = GoogleIdentity(sub = "google-sub-1", email = "taro@example.com", name = "Taro")

    @Test
    fun `accessトークンからユーザーIDを取り出せる`() {
        assertEquals(TEST_USER_ID, service.parseAccessToken(service.issueAccessToken(TEST_USER_ID)))
    }

    @Test
    fun `signupトークンからGoogleの本人情報を取り出せる`() {
        assertEquals(identity, service.parseSignupToken(service.issueSignupToken(identity)))
    }

    @Test
    fun `signupトークンはaccessトークンとして使えない`() {
        assertNull(service.parseAccessToken(service.issueSignupToken(identity)))
    }

    @Test
    fun `accessトークンはsignupトークンとして使えない`() {
        assertNull(service.parseSignupToken(service.issueAccessToken(TEST_USER_ID)))
    }

    @Test
    fun `別の鍵で署名されたトークンは受け付けない`() {
        val other = JwtTokenService(Base64.getEncoder().encodeToString(ByteArray(32) { 2 }), 3600)

        assertNull(service.parseAccessToken(other.issueAccessToken(TEST_USER_ID)))
    }

    @Test
    fun `期限切れのトークンは受け付けない`() {
        val issued = Instant.parse("2026-01-01T00:00:00Z")
        service.clock = Clock.fixed(issued, ZoneOffset.UTC)
        val token = service.issueSignupToken(identity)

        service.clock = Clock.fixed(issued.plusSeconds(15 * 60 + 1), ZoneOffset.UTC)

        assertNull(service.parseSignupToken(token))
    }

    @Test
    fun `不正な文字列は受け付けない`() {
        assertNull(service.parseAccessToken("not-a-jwt"))
    }
}
