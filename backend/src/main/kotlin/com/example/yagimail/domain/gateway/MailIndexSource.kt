package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.IndexedMail
import com.example.yagimail.domain.model.MailFlags
import com.example.yagimail.domain.model.Mailbox

/** 検索インデックスを同期するために、メールボックスのメールを IMAP から読み取る。読み取るだけで、既読などは変えない。 */
interface MailIndexSource {
    /** IMAP に 1 回だけ接続して [block] を呼び、切断する。 */
    fun <T> connect(
        mailbox: Mailbox,
        block: (MailIndexConnection) -> T,
    ): T
}

interface MailIndexConnection {
    /**
     * 検索の対象にするフォルダー。同じメールが重複せず、すべてのメールが含まれるように選ぶ。
     * 「すべてのメール」(Gmail など) があればそれとゴミ箱・迷惑メール。なければメールを保持できるフォルダーすべて
     * (他のフォルダーのメールを集めた仮想フォルダーを除き、INBOX が先頭)。
     */
    fun listFolderIds(): List<String>

    /** フォルダーを読み取り専用で開いて [block] を呼び、閉じる。 */
    fun <T> openFolder(
        folderId: String,
        block: (MailIndexFolder) -> T,
    ): T
}

interface MailIndexFolder {
    val uidValidity: Long

    /** フォルダー内のすべてのメールの UID と既読・スター。 */
    fun listFlags(): Map<Long, MailFlags>

    /**
     * 指定した UID のメールのヘッダー。同じフォルダーで先に [listFlags] を呼ぶこと (それが返さなかった UID は無視する)。
     * その後に削除されたメールと、ヘッダーを読めないメールは含まない (読めないメールは次の同期でも取得し直す)。
     */
    fun fetchHeaders(uids: List<Long>): List<IndexedMail>
}
