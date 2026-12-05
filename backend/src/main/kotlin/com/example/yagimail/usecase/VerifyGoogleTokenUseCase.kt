package com.example.yagimail.usecase

import com.example.yagimail.domain.model.GoogleIdentity
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.jwk.source.JWKSourceBuilder
import com.nimbusds.jose.proc.JWSVerificationKeySelector
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jwt.proc.DefaultJWTProcessor
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.net.URI

@Service
class VerifyGoogleTokenUseCase(
    @Value("\${google.client-id}") private val googleClientId: String,
) {
    private val jwkSource =
        JWKSourceBuilder
            .create<SecurityContext>(URI("https://www.googleapis.com/oauth2/v3/certs").toURL())
            .build()

    /** トークンが有効で、メールアドレスが確認済みの場合だけ本人情報を返す。 */
    fun execute(idToken: String): GoogleIdentity? {
        return try {
            val processor = DefaultJWTProcessor<SecurityContext>()
            processor.jwsKeySelector = JWSVerificationKeySelector(JWSAlgorithm.RS256, jwkSource)

            val claims = processor.process(idToken, null)

            val aud = claims.audience
            if (!aud.contains(googleClientId)) return null

            val iss = claims.issuer
            if (iss != "https://accounts.google.com" && iss != "accounts.google.com") return null

            // 許可リストをメールアドレスで照合するため、Google が確認済みのアドレスに限る
            val emailVerified =
                when (val value = claims.getClaim("email_verified")) {
                    is Boolean -> value
                    is String -> value.toBoolean()
                    else -> false
                }
            if (!emailVerified) return null

            val email = claims.getStringClaim("email") ?: return null
            GoogleIdentity(
                sub = claims.subject,
                email = email,
                name = claims.getStringClaim("name") ?: email,
            )
        } catch (_: Exception) {
            null
        }
    }
}
