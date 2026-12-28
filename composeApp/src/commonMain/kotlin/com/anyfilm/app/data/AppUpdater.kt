package com.anyfilm.app.data

import com.anyfilm.app.data.backend.SharedBackendClient
import com.anyfilm.app.data.network.createHttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class UpdateInfo(
    val available: Boolean = false,
    val version: String = "",
    val versionCode: Int = 0,
    val changelog: String = "",
    val downloadUrl: String = "",
    val sha256: String? = null,
)

private val UpdateJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/**
 * Compares dotted version strings numerically (e.g. "1.00.01" > "1.00.00").
 */
internal fun isNewerVersion(remote: String, current: String): Boolean {
    val rClean = remote.trim().removePrefix("v").removePrefix("V")
    val cClean = current.trim().removePrefix("v").removePrefix("V")
    if (rClean.isEmpty() || rClean == cClean) return false
    val rParts = rClean.split('.', '-', '_').map { it.toIntOrNull() }
    val cParts = cClean.split('.', '-', '_').map { it.toIntOrNull() }
    if (rParts.all { it != null } && cParts.all { it != null }) {
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrNull(i) ?: 0
            val cv = cParts.getOrNull(i) ?: 0
            if (rv != cv) return rv > cv
        }
        return false
    }
    return rClean > cClean
}

expect object AppUpdater {
    fun currentVersionName(): String
    fun currentVersionCode(): Int
    suspend fun checkForUpdate(platform: String): UpdateInfo?
    suspend fun downloadAndInstall(info: UpdateInfo, onProgress: (Float) -> Unit): Result<Unit>
}

internal suspend fun fetchLatestUpdate(
    platform: String,
    currentVersionCode: Int,
    currentVersionName: String,
): UpdateInfo? {
    val base = SharedBackendClient.baseUrl.trimEnd('/')
    if (!base.startsWith("https://", ignoreCase = true)) return null
    val url = "$base/v1/updates/latest?platform=${platform.encodeURLParameter()}"
    val client = createHttpClient()
    return try {
        val response = client.get(url)
        if (!response.status.isSuccess()) return null
        val text = response.bodyAsText().trim()
        if (text.isEmpty() || text == "null") return null
        val info = UpdateJson.decodeFromString(UpdateInfo.serializer(), text)
        val isNewer = info.versionCode > currentVersionCode ||
            isNewerVersion(info.version, currentVersionName)
        if (info.available && isNewer && info.downloadUrl.startsWith("https://", ignoreCase = true)) {
            info
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    } finally {
        client.close()
    }
}
