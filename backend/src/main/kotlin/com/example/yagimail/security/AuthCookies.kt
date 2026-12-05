package com.example.yagimail.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import java.time.Duration

/** 認証用 Cookie (HttpOnly, SameSite=Strict) の Set-Cookie 値を組み立てる。 */
@Component
class AuthCookies(
    @Value("\${yagimail.cookie.secure}") private val secure: Boolean,
) {
    fun authToken(
        token: String,
        maxAgeSeconds: Long,
    ): String = build(AUTH_TOKEN, token, Duration.ofSeconds(maxAgeSeconds))

    fun signupToken(
        token: String,
        maxAgeSeconds: Long,
    ): String = build(SIGNUP_TOKEN, token, Duration.ofSeconds(maxAgeSeconds))

    fun clearAuthToken(): String = build(AUTH_TOKEN, "", Duration.ZERO)

    fun clearSignupToken(): String = build(SIGNUP_TOKEN, "", Duration.ZERO)

    private fun build(
        name: String,
        value: String,
        maxAge: Duration,
    ): String =
        ResponseCookie
            .from(name, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            // フロントエンドの middleware が /signup で signup_token を参照できるよう Path=/ にする
            .path("/")
            .maxAge(maxAge)
            .build()
            .toString()

    companion object {
        const val AUTH_TOKEN = "auth_token"
        const val SIGNUP_TOKEN = "signup_token"
    }
}
