package com.example.features.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.notifications.NotificationPreferencesDialog
import com.example.features.notifications.NotificationsViewModel
import com.example.models.UpdateAvailabilityState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.components.MetricStatCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateStage
import kotlinx.coroutines.delay

@Composable
fun MemberProfileScreen(
    profileViewModel: ProfileViewModel,
    notificationsViewModel: NotificationsViewModel,
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onNavigateToMembership: () -> Unit,
    onNavigateToAppUpdates: () -> Unit,
    isAdminAuthorized: Boolean = false,
    onNavigateToAdminPreview: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by profileViewModel.uiState.collectAsStateWithLifecycle()
    val notifPrefs by notificationsViewModel.preferences.collectAsStateWithLifecycle()
    val notifStatus by notificationsViewModel.statusMessage.collectAsStateWithLifecycle()
    val updaterState by AppUpdateManager.state.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current

    var showNotificationDialog by remember { mutableStateOf(false) }
    var showAttendanceHistoryDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showProfileMenu by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let { profileViewModel.updateProfilePhoto(context, it.toString()) }
        }
    )

    LaunchedEffect(state.profileStatusMessage) {
        if (!state.profileStatusMessage.isNullOrBlank()) {
            delay(3000)
            profileViewModel.clearProfileMessage()
        }
    }

    val member = state.member
    val membership = state.membership

    if (state.isLoading && member == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (member == null || membership == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateView(
                icon = Icons.Rounded.FitnessCenter,
                title = "Profile Unavailable",
                subtitle = state.profileStatusMessage ?: "Try again."
            )
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Profile Hero Card with Three-Dots Action Menu
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            MemberAvatar(
                                fullName = member.fullName,
                                avatarUri = member.avatarUri,
                                size = 68.dp,
                                borderColor = MaterialTheme.colorScheme.primary
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = member.fullName,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RoleBadge(role = member.role)
                                    Text(
                                        text = member.memberCode,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { showProfileMenu = true },
                                    modifier = Modifier.testTag("profile_more_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Profile options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = showProfileMenu,
                                    onDismissRequest = { showProfileMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Change Photo") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                                        },
                                        onClick = {
                                            showProfileMenu = false
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.testTag("profile_menu_change_photo")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit Profile") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Edit, contentDescription = null)
                                        },
                                        onClick = {
                                            showProfileMenu = false
                                            showEditProfileDialog = true
                                        },
                                        modifier = Modifier.testTag("profile_menu_edit_details")
                                    )
                                    if (state.referralCode.isNotBlank()) {
                                        DropdownMenuItem(
                                            text = { Text("Copy Referral Code") },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                            },
                                            onClick = {
                                                showProfileMenu = false
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(
                                                    ClipData.newPlainText("GymChal Referral", state.referralCode)
                                                )
                                            },
                                            modifier = Modifier.testTag("profile_menu_copy_referral")
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = !state.profileStatusMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.infoCyanContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = state.profileStatusMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.infoCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { profileViewModel.clearProfileMessage() },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("profile_status_dismiss_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss",
                                            tint = semantic.infoCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        ProfileInfoRow(icon = Icons.Rounded.Phone, value = member.phone)
                        ProfileInfoRow(icon = Icons.Rounded.Email, value = member.email)
                        ProfileInfoRow(icon = Icons.Rounded.FitnessCenter, value = member.fitnessGoal)
                        if (state.referralCode.isNotBlank()) {
                            ProfileInfoRow(
                                icon = Icons.Rounded.CardGiftcard,
                                value = "${state.referralCode} • ${member.stats.referralsCount} referrals"
                            )
                        }
                    }
                }
            }

            // 2. Membership Information Summary Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_membership_card"),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    onClick = onNavigateToMembership
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardMembership,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = membership.planName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Renews ${membership.nextRenewalDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MembershipStatusBadge(status = membership.status)
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open My Membership",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Personal Statistics Grid
            item {
                SectionHeader(title = "Personal Statistics")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            label = "Active Streak",
                            value = "${member.stats.currentStreakDays}d",
                            caption = "Best: ${member.stats.longestStreakDays}d",
                            icon = Icons.Rounded.LocalFireDepartment,
                            accentColor = semantic.warningAmber,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = "Total Workouts",
                            value = "${member.stats.totalWorkouts}",
                            caption = "${member.stats.monthlyWorkouts} this month",
                            icon = Icons.Rounded.FitnessCenter,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            label = "Club Rank",
                            value = if (member.stats.leaderboardRank > 0) "#${member.stats.leaderboardRank}" else "--",
                            caption = "Of ${member.stats.totalGymMembers}",
                            icon = Icons.Rounded.EmojiEvents,
                            accentColor = semantic.infoCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = "Weekly Target",
                            value = "${member.stats.weeklyTargetMetWeeks} wks",
                            caption = "${member.stats.referralsCount} referrals",
                            icon = Icons.Rounded.CalendarToday,
                            accentColor = semantic.activeGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Theme Settings (Light / Dark / System)
            item {
                SectionHeader(title = "Appearance")
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = currentThemeMode == mode,
                                    onClick = { onChangeThemeMode(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_chip_${mode.name.lowercase()}"),
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Attendance History, Notification Preferences & Admin Console
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        ProfileActionRow(
                            icon = Icons.Rounded.History,
                            title = "Attendance History",
                            subtitle = "${state.attendanceHistory.size} check-ins",
                            accentColor = MaterialTheme.colorScheme.primary,
                            testTag = "profile_attendance_history_row",
                            onClick = { showAttendanceHistoryDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ProfileActionRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Notifications",
                            subtitle = "Reminders & alerts",
                            accentColor = semantic.infoCyan,
                            testTag = "profile_notifications_row",
                            onClick = {
                                notificationsViewModel.clearStatusMessage()
                                showNotificationDialog = true
                            }
                        )
                        if (isAdminAuthorized) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ProfileActionRow(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = "Admin Console",
                                subtitle = "Club operations",
                                accentColor = semantic.warningAmber,
                                testTag = "profile_admin_preview_row",
                                onClick = onNavigateToAdminPreview
                            )
                        }
                    }
                }
            }

            // 6. Single Inline Update Button (No Separate Screen)
            item {
                val hasNewer = updaterState.hasNewerRelease && updaterState.hasDownloadableApk
                val updateLabel = when (updaterState.stage) {
                    AppUpdateStage.CHECKING -> "Checking..."
                    AppUpdateStage.DOWNLOADING -> "Downloading ${(updaterState.progressFraction * 100).toInt()}%"
                    AppUpdateStage.VERIFYING -> "Verifying..."
                    AppUpdateStage.READY_TO_INSTALL,
                    AppUpdateStage.PENDING_USER_CONFIRMATION -> "Install v${state.updateInfo.latestVersion}"
                    AppUpdateStage.PERMISSION_REQUIRED -> "Allow Install (v${state.updateInfo.latestVersion})"
                    AppUpdateStage.INSTALLING -> "Installing..."
                    else -> if (hasNewer || state.updateInfo.availabilityState == UpdateAvailabilityState.UPDATE_AVAILABLE) {
                        "Update to v${state.updateInfo.latestVersion}"
                    } else {
                        "Check for Updates (v${state.updateInfo.installedVersion})"
                    }
                }
                val isHighlighted = hasNewer || state.updateInfo.availabilityState != UpdateAvailabilityState.UP_TO_DATE
                Button(
                    onClick = onNavigateToAppUpdates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_inline_update_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isHighlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = updateLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            // 7. Logout Option
            item {
                OutlinedButton(
                    onClick = onLogout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_logout_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Log out",
                        tint = semantic.alertCoral
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Log Out",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.alertCoral
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showNotificationDialog) {
        NotificationPreferencesDialog(
            preferences = notifPrefs,
            statusMessage = notifStatus,
            onUpdate = notificationsViewModel::updatePreferences,
            onSendTestReminder = { notificationsViewModel.sendTestReminder(context) },
            onDismiss = { showNotificationDialog = false }
        )
    }

    if (showAttendanceHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showAttendanceHistoryDialog = false },
            title = { Text("Attendance History") },
            text = {
                if (state.attendanceHistory.isEmpty()) {
                    Text(
                        text = "No check-ins yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.attendanceHistory.take(8).forEach { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = rec.dateLabel, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = rec.checkInTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAttendanceHistoryDialog = false }) { Text("Close") }
            }
        )
    }

    if (showEditProfileDialog) {
        var draftName by remember(member.fullName) { mutableStateOf(member.fullName) }
        var draftPhone by remember(member.phone) {
            mutableStateOf(if (member.phone == "Not added") "" else member.phone)
        }
        var draftGoal by remember(member.fitnessGoal) { mutableStateOf(member.fitnessGoal) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )
                    OutlinedTextField(
                        value = draftPhone,
                        onValueChange = { draftPhone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_phone_input")
                    )
                    OutlinedTextField(
                        value = draftGoal,
                        onValueChange = { draftGoal = it },
                        label = { Text("Goal") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_goal_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        profileViewModel.updateProfileDetails(draftName, draftPhone, draftGoal)
                        showEditProfileDialog = false
                    },
                    modifier = Modifier.testTag("edit_profile_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        color = Color.Transparent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
