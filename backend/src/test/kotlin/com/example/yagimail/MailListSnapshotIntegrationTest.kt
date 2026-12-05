package com.example.yagimail

import com.example.yagimail.domain.gateway.MailListSnapshotRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailListSnapshot
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.domain.model.User
import com.example.yagimail.security.JwtTokenService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.simple.JdbcClient
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 保存したメール一覧を実際の DB で読み書きし、IMAP に接続しない API から返せることを確かめる。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
class MailListSnapshotIntegrationTest {
    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var mailboxRepository: MailboxRepository

    @Autowired
    private lateinit var snapshotRepository: MailListSnapshotRepository

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    private val http = HttpClient.newHttpClient()

    private val mails =
        listOf(
            MailItem("12168", "ブクログ通信", "今週の話題", "2026/12/05 14:09", isStarred = true, isRead = false, senderIcon = "user"),
            MailItem("12167", "Bob", "Hello", "2026/12/05 10:00", isStarred = false, isRead = true, senderIcon = "user"),
        )

    private fun createUser(): User =
        User(UUID.randomUUID(), "sub-${UUID.randomUUID()}", "user@example.com", "User").also { userRepository.create(it) }

    private fun createMailbox(owner: User): Mailbox =
        testMailbox(id = UUID.randomUUID(), userId = owner.id).also {
            mailboxRepository.create(it)
        }

    private fun getMailSnapshot(
        mailboxId: UUID,
        folderId: String,
        user: User,
    ): HttpResponse<String> {
        val folder = URLEncoder.encode(folderId, Charsets.UTF_8).replace("+", "%20")
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/v1/mailboxes/$mailboxId/folders/$folder/mails?cached=true"))
                .header("Cookie", "auth_token=${jwtTokenService.issueAccessToken(user.id)}")
                .GET()
                .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    @Test
    fun `保存したメール一覧をフォルダごとに読み出せて、保存し直すと置き換わる`() {
        val mailbox = createMailbox(createUser())
        val inbox = MailListSnapshot(mails, Instant.parse("2026-12-05T01:00:00Z"))
        val sent = MailListSnapshot(mails.take(1), Instant.parse("2026-12-05T01:30:00Z"))
        val newInbox = MailListSnapshot(mails.drop(1), Instant.parse("2026-12-05T02:00:00Z"))

        snapshotRepository.save(mailbox.id, "INBOX", inbox)
        snapshotRepository.save(mailbox.id, "Sent", sent)
        // isRead / isStarred も含めて同じものが読み出せる
        assertEquals(inbox, snapshotRepository.find(mailbox.id, "INBOX"))
        assertEquals(sent, snapshotRepository.find(mailbox.id, "Sent"))

        snapshotRepository.save(mailbox.id, "INBOX", newInbox)
        assertEquals(newInbox, snapshotRepository.find(mailbox.id, "INBOX"))
        assertEquals(sent, snapshotRepository.find(mailbox.id, "Sent"))
    }

    @Test
    fun `削除したものと、読めない形で保存されたものはないものとして扱う`() {
        val deleted = createMailbox(createUser())
        snapshotRepository.save(deleted.id, "INBOX", MailListSnapshot(mails, Instant.now()))
        snapshotRepository.save(deleted.id, "Sent", MailListSnapshot(mails, Instant.now()))
        snapshotRepository.deleteAll(deleted.id)

        val broken = createMailbox(createUser())
        jdbcClient
            .sql(
                "INSERT INTO mail_list_snapshots (mailbox_id, folder_id, mails, synced_at) VALUES (:id, 'INBOX', '{\"old\": 1}', now())",
            ).param("id", broken.id)
            .update()

        assertNull(snapshotRepository.find(deleted.id, "INBOX"))
        assertNull(snapshotRepository.find(deleted.id, "Sent"))
        assertNull(snapshotRepository.find(broken.id, "INBOX"))
    }

    @Test
    fun `メールボックスを削除すると保存したメール一覧も削除される`() {
        val mailbox = createMailbox(createUser())
        snapshotRepository.save(mailbox.id, "INBOX", MailListSnapshot(mails, Instant.now()))

        jdbcClient.sql("DELETE FROM mailboxes WHERE id = :id").param("id", mailbox.id).update()

        val count =
            jdbcClient
                .sql("SELECT count(*) FROM mail_list_snapshots WHERE mailbox_id = :id")
                .param("id", mailbox.id)
                .query(Int::class.java)
                .single()
        assertEquals(0, count)
    }

    @Test
    fun `cached=trueは保存したメール一覧を返し、なければ204、他人のメールボックスは404を返す`() {
        val owner = createUser()
        val other = createUser()
        val mailbox = createMailbox(owner)

        assertEquals(204, getMailSnapshot(mailbox.id, "仕事 2026", owner).statusCode())

        snapshotRepository.save(mailbox.id, "仕事 2026", MailListSnapshot(mails, Instant.now()))
        val fromOwner = getMailSnapshot(mailbox.id, "仕事 2026", owner)
        val fromOther = getMailSnapshot(mailbox.id, "仕事 2026", other)

        assertEquals(200, fromOwner.statusCode())
        assertTrue(fromOwner.body().startsWith("""[{"id":"12168""""))
        assertTrue(fromOwner.body().contains(""""isStarred":true,"isRead":false"""))
        assertEquals(204, getMailSnapshot(mailbox.id, "INBOX", owner).statusCode())
        assertEquals(404, fromOther.statusCode())
    }
}
