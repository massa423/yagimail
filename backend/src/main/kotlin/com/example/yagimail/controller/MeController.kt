package com.example.yagimail.controller

import com.example.yagimail.domain.model.User
import com.example.yagimail.usecase.GetCurrentUserUseCase
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.util.UUID

data class UserResponse(
    val id: UUID,
    val email: String,
    val name: String,
)

fun User.toResponse() = UserResponse(id, email, name)

@RestController
class MeController(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
) {
    @GetMapping("/api/v1/me")
    fun me(principal: Principal): ResponseEntity<UserResponse> {
        // トークンは有効でもユーザーが存在しない (DB をリセットした等) 場合は、ログインし直してもらう
        val user =
            getCurrentUserUseCase.execute(principal.userId())
                ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()
        return ResponseEntity.ok(user.toResponse())
    }
}
