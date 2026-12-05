package com.example.yagimail.domain.model

import java.util.UUID

/** 接続時の暗号化方式。平文での接続はサポートしない。 */
enum class MailSecurity {
    /** 接続直後から TLS (IMAPS 993 / SMTPS 465 など) */
    SSL_TLS,

    /** 平文で接続して STARTTLS で TLS に切り替える (SMTP 587 など)。TLS に切り替えられなければ失敗させる */
    STARTTLS,
}

class MailServerSettings(
    val host: String,
    val port: Int,
    val security: MailSecurity,
    val username: String,
    val password: String,
) {
    fun copy(
        host: String = this.host,
        port: Int = this.port,
        security: MailSecurity = this.security,
        username: String = this.username,
        password: String = this.password,
    ) = MailServerSettings(host, port, security, username, password)

    override fun equals(other: Any?): Boolean =
        other is MailServerSettings &&
            host == other.host &&
            port == other.port &&
            security == other.security &&
            username == other.username &&
            password == other.password

    override fun hashCode(): Int = listOf(host, port, security, username, password).hashCode()

    // ログに出てもパスワードが漏れないようにする
    override fun toString(): String = "MailServerSettings(host=$host, port=$port, security=$security, username=$username, password=***)"
}

/** ユーザーが登録したメールボックス 1 件分の設定。1 ユーザーが複数持てる。 */
data class Mailbox(
    val id: UUID,
    val userId: UUID,
    /** 送信者名 (From ヘッダーの表示名) */
    val displayName: String,
    val emailAddress: String,
    val imap: MailServerSettings,
    val smtp: MailServerSettings,
    val trashFolder: String,
    val sentFolder: String,
)
