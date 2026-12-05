package com.example.yagimail

import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.GoogleIdentity
import com.example.yagimail.domain.model.User
import com.example.yagimail.domain.model.UserAlreadyExistsException
import com.example.yagimail.security.JwtTokenService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.simple.JdbcClient
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 実際の DB とサーバーで、認証・メールボックスの所有者チェック・パスワードの暗号化を確かめる。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
class MailboxAccessIntegrationTest {
    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var mailboxRepository: MailboxRepository

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    private val http = HttpClient.newHttpClient()

    private fun createUser(): User =
        User(UUID.randomUUID(), "sub-${UUID.randomUUID()}", "user@example.com", "User").also { userRepository.create(it) }

    private fun get(
        path: String,
        cookie: String? = null,
    ): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port$path"))
                .apply { if (cookie != null) header("Cookie", cookie) }
                .GET()
                .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    private fun authCookie(user: User) = "auth_token=${jwtTokenService.issueAccessToken(user.id)}"

    @Test
    fun `auth_tokenがなければAPIは401を返す`() {
        assertEquals(401, get("/api/v1/me").statusCode())
        assertEquals(401, get("/api/v1/mailboxes").statusCode())
    }

    @Test
    fun `signup_tokenではAPIにアクセスできない`() {
        val signupToken = jwtTokenService.issueSignupToken(GoogleIdentity("sub", "user@example.com", "User"))

        assertEquals(401, get("/api/v1/me", "auth_token=$signupToken").statusCode())
    }

    @Test
    fun `有効なauth_tokenで自分の情報を取得できる`() {
        val user = createUser()

        val response = get("/api/v1/me", authCookie(user))

        assertEquals(200, response.statusCode())
        assertTrue(response.body().contains(user.id.toString()))
    }

    @Test
    fun `ユーザーが存在しないauth_tokenは401を返す`() {
        val ghost = User(UUID.randomUUID(), "ghost", "ghost@example.com", "Ghost")

        assertEquals(401, get("/api/v1/me", authCookie(ghost)).statusCode())
    }

    @Test
    fun `他人のメールボックスは404で、自分のメールボックスはパスワードなしで取得できる`() {
        val owner = createUser()
        val other = createUser()
        val mailbox = testMailbox(id = UUID.randomUUID(), userId = owner.id)
        mailboxRepository.create(mailbox)

        val fromOther = get("/api/v1/mailboxes/${mailbox.id}", authCookie(other))
        val fromOwner = get("/api/v1/mailboxes/${mailbox.id}", authCookie(owner))
        val listFromOther = get("/api/v1/mailboxes", authCookie(other))

        assertEquals(404, fromOther.statusCode())
        assertEquals(404, get("/api/v1/mailboxes/${mailbox.id}/folders", authCookie(other)).statusCode())
        assertEquals(200, fromOwner.statusCode())
        assertTrue(fromOwner.body().contains("imap.example.com"))
        assertFalse(fromOwner.body().contains("secret"))
        assertEquals("""{"mailboxes":[]}""", listFromOther.body())
    }

    @Test
    fun `メールボックスのパスワードは暗号化して保存し、読み込み時に復号する`() {
        val owner = createUser()
        val mailbox = testMailbox(id = UUID.randomUUID(), userId = owner.id, imapPassword = "imap-secret")
        mailboxRepository.create(mailbox)

        val stored =
            jdbcClient
                .sql("SELECT imap_password_encrypted FROM mailboxes WHERE id = :id")
                .param("id", mailbox.id)
                .query(String::class.java)
                .single()

        assertTrue(stored.startsWith("v1:"))
        assertFalse(stored.contains("imap-secret"))
        assertEquals("imap-secret", mailboxRepository.findByIdAndUserId(mailbox.id, owner.id)?.imap?.password)
        assertNull(mailboxRepository.findByIdAndUserId(mailbox.id, UUID.randomUUID()))
    }

    @Test
    fun `同じGoogleアカウントのユーザーは重複して登録できない`() {
        val user = createUser()

        assertFailsWith<UserAlreadyExistsException> {
            userRepository.create(user.copy(id = UUID.randomUUID()))
        }
    }
}
