package com.example.carmusicmeter.versioncheck

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Единственный выход приложения в сеть: GET последнего стабильного релиза.
 * Тела запроса нет, журнал не прикладывается.
 */
object GithubReleaseClient {
    const val LATEST_URL =
        "https://api.github.com/repos/dziominpavel/CarMusicMeter/releases/latest"
    const val TIMEOUT_MS = 15_000

    fun fetch(url: String = LATEST_URL, timeoutMs: Int = TIMEOUT_MS): FetchBody {
        val connection = (URL(url).openConnection() as HttpURLConnection)
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = true
            connection.doOutput = false
            connection.setRequestProperty("User-Agent", "CarMusicMeter")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) return FetchBody.Status(code)
            val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            FetchBody.Success(json)
        } catch (_: SocketTimeoutException) {
            FetchBody.Timeout
        } catch (_: IOException) {
            FetchBody.Failed
        } finally {
            connection.disconnect()
        }
    }
}
