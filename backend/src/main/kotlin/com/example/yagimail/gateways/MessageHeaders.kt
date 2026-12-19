package com.example.yagimail.gateways

import jakarta.mail.Message
import jakarta.mail.internet.MimeUtility

/** 件名を MIME デコードする。件名がなければ "(No Subject)"。 */
internal fun decodeSubject(message: Message): String {
    val rawSubject = message.subject ?: "(No Subject)"
    return try {
        MimeUtility.decodeText(rawSubject)
    } catch (e: Exception) {
        rawSubject
    }
}

/** "Display Name <email@example.com>" の形式 (MIME エンコードされていてもよい) から表示名を取り出す。表示名がなければそのまま返す。 */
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
