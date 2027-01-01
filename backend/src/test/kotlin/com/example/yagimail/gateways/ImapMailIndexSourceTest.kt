package com.example.yagimail.gateways

import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.testMailbox
import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.Message
import jakarta.mail.Store
import jakarta.mail.internet.InternetAddress
import org.eclipse.angus.mail.imap.IMAPFolder
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ImapMailIndexSourceTest {
    private fun folder(
        fullName: String,
        vararg attributes: String,
        holdsMessages: Boolean = true,
    ) = ListedFolder(fullName, attributes.toSet(), holdsMessages)

    @Test
    fun `すべてのメールがあれば、それとゴミ箱と迷惑メールだけを対象にする`() {
        val gmail =
            listOf(
                folder("INBOX", "\\HasNoChildren"),
                folder("仕事", "\\HasNoChildren"),
                folder("[Gmail]", "\\HasChildren", "\\Noselect", holdsMessages = false),
                folder("[Gmail]/すべてのメール", "\\All", "\\HasNoChildren"),
                folder("[Gmail]/スター付き", "\\Flagged", "\\HasNoChildren"),
                folder("[Gmail]/重要", "\\HasNoChildren", "\\Important"),
                folder("[Gmail]/送信済みメール", "\\HasNoChildren", "\\Sent"),
                folder("[Gmail]/ゴミ箱", "\\HasNoChildren", "\\Trash"),
                folder("[Gmail]/迷惑メール", "\\HasNoChildren", "\\Junk"),
            )

        assertEquals(listOf("[Gmail]/すべてのメール", "[Gmail]/ゴミ箱", "[Gmail]/迷惑メール"), selectIndexFolders(gmail))
    }

    @Test
    fun `すべてのメールがなければ、メールを保持できるフォルダすべてを対象にし、仮想フォルダは除いてINBOXを先頭にする`() {
        val folders =
            listOf(
                folder("Sent", "\\Sent"),
                folder("Projects", "\\Noselect", holdsMessages = false),
                folder("Projects/2026"),
                folder("inbox"),
                folder("Flagged", "\\flagged"),
                folder("Important", "\\Important"),
                folder("Trash", "\\Trash"),
            )

        assertEquals(listOf("inbox", "Sent", "Projects/2026", "Trash"), selectIndexFolders(folders))
    }

    private val mailbox = testMailbox()

    private fun message(
        uid: Long,
        folder: IMAPFolder,
        vararg flags: Flags.Flag,
    ): Message =
        mock(Message::class.java).also {
            given(it.flags).willReturn(Flags().apply { flags.forEach(::add) })
            given(folder.getUID(it)).willReturn(uid)
        }

    private fun connect(inbox: IMAPFolder): ImapMailIndexSource {
        val listed = mock(IMAPFolder::class.java)
        given(listed.fullName).willReturn("INBOX")
        given(listed.attributes).willReturn(arrayOf("\\HasNoChildren"))
        given(listed.type).willReturn(Folder.HOLDS_MESSAGES)
        val root = mock(IMAPFolder::class.java)
        given(root.list("*")).willReturn(arrayOf(listed))
        val store = mock(Store::class.java)
        given(store.defaultFolder).willReturn(root)
        given(store.getFolder("INBOX")).willReturn(inbox)
        val sessionFactory = mock(MailSessionFactory::class.java)
        given(sessionFactory.connectImap(mailbox.imap)).willReturn(store)
        return ImapMailIndexSource(sessionFactory)
    }

    @Test
    fun `フォルダは読み取り専用で開いて閉じ、削除の印が付いたメールは含めずに既読とスターとヘッダーを読む`() {
        val inbox = mock(IMAPFolder::class.java)
        given(inbox.fullName).willReturn("INBOX")
        given(inbox.uidValidity).willReturn(7L)
        val read = message(1, inbox, Flags.Flag.SEEN, Flags.Flag.FLAGGED)
        val deleted = message(2, inbox, Flags.Flag.DELETED)
        val unread = message(3, inbox)
        given(unread.subject).willReturn("=?UTF-8?B?6KuL5rGC5pu4?=")
        given(unread.from).willReturn(arrayOf(InternetAddress("alice@example.com", "Alice")))
        given(unread.receivedDate).willReturn(Date(0))
        given(inbox.messages).willReturn(arrayOf(read, deleted, unread))

        val (folderIds, flags, headers) =
            connect(inbox).connect(mailbox) { connection ->
                val folderIds = connection.listFolderIds()
                connection.openFolder("INBOX") { folder ->
                    assertEquals(7L, folder.uidValidity)
                    Triple(folderIds, folder.listFlags(), folder.fetchHeaders(listOf(3L, 2L)))
                }
            }

        assertEquals(listOf("INBOX"), folderIds)
        assertEquals(mapOf(1L to MailFlags(isRead = true, isStarred = true), 3L to MailFlags(isRead = false, isStarred = false)), flags)
        val mail = headers.single()
        assertEquals(3L, mail.uid)
        assertEquals("請求書", mail.subject)
        assertEquals("Alice", mail.fromName)
        assertEquals("alice@example.com", mail.fromAddress)
        verify(inbox).open(Folder.READ_ONLY)
        verify(inbox, never()).open(Folder.READ_WRITE)
        verify(inbox).close(false)
    }

    @Test
    fun `listFlagsの前にfetchHeadersを呼ぶと失敗する`() {
        val inbox = mock(IMAPFolder::class.java)
        given(inbox.fullName).willReturn("INBOX")

        assertFailsWith<IllegalStateException> {
            connect(inbox).connect(mailbox) { connection -> connection.openFolder("INBOX") { it.fetchHeaders(listOf(1L)) } }
        }
        verify(inbox).close(false)
    }
}
