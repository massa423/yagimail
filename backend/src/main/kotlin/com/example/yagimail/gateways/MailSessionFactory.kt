package com.example.yagimail.gateways

import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailSecurity
import com.example.yagimail.domain.model.MailServerSettings
import com.example.yagimail.domain.model.MailServerTarget
import jakarta.mail.AuthenticationFailedException
import jakarta.mail.Session
import jakarta.mail.Store
import jakarta.mail.Transport
import org.springframework.stereotype.Component
import java.security.cert.CertificateException
import java.util.Properties
import javax.net.ssl.SSLException

/** SMTP の接続。送信するメッセージはこの session で組み立てる。 */
class SmtpConnection(
    val session: Session,
    val transport: Transport,
) : AutoCloseable {
    override fun close() {
        runCatching { transport.close() }
    }
}

/**
 * メールボックスの設定から IMAP / SMTP の接続を作る。
 *
 * - 証明書は JVM の信頼ストアで検証し、ホスト名も確認する
 * - STARTTLS は必須 (TLS に切り替えられなければ失敗)
 * - 応答しないサーバーでリクエストが止まらないよう、接続・読み取りにタイムアウトを設ける
 */
@Component
class MailSessionFactory(
    private val hostPolicy: MailHostPolicy,
) {
    /** 接続済みの Store を返す。呼び出し側で close すること。 */
    fun connectImap(settings: MailServerSettings): Store {
        hostPolicy.check(settings.host, MailServerTarget.IMAP)
        val protocol = if (settings.security == MailSecurity.SSL_TLS) "imaps" else "imap"
        val properties =
            baseProperties(protocol, settings).apply {
                put("mail.store.protocol", protocol)
            }
        val store = Session.getInstance(properties).getStore(protocol)
        store.connect(settings.host, settings.port, settings.username, settings.password)
        return store
    }

    /** 接続済みの SMTP Transport を返す。呼び出し側で close すること。 */
    fun connectSmtp(settings: MailServerSettings): SmtpConnection {
        hostPolicy.check(settings.host, MailServerTarget.SMTP)
        val protocol = if (settings.security == MailSecurity.SSL_TLS) "smtps" else "smtp"
        val properties =
            baseProperties(protocol, settings).apply {
                put("mail.transport.protocol", protocol)
                put("mail.$protocol.auth", "true")
            }
        val session = Session.getInstance(properties)
        val transport = session.getTransport(protocol)
        transport.connect(settings.host, settings.port, settings.username, settings.password)
        return SmtpConnection(session, transport)
    }

    private fun baseProperties(
        protocol: String,
        settings: MailServerSettings,
    ) = Properties().apply {
        put("mail.$protocol.host", settings.host)
        put("mail.$protocol.port", settings.port.toString())
        put("mail.$protocol.connectiontimeout", CONNECT_TIMEOUT_MILLIS.toString())
        put("mail.$protocol.timeout", READ_TIMEOUT_MILLIS.toString())
        put("mail.$protocol.ssl.checkserveridentity", "true")
        if (settings.security == MailSecurity.STARTTLS) {
            put("mail.$protocol.starttls.enable", "true")
            put("mail.$protocol.starttls.required", "true")
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 10_000
        const val READ_TIMEOUT_MILLIS = 30_000
    }
}

/** 接続時の例外を、ユーザーに伝える失敗理由に分類する。 */
internal fun classifyConnectionFailure(e: Throwable): MailConnectionFailure {
    if (e is AuthenticationFailedException) return MailConnectionFailure.AUTH
    val chain = generateSequence(e) { it.cause }.take(10).toList()
    val isTlsFailure =
        chain.any { it is SSLException || it is CertificateException } ||
            chain.any { it.message?.contains("STARTTLS", ignoreCase = true) == true }
    return if (isTlsFailure) MailConnectionFailure.TLS else MailConnectionFailure.CONNECT
}
