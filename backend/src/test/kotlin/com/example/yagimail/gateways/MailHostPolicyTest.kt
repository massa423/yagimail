package com.example.yagimail.gateways

import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailServerTarget
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MailHostPolicyTest {
    private val policy = MailHostPolicy(allowPrivateHosts = false)

    @ParameterizedTest
    @ValueSource(
        strings = [
            "127.0.0.1",
            "localhost",
            "0.0.0.0",
            "10.0.0.1",
            "172.16.0.1",
            "192.168.1.1",
            "169.254.169.254",
            "100.64.0.1",
            "::1",
            "fd00::1",
            "fe80::1",
        ],
    )
    fun `内部ネットワークのアドレスは拒否する`(host: String) {
        val e = assertFailsWith<MailConnectionException> { policy.check(host, MailServerTarget.IMAP) }

        assertEquals(MailConnectionFailure.HOST_NOT_ALLOWED, e.reason)
    }

    @ParameterizedTest
    @ValueSource(strings = ["8.8.8.8", "142.250.0.1", "2001:4860:4860::8888"])
    fun `公開アドレスは許可する`(host: String) {
        policy.check(host, MailServerTarget.SMTP)
    }

    @ParameterizedTest
    @ValueSource(strings = ["127.0.0.1", "192.168.1.1"])
    fun `許可フラグが有効なら内部アドレスも許可する`(host: String) {
        MailHostPolicy(allowPrivateHosts = true).check(host, MailServerTarget.IMAP)
    }
}
