package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.User
import java.util.UUID

interface UserRepository {
    fun findById(id: UUID): User?

    fun findByGoogleSub(googleSub: String): User?

    /** @throws com.example.yagimail.domain.model.UserAlreadyExistsException 同じ googleSub が既にある場合 */
    fun create(user: User)
}
