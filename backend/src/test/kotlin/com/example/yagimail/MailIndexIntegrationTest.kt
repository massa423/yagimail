package com.example.yagimail

import com.example.yagimail.domain.gateway.MailIndexConnection
import com.example.yagimail.domain.gateway.MailIndexFolder
import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.gateway.MailIndexSource
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.IndexedFolder
import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.Mailbox
import com.example.yagimail.domain.model.SearchText
import com.example.yagimail.domain.model.User
import com.example.yagimail.security.JwtTokenService
import com.example.yagimail.usecase.MailIndexSyncLauncher
import com.example.yagimail.usecase.SyncMailIndexUseCase
import jakarta.mail.MessagingException
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.ArgumentMatchers.isNull
import org.mockito.BDDMockito.given
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.bean.override.mockito.MockitoBean
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** IMAP の代わりに、テストで中身を変えられるフォルダーを返す。 */
class FakeMailIndexSource(
    val folders: LinkedHashMap<String, FakeIndexFolder> = linkedMapOf(),
) : MailIndexSource {
    var failingFolders: Set<String> = emptySet()

    override fun <T> connect(
        mailbox: Mailbox,
        block: (MailIndexConnection) -> T,
    ): T =
        block(
            object : MailIndexConnection {
                override fun listFolderIds(): List<String> = folders.keys.toList()

                override fun <T> openFolder(
                    folderId: String,
                    block: (MailIndexFolder) -> T,
                ): T {
                    if (folderId in failingFolders) throw MessagingException("Folder cannot be opened: $folderId")
                    // 本物と同じく、開くたびに listFlags からやり直す
                    return block(folders.getValue(folderId).also { it.open() })
                }
            },
        )
}

class FakeIndexFolder(
    override var uidValidity: Long,
    mails: List<IndexedMail>,
) : MailIndexFolder {
    val mails: MutableMap<Long, IndexedMail> = mails.associateByTo(LinkedHashMap()) { it.uid }

    /** fetchHeaders に渡された UID (呼ばれた順) */
    val fetched = mutableListOf<List<Long>>()

    /** fetchHeaders がこの回数目 (1 から) で接続が切れたように失敗する */
    var failOnFetch: Int? = null

    /** listFlags が IMAP から読んだ直後に呼ぶ (同期の途中でこの API を使ったことにする) */
    var afterListFlags: () -> Unit = {}

    // 本物の IndexFolder と同じく、listFlags で返した UID のヘッダーだけを取得できる
    private var listed: Set<Long>? = null

    fun open() {
        listed = null
    }

    override fun listFlags(): Map<Long, MailFlags> {
        val flags = mails.mapValues { it.value.flags }
        listed = flags.keys.toSet()
        afterListFlags()
        return flags
    }

    override fun fetchHeaders(uids: List<Long>): List<IndexedMail> {
        val listed = checkNotNull(listed) { "listFlags must be called before fetchHeaders" }
        fetched += uids
        if (fetched.size == failOnFetch) throw MessagingException("Connection reset")
        return uids.filter { it in listed }.mapNotNull { mails[it] }
    }
}

private val BASE_TIME: Instant = Instant.parse("2026-01-01T00:00:00Z")

fun indexedMail(
    uid: Long,
    subject: String = "Mail $uid",
    fromName: String = "Alice",
    fromAddress: String = "alice@example.com",
    recipients: List<String> = listOf("Taro taro@example.com"),
    receivedAt: Instant? = BASE_TIME.plusSeconds(uid * 60),
    flags: MailFlags = MailFlags(isRead = false, isStarred = false),
) = IndexedMail(uid, subject, fromName, fromAddress, recipients, receivedAt, flags)

/** 検索インデックスの同期と検索を実際の DB で確かめる。IMAP の代わりに FakeMailIndexSource を使う。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
class MailIndexIntegrationTest {
    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var mailboxRepository: MailboxRepository

    @Autowired
    private lateinit var repository: MailIndexRepository

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // API からの検索でバックグラウンドの同期 (IMAP への接続) を始めないようにする
    @MockitoBean
    private lateinit var syncLauncher: MailIndexSyncLauncher

    private val http = HttpClient.newHttpClient()

    private fun createUser(): User =
        User(UUID.randomUUID(), "sub-${UUID.randomUUID()}", "user@example.com", "User").also { userRepository.create(it) }

    private fun createMailbox(owner: User = createUser()): Mailbox =
        testMailbox(id = UUID.randomUUID(), userId = owner.id).also { mailboxRepository.create(it) }

    private fun search(
        mailbox: Mailbox,
        query: String,
        limit: Int = 50,
    ): List<Pair<String, String>> = repository.search(mailbox.id, SearchText.terms(query), limit).map { it.folderId to it.mail.id }

    private fun getSearch(
        mailboxId: UUID,
        user: User,
        query: String,
        limit: Int = 50,
    ): HttpResponse<String> {
        val q = URLEncoder.encode(query, Charsets.UTF_8)
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/v1/mailboxes/$mailboxId/mails/search?q=$q&limit=$limit"))
                .header("Cookie", "auth_token=${jwtTokenService.issueAccessToken(user.id)}")
                .GET()
                .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    @Test
    fun `初めての同期は新しいメールから保存し、次からは新しいメールだけ取得して削除と既読・スターの変化を反映する`() {
        val mailbox = createMailbox()
        val inbox = FakeIndexFolder(uidValidity = 1, mails = (1L..1200L).map { indexedMail(it) })
        val sync = SyncMailIndexUseCase(FakeMailIndexSource(linkedMapOf("INBOX" to inbox)), repository)

        sync.execute(mailbox)

        assertEquals(listOf((1200L downTo 701L).toList(), (700L downTo 201L).toList(), (200L downTo 1L).toList()), inbox.fetched)
        assertEquals(1200, repository.findFlags(mailbox.id, "INBOX").size)
        assertNotNull(repository.findSyncedAt(mailbox.id))

        inbox.mails.keys.removeAll((1L..10L).toSet())
        inbox.mails[11] = indexedMail(11, flags = MailFlags(isRead = true, isStarred = true))
        inbox.mails[1201] = indexedMail(1201, subject = "届いたばかり")
        inbox.fetched.clear()

        sync.execute(mailbox)

        assertEquals(listOf(listOf(1201L)), inbox.fetched)
        val flags = repository.findFlags(mailbox.id, "INBOX")
        assertEquals(1191, flags.size)
        assertNull(flags[1])
        assertEquals(MailFlags(isRead = true, isStarred = true), flags[11])
        assertEquals(listOf("INBOX" to "1201"), search(mailbox, "届いたばかり"))
    }

    @Test
    fun `UIDVALIDITYが変わったフォルダは作り直し、なくなったフォルダは消す`() {
        val mailbox = createMailbox()
        val inbox = FakeIndexFolder(uidValidity = 1, mails = listOf(indexedMail(1, subject = "古い 1"), indexedMail(2, subject = "古い 2")))
        val source =
            FakeMailIndexSource(linkedMapOf("INBOX" to inbox, "Old" to FakeIndexFolder(1, listOf(indexedMail(1, subject = "古い 3")))))
        val sync = SyncMailIndexUseCase(source, repository)
        sync.execute(mailbox)
        assertEquals(3, search(mailbox, "古い").size)

        inbox.uidValidity = 2
        inbox.mails.clear()
        inbox.mails[1] = indexedMail(1, subject = "新しい 1")
        source.folders.remove("Old")
        sync.execute(mailbox)

        assertEquals(emptyList(), search(mailbox, "古い"))
        assertEquals(listOf("INBOX" to "1"), search(mailbox, "新しい"))
        assertEquals(mapOf("INBOX" to IndexedFolder(uidValidity = 2, isComplete = true)), repository.findFolders(mailbox.id))
    }

    @Test
    fun `以前に同期し終えたフォルダが開けなくなっても、その行は残し、他を同期すれば同期し終えたことにする`() {
        val mailbox = createMailbox()
        val inbox = FakeIndexFolder(1, listOf(indexedMail(1)))
        val source =
            FakeMailIndexSource(linkedMapOf("INBOX" to inbox, "Work" to FakeIndexFolder(1, listOf(indexedMail(1, subject = "仕事")))))
        val sync = SyncMailIndexUseCase(source, repository)
        sync.execute(mailbox)
        repository.saveSyncedAt(mailbox.id, Instant.EPOCH)

        source.failingFolders = setOf("Work")
        inbox.mails[2] = indexedMail(2)
        sync.execute(mailbox)

        assertEquals(listOf("Work" to "1"), search(mailbox, "仕事"))
        assertEquals(setOf(1L, 2L), repository.findFlags(mailbox.id, "INBOX").keys)
        assertTrue(assertNotNull(repository.findSyncedAt(mailbox.id)) > Instant.EPOCH)
    }

    @Test
    fun `初めてのフォルダを同期できなければ、他のフォルダを保存しても同期し終えたことにしない`() {
        val mailbox = createMailbox()
        val source =
            FakeMailIndexSource(
                linkedMapOf(
                    "INBOX" to FakeIndexFolder(1, listOf(indexedMail(1))),
                    "New" to FakeIndexFolder(1, emptyList()),
                ),
            )
        source.failingFolders = setOf("New")

        assertFailsWith<IllegalStateException> { SyncMailIndexUseCase(source, repository).execute(mailbox) }

        assertEquals(1, repository.findFlags(mailbox.id, "INBOX").size)
        assertNull(repository.findSyncedAt(mailbox.id))
    }

    @Test
    fun `どのフォルダも開けなければ、以前に同期し終えたフォルダでも同期し終えたことにしない`() {
        val mailbox = createMailbox()
        val source = FakeMailIndexSource(linkedMapOf("INBOX" to FakeIndexFolder(1, listOf(indexedMail(1)))))
        val sync = SyncMailIndexUseCase(source, repository)
        sync.execute(mailbox)
        val syncedAt = repository.findSyncedAt(mailbox.id)

        source.failingFolders = setOf("INBOX")

        assertFailsWith<IllegalStateException> { sync.execute(mailbox) }
        assertEquals(syncedAt, repository.findSyncedAt(mailbox.id))
    }

    @Test
    fun `フォルダが1つもなければ、インデックスを消さずに失敗する`() {
        val mailbox = createMailbox()
        val source = FakeMailIndexSource(linkedMapOf("INBOX" to FakeIndexFolder(1, listOf(indexedMail(1)))))
        val sync = SyncMailIndexUseCase(source, repository)
        sync.execute(mailbox)

        source.folders.clear()

        assertFailsWith<IllegalStateException> { sync.execute(mailbox) }
        assertEquals(1, repository.findFlags(mailbox.id, "INBOX").size)
    }

    @Test
    fun `初めての同期が途中で失敗しても、保存済みの新しいメールは検索でき、次の同期は残りだけ取得する`() {
        val mailbox = createMailbox()
        val inbox = FakeIndexFolder(uidValidity = 1, mails = (1L..1200L).map { indexedMail(it, subject = "お知らせ $it") })
        inbox.failOnFetch = 2
        val sync = SyncMailIndexUseCase(FakeMailIndexSource(linkedMapOf("INBOX" to inbox)), repository)

        assertFailsWith<IllegalStateException> { sync.execute(mailbox) }

        assertEquals(listOf("INBOX" to "1200"), search(mailbox, "お知らせ", limit = 1))
        assertEquals((701L..1200L).toSet(), repository.findFlags(mailbox.id, "INBOX").keys)
        assertNull(repository.findSyncedAt(mailbox.id))
        assertEquals(mapOf("INBOX" to IndexedFolder(uidValidity = 1, isComplete = false)), repository.findFolders(mailbox.id))

        inbox.failOnFetch = null
        inbox.fetched.clear()
        sync.execute(mailbox)

        assertEquals(listOf((700L downTo 201L).toList(), (200L downTo 1L).toList()), inbox.fetched)
        assertEquals(1200, repository.findFlags(mailbox.id, "INBOX").size)
        assertNotNull(repository.findSyncedAt(mailbox.id))
        assertEquals(mapOf("INBOX" to IndexedFolder(uidValidity = 1, isComplete = true)), repository.findFolders(mailbox.id))
    }

    @Test
    fun `同期の途中にこのAPIで変えた既読とスターを、同期の初めの値で戻さない`() {
        val mailbox = createMailbox()
        val inbox = FakeIndexFolder(1, listOf(indexedMail(1), indexedMail(2)))
        val sync = SyncMailIndexUseCase(FakeMailIndexSource(linkedMapOf("INBOX" to inbox)), repository)
        sync.execute(mailbox)

        // 1 はほかのメールソフトで既読にされた。IMAP から読んだ後に、この API で 1 にスターを付け、2 を既読にした
        inbox.mails[1] = indexedMail(1, flags = MailFlags(isRead = true, isStarred = false))
        inbox.afterListFlags = {
            repository.markStarred(mailbox.id, "INBOX", 1, isStarred = true)
            repository.markRead(mailbox.id, "INBOX", listOf(2L), isRead = true)
        }
        sync.execute(mailbox)

        val flags = repository.findFlags(mailbox.id, "INBOX")
        assertTrue(assertNotNull(flags[1]).isStarred)
        assertTrue(assertNotNull(flags[2]).isRead)
    }

    @Test
    fun `全角半角と大文字小文字を区別せず、すべての語を件名・差出人・宛先に含むメールを新しい順に探す`() {
        val mailbox = createMailbox()
        val mails =
            listOf(
                indexedMail(1, subject = "Ｙａｇｉｍａｉｌ リリースのお知らせ", fromName = "ﾔｷﾞ ﾀﾛｳ"),
                indexedMail(2, subject = "yagimail 障害のお知らせ", fromName = "Bob"),
                indexedMail(3, subject = "別件", fromName = "Carol", recipients = listOf("Goat Team team@goat.example")),
            )
        repository.resetFolder(mailbox.id, "INBOX", 1)
        repository.save(mailbox.id, "INBOX", mails)
        // 別のメールボックスの同じメールは見つからない
        val other = createMailbox()
        repository.save(other.id, "INBOX", mails)

        assertEquals(listOf("INBOX" to "2", "INBOX" to "1"), search(mailbox, "YAGIMAIL"))
        assertEquals(listOf("INBOX" to "1"), search(mailbox, "ヤギ"))
        assertEquals(listOf("INBOX" to "2", "INBOX" to "1"), search(mailbox, "お知らせ　ｙａｇｉｍａｉｌ"))
        assertEquals(listOf("INBOX" to "1"), search(mailbox, "リリース お知らせ"))
        assertEquals(listOf("INBOX" to "3"), search(mailbox, "TEAM@goat"))
        assertEquals(listOf("INBOX" to "3", "INBOX" to "2", "INBOX" to "1"), search(mailbox, "alice@example"))
        assertEquals(listOf("INBOX" to "2"), search(mailbox, "お知らせ", limit = 1))
    }

    @Test
    fun `検索語の百分率記号と下線とバックスラッシュは文字そのものとして探す`() {
        val mailbox = createMailbox()
        repository.save(
            mailbox.id,
            "INBOX",
            listOf(
                indexedMail(1, subject = "100% 還元"),
                indexedMail(2, subject = "1000 円"),
                indexedMail(3, subject = "a_b"),
                indexedMail(4, subject = "axb"),
                indexedMail(5, subject = "C:\\temp"),
                indexedMail(6, subject = "C:temp"),
            ),
        )

        assertEquals(listOf("INBOX" to "1"), search(mailbox, "100%"))
        assertEquals(listOf("INBOX" to "3"), search(mailbox, "a_b"))
        assertEquals(listOf("INBOX" to "5"), search(mailbox, "c:\\t"))
    }

    @Test
    fun `既読・スター・削除をインデックスに反映でき、メールボックスの分をまとめて消せる`() {
        val mailbox = createMailbox()
        repository.resetFolder(mailbox.id, "INBOX", 1)
        repository.save(mailbox.id, "INBOX", (1L..3L).map { indexedMail(it) })
        repository.saveSyncedAt(mailbox.id, Instant.now())

        repository.markRead(mailbox.id, "INBOX", listOf(1L, 2L), isRead = true)
        repository.markStarred(mailbox.id, "INBOX", 2L, isStarred = true)
        repository.delete(mailbox.id, "INBOX", listOf(3L))

        assertEquals(
            mapOf(1L to MailFlags(isRead = true, isStarred = false), 2L to MailFlags(isRead = true, isStarred = true)),
            repository.findFlags(mailbox.id, "INBOX"),
        )

        repository.deleteAll(mailbox.id)
        assertEquals(emptyMap(), repository.findFlags(mailbox.id, "INBOX"))
        assertEquals(emptyMap(), repository.findFolders(mailbox.id))
        assertNull(repository.findSyncedAt(mailbox.id))
    }

    @Test
    fun `APIは見つかったメールをフォルダと一緒に返し、qが空なら探さず、他人のメールボックスは404を返す`() {
        val owner = createUser()
        val mailbox = createMailbox(owner)
        repository.save(mailbox.id, "仕事/2026", (1L..3L).map { indexedMail(it, subject = "請求書 $it") })

        val found = getSearch(mailbox.id, owner, "請求書", limit = 2)
        assertEquals(200, found.statusCode())
        val body: JsonNode = jsonMapper.readTree(found.body())
        assertEquals(listOf("3", "2"), body["mails"].map { it["id"].asString() })
        assertEquals("仕事/2026", body["mails"][0]["folderId"].asString())
        assertTrue(body["hasMore"].asBoolean())
        assertTrue(body["syncedAt"].isNull)
        assertFalse(body["syncFailed"].asBoolean())

        val empty = jsonMapper.readTree(getSearch(mailbox.id, owner, "  ").body())
        assertEquals(0, empty["mails"].size())
        // 検索語が空でも、まだ同期していなければ同期を始める
        verify(syncLauncher, times(2)).syncIfStale(eq(mailbox) ?: mailbox, isNull(), any(Instant::class.java) ?: Instant.EPOCH)

        assertEquals(404, getSearch(mailbox.id, createUser(), "請求書").statusCode())
        // 他人のメールボックスでは同期を始めない
        verify(syncLauncher, times(2)).syncIfStale(any(Mailbox::class.java) ?: mailbox, any(), any(Instant::class.java) ?: Instant.EPOCH)
    }

    @Test
    fun `APIは直前の同期が失敗したことを返す`() {
        val owner = createUser()
        val mailbox = createMailbox(owner)
        given(syncLauncher.lastSyncFailed(mailbox.id)).willReturn(true)

        val body = jsonMapper.readTree(getSearch(mailbox.id, owner, "").body())

        assertTrue(body["syncFailed"].asBoolean())
    }

    @Test
    fun `ヘッダーのNUL文字は取り除いて保存し、検索語のNUL文字も無視する`() {
        val mailbox = createMailbox()
        repository.save(
            mailbox.id,
            "INBOX",
            listOf(indexedMail(1, subject = "a\u0000b 請求", fromName = "x\u0000y", recipients = listOf("t\u0000@example.com"))),
        )

        val hits = repository.search(mailbox.id, SearchText.terms("請求\u0000"), 10)

        assertEquals(listOf("ab 請求"), hits.map { it.mail.subject })
        assertEquals("xy", hits.single().mail.displayName)
        assertEquals(listOf("INBOX" to "1"), search(mailbox, "t@example"))
    }

    @Test
    fun `日時のないメールは最後に並べて日時を空で返し、件名や差出人のないメールは一覧と同じ表示にする`() {
        val mailbox = createMailbox()
        repository.save(
            mailbox.id,
            "INBOX",
            listOf(
                indexedMail(
                    1,
                    subject = "",
                    fromName = "",
                    fromAddress = "",
                    recipients = listOf("Team team@example.com"),
                    receivedAt = null,
                ),
                indexedMail(2, recipients = listOf("Team team@example.com")),
            ),
        )

        val hits = repository.search(mailbox.id, SearchText.terms("team"), 10)

        assertEquals(listOf("2", "1"), hits.map { it.mail.id })
        assertEquals("", hits[1].mail.receivedDate)
        assertEquals("(No Subject)", hits[1].mail.subject)
        assertEquals("Unknown", hits[1].mail.displayName)
        // 表示のための文字では見つからない
        assertEquals(emptyList(), search(mailbox, "unknown"))
    }

    @Test
    fun `10万通のメールボックスでもAPIの検索は500ms未満で返す`() {
        val owner = createUser()
        val mailbox = createMailbox(owner)
        // 別のメールボックスの行も同じだけあっても、自分のメールボックスの行だけを調べる
        for (id in listOf(mailbox.id, createMailbox().id)) {
            jdbcClient
                .sql(
                    """
                    INSERT INTO mail_index (mailbox_id, folder_id, uid, subject, from_name, received_at, is_read, is_starred, search_text)
                    SELECT :mailboxId, 'INBOX', g, s.subject, 'Sender ' || (g % 500),
                           timestamptz '2020-01-01' + g * interval '1 minute', g % 3 = 0, g % 50 = 0,
                           lower(s.subject || E'\nSender ' || (g % 500) || E'\nsender' || (g % 500) || '@example.com' || E'\nTaro taro@example.com')
                    FROM generate_series(1, 100000) g,
                         LATERAL (SELECT CASE WHEN g % 1000 = 0 THEN '会員様へのお知らせ ' ELSE 'お知らせ ' END || md5(g::text) AS subject) s
                    """.trimIndent(),
                ).param("mailboxId", id)
                .update()
        }
        jdbcClient.sql("ANALYZE mail_index").update()

        // 新しい順に調べて 51 件見つかれば止まる語、半分ほど調べる語、全行を調べる (どれにも一致しない) 語
        val queries = mapOf("お知らせ" to 50, "会員" to 50, "sender42 example" to 50, "存在しない件名" to 0)
        for ((query, expected) in queries) {
            repeat(3) { getSearch(mailbox.id, owner, query) }
            val millis =
                (1..10)
                    .map {
                        val start = System.nanoTime()
                        val response = getSearch(mailbox.id, owner, query)
                        val elapsed = (System.nanoTime() - start) / 1_000_000
                        assertEquals(expected, jsonMapper.readTree(response.body())["mails"].size())
                        elapsed
                    }.sorted()
            println("search \"$query\" over 100k mails: median ${millis[5]} ms, max ${millis.last()} ms")
            assertTrue(millis[5] < 500, "median ${millis[5]} ms for \"$query\"")
        }
    }
}
