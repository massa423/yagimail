package com.example.yagimail.security

import org.junit.jupiter.api.Test
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CredentialCipherTest {
    private val key = Base64.getEncoder().encodeToString(ByteArray(32) { it.toByte() })
    private val cipher = CredentialCipher(key)

    @Test
    fun `暗号化した値を復号すると元に戻る`() {
        val encrypted = cipher.encrypt("p@ssw0rd-日本語")

        assertTrue(encrypted.startsWith("v1:"))
        assertEquals("p@ssw0rd-日本語", cipher.decrypt(encrypted))
    }

    @Test
    fun `同じ値でも暗号化のたびに異なる暗号文になる`() {
        assertNotEquals(cipher.encrypt("secret"), cipher.encrypt("secret"))
    }

    @Test
    fun `改ざんされた暗号文は復号できない`() {
        val bytes = Base64.getDecoder().decode(cipher.encrypt("secret").removePrefix("v1:"))
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 0x01).toByte()
        val tampered = "v1:" + Base64.getEncoder().encodeToString(bytes)

        assertFailsWith<IllegalArgumentException> { cipher.decrypt(tampered) }
    }

    @Test
    fun `別の鍵で暗号化した値は復号できない`() {
        val otherKey = Base64.getEncoder().encodeToString(ByteArray(32) { 7 })
        val encrypted = CredentialCipher(otherKey).encrypt("secret")

        assertFailsWith<IllegalArgumentException> { cipher.decrypt(encrypted) }
    }

    @Test
    fun `未知の形式は復号できない`() {
        assertFailsWith<IllegalArgumentException> { cipher.decrypt("plain-text") }
    }

    @Test
    fun `鍵が32バイトでなければ起動時に失敗する`() {
        val shortKey = Base64.getEncoder().encodeToString(ByteArray(16))

        assertFailsWith<IllegalArgumentException> { CredentialCipher(shortKey) }
    }
}
