package com.example.yagimail.config

import com.example.yagimail.security.JwtTokenService
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.cors.CorsConfiguration
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SecurityConfigTest {
    private val jwtTokenService = JwtTokenService(Base64.getEncoder().encodeToString(ByteArray(32) { 1 }), 3600)

    private fun corsConfiguration(allowedOrigins: String): CorsConfiguration =
        assertNotNull(
            SecurityConfig(jwtTokenService, allowedOrigins)
                .corsConfigurationSource()
                .getCorsConfiguration(MockHttpServletRequest("POST", "/api/auth/login")),
        )

    @Test
    fun `カンマ区切りで指定したoriginをすべて許可する`() {
        val config = corsConfiguration(" https://mail.example.com , http://localhost:3000 ,")

        assertEquals("https://mail.example.com", config.checkOrigin("https://mail.example.com"))
        assertEquals("http://localhost:3000", config.checkOrigin("http://localhost:3000"))
        assertNull(config.checkOrigin("https://evil.example.com"))
    }

    @Test
    fun `originが1つもなければ起動時にエラーにする`() {
        assertFailsWith<IllegalArgumentException> { SecurityConfig(jwtTokenService, " , ") }
    }

    @Test
    fun `ワイルドカードはCookie付きのリクエストと併用できないので起動時にエラーにする`() {
        assertFailsWith<IllegalArgumentException> { SecurityConfig(jwtTokenService, "*") }
    }
}
