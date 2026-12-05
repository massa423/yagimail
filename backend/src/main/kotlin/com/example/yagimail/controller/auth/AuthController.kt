package com.example.yagimail.controller.auth

import com.example.yagimail.controller.ErrorResponse
import com.example.yagimail.controller.MailboxRequest
import com.example.yagimail.controller.UserResponse
import com.example.yagimail.controller.toResponse
import com.example.yagimail.security.AuthCookies
import com.example.yagimail.security.JwtTokenService
import com.example.yagimail.usecase.LoginResult
import com.example.yagimail.usecase.LoginUseCase
import com.example.yagimail.usecase.SignUpUseCase
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class LoginRequest(
    val idToken: String,
)

data class LoginResponse(
    /**
     * - `authenticated`: 登録済み。auth_token Cookie を発行した
     * - `signup_required`: 未登録。signup_token Cookie を発行したので、サインアップ画面へ進む
     */
    val status: String,
    val email: String,
    val name: String,
) {
    companion object {
        const val AUTHENTICATED = "authenticated"
        const val SIGNUP_REQUIRED = "signup_required"
    }
}

data class SignupRequest(
    val mailbox: MailboxRequest,
)

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val loginUseCase: LoginUseCase,
    private val signUpUseCase: SignUpUseCase,
    private val jwtTokenService: JwtTokenService,
    private val authCookies: AuthCookies,
) {
    @PostMapping("/login")
    fun login(
        @RequestBody request: LoginRequest,
    ): ResponseEntity<*> =
        when (val result = loginUseCase.execute(request.idToken)) {
            is LoginResult.Authenticated ->
                ResponseEntity
                    .ok()
                    .header(HttpHeaders.SET_COOKIE, accessTokenCookie(result.user.id))
                    .header(HttpHeaders.SET_COOKIE, authCookies.clearSignupToken())
                    .body(LoginResponse(LoginResponse.AUTHENTICATED, result.user.email, result.user.name))

            is LoginResult.SignupRequired ->
                ResponseEntity
                    .ok()
                    .header(
                        HttpHeaders.SET_COOKIE,
                        authCookies.signupToken(
                            jwtTokenService.issueSignupToken(result.identity),
                            jwtTokenService.signupTokenExpirationSeconds,
                        ),
                    ).body(LoginResponse(LoginResponse.SIGNUP_REQUIRED, result.identity.email, result.identity.name))

            LoginResult.NotAllowed ->
                ResponseEntity.status(HttpStatus.FORBIDDEN).body(ErrorResponse("signup_not_allowed"))

            LoginResult.InvalidToken ->
                ResponseEntity.status(HttpStatus.UNAUTHORIZED).build<Unit>()
        }

    /** ログイン時に発行した signup_token Cookie を使って、ユーザーと最初のメールボックスを登録する。 */
    @PostMapping("/signup")
    fun signup(
        @CookieValue(AuthCookies.SIGNUP_TOKEN, required = false) signupToken: String?,
        @RequestBody request: SignupRequest,
    ): ResponseEntity<UserResponse> {
        val identity =
            signupToken?.let { jwtTokenService.parseSignupToken(it) }
                ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val user = signUpUseCase.execute(identity, request.mailbox.toInput())

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE, accessTokenCookie(user.id))
            .header(HttpHeaders.SET_COOKIE, authCookies.clearSignupToken())
            .body(user.toResponse())
    }

    @PostMapping("/logout")
    fun logout(): ResponseEntity<Void> =
        ResponseEntity
            .noContent()
            .header(HttpHeaders.SET_COOKIE, authCookies.clearAuthToken())
            .header(HttpHeaders.SET_COOKIE, authCookies.clearSignupToken())
            .build()

    private fun accessTokenCookie(userId: UUID): String =
        authCookies.authToken(
            jwtTokenService.issueAccessToken(userId),
            jwtTokenService.accessTokenExpirationSeconds,
        )
}
