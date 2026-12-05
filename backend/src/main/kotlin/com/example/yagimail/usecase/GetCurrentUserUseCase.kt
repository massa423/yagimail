package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.User
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetCurrentUserUseCase(
    private val userRepository: UserRepository,
) {
    fun execute(userId: UUID): User? = userRepository.findById(userId)
}
