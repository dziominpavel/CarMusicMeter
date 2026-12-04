package com.example.carmusicmeter.versioncheck

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicReference

class GithubReleaseClientTest {

    @Test
    fun `успешный ответ отдаёт json и заголовки без тела`() {
        val method = AtomicReference<String>()
        val agent = AtomicReference<String>()
        val accept = AtomicReference<String>()
        val length = AtomicReference<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/latest") { exchange ->
            method.set(exchange.requestMethod)
            agent.set(exchange.requestHeaders.getFirst("User-Agent"))
            accept.set(exchange.requestHeaders.getFirst("Accept"))
            length.set(exchange.requestHeaders.getFirst("Content-Length"))
            val body = """{"tag_name":"v0.2.1","draft":false,"prerelease":false,"assets":[]}"""
                .toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            val result = GithubReleaseClient.fetch("http://127.0.0.1:$port/latest", timeoutMs = 2_000)
            assertTrue(result is FetchBody.Success)
            assertEquals("GET", method.get())
            assertEquals("CarMusicMeter", agent.get())
            assertEquals("application/vnd.github+json", accept.get())
            assertEquals(null, length.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `код не 200 не считается релизом`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/latest") { exchange ->
            val body = "no".toByteArray()
            exchange.sendResponseHeaders(503, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            val result = GithubReleaseClient.fetch("http://127.0.0.1:$port/latest", timeoutMs = 2_000)
            assertEquals(FetchBody.Status(503), result)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `обрыв по времени — таймаут`() {
        val socket = ServerSocket(0)
        val port = socket.localPort
        val accepted = Thread {
            socket.accept().use { Thread.sleep(5_000) }
        }
        accepted.isDaemon = true
        accepted.start()
        try {
            val result = GithubReleaseClient.fetch("http://127.0.0.1:$port/latest", timeoutMs = 300)
            assertEquals(FetchBody.Timeout, result)
        } finally {
            socket.close()
        }
    }
}
