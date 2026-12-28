package com.anyfilm.app.data

import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.anyfilm.app.AnyFilmApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

private const val MAX_REDIRECTS = 5
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000
private const val UPDATE_DIR_NAME = "updates"
private const val UPDATE_APK_NAME = "helsfilm-update.apk"

private const val CURRENT_APP_VERSION = "1.01.00"
private const val CURRENT_VERSION_CODE = 2

actual object AppUpdater {
    actual fun currentVersionName(): String {
        val context = AnyFilmApp.appOrNull ?: return CURRENT_APP_VERSION
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName?.takeIf { it.isNotBlank() } ?: CURRENT_APP_VERSION
        }.getOrDefault(CURRENT_APP_VERSION)
    }

    actual fun currentVersionCode(): Int {
        val context = AnyFilmApp.appOrNull ?: return CURRENT_VERSION_CODE
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
        }.getOrDefault(CURRENT_VERSION_CODE)
    }

    actual suspend fun checkForUpdate(platform: String): UpdateInfo? =
        fetchLatestUpdate(
            platform = platform,
            currentVersionCode = currentVersionCode(),
            currentVersionName = currentVersionName(),
        )

    actual suspend fun downloadAndInstall(
        info: UpdateInfo,
        onProgress: (Float) -> Unit,
    ): Result<Unit> {
        val context = AnyFilmApp.appOrNull
            ?: return Result.failure(IllegalStateException("Aplikasi belum siap"))
        if (!info.downloadUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Tautan update harus menggunakan HTTPS"))
        }

        return try {
            val apkFile = withContext(Dispatchers.IO) {
                val updatesDir = File(context.cacheDir, UPDATE_DIR_NAME).apply { mkdirs() }
                val partFile = File(updatesDir, "$UPDATE_APK_NAME.part")
                val targetFile = File(updatesDir, UPDATE_APK_NAME)
                if (partFile.exists()) partFile.delete()

                val conn = openHttpsConnection(info.downloadUrl)
                try {
                    val status = conn.responseCode
                    if (status !in 200..299) {
                        throw IllegalStateException("Gagal mengunduh update (HTTP $status)")
                    }
                    val totalBytes = conn.contentLengthLong
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buffer = ByteArray(32 * 1024)
                    var downloaded = 0L
                    var lastReportedPct = -1

                    conn.inputStream.use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    val fraction = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    val pct = (fraction * 100f).toInt()
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        withContext(Dispatchers.Main) { onProgress(fraction) }
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    val expectedHash = info.sha256?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                    if (expectedHash != null) {
                        val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                            partFile.delete()
                            throw IllegalStateException("Verifikasi SHA-256 gagal. File update tidak valid.")
                        }
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    withContext(Dispatchers.Main) { onProgress(1f) }
                    targetFile
                } finally {
                    conn.disconnect()
                }
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile,
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun openHttpsConnection(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                throw IllegalArgumentException("Redirect ke URL non-HTTPS ditolak")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")?.trim()
                conn.disconnect()
                if (location.isNullOrEmpty()) {
                    throw IllegalStateException("Redirect update tidak memiliki tujuan")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak redirect saat mengunduh update")
    }
}
