package com.example.yagimail.domain.model

import java.text.Normalizer
import java.time.Instant
import java.util.Locale

data class MailFlags(
    val isRead: Boolean,
    val isStarred: Boolean,
)

/** 検索インデックスに保存する、メール 1 通分のヘッダー。 */
data class IndexedMail(
    val uid: Long,
    val subject: String,
    /** 差出人の表示名 (なければアドレス)。一覧の displayName と同じ */
    val fromName: String,
    val fromAddress: String,
    /** 宛先 (To / Cc) の表示名とアドレス */
    val recipients: List<String>,
    /** IMAP の INTERNALDATE */
    val receivedAt: Instant,
    val flags: MailFlags,
)

/** 検索で見つかったメール。メールを開くにはフォルダーも要る。 */
data class MailSearchHit(
    val folderId: String,
    val mail: MailItem,
)

data class MailSearchResult(
    /** 新しい順 */
    val hits: List<MailSearchHit>,
    /** limit より多く見つかった */
    val hasMore: Boolean,
    /** 全フォルダーを最後に IMAP と同期し終えた日時。null ならまだ一度も同期し終えておらず、検索できるのは一部のメールだけ */
    val syncedAt: Instant?,
    /** IMAP と同期中。終わると結果が変わるかもしれない */
    val syncing: Boolean,
)

/**
 * 検索語と検索対象の文字列の正規化。
 *
 * NFKC で全角英数字・半角カナ・全角スペースなどを揃え、小文字にする。
 * 両方を同じく正規化して部分一致で探すので、全角・半角や大文字・小文字の違いを無視して見つかる。
 */
object SearchText {
    private val whitespace = Regex("\\s+")

    fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)

    /** 空白で区切った検索語。すべてを含むメールを探す */
    fun terms(query: String): List<String> = normalize(query).split(whitespace).filter { it.isNotEmpty() }.distinct()
}
