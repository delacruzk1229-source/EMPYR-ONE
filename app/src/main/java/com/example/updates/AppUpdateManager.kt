package com.example.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String,
    val mandatory: Boolean
)

enum class AppUpdateStage {
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    PERMISSION_REQUIRED,
    FAILED
}

data class AppUpdateUiState(
    val info: AppUpdateInfo,
    val stage: AppUpdateStage,
    val progress: Int = 0,
    val message: String? = null
)

class AppUpdateManager(private val context: Context) {
    companion object {
        private const val MANIFEST_URL =
            "https://github.com/delacruzk1229-source/EMPYR-ONE/releases/download/migration-test/update.json"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_APK_BYTES = 150L * 1024L * 1024L
    }

    private val updateFile: File
        get() = File(File(context.cacheDir, "updates"), "EMPYR-CONNECT.apk")

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        // Stable release asset names can be cached by GitHub/CDN; bypass that cache on every check.
        val manifestUrl = URL("$MANIFEST_URL?refresh=${System.currentTimeMillis()}")
        val connection = (manifestUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
            setRequestProperty("Pragma", "no-cache")
            useCaches = false
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Update service returned HTTP ${connection.responseCode}.")
            }
            val manifest = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(manifest)
            val latestVersion = json.getLong("versionCode")
            val installedVersion = installedVersionCode()
            if (latestVersion <= installedVersion) return@withContext null

            val apkUrl = json.getString("apkUrl")
            val apkUri = Uri.parse(apkUrl)
            require(
                apkUri.scheme == "https" &&
                    apkUri.host == "github.com" &&
                    apkUri.path.orEmpty().startsWith("/delacruzk1229-source/EMPYR-ONE/releases/")
            ) { "The update download link is not an official EMPYR CONNECT release." }
            val checksum = json.getString("sha256").lowercase()
            require(checksum.matches(Regex("[a-f0-9]{64}"))) { "The update checksum is invalid." }

            AppUpdateInfo(
                versionCode = latestVersion,
                versionName = json.optString("versionName", latestVersion.toString()),
                apkUrl = apkUrl,
                sha256 = checksum,
                releaseNotes = json.optString("releaseNotes", "The latest EMPYR CONNECT improvements are ready."),
                mandatory = json.optBoolean("mandatory", false)
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun downloadUpdate(
        info: AppUpdateInfo,
        onProgress: suspend (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val folder = updateFile.parentFile ?: error("Update cache folder is unavailable.")
        if (!folder.exists() && !folder.mkdirs()) error("Could not prepare update storage.")
        updateFile.delete()

        val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.android.package-archive")
        }
        try {
            if (connection.responseCode !in 200..299) {
                error("APK download failed with HTTP ${connection.responseCode}.")
            }
            // GitHub release downloads redirect to its dedicated asset host. Do not
            // follow an unexpected redirect to an unrelated host or a non-HTTPS URL.
            val finalUri = Uri.parse(connection.url.toString())
            require(
                finalUri.scheme == "https" &&
                    finalUri.host in setOf("github.com", "release-assets.githubusercontent.com")
            ) { "The APK download redirected to an untrusted location." }
            val expectedBytes = connection.contentLengthLong
            if (expectedBytes > MAX_APK_BYTES) error("The update APK is larger than expected.")

            var totalBytes = 0L
            var lastReported = -1
            connection.inputStream.use { input ->
                FileOutputStream(updateFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        if (totalBytes > MAX_APK_BYTES) error("The update APK exceeded the size limit.")
                        output.write(buffer, 0, count)
                        if (expectedBytes > 0L) {
                            val progress = ((totalBytes * 100L) / expectedBytes).toInt().coerceIn(0, 100)
                            if (progress != lastReported) {
                                lastReported = progress
                                withContext(Dispatchers.Main) { onProgress(progress) }
                            }
                        }
                    }
                    output.fd.sync()
                }
            }

            if (!updateFile.exists() || updateFile.length() == 0L) error("The downloaded update is empty.")
            val actualChecksum = sha256(updateFile)
            if (!actualChecksum.equals(info.sha256, ignoreCase = true)) {
                updateFile.delete()
                error("The update file failed its security check. Please try again.")
            }

            @Suppress("DEPRECATION")
            val signingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = context.packageManager.getPackageArchiveInfo(updateFile.absolutePath, signingFlags)
                ?: error("Android could not read the downloaded update.")
            if (archiveInfo.packageName != context.packageName) {
                updateFile.delete()
                error("This update is not an EMPYR CONNECT installation package.")
            }
            val archiveVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode.toLong()
            }
            if (archiveVersion != info.versionCode) {
                updateFile.delete()
                error("The update version does not match its release information.")
            }

            val installedInfo = context.packageManager.getPackageInfo(context.packageName, signingFlags)
            val installedSigners = signingCertificates(installedInfo)
            val updateSigners = signingCertificates(archiveInfo)
            if (installedSigners.isEmpty() || installedSigners != updateSigners) {
                updateFile.delete()
                error("The update was not signed with the app's existing trusted certificate.")
            }
            updateFile
        } finally {
            connection.disconnect()
        }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installDownloadedUpdate(): Boolean {
        if (!updateFile.exists() || updateFile.length() == 0L) {
            error("Download the update before installing it.")
        }
        if (!canInstallPackages()) {
            openInstallPermissionSettings()
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            updateFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    private fun installedVersionCode(): Long {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
    }

    @Suppress("DEPRECATION")
    private fun signingCertificates(info: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures?.map { it.toCharsString() }?.toSet().orEmpty()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(64 * 1024).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
