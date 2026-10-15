package com.mirabelle.server.auth

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class JwksHttpClientTest {
    @Test
    fun `refreshes use fresh connections instead of retaining connections across suspension`() =
        runBlocking {
            val connections = CopyOnWriteArrayList<Int>()
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/keys") { exchange ->
                connections += exchange.remoteAddress.port
                val body = "{\"keys\":[]}".encodeToByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            server.start()
            val http = jwksHttpClient()
            try {
                val client = HttpExternalJwksClient(http)
                repeat(2) {
                    assertEquals(
                        emptyList(),
                        client.fetch("http://127.0.0.1:${server.address.port}/keys").keys,
                    )
                }
                assertEquals(2, connections.distinct().size)
            } finally {
                http.close()
                server.stop(0)
            }
        }
}
