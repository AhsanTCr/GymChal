package com.example.features.profile

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.UpdateAvailabilityState
import com.example.ui.components.ApexSubScreenTopBar
import com.example.ui.components.PrimaryAthleticButton
import com.example.ui.components.SecondaryAthleticButton
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateStage
import kotlin.math.roundToInt

@Composable
fun AppUpdatesScreen(
    viewModel: ProfileViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }
    val profileState by viewModel.uiState.collectAsStateWithLifecycle()
    val updaterState by AppUpdateManager.state.collectAsStateWithLifecycle()
    val pendingConfirmIntent by AppUpdateManager.pendingConfirmIntent.collectAsStateWithLifecycle()

    val info = profileState.updateInfo
    val release = updaterState.release
    val verifiedApk = updaterState.verifiedApk
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        AppUpdateManager.onInstallPermissionResult(context)
    }

    val packageInstallerConfirmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        // PackageInstaller delivers final status to AppUpdateManager's BroadcastReceiver
    }

    LaunchedEffect(pendingConfirmIntent) {
        val intentToLaunch = pendingConfirmIntent ?: return@LaunchedEffect
        AppUpdateManager.consumeConfirmIntent()
        runCatching {
            packageInstallerConfirmLauncher.launch(intentToLaunch)
        }.onFailure {
            AppUpdateManager.openFallbackSystemInstaller(context)
        }
    }

    val isBusyChecking = updaterState.stage == AppUpdateStage.CHECKING ||
        info.availabilityState == UpdateAvailabilityState.CHECKING
    val isDownloading = updaterState.stage == AppUpdateStage.DOWNLOADING
    val isVerifying = updaterState.stage == AppUpdateStage.VERIFYING
    val isInstalling = updaterState.stage == AppUpdateStage.INSTALLING ||
        updaterState.stage == AppUpdateStage.PENDING_USER_CONFIRMATION
    val hasUpdateAvailable = updaterState.hasNewerRelease ||
        info.availabilityState == UpdateAvailabilityState.UPDATE_AVAILABLE ||
        info.availabilityState == UpdateAvailabilityState.READY_TO_INSTALL

    val displayLatestVersion = release?.version ?: info.latestVersion
    val displayReleaseDate = release?.releaseDate ?: info.releaseDate

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            ApexSubScreenTopBar(
                title = "App Updates",
                subtitle = "GitHub Releases • ${updaterState.githubRepo}",
                onBackClick = onNavigateBack
            )

            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Version & Availability Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val badgeContainer = when (updaterState.stage) {
                                    AppUpdateStage.FAILED -> semantic.alertCoralContainer
                                    AppUpdateStage.UP_TO_DATE,
                                    AppUpdateStage.INSTALLED -> semantic.activeGreenContainer
                                    else -> semantic.warningAmberContainer
                                }
                                val badgeTint = when (updaterState.stage) {
                                    AppUpdateStage.FAILED -> semantic.alertCoral
                                    AppUpdateStage.UP_TO_DATE,
                                    AppUpdateStage.INSTALLED -> semantic.activeGreen
                                    else -> semantic.warningAmber
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = badgeContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBusyChecking || isDownloading || isVerifying || isInstalling) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (updaterState.stage == AppUpdateStage.FAILED) {
                                                    Icons.Rounded.ErrorOutline
                                                } else {
                                                    Icons.Rounded.SystemUpdate
                                                },
                                                contentDescription = null,
                                                tint = badgeTint
                                            )
                                        }
                                    }
                                }
                                Column {
                                    Text(
                                        text = when (updaterState.stage) {
                                            AppUpdateStage.CHECKING -> "Checking Releases..."
                                            AppUpdateStage.DOWNLOADING -> "Downloading Update..."
                                            AppUpdateStage.VERIFYING -> "Verifying Package..."
                                            AppUpdateStage.PERMISSION_REQUIRED -> "Install Permission Needed"
                                            AppUpdateStage.READY_TO_INSTALL -> "Ready to Install"
                                            AppUpdateStage.INSTALLING -> "Starting Installer..."
                                            AppUpdateStage.PENDING_USER_CONFIRMATION -> "Confirm Installation"
                                            AppUpdateStage.INSTALLED -> "Update Installed"
                                            AppUpdateStage.CANCELLED -> "Update Cancelled"
                                            AppUpdateStage.FAILED -> "Update Attention Needed"
                                            AppUpdateStage.UPDATE_AVAILABLE -> "Update Available"
                                            AppUpdateStage.UP_TO_DATE,
                                            AppUpdateStage.IDLE -> if (hasUpdateAvailable) "Update Available" else "Up to Date"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Published $displayReleaseDate",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val pillBg = if (!hasUpdateAvailable) semantic.activeGreenContainer else semantic.warningAmberContainer
                            val pillFg = if (!hasUpdateAvailable) semantic.activeGreen else semantic.warningAmber
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = pillBg
                            ) {
                                Text(
                                    text = if (!hasUpdateAvailable) "LATEST" else "NEW v$displayLatestVersion",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = pillFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Installed App Version",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${updaterState.installedVersion} (Build #${updaterState.installedVersionCode})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Latest GitHub Release",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v$displayLatestVersion",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (release != null && release.tagName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Release Tag",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = release.tagName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!release?.apkAssetName.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Detected APK Asset",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val sizeSuffix = if ((release?.apkSizeBytes ?: 0L) > 0L) {
                                    " (${Formatter.formatShortFileSize(context, release!!.apkSizeBytes)})"
                                } else ""
                                Text(
                                    text = "${release?.apkAssetName}$sizeSuffix",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Live Download Progress Card
                if (isDownloading || isVerifying || isInstalling) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_updates_progress_card"),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        isVerifying -> "Verifying package & SHA-256..."
                                        isInstalling -> "Launching Android installer..."
                                        else -> "Downloading GymChal v$displayLatestVersion"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isDownloading && updaterState.totalBytes > 0L) {
                                    Text(
                                        text = "${(updaterState.progressFraction * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (isDownloading && updaterState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { updaterState.progressFraction.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )
                                val downloadedLabel = Formatter.formatShortFileSize(context, updaterState.bytesDownloaded)
                                val totalLabel = Formatter.formatShortFileSize(context, updaterState.totalBytes)
                                Text(
                                    text = "$downloadedLabel of $totalLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )
                                if (isDownloading && updaterState.bytesDownloaded > 0L) {
                                    Text(
                                        text = "${Formatter.formatShortFileSize(context, updaterState.bytesDownloaded)} downloaded",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Verified APK Security & Package Check Card
                if (verifiedApk != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_updates_verified_card"),
                        shape = MaterialTheme.shapes.large,
                        color = semantic.activeGreenContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = semantic.activeGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "APK Verified for In-Place Upgrade",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Package: ${verifiedApk.packageName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "APK Version: v${verifiedApk.versionName} (Build #${verifiedApk.versionCode})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (verifiedApk.digestVerified) {
                                    "SHA-256 Verified: ${verifiedApk.computedSha256.take(16)}..."
                                } else {
                                    "SHA-256 Fingerprint: ${verifiedApk.computedSha256.take(16)}..."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = semantic.activeGreen
                            )
                        }
                    }
                }

                // 4. Install Unknown Apps Permission Card
                if (updaterState.stage == AppUpdateStage.PERMISSION_REQUIRED) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = semantic.warningAmberContainer,
                        border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = semantic.warningAmber,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Install Permission Required",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Enable \"Allow from this source\" in Android Settings so GymChal can install the verified APK while preserving your data.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 5. Status or Error Banner
                val bannerText = updaterState.errorMessage ?: updaterState.statusMessage
                if (!bannerText.isNullOrBlank()) {
                    val isError = !updaterState.errorMessage.isNullOrBlank()
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (isError) semantic.alertCoralContainer else semantic.infoCyanContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) semantic.alertCoral else semantic.infoCyan,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 6. Action Buttons (Download / Cancel / Grant Permission / Install / Check)
                when {
                    isDownloading -> {
                        OutlinedButton(
                            onClick = { AppUpdateManager.cancelDownload() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("app_updates_cancel_button"),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = "Cancel update download",
                                tint = semantic.alertCoral
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Cancel Download",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.alertCoral
                            )
                        }
                    }

                    updaterState.stage == AppUpdateStage.PERMISSION_REQUIRED -> {
                        PrimaryAthleticButton(
                            text = "Allow App Installs",
                            icon = Icons.Rounded.Security,
                            testTag = "app_updates_permission_button",
                            onClick = {
                                unknownSourcesLauncher.launch(
                                    AppUpdateManager.buildManageUnknownSourcesIntent(context)
                                )
                            }
                        )
                    }

                    verifiedApk != null && (
                        updaterState.stage == AppUpdateStage.READY_TO_INSTALL ||
                            updaterState.stage == AppUpdateStage.CANCELLED ||
                            updaterState.stage == AppUpdateStage.PENDING_USER_CONFIRMATION ||
                            updaterState.stage == AppUpdateStage.FAILED
                        ) -> {
                        PrimaryAthleticButton(
                            text = "Install GymChal v${verifiedApk.versionName}",
                            icon = Icons.Rounded.InstallMobile,
                            testTag = "app_updates_install_button",
                            onClick = { AppUpdateManager.downloadAndInstallUpdate(context) }
                        )
                        if (updaterState.stage == AppUpdateStage.FAILED) {
                            SecondaryAthleticButton(
                                text = "Open Android System Installer",
                                icon = Icons.Rounded.SystemUpdate,
                                testTag = "app_updates_fallback_installer_button",
                                onClick = { AppUpdateManager.openFallbackSystemInstaller(context) }
                            )
                        }
                    }

                    hasUpdateAvailable && updaterState.hasDownloadableApk && !isVerifying && !isInstalling -> {
                        PrimaryAthleticButton(
                            text = "Download & Install v$displayLatestVersion",
                            icon = Icons.Rounded.Download,
                            testTag = "app_updates_download_button",
                            onClick = { AppUpdateManager.downloadAndInstallUpdate(context) }
                        )
                    }
                }

                if (!isDownloading && !isVerifying && !isInstalling) {
                    SecondaryAthleticButton(
                        text = if (isBusyChecking) "Checking GitHub..." else "Check for Updates",
                        icon = Icons.Rounded.Refresh,
                        enabled = !isBusyChecking,
                        testTag = "app_updates_check_button",
                        onClick = { viewModel.checkForAppUpdates(context) }
                    )
                }

                // 7. Release Notes Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NewReleases,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Release Notes (v$displayLatestVersion)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val notesList = release?.highlights?.takeIf { it.isNotEmpty() } ?: info.releaseHighlights
                        if (notesList.isNotEmpty()) {
                            notesList.forEach { bullet ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = semantic.activeGreen,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(16.dp)
                                    )
                                    Text(
                                        text = bullet,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else if (!release?.rawReleaseNotes.isNullOrBlank()) {
                            Text(
                                text = release?.rawReleaseNotes.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "No release notes were published for this version.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
