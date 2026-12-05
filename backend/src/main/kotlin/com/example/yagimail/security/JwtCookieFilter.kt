package com.example.yagimail.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter

/**
 * `auth_token` Cookie の access トークンを検証し、principal の name をユーザー ID にする。
 *
 * Bean にはせず SecurityConfig で生成する。Bean にすると @WebMvcTest にも読み込まれ、
 * サーブレットフィルターとしても二重登録されるため。
 */
class JwtCookieFilter(
    private val jwtTokenService: JwtTokenService,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token = request.cookies?.firstOrNull { it.name == AuthCookies.AUTH_TOKEN }?.value
        val userId = token?.let { jwtTokenService.parseAccessToken(it) }

        if (userId != null) {
            SecurityContextHolder.getContext().authentication =
                UsernamePasswordAuthenticationToken(
                    userId.toString(),
                    null,
                    listOf(SimpleGrantedAuthority("ROLE_USER")),
                )
        }

        filterChain.doFilter(request, response)
    }
}
