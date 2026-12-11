package com.example.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.example.config.AppConfig
import com.example.utils.GitHubReleaseChecker
import com.example.utils.GitHubReleaseFetchResult
import com.example.utils.GitHubReleaseResult
import com.example.utils.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

enum class AppUpdateStage {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    PERMISSION_REQUIRED,
    READY_TO_INSTALL,
    INSTALLING,
    PENDING_USER_CONFIRMATION,
    INSTALLED,
    CANCELLED,
    FAILED
}

data class VerifiedApkMetadata(
    val filePath: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val fileSizeBytes: Long,
    val computedSha256: String,
    val expectedSha256: String?,
    val digestVerified: Boolean
)

data class AppUpdateManagerState(
    val stage: AppUpdateStage = AppUpdateStage.IDLE,
    val installedVersion: String = AppConfig.INSTALLED_VERSION,
    val installedVersionCode: Long = AppConfig.INSTALLED_BUILD_NUMBER.toLong(),
    val githubRepo: String = AppConfig.DEFAULT_GITHUB_REPO,
    val release: GitHubReleaseResult? = null,
    val verifiedApk: VerifiedApkMetadata? = null,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val progressFraction: Float = 0f,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val bannerDismissed: Boolean = false,
    val dialogDismissedForTag: String? = null,
    val notifiedTag: String? = null,
    val hasCheckedLaunch: Boolean = false
) {
    val releaseKey: String?
        get() = release?.let { it.tagName.ifBlank { it.version } }

    val hasNewerRelease: Boolean
        get() {
            val rel = release ?: return false
            return GitHubReleaseChecker.isNewerVersion(rel.version, installedVersion)
        }

    val hasDownloadableApk: Boolean
        get() {
            val url = release?.downloadUrl ?: return false
            return !release.apkAssetName.isNullOrBlank() ||
                url.substringBefore('?').endsWith(".apk", ignoreCase = true)
        }

    val shouldShowAutoUpdateDialog: Boolean
        get() {
            val key = releaseKey ?: return false
            if (!hasNewerRelease || !hasDownloadableApk) return false
            if (dialogDismissedForTag == key) return false
            return stage in setOf(
                AppUpdateStage.UPDATE_AVAILABLE,
                AppUpdateStage.DOWNLOADING,
                AppUpdateStage.VERIFYING,
                AppUpdateStage.PERMISSION_REQUIRED,
                AppUpdateStage.READY_TO_INSTALL,
                AppUpdateStage.INSTALLING,
                AppUpdateStage.PENDING_USER_CONFIRMATION
            )
        }
}

object AppUpdateManager {

    private const val UPDATES_DIR = "updates"
    private const val APK_FILE_NAME = "gymchal-update.apk"
    private const val APK_PART_FILE_NAME = "gymchal-update.apk.part"
    private const val ACTION_INSTALL_COMMIT_PREFIX = "com.gymchal.ahsantcr.ACTION_INSTALL_COMMIT_"
    private const val EXTRA_INSTALL_TOKEN = "extra_install_token"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AppUpdateManagerState())
    val state: StateFlow<AppUpdateManagerState> = _state.asStateFlow()

    private val _pendingConfirmIntent = MutableStateFlow<Intent?>(null)
    val pendingConfirmIntent: StateFlow<Intent?> = _pendingConfirmIntent.asStateFlow()

    @Volatile
    private var checkJob: Job? = null

    @Volatile
    private var downloadJob: Job? = null

    @Volatile
    private var activeInstallReceiver: BroadcastReceiver? = null

    @Volatile
    private var activeInstallToken: String? = null

    @Volatile
    private var userCancelledTag: String? = null

    fun checkForUpdatesOnLaunch(context: Context) {
        if (_state.value.hasCheckedLaunch) return
        checkForUpdates(context = context, force = false)
    }

    fun openUpdateDialog() {
        _state.update { it.copy(dialogDismissedForTag = null) }
    }

    fun checkForUpdates(context: Context, force: Boolean = true) {
        val currentStage = _state.value.stage
        if (currentStage == AppUpdateStage.DOWNLOADING ||
            currentStage == AppUpdateStage.VERIFYING ||
            currentStage == AppUpdateStage.INSTALLING
        ) {
            return
        }
        if (!force && _state.value.hasCheckedLaunch) return
        if (checkJob?.isActive == true) return

        val appContext = context.applicationContext
        val installedVer = readInstalledVersionName(appContext)
        val installedCode = readInstalledVersionCode(appContext)

        checkJob = scope.launch {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.CHECKING,
                    installedVersion = installedVer,
                    installedVersionCode = installedCode,
                    githubRepo = AppConfig.DEFAULT_GITHUB_REPO,
                    errorMessage = null,
                    statusMessage = "Checking ${AppConfig.DEFAULT_GITHUB_REPO} releases...",
                    hasCheckedLaunch = true
                )
            }

            when (val result = GitHubReleaseChecker.fetchLatestReleaseDetailed(AppConfig.DEFAULT_GITHUB_REPO)) {
                is GitHubReleaseFetchResult.Failure -> {
                    _state.update {
                        it.copy(
                            stage = AppUpdateStage.FAILED,
                            statusMessage = null,
                            errorMessage = result.message
                        )
                    }
                }

                is GitHubReleaseFetchResult.Success -> {
                    val release = result.release
                    val isNewer = GitHubReleaseChecker.isNewerVersion(release.version, installedVer)
                    val hasApk = !release.apkAssetName.isNullOrBlank() ||
                        (release.downloadUrl?.substringBefore('?')?.endsWith(".apk", ignoreCase = true) == true)

                    when {
                        !isNewer -> {
                            _state.update {
                                it.copy(
                                    stage = AppUpdateStage.UP_TO_DATE,
                                    release = release,
                                    statusMessage = "You are on the latest GymChal release (v$installedVer).",
                                    errorMessage = null
                                )
                            }
                        }

                        !hasApk -> {
                            _state.update {
                                it.copy(
                                    stage = AppUpdateStage.FAILED,
                                    release = release,
                                    statusMessage = null,
                                    errorMessage = "Release v${release.version} was found, but no GymChal APK asset is attached yet."
                                )
                            }
                        }

                        else -> {
                            // Keep already verified APK if it already matches this exact release version
                            val existingVerified = _state.value.verifiedApk?.takeIf {
                                File(it.filePath).exists() &&
                                    GitHubReleaseChecker.extractActualVersion(it.versionName) ==
                                    GitHubReleaseChecker.extractActualVersion(release.version)
                            }
                            val nextStage = if (existingVerified != null) {
                                if (canRequestInstallPackages(appContext)) AppUpdateStage.READY_TO_INSTALL
                                else AppUpdateStage.PERMISSION_REQUIRED
                            } else {
                                AppUpdateStage.UPDATE_AVAILABLE
                            }
                            val releaseKey = release.tagName.ifBlank { release.version }
                            val alreadyNotified = _state.value.notifiedTag == releaseKey

                            _state.update {
                                it.copy(
                                    stage = nextStage,
                                    release = release,
                                    verifiedApk = existingVerified,
                                    bannerDismissed = false,
                                    notifiedTag = releaseKey,
                                    statusMessage = if (existingVerified != null) {
                                        "Verified v${release.version} APK is ready to install."
                                    } else {
                                        "GymChal v${release.version} is available to download."
                                    },
                                    errorMessage = null
                                )
                            }

                            if (!alreadyNotified) {
                                NotificationHelper.showAppUpdateNotification(
                                    context = appContext,
                                    version = release.version,
                                    summary = release.highlights.firstOrNull().orEmpty(),
                                    isReadyToInstall = existingVerified != null
                                )
                            }

                            if (existingVerified == null && (force || userCancelledTag != releaseKey)) {
                                if (force) userCancelledTag = null
                                downloadAndInstallUpdate(
                                    context = appContext,
                                    launchInstallerOnReady = force
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate(
        context: Context,
        launchInstallerOnReady: Boolean = true
    ) {
        val appContext = context.applicationContext
        val current = _state.value

        // If the verified APK for this release is already downloaded, proceed straight to install
        val cachedVerified = current.verifiedApk
        val release = current.release
        if (cachedVerified != null && File(cachedVerified.filePath).exists() &&
            (release == null || GitHubReleaseChecker.extractActualVersion(cachedVerified.versionName) ==
                GitHubReleaseChecker.extractActualVersion(release.version))
        ) {
            proceedWithVerifiedApk(appContext, File(cachedVerified.filePath))
            return
        }

        val downloadUrl = release?.downloadUrl
        if (release == null || downloadUrl.isNullOrBlank() || !current.hasDownloadableApk) {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.FAILED,
                    errorMessage = "No downloadable GymChal APK asset found for this release."
                )
            }
            return
        }

        if (downloadJob?.isActive == true) return

        downloadJob = scope.launch {
            val updatesDir = File(appContext.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val partFile = File(updatesDir, APK_PART_FILE_NAME)
            val finalFile = File(updatesDir, APK_FILE_NAME)

            runCatching { partFile.delete() }

            try {
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.DOWNLOADING,
                        bytesDownloaded = 0L,
                        totalBytes = release.apkSizeBytes.coerceAtLeast(0L),
                        progressFraction = 0f,
                        statusMessage = "Downloading ${release.apkAssetName ?: "GymChal APK"}...",
                        errorMessage = null
                    )
                }

                val computedSha256 = downloadFileWithRedirects(
                    urlString = downloadUrl,
                    destinationPartFile = partFile,
                    fallbackExpectedBytes = release.apkSizeBytes
                ) { downloaded, total ->
                    val fraction = if (total > 0L) {
                        (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    _state.update {
                        it.copy(
                            bytesDownloaded = downloaded,
                            totalBytes = total,
                            progressFraction = fraction
                        )
                    }
                }

                coroutineContext.ensureActive()

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                _state.update {
                    it.copy(
                        stage = AppUpdateStage.VERIFYING,
                        progressFraction = 1f,
                        statusMessage = "Verifying APK package, version, and SHA-256...",
                        errorMessage = null
                    )
                }

                val verified = verifyDownloadedApk(
                    appContext = appContext,
                    apkFile = finalFile,
                    computedSha256 = computedSha256,
                    expectedSha256 = release.sha256Digest,
                    expectedReleaseVersion = release.version
                )

                _state.update {
                    it.copy(
                        verifiedApk = verified,
                        stage = if (launchInstallerOnReady) it.stage else {
                            if (canRequestInstallPackages(appContext)) AppUpdateStage.READY_TO_INSTALL
                            else AppUpdateStage.PERMISSION_REQUIRED
                        },
                        statusMessage = if (verified.digestVerified) {
                            "Verified v${verified.versionName} (${verified.packageName}) & SHA-256 digest."
                        } else {
                            "Verified v${verified.versionName} (${verified.packageName})."
                        },
                        errorMessage = null
                    )
                }

                if (launchInstallerOnReady) {
                    proceedWithVerifiedApk(appContext, finalFile)
                } else {
                    NotificationHelper.showAppUpdateNotification(
                        context = appContext,
                        version = release.version,
                        summary = release.highlights.firstOrNull().orEmpty(),
                        isReadyToInstall = true
                    )
                }
            } catch (_: CancellationException) {
                runCatching { partFile.delete() }
                val revertStage = if (_state.value.hasNewerRelease) {
                    AppUpdateStage.CANCELLED
                } else {
                    AppUpdateStage.UP_TO_DATE
                }
                _state.update {
                    it.copy(
                        stage = revertStage,
                        bytesDownloaded = 0L,
                        progressFraction = 0f,
                        statusMessage = "Download cancelled.",
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                runCatching { partFile.delete() }
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.FAILED,
                        bytesDownloaded = 0L,
                        progressFraction = 0f,
                        statusMessage = null,
                        errorMessage = e.message ?: "Unable to download or verify the GymChal update."
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        userCancelledTag = _state.value.releaseKey
        downloadJob?.cancel()
        downloadJob = null
    }

    fun onInstallPermissionResult(context: Context) {
        val appContext = context.applicationContext
        val verified = _state.value.verifiedApk ?: return
        val apkFile = File(verified.filePath)
        if (!apkFile.exists()) {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.UPDATE_AVAILABLE,
                    verifiedApk = null,
                    statusMessage = "Downloaded file was cleared. Tap Download & Install again."
                )
            }
            return
        }

        if (canRequestInstallPackages(appContext)) {
            proceedWithVerifiedApk(appContext, apkFile)
        } else {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.PERMISSION_REQUIRED,
                    statusMessage = "Allow \"Install unknown apps\" for GymChal to complete installation.",
                    errorMessage = null
                )
            }
        }
    }

    fun buildManageUnknownSourcesIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun canRequestInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun consumeConfirmIntent() {
        _pendingConfirmIntent.value = null
    }

    fun dismissHomeBanner() {
        _state.update { it.copy(bannerDismissed = true) }
    }

    fun dismissAutoUpdateDialog() {
        _state.update { state ->
            state.copy(dialogDismissedForTag = state.releaseKey ?: state.dialogDismissedForTag)
        }
    }

    fun openFallbackSystemInstaller(context: Context): Boolean {
        val verified = _state.value.verifiedApk ?: return false
        val apkFile = File(verified.filePath)
        if (!apkFile.exists()) return false
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun proceedWithVerifiedApk(appContext: Context, apkFile: File) {
        if (!apkFile.exists()) {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.UPDATE_AVAILABLE,
                    verifiedApk = null,
                    errorMessage = "Verified APK file is no longer cached. Please download again."
                )
            }
            return
        }

        if (!canRequestInstallPackages(appContext)) {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.PERMISSION_REQUIRED,
                    statusMessage = "Permission required to install GymChal updates on this device.",
                    errorMessage = null
                )
            }
            return
        }

        scope.launch {
            val opened = openFallbackSystemInstaller(appContext)
            if (!opened) {
                startPackageInstallerSession(appContext, apkFile)
            }
        }
    }

    private fun startPackageInstallerSession(appContext: Context, apkFile: File) {
        var session: PackageInstaller.Session? = null
        try {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.INSTALLING,
                    statusMessage = "Preparing Android installer...",
                    errorMessage = null
                )
            }

            val token = UUID.randomUUID().toString()
            val action = ACTION_INSTALL_COMMIT_PREFIX + token
            activeInstallToken = token
            unregisterInstallReceiver(appContext)

            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent == null || intent.getStringExtra(EXTRA_INSTALL_TOKEN) != activeInstallToken) {
                        return
                    }
                    handlePackageInstallerCallback(appContext, intent, apkFile)
                }
            }
            activeInstallReceiver = receiver
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(action),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val packageInstaller = appContext.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(appContext.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

            val sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            apkFile.inputStream().use { input ->
                session.openWrite("base.apk", 0L, apkFile.length()).use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                    session.fsync(out)
                }
            }

            val callbackIntent = Intent(action).apply {
                setPackage(appContext.packageName)
                putExtra(EXTRA_INSTALL_TOKEN, token)
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                sessionId,
                callbackIntent,
                pendingFlags
            )

            session.commit(pendingIntent.intentSender)
            session.close()
            session = null
        } catch (e: Exception) {
            runCatching { session?.abandon() }
            unregisterInstallReceiver(appContext)
            _state.update {
                it.copy(
                    stage = AppUpdateStage.FAILED,
                    statusMessage = null,
                    errorMessage = "Could not start Android package installer: ${e.message ?: "Unknown error"}"
                )
            }
        }
    }

    private fun handlePackageInstallerCallback(
        appContext: Context,
        intent: Intent,
        apkFile: File
    ) {
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    _state.update {
                        it.copy(
                            stage = AppUpdateStage.PENDING_USER_CONFIRMATION,
                            statusMessage = "Confirm the Android update prompt to install GymChal.",
                            errorMessage = null
                        )
                    }
                    _pendingConfirmIntent.value = confirmIntent
                } else {
                    unregisterInstallReceiver(appContext)
                    _state.update {
                        it.copy(
                            stage = AppUpdateStage.FAILED,
                            errorMessage = "Android installer confirmation intent was missing."
                        )
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                unregisterInstallReceiver(appContext)
                runCatching { apkFile.delete() }
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.INSTALLED,
                        verifiedApk = null,
                        statusMessage = "GymChal update installed successfully.",
                        errorMessage = null
                    )
                }
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                unregisterInstallReceiver(appContext)
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.CANCELLED,
                        statusMessage = "Installation cancelled. Verified APK is still ready to install.",
                        errorMessage = null
                    )
                }
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                unregisterInstallReceiver(appContext)
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.FAILED,
                        statusMessage = null,
                        errorMessage = "Install conflict: the downloaded APK signing certificate differs from the currently installed build."
                    )
                }
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                unregisterInstallReceiver(appContext)
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.FAILED,
                        statusMessage = null,
                        errorMessage = "Insufficient device storage to install this GymChal update."
                    )
                }
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INVALID -> {
                unregisterInstallReceiver(appContext)
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.FAILED,
                        statusMessage = null,
                        errorMessage = "Downloaded APK is incompatible or invalid${if (rawMessage.isNotBlank()) " ($rawMessage)" else "."}"
                    )
                }
            }

            else -> {
                unregisterInstallReceiver(appContext)
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.FAILED,
                        statusMessage = null,
                        errorMessage = if (rawMessage.isNotBlank()) {
                            "Installation failed: $rawMessage"
                        } else {
                            "Installation failed (code $status)."
                        }
                    )
                }
            }
        }
    }

    private fun unregisterInstallReceiver(appContext: Context) {
        val receiver = activeInstallReceiver ?: return
        activeInstallReceiver = null
        runCatching { appContext.unregisterReceiver(receiver) }
    }

    private fun downloadFileWithRedirects(
        urlString: String,
        destinationPartFile: File,
        fallbackExpectedBytes: Long,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): String {
        var currentUrl = urlString
        var conn: HttpURLConnection? = null

        for (hop in 0..8) {
            val connection = (URL(currentUrl).openConnection() as? HttpURLConnection)
                ?: throw IllegalStateException("Unable to open download connection.")
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "GymChal-Android-Updater")
            connection.setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")

            val code = connection.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Download redirect had no Location header.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                continue
            }

            if (code !in 200..299) {
                connection.disconnect()
                throw IllegalStateException("APK download failed with HTTP $code.")
            }

            conn = connection
            break
        }

        val activeConn = conn ?: throw IllegalStateException("Too many redirects while downloading APK.")

        return try {
            val contentLength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                activeConn.contentLengthLong
            } else {
                activeConn.contentLength.toLong()
            }
            val totalBytes = if (contentLength > 0L) contentLength else fallbackExpectedBytes.coerceAtLeast(0L)
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var downloaded = 0L
            var lastReportedBytes = 0L

            activeConn.inputStream.use { input ->
                FileOutputStream(destinationPartFile).use { output ->
                    while (true) {
                        if (Thread.currentThread().isInterrupted) {
                            throw CancellationException("Download interrupted")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReportedBytes >= 256 * 1024 || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastReportedBytes = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
            if (downloaded <= 0L) {
                throw IllegalStateException("Downloaded APK file was empty.")
            }

            digest.digest().joinToString("") { "%02x".format(it) }
        } finally {
            activeConn.disconnect()
        }
    }

    private fun verifyDownloadedApk(
        appContext: Context,
        apkFile: File,
        computedSha256: String,
        expectedSha256: String?,
        expectedReleaseVersion: String
    ): VerifiedApkMetadata {
        if (!expectedSha256.isNullOrBlank() &&
            !computedSha256.equals(expectedSha256.trim(), ignoreCase = true)
        ) {
            runCatching { apkFile.delete() }
            throw IllegalStateException(
                "SHA-256 verification failed. Expected ${expectedSha256.take(12)}..., got ${computedSha256.take(12)}..."
            )
        }

        val archiveInfo = readPackageArchiveInfo(appContext.packageManager, apkFile.absolutePath)
            ?: run {
                runCatching { apkFile.delete() }
                throw IllegalStateException("Downloaded file is not a valid Android APK package.")
            }

        val apkPackage = archiveInfo.packageName.orEmpty()
        if (apkPackage != appContext.packageName) {
            runCatching { apkFile.delete() }
            throw IllegalStateException(
                "Package name mismatch: expected ${appContext.packageName}, but APK is $apkPackage."
            )
        }

        val installedVersion = readInstalledVersionName(appContext)
        val installedCode = readInstalledVersionCode(appContext)
        val rawApkVersionName = archiveInfo.versionName.orEmpty().trim()
        val apkVersionName = GitHubReleaseChecker.extractActualVersion(rawApkVersionName)
            .ifBlank { rawApkVersionName }
        val apkVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)

        if (apkVersionCode < installedCode) {
            runCatching { apkFile.delete() }
            throw IllegalStateException(
                "Downloaded APK build #$apkVersionCode is older than installed build #$installedCode."
            )
        }

        val isApkNewerVersion = GitHubReleaseChecker.isNewerVersion(apkVersionName, installedVersion)
        if (!isApkNewerVersion && apkVersionCode <= installedCode) {
            runCatching { apkFile.delete() }
            throw IllegalStateException(
                "Downloaded APK (v${apkVersionName.ifBlank { rawApkVersionName }}, build #$apkVersionCode) is not newer than installed v$installedVersion (build #$installedCode)."
            )
        }

        val expectedClean = GitHubReleaseChecker.extractActualVersion(expectedReleaseVersion)
        if (expectedClean.isNotBlank() && apkVersionName.isNotBlank() &&
            GitHubReleaseChecker.isNewerVersion(expectedClean, apkVersionName)
        ) {
            // If GitHub tag says 1.0.12 but APK has e.g. 1.0.9, reject stale asset
            runCatching { apkFile.delete() }
            throw IllegalStateException(
                "APK version (v$apkVersionName) does not match release v$expectedClean."
            )
        }

        return VerifiedApkMetadata(
            filePath = apkFile.absolutePath,
            packageName = apkPackage,
            versionName = apkVersionName.ifBlank { expectedClean.ifBlank { rawApkVersionName } },
            versionCode = apkVersionCode,
            fileSizeBytes = apkFile.length(),
            computedSha256 = computedSha256,
            expectedSha256 = expectedSha256,
            digestVerified = !expectedSha256.isNullOrBlank()
        )
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0L))
        } else {
            pm.getPackageArchiveInfo(apkPath, 0)
        }
    }

    @Suppress("DEPRECATION")
    private fun readInstalledVersionName(context: Context): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: AppConfig.INSTALLED_VERSION
    }

    @Suppress("DEPRECATION")
    private fun readInstalledVersionCode(context: Context): Long {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            PackageInfoCompat.getLongVersionCode(info)
        }.getOrDefault(AppConfig.INSTALLED_BUILD_NUMBER.toLong())
    }
}
