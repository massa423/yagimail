package com.example.yagimail.domain.model

/** Google ID トークンで確認できた本人情報 (メールアドレスは確認済みのもののみ)。 */
data class GoogleIdentity(
    val sub: String,
    val email: String,
    val name: String,
)
