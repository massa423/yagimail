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
    /** 宛先 (To / Cc) の表示名とアドレス。先頭の 50 件まで */
    val recipients: List<String>,
    /** IMAP の INTERNALDATE。なければ Date ヘッダー。どちらもなければ null */
    val receivedAt: Instant?,
    val flags: MailFlags,
)

/** 検索インデックスに保存しているフォルダーの状態。 */
data class IndexedFolder(
    /** 保存している UID がどの UIDVALIDITY のものか */
    val uidValidity: Long,
    /** この UIDVALIDITY で、フォルダーの全メールを一度でも同期し終えたか */
    val isComplete: Boolean,
)

/** 同期で見つけた既読・スターの変化。[from] は同期の初めにインデックスから読んだ値 */
data class MailFlagsChange(
    val from: MailFlags,
    val to: MailFlags,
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
    /**
     * 最後に IMAP と同期し終えた日時。開けなかったフォルダーがあっても、どれも以前に同期し終えたものなら記録している。
     * null ならまだ一度も同期し終えておらず、検索できるのは一部のメールだけ
     */
    val syncedAt: Instant?,
    /** IMAP と同期中 (このプロセスで)。同期が進むにつれて結果が変わる */
    val syncing: Boolean,
    /** このプロセスでの直前の同期が失敗した (IMAP に接続できないなど)。結果は [syncedAt] の時点のもの */
    val syncFailed: Boolean,
)

/**
 * 検索語と検索対象の文字列の正規化。
 *
 * NFKC で全角英数字・半角カナ・全角スペースなどを揃え、小文字にする。
 * 両方を同じく正規化して部分一致で探すので、全角・半角や大文字・小文字の違いを無視して見つかる。
 * NUL 文字は PostgreSQL の TEXT に保存できず、パラメーターにも渡せないので取り除く。
 */
object SearchText {
    private val whitespace = Regex("\\s+")

    fun normalize(text: String): String = Normalizer.normalize(text.replace("\u0000", ""), Normalizer.Form.NFKC).lowercase(Locale.ROOT)

    /**
     * 空白で区切った検索語。すべてを含むメールを探す。
     *
     * 正規化してから区切る: Java の \s は ASCII の空白だけに一致するので、全角スペースなどは NFKC で半角スペースにしてから区切る。
     */
    fun terms(query: String): List<String> = normalize(query).split(whitespace).filter { it.isNotEmpty() }.distinct()
}
