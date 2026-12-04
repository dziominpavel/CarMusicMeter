package com.example.carmusicmeter.versioncheck

import org.json.JSONObject

/** Результат сверки установленного номера с телом релиза GitHub. */
sealed class VersionCheck {
    data object NothingToCompare : VersionCheck()
    data object UpToDate : VersionCheck()
    data class Available(
        val version: String,
        val apkUrl: String,
        val sha256: String,
    ) : VersionCheck()
    data class Error(val message: String) : VersionCheck()

    fun text(): String = when (this) {
        NothingToCompare -> "Сравнивать не с чем"
        UpToDate -> "У вас последняя версия"
        is Available -> "Доступна версия $version"
        is Error -> message
    }
}

/**
 * Что вернул транспорт. Разбор JSON сюда не входит.
 * [fetch] не вызывается, если установленный номер не разбирается.
 */
sealed class FetchBody {
    data class Success(val json: String) : FetchBody()
    data class Status(val code: Int) : FetchBody()
    data object Timeout : FetchBody()
    data object Failed : FetchBody()
}

private const val UNSTABLE = "Релиз не стабильный"
private const val BAD_TAG = "Номер версии не разбирается"
private const val NO_APK = "В релизе нет APK"
private const val NO_DIGEST = "В релизе нет контрольной суммы"
private const val HTTP_ERROR = "Не удалось проверить версию"
private const val TIMEOUT_ERROR = "Не удалось проверить версию: нет ответа"

fun checkRelease(currentRaw: String, fetch: () -> FetchBody): VersionCheck {
    if (VersionNumber.parse(currentRaw) == null) return VersionCheck.NothingToCompare
    return when (val body = fetch()) {
        is FetchBody.Success -> interpretRelease(currentRaw, body.json)
        is FetchBody.Status -> VersionCheck.Error("$HTTP_ERROR: HTTP ${body.code}")
        FetchBody.Timeout -> VersionCheck.Error(TIMEOUT_ERROR)
        FetchBody.Failed -> VersionCheck.Error(HTTP_ERROR)
    }
}

fun interpretRelease(currentRaw: String, json: String): VersionCheck {
    val current = VersionNumber.parse(currentRaw) ?: return VersionCheck.NothingToCompare
    val doc = try {
        JSONObject(json)
    } catch (_: Exception) {
        return VersionCheck.Error(HTTP_ERROR)
    }
    if (doc.optBoolean("draft") || doc.optBoolean("prerelease")) {
        return VersionCheck.Error(UNSTABLE)
    }
    val published = VersionNumber.parse(doc.optString("tag_name"))
        ?: return VersionCheck.Error(BAD_TAG)
    if (!published.newerThan(current)) return VersionCheck.UpToDate
    val expected = "CarMusicMeter-$published.apk"
    val assets = doc.optJSONArray("assets") ?: return VersionCheck.Error(NO_APK)
    val asset = (0 until assets.length())
        .mapNotNull { assets.optJSONObject(it) }
        .firstOrNull { it.optString("name") == expected }
        ?: return VersionCheck.Error(NO_APK)
    val url = asset.optString("browser_download_url")
    val sha = parseSha256Digest(asset.optString("digest"))
    if (url.isBlank() || sha == null) return VersionCheck.Error(NO_DIGEST)
    return VersionCheck.Available(published.toString(), url, sha)
}

/** GitHub `digest` вида `sha256:<64 hex>`. Другой алгоритм — не сумма для установки. */
fun parseSha256Digest(raw: String): String? {
    val separator = raw.indexOf(':')
    if (separator <= 0) return null
    val algo = raw.substring(0, separator).trim()
    val hex = raw.substring(separator + 1).trim().lowercase()
    if (!algo.equals("sha256", ignoreCase = true)) return null
    if (hex.length != 64 || hex.any { it !in '0'..'9' && it !in 'a'..'f' }) return null
    return hex
}
