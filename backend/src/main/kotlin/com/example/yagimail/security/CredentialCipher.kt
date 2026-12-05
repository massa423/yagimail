package com.example.yagimail.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * メールサーバーのパスワードを DB に保存するための暗号化。
 *
 * AES-256-GCM で暗号化し、`v1:` + Base64(IV || 暗号文 || 認証タグ) の形式で表す。
 * 先頭のバージョンは、将来の鍵ローテーションや方式変更で旧データを判別するために付けている。
 */
@Component
class CredentialCipher(
    @Value("\${yagimail.credentials.encryption-key}") encodedKey: String,
) {
    private val key =
        Base64.getDecoder().decode(encodedKey).let { bytes ->
            require(bytes.size == KEY_BYTES) {
                "yagimail.credentials.encryption-key must be $KEY_BYTES bytes after Base64 decoding"
            }
            SecretKeySpec(bytes, "AES")
        }
    private val random = SecureRandom()

    fun encrypt(plaintext: String): String {
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return VERSION_PREFIX + Base64.getEncoder().encodeToString(iv + ciphertext)
    }

    /** @throws IllegalArgumentException 形式が不正、または改ざんされている場合 */
    fun decrypt(encrypted: String): String {
        require(encrypted.startsWith(VERSION_PREFIX)) { "Unsupported credential format" }
        val bytes = Base64.getDecoder().decode(encrypted.removePrefix(VERSION_PREFIX))
        require(bytes.size > IV_BYTES) { "Credential is too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        val plaintext =
            try {
                cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
            } catch (e: javax.crypto.AEADBadTagException) {
                throw IllegalArgumentException("Credential could not be authenticated", e)
            }
        return String(plaintext, Charsets.UTF_8)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val VERSION_PREFIX = "v1:"
        const val KEY_BYTES = 32
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
