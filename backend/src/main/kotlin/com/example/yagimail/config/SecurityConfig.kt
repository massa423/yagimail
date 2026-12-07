package com.example.yagimail.config

import com.example.yagimail.security.JwtCookieFilter
import com.example.yagimail.security.JwtTokenService
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.HttpStatusEntryPoint
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
class SecurityConfig(
    private val jwtTokenService: JwtTokenService,
    @Value("\${yagimail.cors.allowed-origins}") corsAllowedOrigins: String,
) {
    // フロントエンドの rewrites はブラウザの Origin ヘッダーをそのまま転送するので、
    // フロントエンドを公開する origin を許可しないとログインなどの POST が 403 になる
    private val corsConfiguration =
        CorsConfiguration().apply {
            allowedOrigins =
                corsAllowedOrigins
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf("*")
            allowCredentials = true
            // 設定ミスはリクエストごとの 403 / 500 ではなく起動時のエラーにする
            require(!allowedOrigins.isNullOrEmpty()) { "yagimail.cors.allowed-origins must list at least one origin" }
            // allowCredentials と "*" は併用できない
            validateAllowCredentials()
        }

    @Bean
    fun filterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .cors { it.configurationSource(corsConfigurationSource()) }
            .exceptionHandling {
                // 未認証のリクエストは 401 を返す (フロントエンドはこれを見てログイン画面へ戻す)
                it.authenticationEntryPoint(HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
            }.authorizeHttpRequests { auth ->
                auth
                    .requestMatchers("/api/auth/**")
                    .permitAll()
                    .requestMatchers("/api/v1/**")
                    .authenticated()
                    .anyRequest()
                    .denyAll()
            }.addFilterBefore(JwtCookieFilter(jwtTokenService), UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource =
        UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", corsConfiguration)
        }
}
