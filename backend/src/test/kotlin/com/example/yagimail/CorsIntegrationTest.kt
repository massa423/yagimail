package com.example.yagimail

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals

/** 実際のサーバーで、CORS の許可 origin (テストでは http://localhost:3000) 以外からのリクエストを拒否することを確かめる。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
class CorsIntegrationTest {
    @Value("\${local.server.port}")
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    // フロントエンドの rewrites 経由のリクエストと同じく、ブラウザの Origin ヘッダーが付いた POST を送る
    private fun logout(origin: String): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/auth/logout"))
                .header("Origin", origin)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    @Test
    fun `許可したoriginからのリクエストは受け付ける`() {
        val response = logout("http://localhost:3000")

        assertEquals(204, response.statusCode())
        assertEquals("http://localhost:3000", response.headers().firstValue("Access-Control-Allow-Origin").orElse(null))
    }

    @Test
    fun `許可していないoriginからのリクエストは403を返す`() {
        assertEquals(403, logout("https://evil.example.com").statusCode())
    }
}
