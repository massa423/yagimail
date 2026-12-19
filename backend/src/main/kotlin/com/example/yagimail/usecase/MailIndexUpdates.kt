package com.example.yagimail.usecase

import org.slf4j.Logger
import java.util.UUID

/**
 * IMAP での操作 (既読・スター・ゴミ箱への移動) を検索インデックスにも反映する。
 *
 * 反映できなくても IMAP の操作は済んでいるので失敗にはせず、次の同期で直るのを待つ。
 */
internal inline fun Logger.updateMailIndexQuietly(
    mailboxId: UUID,
    block: () -> Unit,
) {
    try {
        block()
    } catch (e: Exception) {
        warn("検索インデックスを更新できませんでした: mailboxId=$mailboxId", e)
    }
}

/** メール ID (IMAP の UID) のうち数値のもの */
internal fun List<String>.toUids(): List<Long> = mapNotNull { it.toLongOrNull() }
