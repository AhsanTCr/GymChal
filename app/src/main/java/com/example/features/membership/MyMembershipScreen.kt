package com.example.features.membership

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.MembershipStatus
import com.example.ui.components.ApexSubScreenTopBar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.components.PrimaryAthleticButton
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.DateTimeUtils
import kotlinx.coroutines.delay

private enum class DatePickStep {
    NONE,
    START_DATE,
    RENEWAL_DATE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyMembershipScreen(
    viewModel: MembershipViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val overview = state.overview
    val semantic = LocalGymSemanticColors.current

    var datePickStep by remember { mutableStateOf(DatePickStep.NONE) }
    var pendingStartMillis by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(state.submissionMessage) {
        if (!state.submissionMessage.isNullOrBlank()) {
            delay(2500)
            viewModel.clearMessage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            ApexSubScreenTopBar(
                title = "My Membership",
                subtitle = null,
                onBackClick = onNavigateBack
            )

            if (state.isLoading && overview == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (overview == null) {
                Box(modifier = Modifier.padding(24.dp)) {
                    EmptyStateView(
                        icon = Icons.Rounded.CreditCard,
                        title = "Membership Unavailable",
                        subtitle = state.errorMessage ?: "Try again."
                    )
                }
            } else {
                val isPaid = overview.status == MembershipStatus.ACTIVE
                val accent = when (overview.status) {
                    MembershipStatus.ACTIVE -> semantic.activeGreen
                    MembershipStatus.EXPIRING_SOON -> semantic.warningAmber
                    MembershipStatus.EXPIRED, MembershipStatus.PAYMENT_OVERDUE -> semantic.alertCoral
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Single Clean Membership Pass Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("membership_pass_card"),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(accent.copy(alpha = 0.14f), MaterialTheme.colorScheme.surface)
                                        )
                                    )
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = overview.planName,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = overview.monthlyFeeFormatted,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    MembershipStatusBadge(status = overview.status)
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                MembershipDetailRow("Start Date", overview.membershipStartDate)
                                MembershipDetailRow("Cycle", overview.currentCycle.cycleLabel)
                                MembershipDetailRow("Renewal Date", overview.nextRenewalDate)

                                Spacer(modifier = Modifier.height(2.dp))

                                OutlinedButton(
                                    onClick = {
                                        pendingStartMillis = DateTimeUtils.parseShortDateToUtcPickerMillis(
                                            overview.membershipStartDate
                                        )
                                        datePickStep = DatePickStep.START_DATE
                                    },
                                    enabled = !state.isSubmittingPayment,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("membership_edit_dates_button"),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditCalendar,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Edit Dates")
                                }
                            }
                        }

                        AnimatedVisibility(visible = !state.submissionMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.activeGreenContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = semantic.activeGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = state.submissionMessage.orEmpty(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = semantic.activeGreen
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.alertCoralContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.alertCoral,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Bottom Paid Action Button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp, bottom = 8.dp)
                    ) {
                        if (isPaid) {
                            Button(
                                onClick = { viewModel.markMembershipPaid() },
                                enabled = !state.isSubmittingPayment,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("membership_paid_button"),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.activeGreen,
                                    contentColor = MaterialTheme.colorScheme.background
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Paid",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            PrimaryAthleticButton(
                                text = "Paid",
                                icon = Icons.Rounded.CheckCircle,
                                enabled = !state.isSubmittingPayment,
                                testTag = "membership_paid_button",
                                onClick = { viewModel.markMembershipPaid() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (datePickStep == DatePickStep.START_DATE) {
        val startPickerState = rememberDatePickerState(
            initialSelectedDateMillis = pendingStartMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { datePickStep = DatePickStep.NONE },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenStart = startPickerState.selectedDateMillis ?: System.currentTimeMillis()
                        pendingStartMillis = chosenStart
                        datePickStep = DatePickStep.RENEWAL_DATE
                    },
                    modifier = Modifier.testTag("membership_start_date_next")
                ) {
                    Text("Next: Renewal Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickStep = DatePickStep.NONE }) {
                    Text("Cancel")
                }
            }
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Start Date",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                DatePicker(state = startPickerState)
            }
        }
    } else if (datePickStep == DatePickStep.RENEWAL_DATE) {
        val baseStart = pendingStartMillis ?: System.currentTimeMillis()
        val defaultRenewal = DateTimeUtils.addOneMonthUtcMillis(baseStart)
        val renewalPickerState = rememberDatePickerState(
            initialSelectedDateMillis = defaultRenewal
        )
        DatePickerDialog(
            onDismissRequest = { datePickStep = DatePickStep.NONE },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenRenewal = renewalPickerState.selectedDateMillis ?: defaultRenewal
                        datePickStep = DatePickStep.NONE
                        viewModel.updateMembershipDates(
                            startDateUtcMillis = baseStart,
                            renewalDateUtcMillis = chosenRenewal
                        )
                    },
                    modifier = Modifier.testTag("membership_renewal_date_save")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickStep = DatePickStep.NONE }) {
                    Text("Cancel")
                }
            }
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Renewal Date",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                DatePicker(state = renewalPickerState)
            }
        }
    }
}

@Composable
private fun MembershipDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
