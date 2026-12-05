package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.FolderListSnapshotRepository
import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.FolderListSnapshot
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/** フォルダー一覧は JSON で 1 行に保存し、置き換えを 1 文 (upsert) で済ませる。 */
@Repository
class JdbcFolderListSnapshotRepository(
    private val jdbcClient: JdbcClient,
    private val jsonMapper: JsonMapper,
) : FolderListSnapshotRepository {
    private val logger = LoggerFactory.getLogger(JdbcFolderListSnapshotRepository::class.java)

    override fun find(mailboxId: UUID): FolderListSnapshot? {
        val (json, syncedAt) =
            jdbcClient
                .sql("SELECT folders, synced_at FROM folder_list_snapshots WHERE mailbox_id = :mailboxId")
                .param("mailboxId", mailboxId)
                .query { rs, _ -> rs.getString("folders") to rs.getObject("synced_at", OffsetDateTime::class.java) }
                .optional()
                .orElse(null) ?: return null
        // Folder の形が変わって読めなくなったものは、保存していないものとして扱う (次に IMAP から取得したときに置き換わる)
        return try {
            FolderListSnapshot(jsonMapper.readValue<List<Folder>>(json), syncedAt.toInstant())
        } catch (e: Exception) {
            logger.warn("保存したフォルダー一覧を読めませんでした: mailboxId=$mailboxId", e)
            null
        }
    }

    override fun save(
        mailboxId: UUID,
        snapshot: FolderListSnapshot,
    ) {
        jdbcClient
            .sql(
                """
                INSERT INTO folder_list_snapshots (mailbox_id, folders, synced_at)
                VALUES (:mailboxId, CAST(:folders AS JSONB), :syncedAt)
                ON CONFLICT (mailbox_id) DO UPDATE SET folders = EXCLUDED.folders, synced_at = EXCLUDED.synced_at
                """.trimIndent(),
            ).param("mailboxId", mailboxId)
            .param("folders", jsonMapper.writeValueAsString(snapshot.folders))
            .param("syncedAt", OffsetDateTime.ofInstant(snapshot.syncedAt, ZoneOffset.UTC))
            .update()
    }

    override fun delete(mailboxId: UUID) {
        jdbcClient
            .sql("DELETE FROM folder_list_snapshots WHERE mailbox_id = :mailboxId")
            .param("mailboxId", mailboxId)
            .update()
    }
}
