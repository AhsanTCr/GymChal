package com.example.updater

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalGymSemanticColors
import kotlin.math.roundToInt

/**
 * Launch auto-update modal presented automatically when a newer GymChal release
 * is detected on GitHub Releases, providing one-tap in-app download, verification,
 * permission handling, and PackageInstaller launch.
 */
@Composable
fun AutoUpdateDialog(
    state: AppUpdateManagerState,
    onDismiss: () -> Unit
) {
    val release = state.release ?: return
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    val pendingConfirmIntent by AppUpdateManager.pendingConfirmIntent.collectAsStateWithLifecycle()

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        AppUpdateManager.onInstallPermissionResult(context)
    }

    val packageInstallerConfirmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        // Final installation outcome is broadcast to AppUpdateManager's receiver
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

    val isDownloading = state.stage == AppUpdateStage.DOWNLOADING
    val isVerifying = state.stage == AppUpdateStage.VERIFYING
    val isInstalling = state.stage == AppUpdateStage.INSTALLING ||
        state.stage == AppUpdateStage.PENDING_USER_CONFIRMATION
    val isBusy = isDownloading || isVerifying || isInstalling

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = !isBusy
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("auto_update_launch_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                brush = Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        semantic.infoCyan
                                    )
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = "GymChal Update",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (state.stage) {
                                AppUpdateStage.DOWNLOADING -> "Downloading Update..."
                                AppUpdateStage.VERIFYING -> "Verifying Package..."
                                AppUpdateStage.PERMISSION_REQUIRED -> "Permission Needed"
                                AppUpdateStage.READY_TO_INSTALL -> "Ready to Install"
                                AppUpdateStage.INSTALLING,
                                AppUpdateStage.PENDING_USER_CONFIRMATION -> "Installing Update..."
                                else -> "GymChal Update Available"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val sizeText = if (release.apkSizeBytes > 0L) {
                            " • ${Formatter.formatShortFileSize(context, release.apkSizeBytes)}"
                        } else ""
                        Text(
                            text = "v${state.installedVersion} → v${release.version}$sizeText",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.alertCoralContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_update_warning_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = semantic.alertCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Install update or app will stop working.",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = semantic.alertCoral
                        )
                    }
                }

                if (release.highlights.isNotEmpty() && !isDownloading && !isVerifying) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "What's New in v${release.version}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        release.highlights.take(4).forEach { note ->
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
                                        .size(15.dp)
                                )
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isDownloading || isVerifying || isInstalling) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isDownloading && state.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { state.progressFraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                            )
                            val pct = (state.progressFraction * 100f).roundToInt()
                            val dl = Formatter.formatShortFileSize(context, state.bytesDownloaded)
                            val tot = Formatter.formatShortFileSize(context, state.totalBytes)
                            Text(
                                text = "$pct% • $dl of $tot",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                            )
                            Text(
                                text = state.statusMessage ?: "Working...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                state.verifiedApk?.let { verified ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.activeGreenContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = semantic.activeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Verified v${verified.versionName} (${verified.packageName})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "SHA-256: ${verified.computedSha256.take(16)}...",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = semantic.activeGreen
                                )
                            }
                        }
                    }
                }

                val alertMsg = state.errorMessage ?: if (state.stage == AppUpdateStage.PERMISSION_REQUIRED) {
                    "Enable \"Allow from this source\" so GymChal can install the verified update."
                } else null
                if (!alertMsg.isNullOrBlank()) {
                    val isError = !state.errorMessage.isNullOrBlank()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isError) semantic.alertCoralContainer else semantic.warningAmberContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = alertMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) semantic.alertCoral else semantic.warningAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        isDownloading -> {
                            OutlinedButton(
                                onClick = { AppUpdateManager.cancelDownload() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auto_update_cancel_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text("Cancel Download")
                            }
                        }

                        state.stage == AppUpdateStage.PERMISSION_REQUIRED -> {
                            Button(
                                onClick = {
                                    unknownSourcesLauncher.launch(
                                        AppUpdateManager.buildManageUnknownSourcesIntent(context)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auto_update_permission_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Allow App Installs")
                            }
                        }

                        state.verifiedApk != null -> {
                            Button(
                                onClick = { AppUpdateManager.downloadAndInstallUpdate(context) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auto_update_install_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Install Verified Update")
                            }
                        }

                        else -> {
                            Button(
                                onClick = { AppUpdateManager.downloadAndInstallUpdate(context) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auto_update_now_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Update Now (v${release.version})")
                            }
                        }
                    }

                    if (!isBusy) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("auto_update_later_button")
                            ) {
                                Text("Later")
                            }
                        }
                    }
                }
            }
        }
    }
}
