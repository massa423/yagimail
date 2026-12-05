package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.GoogleIdentity
import com.example.yagimail.domain.model.User
import org.springframework.stereotype.Service

sealed interface LoginResult {
    /** 登録済みユーザー */
    data class Authenticated(
        val user: User,
    ) : LoginResult

    /** Google 認証は済んだが未登録。サインアップへ進む */
    data class SignupRequired(
        val identity: GoogleIdentity,
    ) : LoginResult

    /** 未登録で、許可リストにも含まれていない */
    data object NotAllowed : LoginResult

    /** ID トークンが無効 */
    data object InvalidToken : LoginResult
}

@Service
class LoginUseCase(
    private val verifyGoogleTokenUseCase: VerifyGoogleTokenUseCase,
    private val userRepository: UserRepository,
    private val signupPolicy: SignupPolicy,
) {
    fun execute(idToken: String): LoginResult {
        val identity = verifyGoogleTokenUseCase.execute(idToken) ?: return LoginResult.InvalidToken
        userRepository.findByGoogleSub(identity.sub)?.let { return LoginResult.Authenticated(it) }
        return if (signupPolicy.isAllowed(identity.email)) {
            LoginResult.SignupRequired(identity)
        } else {
            LoginResult.NotAllowed
        }
    }
}
