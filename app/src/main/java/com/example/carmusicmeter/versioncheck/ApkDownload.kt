package com.example.carmusicmeter.versioncheck

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest

const val MAX_APK_BYTES = 128L * 1024 * 1024

sealed class DownloadResult {
    data class Ready(val file: File, val sha256: String) : DownloadResult()
    data class Failed(val message: String) : DownloadResult()
}

/**
 * Скачивает APK без тела запроса. При любой ошибке файл удаляется.
 * Сумма считается по тем байтам, которые легли на диск.
 */
fun downloadApk(
    url: String,
    dest: File,
    timeoutMs: Int = GithubReleaseClient.TIMEOUT_MS,
    maxBytes: Long = MAX_APK_BYTES,
): DownloadResult {
    dest.parentFile?.mkdirs()
    dest.delete()
    val connection = URL(url).openConnection() as HttpURLConnection
    var result: DownloadResult = DownloadResult.Failed("Не удалось скачать обновление")
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.instanceFollowRedirects = true
        connection.doOutput = false
        connection.setRequestProperty("User-Agent", "CarMusicMeter")
        if (connection.contentLengthLong > maxBytes) {
            result = DownloadResult.Failed("Не удалось скачать обновление: файл больше 128 МБ")
        } else {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                result = DownloadResult.Failed("Не удалось скачать обновление: HTTP $code")
            } else {
                val digest = MessageDigest.getInstance("SHA-256")
                var tooBig = false
                connection.inputStream.use { input ->
                    dest.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > maxBytes) {
                                tooBig = true
                                break
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                    }
                }
                result = if (tooBig) {
                    DownloadResult.Failed("Не удалось скачать обновление: файл больше 128 МБ")
                } else {
                    DownloadResult.Ready(dest, digest.digest().toHex())
                }
            }
        }
    } catch (_: SocketTimeoutException) {
        result = DownloadResult.Failed("Не удалось скачать обновление: нет ответа")
    } catch (_: IOException) {
        result = DownloadResult.Failed("Не удалось скачать обновление")
    } finally {
        connection.disconnect()
        if (result !is DownloadResult.Ready) dest.delete()
    }
    return result
}

/** Пустая или чужая сумма не проходит. Совпадение без учёта регистра. */
fun digestAccepted(actual: String, expected: String): Boolean {
    val want = parseSha256Digest(
        if (expected.contains(':')) expected else "sha256:$expected",
    ) ?: return false
    return actual.equals(want, ignoreCase = true)
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
