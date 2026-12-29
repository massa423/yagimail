package com.example.yagimail.gateways

import jakarta.mail.Message
import jakarta.mail.internet.MimeUtility

/** 件名がないメールの表示 */
internal const val NO_SUBJECT = "(No Subject)"

/** 差出人がないメールの表示 */
internal const val UNKNOWN_SENDER = "Unknown"

/** 件名を MIME デコードする。件名がなければ [NO_SUBJECT]。 */
internal fun decodeSubject(message: Message): String = decodeSubjectOrNull(message) ?: NO_SUBJECT

/** 件名を MIME デコードする。件名がなければ null。デコードできなければそのまま返す。 */
internal fun decodeSubjectOrNull(message: Message): String? {
    val rawSubject = message.subject ?: return null
    return try {
        MimeUtility.decodeText(rawSubject)
    } catch (e: Exception) {
        rawSubject
    }
}

/** "Display Name <email@example.com>" の形式 (MIME エンコードされていてもよい) から表示名を取り出す。表示名がなければデコードした文字列を返す。 */
internal fun extractDisplayName(from: String): String {
    val decoded =
        try {
            MimeUtility.decodeText(from)
        } catch (e: Exception) {
            from
        }
    return displayNamePattern
        .find(decoded)
        ?.groupValues
        ?.get(1)
        ?.trim() ?: decoded
}

private val displayNamePattern = Regex("^(.+?)\\s*<.+>$")
