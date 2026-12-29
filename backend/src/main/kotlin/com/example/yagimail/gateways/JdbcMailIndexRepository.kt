package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailIndexRepository
import com.example.yagimail.domain.model.IndexedFolder
import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.MailFlagsChange
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailSearchHit
import com.example.yagimail.domain.model.SearchText
import com.example.yagimail.domain.model.formatReceivedDate
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.Types
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * 検索は search_text への部分一致 (LIKE '%語%') で、メールボックスの行を新しい順にたどる。
 * 1 メールボックス 10 万通で、どれにも一致しない語で全行を調べても、手元の計測では API 全体で数十 ms
 * (MailIndexIntegrationTest は中央値が 500 ms 未満であることを確かめ、実測を出力する)。
 * 3 文字未満の語 (日本語では「請求」のような 2 文字の語がよくある) はトライグラムで絞り込めないので、pg_trgm のインデックスは使っていない。
 */
@Repository
class JdbcMailIndexRepository(
    private val jdbcClient: JdbcClient,
    private val namedJdbc: NamedParameterJdbcTemplate,
) : MailIndexRepository {
    override fun search(
        mailboxId: UUID,
        terms: List<String>,
        limit: Int,
    ): List<MailSearchHit> {
        require(terms.isNotEmpty()) { "terms must not be empty" }
        val conditions = terms.indices.joinToString(" ") { "AND search_text LIKE :term$it ESCAPE '\\'" }
        var spec =
            jdbcClient
                .sql(
                    """
                    SELECT folder_id, uid, subject, from_name, received_at, is_read, is_starred
                    FROM mail_index
                    WHERE mailbox_id = :mailboxId $conditions
                    ORDER BY received_at DESC NULLS LAST, uid DESC
                    LIMIT :limit
                    """.trimIndent(),
                ).param("mailboxId", mailboxId)
                .param("limit", limit)
        terms.forEachIndexed { i, term -> spec = spec.param("term$i", "%${escapeLike(term)}%") }
        return spec
            .query { rs, _ ->
                MailSearchHit(
                    folderId = rs.getString("folder_id"),
                    mail =
                        MailItem(
                            id = rs.getLong("uid").toString(),
                            // 件名・差出人のないメールは空で保存している。表示は一覧と同じにする
                            displayName = rs.getString("from_name").ifEmpty { UNKNOWN_SENDER },
                            subject = rs.getString("subject").ifEmpty { NO_SUBJECT },
                            receivedDate = formatReceivedDate(rs.getObject("received_at", OffsetDateTime::class.java)?.toInstant()),
                            isStarred = rs.getBoolean("is_starred"),
                            isRead = rs.getBoolean("is_read"),
                            senderIcon = "user",
                        ),
                )
            }.list()
    }

    override fun findSyncedAt(mailboxId: UUID): Instant? =
        jdbcClient
            .sql("SELECT synced_at FROM mail_index_syncs WHERE mailbox_id = :mailboxId")
            .param("mailboxId", mailboxId)
            .query { rs, _ -> rs.getObject("synced_at", OffsetDateTime::class.java).toInstant() }
            .optional()
            .orElse(null)

    override fun saveSyncedAt(
        mailboxId: UUID,
        syncedAt: Instant,
    ) {
        jdbcClient
            .sql(
                """
                INSERT INTO mail_index_syncs (mailbox_id, synced_at) VALUES (:mailboxId, :syncedAt)
                ON CONFLICT (mailbox_id) DO UPDATE SET synced_at = EXCLUDED.synced_at
                """.trimIndent(),
            ).param("mailboxId", mailboxId)
            .param("syncedAt", OffsetDateTime.ofInstant(syncedAt, ZoneOffset.UTC))
            .update()
    }

    override fun findFolders(mailboxId: UUID): Map<String, IndexedFolder> =
        jdbcClient
            .sql("SELECT folder_id, uid_validity, is_complete FROM mail_index_folders WHERE mailbox_id = :mailboxId")
            .param("mailboxId", mailboxId)
            .query { rs, _ -> rs.getString("folder_id") to IndexedFolder(rs.getLong("uid_validity"), rs.getBoolean("is_complete")) }
            .list()
            .toMap()

    // 行を先に消す。UIDVALIDITY を先に記録すると、間で失敗したときに古い UID の行が新しい UIDVALIDITY のものとして残る
    override fun resetFolder(
        mailboxId: UUID,
        folderId: String,
        uidValidity: Long,
    ) {
        jdbcClient
            .sql("DELETE FROM mail_index WHERE mailbox_id = :mailboxId AND folder_id = :folderId")
            .param("mailboxId", mailboxId)
            .param("folderId", folderId)
            .update()
        jdbcClient
            .sql(
                """
                INSERT INTO mail_index_folders (mailbox_id, folder_id, uid_validity, is_complete) VALUES (:mailboxId, :folderId, :uidValidity, false)
                ON CONFLICT (mailbox_id, folder_id) DO UPDATE SET uid_validity = EXCLUDED.uid_validity, is_complete = false
                """.trimIndent(),
            ).param("mailboxId", mailboxId)
            .param("folderId", folderId)
            .param("uidValidity", uidValidity)
            .update()
    }

    override fun markFolderComplete(
        mailboxId: UUID,
        folderId: String,
    ) {
        jdbcClient
            .sql("UPDATE mail_index_folders SET is_complete = true WHERE mailbox_id = :mailboxId AND folder_id = :folderId")
            .param("mailboxId", mailboxId)
            .param("folderId", folderId)
            .update()
    }

    override fun deleteFoldersExcept(
        mailboxId: UUID,
        folderIds: Collection<String>,
    ) {
        for (table in listOf("mail_index", "mail_index_folders")) {
            if (folderIds.isEmpty()) {
                jdbcClient.sql("DELETE FROM $table WHERE mailbox_id = :mailboxId").param("mailboxId", mailboxId).update()
            } else {
                jdbcClient
                    .sql("DELETE FROM $table WHERE mailbox_id = :mailboxId AND folder_id NOT IN (:folderIds)")
                    .param("mailboxId", mailboxId)
                    .param("folderIds", folderIds)
                    .update()
            }
        }
    }

    override fun findFlags(
        mailboxId: UUID,
        folderId: String,
    ): Map<Long, MailFlags> =
        jdbcClient
            .sql("SELECT uid, is_read, is_starred FROM mail_index WHERE mailbox_id = :mailboxId AND folder_id = :folderId")
            .param("mailboxId", mailboxId)
            .param("folderId", folderId)
            .query { rs, _ -> rs.getLong("uid") to MailFlags(rs.getBoolean("is_read"), rs.getBoolean("is_starred")) }
            .list()
            .toMap()

    override fun save(
        mailboxId: UUID,
        folderId: String,
        mails: List<IndexedMail>,
    ) {
        if (mails.isEmpty()) return
        namedJdbc.batchUpdate(
            """
            INSERT INTO mail_index (mailbox_id, folder_id, uid, subject, from_name, received_at, is_read, is_starred, search_text)
            VALUES (:mailboxId, :folderId, :uid, :subject, :fromName, :receivedAt, :isRead, :isStarred, :searchText)
            ON CONFLICT (mailbox_id, folder_id, uid) DO UPDATE SET
                subject = EXCLUDED.subject, from_name = EXCLUDED.from_name, received_at = EXCLUDED.received_at,
                is_read = EXCLUDED.is_read, is_starred = EXCLUDED.is_starred, search_text = EXCLUDED.search_text
            """.trimIndent(),
            mails
                .map { mail ->
                    MapSqlParameterSource()
                        .addValue("mailboxId", mailboxId)
                        .addValue("folderId", folderId)
                        .addValue("uid", mail.uid)
                        .addValue("subject", mail.subject.withoutNul())
                        .addValue("fromName", mail.fromName.withoutNul())
                        .addValue(
                            "receivedAt",
                            mail.receivedAt?.let { OffsetDateTime.ofInstant(it, ZoneOffset.UTC) },
                            Types.TIMESTAMP_WITH_TIMEZONE,
                        ).addValue("isRead", mail.flags.isRead)
                        .addValue("isStarred", mail.flags.isStarred)
                        .addValue("searchText", searchTextOf(mail))
                }.toTypedArray(),
        )
    }

    override fun updateFlags(
        mailboxId: UUID,
        folderId: String,
        changes: Map<Long, MailFlagsChange>,
    ) {
        if (changes.isEmpty()) return
        namedJdbc.batchUpdate(
            """
            UPDATE mail_index SET is_read = :isRead, is_starred = :isStarred
            WHERE mailbox_id = :mailboxId AND folder_id = :folderId AND uid = :uid
              AND is_read = :wasRead AND is_starred = :wasStarred
            """.trimIndent(),
            changes
                .map { (uid, change) ->
                    MapSqlParameterSource()
                        .addValue("mailboxId", mailboxId)
                        .addValue("folderId", folderId)
                        .addValue("uid", uid)
                        .addValue("isRead", change.to.isRead)
                        .addValue("isStarred", change.to.isStarred)
                        .addValue("wasRead", change.from.isRead)
                        .addValue("wasStarred", change.from.isStarred)
                }.toTypedArray(),
        )
    }

    override fun markRead(
        mailboxId: UUID,
        folderId: String,
        uids: Collection<Long>,
        isRead: Boolean,
    ) {
        uids.chunked(IN_LIST_CHUNK_SIZE).forEach { chunk ->
            jdbcClient
                .sql("UPDATE mail_index SET is_read = :isRead WHERE mailbox_id = :mailboxId AND folder_id = :folderId AND uid IN (:uids)")
                .param("isRead", isRead)
                .param("mailboxId", mailboxId)
                .param("folderId", folderId)
                .param("uids", chunk)
                .update()
        }
    }

    override fun markStarred(
        mailboxId: UUID,
        folderId: String,
        uid: Long,
        isStarred: Boolean,
    ) {
        jdbcClient
            .sql("UPDATE mail_index SET is_starred = :isStarred WHERE mailbox_id = :mailboxId AND folder_id = :folderId AND uid = :uid")
            .param("isStarred", isStarred)
            .param("mailboxId", mailboxId)
            .param("folderId", folderId)
            .param("uid", uid)
            .update()
    }

    override fun delete(
        mailboxId: UUID,
        folderId: String,
        uids: Collection<Long>,
    ) {
        uids.chunked(IN_LIST_CHUNK_SIZE).forEach { chunk ->
            jdbcClient
                .sql("DELETE FROM mail_index WHERE mailbox_id = :mailboxId AND folder_id = :folderId AND uid IN (:uids)")
                .param("mailboxId", mailboxId)
                .param("folderId", folderId)
                .param("uids", chunk)
                .update()
        }
    }

    override fun deleteAll(mailboxId: UUID) {
        for (table in listOf("mail_index", "mail_index_folders", "mail_index_syncs")) {
            jdbcClient.sql("DELETE FROM $table WHERE mailbox_id = :mailboxId").param("mailboxId", mailboxId).update()
        }
    }

    // 件名・差出人・宛先。区切りの改行は、検索語 (空白を含まない) がまたいで一致しないようにするため。NUL 文字は normalize が取り除く
    private fun searchTextOf(mail: IndexedMail): String =
        SearchText.normalize((listOf(mail.subject, mail.fromName, mail.fromAddress) + mail.recipients).joinToString("\n"))

    // PostgreSQL の TEXT は NUL 文字を保存できない (壊れたヘッダーに含まれることがある)
    private fun String.withoutNul(): String = replace("\u0000", "")

    private fun escapeLike(term: String): String = term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private companion object {
        // IN (...) に並べる値の数。PostgreSQL の 1 文のパラメーター数の上限 (65535) より十分少なく
        const val IN_LIST_CHUNK_SIZE = 1000
    }
}
