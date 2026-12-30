package com.mirabelle.server.ai

import com.mirabelle.server.auth.ExternalJwtAuthConfig
import com.mirabelle.server.auth.RemoteAiGatewayConfig
import com.mirabelle.server.plugins.gatewayHttp
import com.mirabelle.server.plugins.serverModule
import com.mirabelle.shared.dto.VideoGatewayRequestDto
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.koin.dsl.koinApplication

class GatewayConnectionTest {
    @Test
    fun `hosted status calls reuse the service token and open fresh connections`() = runBlocking {
        val ports = CopyOnWriteArrayList<Int>()
        val paths = CopyOnWriteArrayList<String>()
        val tokenPath = "/v1/ai/service-token"
        val statusPath = "/v1/ai/v1/video/source"
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                it.requestBody.transferTo(java.io.OutputStream.nullOutputStream())
                ports += it.remoteAddress.port
                paths += it.requestURI.path
                val response =
                    if (it.requestURI.path == tokenPath) {
                        """{"accessToken":"local","tokenType":"Bearer","expiresAt":"2099-01-01T00:00:00Z","scope":"ai:features:v1"}"""
                    } else {
                        """{"enabled":true,"acceptsDeviceEvidence":true}"""
                    }
                val bytes = response.encodeToByteArray()
                it.responseHeaders.add("Content-Type", "application/json")
                it.sendResponseHeaders(200, bytes.size.toLong())
                it.responseBody.write(bytes)
            }
        }
        server.start()
        val app = koinApplication { modules(serverModule) }
        try {
            val client =
                RemoteAiGatewayClient(
                    app.koin.get<HttpClient>(gatewayHttp),
                    RemoteAiGatewayConfig("http://127.0.0.1:${server.address.port}", "gateway"),
                    ExternalJwtAuthConfig(
                        "local",
                        "local",
                        "test",
                        "https://local.test/keys",
                        "local-test",
                    ),
                )
            repeat(2) { client.videoRequest(VideoGatewayRequestDto("", "capabilities", "status")) }
            assertEquals(listOf(tokenPath, statusPath, statusPath), paths.toList())
            assertEquals(3, ports.distinct().size)
        } finally {
            app.close()
            server.stop(0)
        }
    }
}
