package com.example.carmusicmeter.versioncheck

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.security.MessageDigest

class ApkDownloadTest {

    @Test
    fun `файл скачивается и сумма совпадает`() {
        val bytes = "apk-bytes".toByteArray()
        val expected = sha(bytes)
        val dir = tempDir()
        val server = server(200, bytes)
        try {
            val dest = File(dir, "update.apk")
            val result = downloadApk(url(server), dest, timeoutMs = 2_000)
            val ready = result as DownloadResult.Ready
            assertEquals(expected, ready.sha256)
            assertTrue(digestAccepted(ready.sha256, expected))
            assertTrue(dest.exists())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun `порча ожидаемой суммы не проходит`() {
        val bytes = "apk-bytes".toByteArray()
        val dir = tempDir()
        val server = server(200, bytes)
        try {
            val dest = File(dir, "update.apk")
            val ready = downloadApk(url(server), dest, timeoutMs = 2_000) as DownloadResult.Ready
            assertFalse(digestAccepted(ready.sha256, "ab".repeat(32)))
            assertFalse(digestAccepted(ready.sha256, "sha1:" + "ab".repeat(20)))
            assertFalse(digestAccepted(ready.sha256, ""))
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun `код не 200 не оставляет файл`() {
        val dir = tempDir()
        val server = server(503, "no".toByteArray())
        try {
            val dest = File(dir, "update.apk")
            val result = downloadApk(url(server), dest, timeoutMs = 2_000)
            assertTrue(result is DownloadResult.Failed)
            assertFalse(dest.exists())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }

    @Test
    fun `таймаут не оставляет файл`() {
        val dir = tempDir()
        val socket = ServerSocket(0)
        val port = socket.localPort
        val accepted = Thread {
            runCatching { socket.accept().use { Thread.sleep(5_000) } }
        }
        accepted.isDaemon = true
        accepted.start()
        val dest = File(dir, "update.apk")
        try {
            val result = downloadApk("http://127.0.0.1:$port/apk", dest, timeoutMs = 300)
            assertTrue(result is DownloadResult.Failed)
            assertFalse(dest.exists())
        } finally {
            socket.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `установщик смотрит на content-uri и не удаляет пакет`() {
        val step = chooseInstallStep(true, "com.syu.widget.music", "content://app/update.apk")
        assertEquals("android.intent.action.VIEW", step.action)
        assertEquals("content://app/update.apk", step.data)
        assertEquals("application/vnd.android.package-archive", step.mime)
        assertTrue(step.grantRead)
        assertFalse(step.removesPackage)

        val ask = chooseInstallStep(false, "com.syu.widget.music", "content://app/update.apk")
        assertEquals("android.settings.MANAGE_UNKNOWN_APP_SOURCES", ask.action)
        assertEquals("package:com.syu.widget.music", ask.data)
        assertFalse(ask.removesPackage)
    }

    private fun tempDir(): File = File("build/apk-download-test-${System.nanoTime()}").apply { mkdirs() }

    private fun server(code: Int, body: ByteArray): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/apk") { exchange ->
            exchange.sendResponseHeaders(code, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        return server
    }

    private fun url(server: HttpServer) = "http://127.0.0.1:${server.address.port}/apk"

    private fun sha(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
