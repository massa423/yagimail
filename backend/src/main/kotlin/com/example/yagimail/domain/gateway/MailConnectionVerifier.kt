package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.Mailbox

interface MailConnectionVerifier {
    /**
     * IMAP / SMTP にログインでき、ゴミ箱・送信済みフォルダーが存在することを確かめる。
     *
     * @throws com.example.yagimail.domain.model.MailConnectionException 検証に失敗した場合
     */
    fun verify(mailbox: Mailbox)
}
