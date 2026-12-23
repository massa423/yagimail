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
    /** 検索の対象にするフォルダー。メールを保持でき、他のフォルダーの写し (Gmail の「すべてのメール」など) でないもの。INBOX が先頭 */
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

    /** [listFlags] で返した UID のうち、指定したもののヘッダー。その後に削除されたメールは含まない。 */
    fun fetchHeaders(uids: List<Long>): List<IndexedMail>
}
