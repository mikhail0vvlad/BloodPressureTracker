// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
}

// Версия общая для обоих приложений. CI передаёт её из тега: v1.2.3 → -PappVersion=1.2.3.
// Локальная сборка без параметра получает versionCode 1, и любой релиз считается новее.
val appVersion = providers.gradleProperty("appVersion").orNull
extra["appVersionName"] = appVersion ?: "1.0-dev"
extra["appVersionCode"] = appVersion?.let { version ->
    val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(version)?.destructured?.toList()?.map(String::toInt)
        ?.takeIf { (_, minor, patch) -> minor < 100 && patch < 100 }
        ?: error("appVersion должен быть вида X.Y.Z (Y и Z меньше 100), получено: $version")
    parts[0] * 10_000 + parts[1] * 100 + parts[2]
} ?: 1
