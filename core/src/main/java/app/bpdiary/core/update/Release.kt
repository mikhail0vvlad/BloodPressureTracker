package app.bpdiary.core.update

import org.json.JSONObject

/** Релиз на GitHub с APK для конкретного приложения. */
data class Release(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val apkSize: Long,
)

/**
 * Тег vX.Y.Z → versionCode X*10000 + Y*100 + Z. Формула та же, что в корневом build.gradle.kts:
 * по ней приложение понимает, новее ли релиз, чем установленная сборка.
 */
internal fun versionCodeOf(tag: String): Long? {
    val match = Regex("""v?(\d+)\.(\d+)\.(\d+)""").matchEntire(tag) ?: return null
    val (major, minor, patch) = match.destructured.toList().map(String::toLong)
    if (minor >= 100 || patch >= 100) return null
    return major * 10_000 + minor * 100 + patch
}

/** Разбирает ответ GitHub API `releases/latest`; null, если тег не по формату или нужного APK нет. */
internal fun parseRelease(json: String, assetName: String): Release? {
    val root = JSONObject(json)
    val tag = root.optString("tag_name")
    val versionCode = versionCodeOf(tag) ?: return null
    val assets = root.optJSONArray("assets") ?: return null
    for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        if (asset.optString("name") == assetName) {
            return Release(versionCode, tag.removePrefix("v"), asset.getString("browser_download_url"), asset.optLong("size", -1))
        }
    }
    return null
}
