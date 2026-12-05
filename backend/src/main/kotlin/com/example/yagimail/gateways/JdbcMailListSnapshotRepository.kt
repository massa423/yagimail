package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.MailListSnapshotRepository
import com.example.yagimail.domain.model.MailItem
import com.example.yagimail.domain.model.MailListSnapshot
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/** フォルダーごとのメール一覧は JSON で 1 行に保存し、置き換えを 1 文 (upsert) で済ませる。 */
@Repository
class JdbcMailListSnapshotRepository(
    private val jdbcClient: JdbcClient,
    private val jsonMapper: JsonMapper,
) : MailListSnapshotRepository {
    private val logger = LoggerFactory.getLogger(JdbcMailListSnapshotRepository::class.java)

    override fun find(
        mailboxId: UUID,
        folderId: String,
    ): MailListSnapshot? {
        val (json, syncedAt) =
            jdbcClient
                .sql(
                    "SELECT mails, synced_at FROM mail_list_snapshots WHERE mailbox_id = :mailboxId AND folder_id = :folderId",
                ).param("mailboxId", mailboxId)
                .param("folderId", folderId)
                .query { rs, _ -> rs.getString("mails") to rs.getObject("synced_at", OffsetDateTime::class.java) }
                .optional()
                .orElse(null) ?: return null
        // MailItem の形が変わって読めなくなったものは、保存していないものとして扱う (次に IMAP から取得したときに置き換わる)
        return try {
            MailListSnapshot(jsonMapper.readValue<List<MailItem>>(json), syncedAt.toInstant())
        } catch (e: Exception) {
            logger.warn("保存したメール一覧を読めませんでした: mailboxId=$mailboxId, folderId=$folderId", e)
            null
        }
    }

    override fun save(
        mailboxId: UUID,
        folderId: String,
        snapshot: MailListSnapshot,
    ) {
        jdbcClient
            .sql(
                """
                INSERT INTO mail_list_snapshots (mailbox_id, folder_id, mails, synced_at)
                VALUES (:mailboxId, :folderId, CAST(:mails AS JSONB), :syncedAt)
                ON CONFLICT (mailbox_id, folder_id) DO UPDATE SET mails = EXCLUDED.mails, synced_at = EXCLUDED.synced_at
                """.trimIndent(),
            ).param("mailboxId", mailboxId)
            .param("folderId", folderId)
            .param("mails", jsonMapper.writeValueAsString(snapshot.mails))
            .param("syncedAt", OffsetDateTime.ofInstant(snapshot.syncedAt, ZoneOffset.UTC))
            .update()
    }

    override fun deleteAll(mailboxId: UUID) {
        jdbcClient
            .sql("DELETE FROM mail_list_snapshots WHERE mailbox_id = :mailboxId")
            .param("mailboxId", mailboxId)
            .update()
    }
}
