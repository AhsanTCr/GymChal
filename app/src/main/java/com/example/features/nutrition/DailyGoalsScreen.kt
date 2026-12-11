package com.example.features.nutrition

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.DataSourceType
import com.example.models.FoodLogHistoryItem
import com.example.models.HealthyFoodItem
import com.example.models.NutritionChartPeriod
import com.example.models.NutritionReminderSettings
import com.example.ui.components.CircularGoalRing
import com.example.ui.components.NutritionBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalGymSemanticColors

@Composable
fun DailyGoalsScreen(
    viewModel: NutritionGoalsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    var showReminderDialog by remember { mutableStateOf(false) }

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
            // Minimal Clear Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily Goals",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = { showReminderDialog = true },
                            modifier = Modifier.testTag("nutrition_reminders_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = "Reminders",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.small,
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

            // Dual Progress Rings: Meals & Protein
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularGoalRing(
                                progress = state.takenCount.toFloat() / state.dailyFoodTarget.coerceAtLeast(1),
                                centerTitle = "${state.takenCount}/${state.dailyFoodTarget}",
                                centerSubtitle = "meals",
                                ringColor = semantic.activeGreen,
                                size = 86.dp,
                                strokeWidth = 8.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Meals",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularGoalRing(
                                progress = state.loggedProteinGrams.toFloat() / state.proteinGoalGrams.coerceAtLeast(1),
                                centerTitle = "${state.loggedProteinGrams}g",
                                centerSubtitle = "/ ${state.proteinGoalGrams}g",
                                ringColor = semantic.infoCyan,
                                size = 86.dp,
                                strokeWidth = 8.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Protein",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${state.loggedCalories} kcal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Protein Trend Chart
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Protein Trend",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val trackedCount = state.chartPoints.count { it.source != DataSourceType.MISSING }
                            val avgGrams = if (trackedCount > 0) {
                                state.chartPoints
                                    .filter { it.source != DataSourceType.MISSING }
                                    .sumOf { it.proteinGrams } / trackedCount
                            } else 0
                            val summaryPillText = when (state.selectedPeriod) {
                                NutritionChartPeriod.DAILY -> "${state.loggedProteinGrams}g"
                                NutritionChartPeriod.WEEKLY -> "${avgGrams}g avg"
                                NutritionChartPeriod.MONTHLY -> "${avgGrams}g avg"
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = summaryPillText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NutritionChartPeriod.entries.forEach { period ->
                                FilterChip(
                                    selected = state.selectedPeriod == period,
                                    onClick = { viewModel.selectChartPeriod(period) },
                                    modifier = Modifier.testTag("chart_period_${period.name.lowercase()}"),
                                    label = { Text(period.label) }
                                )
                            }
                        }

                        NutritionBarChart(points = state.chartPoints)
                    }
                }
            }

            // Today's Foods Checklist
            item {
                SectionHeader(title = "Today's Foods")
            }

            items(state.foods, key = { it.id }) { food ->
                HealthyFoodRowCard(
                    food = food,
                    onIncrementServing = { viewModel.incrementServing(food.id) },
                    onDecrementServing = { viewModel.decrementServing(food.id) }
                )
            }

            // 7-Day Log History
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(title = "Last 7 Days")
            }

            items(state.logHistory, key = { it.id }) { history ->
                FoodHistoryRowCard(history = history)
            }
        }
    }

    if (showReminderDialog) {
        ReminderSettingsDialog(
            settings = state.reminderSettings,
            onDismiss = { showReminderDialog = false },
            onSave = { updated ->
                viewModel.updateReminderSettings(updated)
                showReminderDialog = false
            }
        )
    }
}

@Composable
private fun HealthyFoodRowCard(
    food: HealthyFoodItem,
    onIncrementServing: () -> Unit,
    onDecrementServing: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val active = food.servingsCount > 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("food_card_${food.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (active) semantic.activeGreen.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (active) semantic.activeGreenContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForFood(food.iconKey),
                        contentDescription = food.name,
                        tint = if (active) semantic.activeGreen
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = food.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${food.servingDescription} • ${food.proteinGrams}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Single Intuitive Servings Stepper
            Surface(
                shape = CircleShape,
                color = if (active) semantic.activeGreenContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(
                    1.dp,
                    if (active) semantic.activeGreen.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = onDecrementServing,
                        enabled = food.servingsCount > 0,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("food_dec_${food.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease ${food.name}",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = "${food.servingsCount}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (active) semantic.activeGreen else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = onIncrementServing,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("food_inc_${food.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add ${food.name}",
                            tint = if (active) semantic.activeGreen else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodHistoryRowCard(history: FoodLogHistoryItem) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = history.dateLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when (history.dataSource) {
                    DataSourceType.MISSING -> "No entries"
                    DataSourceType.ESTIMATED -> "~${history.proteinLoggedGrams}g"
                    DataSourceType.LOGGED -> "${history.proteinLoggedGrams}g / ${history.proteinGoalGrams}g"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReminderSettingsDialog(
    settings: NutritionReminderSettings,
    onDismiss: () -> Unit,
    onSave: (NutritionReminderSettings) -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminders") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReminderToggleRow(
                    title = "Morning (${draft.morningTime})",
                    checked = draft.morningFuelEnabled,
                    onCheckedChange = { draft = draft.copy(morningFuelEnabled = it) }
                )
                ReminderToggleRow(
                    title = "Post-Workout (${draft.postWorkoutTime})",
                    checked = draft.postWorkoutProteinEnabled,
                    onCheckedChange = { draft = draft.copy(postWorkoutProteinEnabled = it) }
                )
                ReminderToggleRow(
                    title = "Evening (${draft.eveningTime})",
                    checked = draft.eveningCheckInEnabled,
                    onCheckedChange = { draft = draft.copy(eveningCheckInEnabled = it) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReminderToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun iconForFood(key: String): ImageVector = when (key) {
    "eggs" -> Icons.Rounded.Egg
    "chicken", "fish" -> Icons.Rounded.SetMeal
    "milk", "yogurt", "shake" -> Icons.Rounded.LocalDrink
    "almonds", "oats" -> Icons.Rounded.Grain
    "fruits" -> Icons.Rounded.Spa
    "vegetables" -> Icons.Rounded.Eco
    else -> Icons.Rounded.Restaurant
}
