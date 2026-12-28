package app.bpdiary.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val release: Release) : UpdateState
    /** [progress] от 0 до 1; null, если размер файла неизвестен. */
    data class Downloading(val release: Release, val progress: Float?) : UpdateState
    /** APK передан системе, ждём, пока человек нажмёт «Обновить» в окне Android. */
    data class Confirming(val release: Release) : UpdateState
    data class Failed(val release: Release, val message: String) : UpdateState
}

/**
 * Обновление из GitHub Releases без магазина: смотрит последний релиз, скачивает APK
 * прямо в сессию PackageInstaller и просит систему показать окно установки.
 * Один на процесс, чтобы [InstallResultReceiver] мог сообщить результат экрану.
 */
object AppUpdater {
    private const val TAG = "AppUpdater"
    private const val LATEST_RELEASE = "https://api.github.com/repos/mikhail0vvlad/BloodPressureTracker/releases/latest"
    private const val CHECK_INTERVAL_MS = 60 * 60 * 1000L

    private val mutableState = MutableStateFlow<UpdateState>(UpdateState.None)
    val state = mutableState.asStateFlow()

    /** Окно подтверждения от системы; его открывает экран, пока приложение на переднем плане. */
    internal val confirmation = MutableStateFlow<Intent?>(null)

    private var lastCheck: Long? = null

    /**
     * Первая установка упирается в «Разрешить установку из этого источника»: после того как
     * разрешение дали, Android закрывает установку как отменённую. Тогда запускаем её сами,
     * чтобы не нажимать «Обновить» второй раз.
     */
    private var retryWhenAllowed = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Не чаще раза в час; ошибки сети молча пропускаем — проверим при следующем открытии. */
    suspend fun check(context: Context, assetName: String) {
        if (state.value is UpdateState.Downloading || state.value is UpdateState.Confirming) return
        val now = SystemClock.elapsedRealtime()
        lastCheck?.let { if (now - it < CHECK_INTERVAL_MS) return }
        lastCheck = now
        val release = try {
            withContext(Dispatchers.IO) { fetchLatest(assetName) }
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось проверить обновления", e)
            lastCheck = null
            return
        }
        val installed = installedVersionCode(context)
        mutableState.value = if (release != null && release.versionCode > installed) {
            UpdateState.Available(release)
        } else {
            UpdateState.None
        }
    }

    suspend fun install(context: Context) {
        val release = when (val current = state.value) {
            is UpdateState.Available -> current.release
            is UpdateState.Failed -> current.release
            is UpdateState.Confirming -> current.release
            is UpdateState.Downloading, UpdateState.None -> return
        }
        mutableState.value = UpdateState.Downloading(release, null)
        val app = context.applicationContext
        retryWhenAllowed = !app.packageManager.canRequestPackageInstalls()
        val installer = app.packageManager.packageInstaller
        // Брошенные прошлые попытки занимают место — убираем.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        var sessionId = -1
        try {
            withContext(Dispatchers.IO) {
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(app.packageName)
                    if (release.apkSize > 0) setSize(release.apkSize)
                }
                sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    download(release, session)
                    session.commit(resultCallback(app, sessionId).intentSender)
                }
            }
            if (state.value is UpdateState.Downloading) mutableState.value = UpdateState.Confirming(release)
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось скачать обновление", e)
            if (sessionId != -1) runCatching { installer.abandonSession(sessionId) }
            mutableState.value = UpdateState.Failed(release, "Не удалось скачать обновление. Проверьте интернет.")
        }
    }

    internal fun onInstallResult(context: Context, status: Int, message: String?, confirm: Intent?) {
        val release = when (val current = state.value) {
            is UpdateState.Confirming -> current.release
            is UpdateState.Downloading -> current.release
            is UpdateState.Failed -> current.release
            is UpdateState.Available -> current.release
            UpdateState.None -> null
        }
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                release?.let { mutableState.value = UpdateState.Confirming(it) }
                confirmation.value = confirm
            }
            // При успехе система уже перезапускает процесс; сюда доходит редко.
            PackageInstaller.STATUS_SUCCESS -> mutableState.value = UpdateState.None
            // Нажали «Отмена» в окне установки — просто снова предлагаем обновиться.
            PackageInstaller.STATUS_FAILURE_ABORTED -> release?.let {
                mutableState.value = UpdateState.Available(it)
                if (retryWhenAllowed && context.packageManager.canRequestPackageInstalls()) {
                    retryWhenAllowed = false
                    scope.launch { install(context) }
                }
            }
            else -> {
                Log.w(TAG, "Установка не удалась: $status $message")
                val text = when (status) {
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        "Не удалось установить: обновление подписано другим ключом."
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Не хватает места для обновления."
                    else -> "Не удалось установить обновление."
                }
                release?.let { mutableState.value = UpdateState.Failed(it, text) }
            }
        }
    }

    private fun fetchLatest(assetName: String): Release? {
        val connection = URL(LATEST_RELEASE).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "bpdiary-updater")
            // 404 — релизов ещё нет.
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (connection.responseCode != HttpURLConnection.HTTP_OK) error("HTTP ${connection.responseCode}")
            return parseRelease(connection.inputStream.bufferedReader().use { it.readText() }, assetName)
        } finally {
            connection.disconnect()
        }
    }

    private fun download(release: Release, session: PackageInstaller.Session) {
        val connection = URL(release.apkUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "bpdiary-updater")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) error("HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkSize.takeIf { it > 0 }
            session.openWrite("app.apk", 0, total ?: -1).use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    var shown = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        written += read
                        if (total != null) {
                            val percent = (written * 100 / total).toInt()
                            if (percent != shown) {
                                shown = percent
                                mutableState.value = UpdateState.Downloading(release, written.toFloat() / total)
                            }
                        }
                    }
                    session.fsync(out)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun resultCallback(context: Context, sessionId: Int): PendingIntent {
        val intent = Intent(context, InstallResultReceiver::class.java)
        // Изменяемый: система дописывает в него статус и окно подтверждения.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context, sessionId, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
    }

    private fun installedVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }
}
