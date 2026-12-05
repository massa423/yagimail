package com.example.yagimail.usecase

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/** サインアップの許可リスト。空なら誰でも登録できる。 */
@Component
class SignupPolicy(
    @Value("\${yagimail.signup.allowed-emails}") allowedEmails: String,
) {
    private val allowed =
        allowedEmails
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun isAllowed(email: String): Boolean = allowed.isEmpty() || email.lowercase() in allowed
}
