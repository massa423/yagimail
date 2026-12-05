package com.example.yagimail.security

import com.example.yagimail.domain.model.GoogleIdentity
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jose.crypto.MACVerifier
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

/**
 * アプリ内部で使う JWT (HS256) の発行と検証。
 *
 * - access: ログイン済みユーザー用。sub はユーザー ID (UUID)
 * - signup: Google 認証は済んだが未登録のユーザーがサインアップを完了するまでの短命トークン。sub は Google の sub
 *
 * `typ` クレームで用途を区別し、signup トークンで API にアクセスできないようにする。
 */
@Component
class JwtTokenService(
    @Value("\${jwt.secret}") secretBase64: String,
    @Value("\${jwt.expiration-seconds}") val accessTokenExpirationSeconds: Long,
) {
    private val secret = Base64.getDecoder().decode(secretBase64)
    private val signer = MACSigner(secret)
    private val verifier = MACVerifier(secret)
    internal var clock: Clock = Clock.systemUTC()

    val signupTokenExpirationSeconds: Long = SIGNUP_TOKEN_EXPIRATION_SECONDS

    fun issueAccessToken(userId: UUID): String =
        sign(
            claims(userId.toString(), TYPE_ACCESS, accessTokenExpirationSeconds).build(),
        )

    fun issueSignupToken(identity: GoogleIdentity): String =
        sign(
            claims(identity.sub, TYPE_SIGNUP, SIGNUP_TOKEN_EXPIRATION_SECONDS)
                .claim("email", identity.email)
                .claim("name", identity.name)
                .build(),
        )

    /** 有効な access トークンならユーザー ID を返す。 */
    fun parseAccessToken(token: String): UUID? =
        verifiedClaims(token, TYPE_ACCESS)?.let { runCatching { UUID.fromString(it.subject) }.getOrNull() }

    /** 有効な signup トークンなら Google の本人情報を返す。 */
    fun parseSignupToken(token: String): GoogleIdentity? =
        verifiedClaims(token, TYPE_SIGNUP)?.let { claims ->
            val email = claims.getStringClaim("email") ?: return null
            GoogleIdentity(
                sub = claims.subject ?: return null,
                email = email,
                name = claims.getStringClaim("name") ?: email,
            )
        }

    private fun claims(
        subject: String,
        type: String,
        expirationSeconds: Long,
    ): JWTClaimsSet.Builder {
        val now = Instant.now(clock)
        return JWTClaimsSet
            .Builder()
            .subject(subject)
            .claim(TYPE_CLAIM, type)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(expirationSeconds)))
    }

    private fun sign(claims: JWTClaimsSet): String = SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims).apply { sign(signer) }.serialize()

    private fun verifiedClaims(
        token: String,
        expectedType: String,
    ): JWTClaimsSet? =
        try {
            val jwt = SignedJWT.parse(token)
            val claims = jwt.jwtClaimsSet
            val notExpired = claims.expirationTime?.after(Date.from(Instant.now(clock))) == true
            if (jwt.header.algorithm == JWSAlgorithm.HS256 &&
                jwt.verify(verifier) &&
                notExpired &&
                claims.getStringClaim(TYPE_CLAIM) == expectedType
            ) {
                claims
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

    private companion object {
        const val TYPE_CLAIM = "typ"
        const val TYPE_ACCESS = "access"
        const val TYPE_SIGNUP = "signup"
        const val SIGNUP_TOKEN_EXPIRATION_SECONDS = 15 * 60L
    }
}
