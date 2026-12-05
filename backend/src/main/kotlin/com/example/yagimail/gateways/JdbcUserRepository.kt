package com.example.yagimail.gateways

import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.User
import com.example.yagimail.domain.model.UserAlreadyExistsException
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID

@Repository
class JdbcUserRepository(
    private val jdbcClient: JdbcClient,
) : UserRepository {
    override fun findById(id: UUID): User? =
        jdbcClient
            .sql("SELECT id, google_sub, email, name FROM users WHERE id = :id")
            .param("id", id)
            .query { rs, _ -> rs.toUser() }
            .optional()
            .orElse(null)

    override fun findByGoogleSub(googleSub: String): User? =
        jdbcClient
            .sql("SELECT id, google_sub, email, name FROM users WHERE google_sub = :googleSub")
            .param("googleSub", googleSub)
            .query { rs, _ -> rs.toUser() }
            .optional()
            .orElse(null)

    override fun create(user: User) {
        try {
            jdbcClient
                .sql("INSERT INTO users (id, google_sub, email, name) VALUES (:id, :googleSub, :email, :name)")
                .param("id", user.id)
                .param("googleSub", user.googleSub)
                .param("email", user.email)
                .param("name", user.name)
                .update()
        } catch (e: DuplicateKeyException) {
            throw UserAlreadyExistsException()
        }
    }

    private fun ResultSet.toUser() =
        User(
            id = getObject("id", UUID::class.java),
            googleSub = getString("google_sub"),
            email = getString("email"),
            name = getString("name"),
        )
}
