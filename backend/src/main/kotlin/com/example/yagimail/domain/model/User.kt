package com.example.yagimail.domain.model

import java.util.UUID

data class User(
    val id: UUID,
    val googleSub: String,
    val email: String,
    val name: String,
)
