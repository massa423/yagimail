package com.example.yagimail

import com.example.yagimail.domain.gateway.FolderListSnapshotRepository
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.FolderListSnapshot
import com.example.yagimail.domain.model.FolderType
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
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 保存したフォルダー一覧を実際の DB で読み書きし、IMAP に接続しない API から返せることを確かめる。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
class FolderListSnapshotIntegrationTest {
    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var mailboxRepository: MailboxRepository

    @Autowired
    private lateinit var snapshotRepository: FolderListSnapshotRepository

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    private val http = HttpClient.newHttpClient()

    private val folders =
        listOf(
            Folder("INBOX", "受信トレイ", FolderType.SYSTEM, messagesTotal = 4766, messagesUnread = 12),
            Folder("仕事/2026", "2026", FolderType.USER, messagesTotal = 3, messagesUnread = 0),
        )

    private fun createUser(): User =
        User(UUID.randomUUID(), "sub-${UUID.randomUUID()}", "user@example.com", "User").also { userRepository.create(it) }

    private fun createMailbox(owner: User): Mailbox =
        testMailbox(id = UUID.randomUUID(), userId = owner.id).also {
            mailboxRepository.create(it)
        }

    private fun getFolderSnapshot(
        mailboxId: UUID,
        user: User,
    ): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/v1/mailboxes/$mailboxId/folders?cached=true"))
                .header("Cookie", "auth_token=${jwtTokenService.issueAccessToken(user.id)}")
                .GET()
                .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    @Test
    fun `保存したフォルダ一覧を読み出せて、保存し直すと置き換わる`() {
        val mailbox = createMailbox(createUser())
        val first = FolderListSnapshot(folders, Instant.parse("2026-12-05T01:00:00Z"))
        val second = FolderListSnapshot(folders.take(1), Instant.parse("2026-12-05T02:00:00Z"))

        snapshotRepository.save(mailbox.id, first)
        assertEquals(first, snapshotRepository.find(mailbox.id))

        snapshotRepository.save(mailbox.id, second)
        assertEquals(second, snapshotRepository.find(mailbox.id))
    }

    @Test
    fun `削除したものと、読めない形で保存されたものはないものとして扱う`() {
        val deleted = createMailbox(createUser())
        snapshotRepository.save(deleted.id, FolderListSnapshot(folders, Instant.now()))
        snapshotRepository.delete(deleted.id)

        val broken = createMailbox(createUser())
        jdbcClient
            .sql("INSERT INTO folder_list_snapshots (mailbox_id, folders, synced_at) VALUES (:id, '{\"old\": 1}', now())")
            .param("id", broken.id)
            .update()

        assertNull(snapshotRepository.find(deleted.id))
        assertNull(snapshotRepository.find(broken.id))
    }

    @Test
    fun `メールボックスを削除すると保存したフォルダ一覧も削除される`() {
        val mailbox = createMailbox(createUser())
        snapshotRepository.save(mailbox.id, FolderListSnapshot(folders, Instant.now()))

        jdbcClient.sql("DELETE FROM mailboxes WHERE id = :id").param("id", mailbox.id).update()

        val count =
            jdbcClient
                .sql("SELECT count(*) FROM folder_list_snapshots WHERE mailbox_id = :id")
                .param("id", mailbox.id)
                .query(Int::class.java)
                .single()
        assertEquals(0, count)
    }

    @Test
    fun `cached=trueは保存したフォルダ一覧を返し、なければ204、他人のメールボックスは404を返す`() {
        val owner = createUser()
        val other = createUser()
        val mailbox = createMailbox(owner)

        assertEquals(204, getFolderSnapshot(mailbox.id, owner).statusCode())

        snapshotRepository.save(mailbox.id, FolderListSnapshot(folders, Instant.parse("2026-12-05T01:02:03Z")))
        val fromOwner = getFolderSnapshot(mailbox.id, owner)
        val fromOther = getFolderSnapshot(mailbox.id, other)

        assertEquals(200, fromOwner.statusCode())
        assertTrue(fromOwner.body().contains(""""id":"仕事/2026""""))
        assertTrue(fromOwner.body().contains(""""messagesTotal":4766"""))
        assertTrue(fromOwner.body().contains(""""type":"system""""))
        assertTrue(fromOwner.body().contains(""""syncedAt":"2026-12-05T01:02:03Z""""))
        assertEquals(404, fromOther.statusCode())
    }
}
