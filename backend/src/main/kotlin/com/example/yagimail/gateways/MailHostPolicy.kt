package com.example.yagimail.gateways

import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailServerTarget
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException

/**
 * ユーザーが入力したメールサーバーのホストに接続してよいかを判定する。
 *
 * サーバーから内部ネットワーク (loopback / プライベート / リンクローカルなど) へ
 * 任意に接続させられないよう、既定ではそれらに解決されるホストを拒否する。
 */
@Component
class MailHostPolicy(
    @Value("\${yagimail.mail.allow-private-hosts}") private val allowPrivateHosts: Boolean,
) {
    fun check(
        host: String,
        target: MailServerTarget,
    ) {
        if (allowPrivateHosts) return
        val addresses =
            try {
                InetAddress.getAllByName(host)
            } catch (e: UnknownHostException) {
                throw MailConnectionException(target, MailConnectionFailure.CONNECT, host, e)
            }
        if (addresses.any { isNonPublic(it) }) {
            throw MailConnectionException(target, MailConnectionFailure.HOST_NOT_ALLOWED, host)
        }
    }

    internal fun isNonPublic(address: InetAddress): Boolean =
        address.isLoopbackAddress ||
            address.isAnyLocalAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress ||
            isUniqueLocalIpv6(address) ||
            isCarrierGradeNat(address)

    // fc00::/7
    private fun isUniqueLocalIpv6(address: InetAddress): Boolean = address is Inet6Address && (address.address[0].toInt() and 0xFE) == 0xFC

    // 100.64.0.0/10
    private fun isCarrierGradeNat(address: InetAddress): Boolean {
        if (address !is Inet4Address) return false
        val bytes = address.address
        return bytes[0].toInt() and 0xFF == 100 && (bytes[1].toInt() and 0xC0) == 64
    }
}
