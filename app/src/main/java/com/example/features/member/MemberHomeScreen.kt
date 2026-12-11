package com.example.features.member

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.models.TodayAttendanceState
import com.example.ui.components.ApexPulseLogo
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage

@Composable
fun MemberHomeScreen(
    viewModel: HomeDashboardViewModel,
    onNavigateToQrAttendance: () -> Unit,
    onNavigateToMembership: () -> Unit = {},
    onNavigateToGoals: () -> Unit = {},
    onNavigateToLeaderboard: () -> Unit = {},
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToProfile: () -> Unit,
    updateState: AppUpdateManagerState? = null,
    onNavigateToAppUpdates: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current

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
                icon = Icons.Rounded.ErrorOutline,
                title = "Dashboard Unavailable",
                subtitle = state.errorMessage ?: "Try again."
            )
        }
        return
    }

    val checkedIn = state.todayAttendance == TodayAttendanceState.CHECKED_IN
    val isDark = semantic.isDark

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ApexPulseLogo(
                            size = 40.dp,
                            showText = false
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.greeting.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Home",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("home_announcements_bell"),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = onNavigateToAnnouncements
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = stringResource(R.string.cd_notifications),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            onClick = onNavigateToProfile,
                            modifier = Modifier.testTag("home_avatar_button")
                        ) {
                            MemberAvatar(
                                fullName = member.fullName,
                                avatarUri = member.avatarUri,
                                size = 40.dp,
                                borderColor = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }
        }

        // Clean Home Body: Optional Update / Broadcast + Main Check-In Hero + Club Announcements Widget ONLY
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val bannerState = updateState?.takeIf { state ->
                    !state.bannerDismissed &&
                        state.hasNewerRelease &&
                        state.stage in setOf(
                            AppUpdateStage.UPDATE_AVAILABLE,
                            AppUpdateStage.DOWNLOADING,
                            AppUpdateStage.VERIFYING,
                            AppUpdateStage.PERMISSION_REQUIRED,
                            AppUpdateStage.READY_TO_INSTALL,
                            AppUpdateStage.PENDING_USER_CONFIRMATION
                        )
                }
                if (bannerState != null) {
                    item {
                        val relVersion = bannerState.release?.version.orEmpty()
                        val bannerSubtitle = when (bannerState.stage) {
                            AppUpdateStage.DOWNLOADING ->
                                "Downloading v$relVersion (${(bannerState.progressFraction * 100).toInt()}%)"
                            AppUpdateStage.READY_TO_INSTALL,
                            AppUpdateStage.PENDING_USER_CONFIRMATION ->
                                "v$relVersion ready to install"
                            AppUpdateStage.PERMISSION_REQUIRED ->
                                "Allow install permission"
                            else ->
                                "Update to v$relVersion"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_app_update_banner"),
                            shape = RoundedCornerShape(18.dp),
                            color = semantic.infoCyanContainer,
                            border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.55f)),
                            onClick = onNavigateToAppUpdates
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = "GymChal Update",
                                    tint = semantic.infoCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "UPDATE AVAILABLE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.infoCyan
                                    )
                                    Text(
                                        text = bannerSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onDismissUpdateBanner,
                                    modifier = Modifier.testTag("home_dismiss_update_banner")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Urgent Club Broadcast (when pushed by Admin)
                state.latestBroadcast?.let { broadcast ->
                    item {
                        val accent = if (broadcast.isUrgent) semantic.alertCoral else semantic.infoCyan
                        val container = if (broadcast.isUrgent) semantic.alertCoralContainer else semantic.infoCyanContainer
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_club_broadcast_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = container,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "Club Broadcast",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = broadcast.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = broadcast.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Athletic Gym Check-In Hero Card
                item {
                    val heroGradient = if (isDark) {
                        listOf(Color(0xFF13203B), Color(0xFF172C4D))
                    } else {
                        listOf(Color(0xFFEAF2FF), Color(0xFFDCEBFF))
                    }
                    val heroBorder = if (isDark) Color(0xFF28416E) else Color(0xFFBED4FF)
                    val proteinRatio = (state.proteinLoggedGrams.toFloat() /
                        state.proteinGoalGrams.coerceAtLeast(1)).coerceIn(0f, 1f)

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.dp, heroBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(heroGradient))
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.90f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = semantic.warningAmber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${member.stats.currentStreakDays}D STREAK",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                MembershipStatusBadge(status = membership.status)
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            GymHeroDialEmblem(
                                checkedIn = checkedIn,
                                readinessProgress = if (checkedIn) 1f else proteinRatio.coerceAtLeast(0.12f),
                                isDark = isDark
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = if (checkedIn) "Checked In" else "Ready to Train",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${membership.planName} • ${membership.currentCycle.daysRemaining}d left",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.65f else 0.85f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HeroStatCell(
                                        label = "Streak",
                                        value = "${member.stats.currentStreakDays}d",
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(width = 1.dp, height = 24.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant)
                                    )
                                    HeroStatCell(
                                        label = "Workouts",
                                        value = "${member.stats.totalWorkouts}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(width = 1.dp, height = 24.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant)
                                    )
                                    HeroStatCell(
                                        label = "Protein",
                                        value = "${state.proteinLoggedGrams}g",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            val ctaColors = if (checkedIn) {
                                listOf(Color(0xFF16A34A), Color(0xFF0D9488))
                            } else {
                                listOf(Color(0xFF2563EB), Color(0xFF0EA5E9))
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .testTag("home_today_attendance_card"),
                                shape = CircleShape,
                                shadowElevation = 4.dp,
                                onClick = onNavigateToQrAttendance
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.horizontalGradient(ctaColors))
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (checkedIn) Icons.Rounded.CheckCircle else Icons.Rounded.QrCodeScanner,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (checkedIn) "ENTRANCE VERIFIED" else "CHECK IN",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Refreshed Club Announcements Widget ONLY
                item {
                    val ann = state.latestAnnouncement
                    val cardAccent = semantic.warningAmber
                    val border = if (isDark) Color(0xFF473A20) else Color(0xFFF0D9A3)
                    val arrowBg = if (isDark) Color(0xFF332914) else Color(0xFFFEF3C7)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("home_latest_announcement_card"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, border),
                        onClick = onNavigateToAnnouncements
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(Brush.linearGradient(listOf(Color(0xFF4F6BF6), Color(0xFFE59712)))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Campaign,
                                            contentDescription = "Club Announcements",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Club Announcements",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (ann != null) {
                                            Text(
                                                text = "${ann.category.label} • ${ann.dateLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cardAccent
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(arrowBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open Club Announcements",
                                        tint = cardAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (ann != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                Text(
                                    text = ann.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ann.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun GymHeroDialEmblem(
    checkedIn: Boolean,
    readinessProgress: Float,
    isDark: Boolean
) {
    val primaryAccent = if (checkedIn) {
        if (isDark) Color(0xFF34D399) else Color(0xFF16A34A)
    } else {
        if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    }
    val secondaryAccent = if (checkedIn) Color(0xFF2DD4BF) else Color(0xFF0EA5E9)
    val trackColor = if (isDark) Color(0xFF27395E) else Color(0xFFC8DCFF)

    Box(
        modifier = Modifier.size(112.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val dialRadius = size.minDimension * 0.46f

            val tickCount = 24
            for (i in 0 until tickCount) {
                val angleRad = Math.toRadians((i * (360.0 / tickCount)) - 90.0)
                val innerR = if (i % 6 == 0) dialRadius - 7.dp.toPx() else dialRadius - 4.dp.toPx()
                val start = Offset(
                    x = center.x + (innerR * kotlin.math.cos(angleRad)).toFloat(),
                    y = center.y + (innerR * kotlin.math.sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (dialRadius * kotlin.math.cos(angleRad)).toFloat(),
                    y = center.y + (dialRadius * kotlin.math.sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (i % 6 == 0) primaryAccent.copy(alpha = 0.55f) else trackColor,
                    start = start,
                    end = end,
                    strokeWidth = if (i % 6 == 0) 2.dp.toPx() else 1.2.dp.toPx()
                )
            }

            val arcInset = 13.dp.toPx()
            val arcSize = androidx.compose.ui.geometry.Size(
                width = size.width - arcInset * 2,
                height = size.height - arcInset * 2
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(primaryAccent, secondaryAccent, primaryAccent)),
                startAngle = -90f,
                sweepAngle = (readinessProgress.coerceIn(0.1f, 1f)) * 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, primaryAccent.copy(alpha = 0.45f)),
            shadowElevation = 3.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(primaryAccent, secondaryAccent))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (checkedIn) Icons.Rounded.VerifiedUser else Icons.Rounded.FitnessCenter,
                    contentDescription = if (checkedIn) "Checked In" else "Ready",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
