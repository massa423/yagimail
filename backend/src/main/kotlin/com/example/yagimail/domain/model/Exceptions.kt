package com.example.yagimail.domain.model

import java.util.UUID

/** メールボックスが存在しない、または他のユーザーのものである。 */
class MailboxNotFoundException(
    mailboxId: UUID,
) : RuntimeException("Mailbox not found: $mailboxId")

/** 同じ Google アカウントのユーザーが既に登録されている。 */
class UserAlreadyExistsException : RuntimeException("User already exists")

/** サインアップの許可リストに含まれていない。 */
class SignupNotAllowedException : RuntimeException("Signup is not allowed for this account")

/** リクエストの値が不正。 */
class InvalidRequestException(
    message: String,
) : RuntimeException(message)

enum class MailServerTarget { IMAP, SMTP }

enum class MailConnectionFailure {
    /** ユーザー名またはパスワードが違う */
    AUTH,

    /** ホストに接続できない (名前解決の失敗、タイムアウトなど) */
    CONNECT,

    /** TLS のハンドシェイクや証明書の検証に失敗した */
    TLS,

    /** loopback / プライベートアドレスへの接続は許可されていない */
    HOST_NOT_ALLOWED,

    /** 指定されたフォルダーが存在しない */
    FOLDER_NOT_FOUND,
}

/** メールサーバーへの接続や設定の検証に失敗した。 */
class MailConnectionException(
    val target: MailServerTarget,
    val reason: MailConnectionFailure,
    val detail: String? = null,
    cause: Throwable? = null,
) : RuntimeException("$target connection failed: $reason${detail?.let { " ($it)" } ?: ""}", cause)
