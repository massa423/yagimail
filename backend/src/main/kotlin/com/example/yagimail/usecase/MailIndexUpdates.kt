package com.example.yagimail.usecase

import org.slf4j.Logger
import java.util.UUID

/**
 * IMAP での操作 (既読・スター・ゴミ箱への移動・メールを開いて既読になること) を検索インデックスにも反映する。
 *
 * 反映できなくても IMAP の操作は済んでいるので失敗にはせず、次の同期で直るのを待つ。
 * [operation] は何を反映しようとしたか (ログに出す。例: "markRead uids=[1, 2]")。
 */
internal inline fun Logger.updateMailIndexQuietly(
    mailboxId: UUID,
    folderId: String,
    operation: String,
    block: () -> Unit,
) {
    try {
        block()
    } catch (e: Exception) {
        warn("検索インデックスを更新できませんでした: mailboxId=$mailboxId, folderId=$folderId, $operation", e)
    }
}

/** メール ID (IMAP の UID) のうち数値のもの */
internal fun List<String>.toUids(): List<Long> = mapNotNull { it.toLongOrNull() }
