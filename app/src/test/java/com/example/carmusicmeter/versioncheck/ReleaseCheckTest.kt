package com.example.carmusicmeter.versioncheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseCheckTest {

    @Test
    fun `стабильный релиз новее и с apk предлагается`() {
        val result = interpretRelease("0.2.1", release("v0.3.0", apk = "CarMusicMeter-0.3.0.apk"))
        assertEquals(
            VersionCheck.Available(
                "0.3.0",
                "https://example.test/CarMusicMeter-0.3.0.apk",
                SHA,
            ),
            result,
        )
    }

    @Test
    fun `тот же номер — последняя версия`() {
        val result = interpretRelease("0.2.1", release("v0.2.1", apk = "CarMusicMeter-0.2.1.apk"))
        assertEquals(VersionCheck.UpToDate, result)
        assertEquals("У вас последняя версия", result.text())
    }

    @Test
    fun `черновик и пререлиз не предлагаются`() {
        val draft = interpretRelease("0.2.1", release("v0.9.0", draft = true))
        val pre = interpretRelease("0.2.1", release("v0.9.0", prerelease = true))
        assertEquals(VersionCheck.Error("Релиз не стабильный"), draft)
        assertEquals(VersionCheck.Error("Релиз не стабильный"), pre)
        assertFalseOffers(draft)
        assertFalseOffers(pre)
    }

    @Test
    fun `нет apk и плохой тег — ошибка`() {
        val missing = interpretRelease("0.2.1", release("v0.3.0", apk = "other.zip"))
        val bad = interpretRelease("0.2.1", release("latest"))
        assertEquals(VersionCheck.Error("В релизе нет APK"), missing)
        assertEquals(VersionCheck.Error("Номер версии не разбирается"), bad)
    }

    @Test
    fun `пустой номер не открывает сеть`() {
        var calls = 0
        val result = checkRelease("") {
            calls += 1
            FetchBody.Success(release("v9.0.0"))
        }
        assertEquals(0, calls)
        assertEquals(VersionCheck.NothingToCompare, result)
        assertEquals("Сравнивать не с чем", result.text())
    }

    @Test
    fun `чужой алгоритм суммы не даёт адрес установки`() {
        val result = interpretRelease(
            "0.2.1",
            release("v0.3.0", apk = "CarMusicMeter-0.3.0.apk", digest = "sha1:" + "ab".repeat(20)),
        )
        assertEquals(VersionCheck.Error("В релизе нет контрольной суммы"), result)
    }

    @Test
    fun `успешная проверка не скачивает файл`() {
        var calls = 0
        val result = checkRelease("0.2.1") {
            calls += 1
            FetchBody.Success(release("v0.3.0", apk = "CarMusicMeter-0.3.0.apk"))
        }
        assertEquals(1, calls)
        val offer = result as VersionCheck.Available
        assertEquals("https://example.test/CarMusicMeter-0.3.0.apk", offer.apkUrl)
        assertEquals(SHA, offer.sha256)
    }

    @Test
    fun `таймаут и код не 200 не разбираются как релиз`() {
        val timeout = checkRelease("0.2.1") { FetchBody.Timeout }
        val status = checkRelease("0.2.1") { FetchBody.Status(503) }
        assertEquals("Не удалось проверить версию: нет ответа", timeout.text())
        assertEquals("Не удалось проверить версию: HTTP 503", status.text())
        assertTrue(timeout is VersionCheck.Error)
        assertTrue(status is VersionCheck.Error)
    }

    private fun assertFalseOffers(result: VersionCheck) {
        assertTrue(result is VersionCheck.Error)
        assertFalse(result.text().contains("0.9.0"))
    }

    private fun release(
        tag: String,
        apk: String = "CarMusicMeter-0.9.0.apk",
        draft: Boolean = false,
        prerelease: Boolean = false,
        digest: String = "sha256:$SHA",
    ): String = """
        {
          "tag_name": "$tag",
          "draft": $draft,
          "prerelease": $prerelease,
          "assets": [{
            "name": "$apk",
            "browser_download_url": "https://example.test/$apk",
            "digest": "$digest"
          }]
        }
    """.trimIndent()

    private companion object {
        const val SHA = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    }
}
