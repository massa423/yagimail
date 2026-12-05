package com.example.yagimail.controller.auth

import com.example.yagimail.TEST_USER_ID
import com.example.yagimail.domain.model.GoogleIdentity
import com.example.yagimail.domain.model.InvalidRequestException
import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailConnectionFailure
import com.example.yagimail.domain.model.MailServerTarget
import com.example.yagimail.domain.model.User
import com.example.yagimail.domain.model.UserAlreadyExistsException
import com.example.yagimail.security.AuthCookies
import com.example.yagimail.security.JwtTokenService
import com.example.yagimail.usecase.LoginResult
import com.example.yagimail.usecase.LoginUseCase
import com.example.yagimail.usecase.MailboxInput
import com.example.yagimail.usecase.SignUpUseCase
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.any
import org.mockito.Mockito.eq
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(AuthController::class)
@Import(JwtTokenService::class, AuthCookies::class)
class AuthControllerTest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @MockitoBean
    private lateinit var loginUseCase: LoginUseCase

    @MockitoBean
    private lateinit var signUpUseCase: SignUpUseCase

    private val identity = GoogleIdentity(sub = "google-sub-1", email = "taro@example.com", name = "Taro")
    private val user = User(TEST_USER_ID, "google-sub-1", "taro@example.com", "Taro")

    private val signupBody =
        """
        {"mailbox":{
          "displayName":"Taro","emailAddress":"taro@example.com",
          "imap":{"host":"imap.example.com","port":993,"security":"SSL_TLS","username":"taro@example.com","password":"p"},
          "smtp":{"host":"smtp.example.com","port":587,"security":"STARTTLS","username":"taro@example.com","password":"p"},
          "trashFolder":"Trash","sentFolder":"Sent"
        }}
        """.trimIndent()

    private fun login() =
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"idToken":"google-id-token"}""")

    private fun signup(signupToken: String? = jwtTokenService.issueSignupToken(identity)) =
        post("/api/auth/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(signupBody)
            .apply { if (signupToken != null) cookie(Cookie(AuthCookies.SIGNUP_TOKEN, signupToken)) }

    private fun anyInput(): MailboxInput = any(MailboxInput::class.java) ?: MailboxInput("", "", dummyServer(), dummyServer(), "", "")

    private fun dummyServer() =
        com.example.yagimail.usecase
            .MailServerInput("", 0, com.example.yagimail.domain.model.MailSecurity.SSL_TLS, "", null)

    @Test
    fun `POST api auth login は登録済みユーザーにauth_tokenを発行する`() {
        given(loginUseCase.execute("google-id-token")).willReturn(LoginResult.Authenticated(user))

        mockMvc
            .perform(login())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("authenticated"))
            .andExpect(jsonPath("$.email").value("taro@example.com"))
            .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("auth_token=ey"))))
            .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("signup_token=;"))))
    }

    @Test
    fun `POST api auth login は未登録ユーザーにsignup_tokenを発行する`() {
        given(loginUseCase.execute("google-id-token")).willReturn(LoginResult.SignupRequired(identity))

        mockMvc
            .perform(login())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("signup_required"))
            .andExpect(jsonPath("$.name").value("Taro"))
            .andExpect(header().string("Set-Cookie", startsWith("signup_token=ey")))
            .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("HttpOnly")))
            .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("SameSite=Strict")))
    }

    @Test
    fun `POST api auth login は許可リストにない未登録ユーザーに403を返す`() {
        given(loginUseCase.execute("google-id-token")).willReturn(LoginResult.NotAllowed)

        mockMvc
            .perform(login())
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("signup_not_allowed"))
            .andExpect(header().doesNotExist("Set-Cookie"))
    }

    @Test
    fun `POST api auth login は無効なIDトークンに401を返す`() {
        given(loginUseCase.execute("google-id-token")).willReturn(LoginResult.InvalidToken)

        mockMvc
            .perform(login())
            .andExpect(status().isUnauthorized())
            .andExpect(header().doesNotExist("Set-Cookie"))
    }

    @Test
    fun `POST api auth signup は登録してauth_tokenを発行しsignup_tokenを消す`() {
        given(signUpUseCase.execute(eq(identity) ?: identity, anyInput())).willReturn(user)

        mockMvc
            .perform(signup())
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(TEST_USER_ID.toString()))
            .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("auth_token=ey"))))
            .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("signup_token=;"))))
    }

    @Test
    fun `POST api auth signup はsignup_tokenがなければ401を返す`() {
        mockMvc.perform(signup(signupToken = null)).andExpect(status().isUnauthorized())

        verifyNoInteractions(signUpUseCase)
    }

    @Test
    fun `POST api auth signup はaccessトークンをsignup_tokenとして受け付けない`() {
        mockMvc
            .perform(signup(signupToken = jwtTokenService.issueAccessToken(TEST_USER_ID)))
            .andExpect(status().isUnauthorized())

        verifyNoInteractions(signUpUseCase)
    }

    @Test
    fun `POST api auth signup は登録済みなら409を返す`() {
        given(signUpUseCase.execute(eq(identity) ?: identity, anyInput())).willThrow(UserAlreadyExistsException())

        mockMvc
            .perform(signup())
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("user_already_exists"))
    }

    @Test
    fun `POST api auth signup はメールサーバーに接続できなければ422で原因を返す`() {
        given(signUpUseCase.execute(eq(identity) ?: identity, anyInput()))
            .willThrow(MailConnectionException(MailServerTarget.IMAP, MailConnectionFailure.FOLDER_NOT_FOUND, "Trash"))

        mockMvc
            .perform(signup())
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.error").value("mail_connection_failed"))
            .andExpect(jsonPath("$.target").value("imap"))
            .andExpect(jsonPath("$.reason").value("folder_not_found"))
            .andExpect(jsonPath("$.detail").value("Trash"))
            .andExpect(header().doesNotExist("Set-Cookie"))
    }

    @Test
    fun `POST api auth signup は不正な入力に400を返す`() {
        given(signUpUseCase.execute(eq(identity) ?: identity, anyInput()))
            .willThrow(InvalidRequestException("imap.host is invalid"))

        mockMvc
            .perform(signup())
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("invalid_request"))
            .andExpect(jsonPath("$.message").value("imap.host is invalid"))
    }

    @Test
    fun `POST api auth logout は両方のCookieを消す`() {
        mockMvc
            .perform(post("/api/auth/logout"))
            .andExpect(status().isNoContent())
            .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("auth_token=;"))))
            .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("signup_token=;"))))
    }
}
