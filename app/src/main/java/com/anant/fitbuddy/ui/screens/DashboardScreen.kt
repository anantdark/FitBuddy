package com.anant.fitbuddy.ui.screens

import com.anant.fitbuddy.R

import androidx.compose.ui.res.stringResource

import com.anant.fitbuddy.util.formatMacro
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.anant.fitbuddy.ui.components.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import com.anant.fitbuddy.ui.components.FestiveMacroMeter
import com.anant.fitbuddy.ui.components.festiveSnowCap
import com.anant.fitbuddy.ui.theme.appShape
import com.anant.fitbuddy.ui.theme.isChristmasStyle
import com.anant.fitbuddy.ui.theme.isMakoStyle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.data.database.ExerciseLog
import com.anant.fitbuddy.data.database.FoodLog
import com.anant.fitbuddy.data.database.WaterDrinkKind
import com.anant.fitbuddy.data.database.WaterLog
import com.anant.fitbuddy.data.settings.AppDashboardLayout
import com.anant.fitbuddy.data.settings.AppSettings
import com.anant.fitbuddy.ui.components.CalorieRing
import com.anant.fitbuddy.ui.components.DashboardWaterSection
import com.anant.fitbuddy.ui.components.MacroCarbsColor
import com.anant.fitbuddy.ui.components.MacroFatsColor
import com.anant.fitbuddy.ui.components.MacroProteinColor
import com.anant.fitbuddy.ui.components.PressableCard
import com.anant.fitbuddy.ui.components.EditWaterLogDialog
import com.anant.fitbuddy.ui.components.QuickAddAmountDialog
import com.anant.fitbuddy.ui.components.VerticalWaterSidePanel
import com.anant.fitbuddy.ui.components.WaterQuickAddRow
import com.anant.fitbuddy.ui.components.WeekDayMacroBar
import com.anant.fitbuddy.ui.components.WeekMacroBarChart
import com.anant.fitbuddy.ui.components.drinkKindAccent
import com.anant.fitbuddy.ui.components.drinkKindIcon
import com.anant.fitbuddy.ui.components.drinkKindLabel
import com.anant.fitbuddy.ui.components.pressable
import com.anant.fitbuddy.ui.loading.LoadingAnimationHost
import com.anant.fitbuddy.ui.loading.LoadingAnimationSlot
import com.anant.fitbuddy.ui.util.LogItemIcons
import com.anant.fitbuddy.ui.viewmodel.DashboardUiState
import com.anant.fitbuddy.ui.viewmodel.DayLogSnapshot
import com.anant.fitbuddy.util.DateUtils
import com.anant.fitbuddy.util.LocalUnitSystem
import com.anant.fitbuddy.util.WaterFormat
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.HorizontalDivider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Macro accent colors shared with the stacked bar chart legend.
private val ProteinColor = MacroProteinColor
private val CarbsColor = MacroCarbsColor
private val FatsColor = MacroFatsColor

/** Space under the last log row so calories clear the Scaffold +Log FAB. */
private val LogFabClearance = 80.dp

@androidx.compose.runtime.Immutable
private data class LogRowItem(
    val title: String,
    val subtitle: String,
    val calories: Int,
    val timestamp: Long,
    val isFood: Boolean,
    val iconTopic: String? = null,
    val foodLog: FoodLog? = null,
    val exerciseLog: ExerciseLog? = null,
    val waterLog: WaterLog? = null,
) {
    val isWater: Boolean get() = waterLog != null
}

/**
 * Home dashboard: calorie ring + macros + today's log.
 * [AppDashboardLayout.EXTENDED] is the classic stacked layout (default);
 * [AppDashboardLayout.COMPACT] combines ring + macros in one denser hero.
 * Tapping the header card opens [WeekHistoryScreen] (press scale + ripple).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardHomeScreen(
    realToday: String,
    weekSnapshots: Map<String, DayLogSnapshot>,
    profileState: DashboardUiState,
    isAnalyzing: Boolean,
    analyzingModel: String? = null,
    animationChoice: String = AppSettings.LOADING_ANIM_RANDOM,
    dashboardLayout: AppDashboardLayout = AppDashboardLayout.EXTENDED,
    waterTrackingEnabled: Boolean = false,
    waterConsumedMl: Int = 0,
    waterGoalMl: Int = AppSettings.DEFAULT_WATER_GOAL_ML,
    waterQuickAddMl: (WaterDrinkKind) -> Int = { it.defaultMl },
    waterLogs: List<WaterLog> = emptyList(),
    onAddWater: (WaterDrinkKind) -> Unit = {},
    onChangeWaterQuickAdd: (WaterDrinkKind, Int) -> Unit = { _, _ -> },
    onDeleteWater: (WaterLog) -> Unit = {},
    onEditWater: (WaterLog, Int) -> Unit = { _, _ -> },
    onOpenWeekHistory: () -> Unit,
    onEditFood: (FoodLog) -> Unit,
    onDeleteFood: (FoodLog) -> Unit,
    onCloneFood: (FoodLog) -> Unit,
    onViewExercise: (ExerciseLog) -> Unit,
    onDeleteExercise: (ExerciseLog) -> Unit,
    onCloneExercise: (ExerciseLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val compact = dashboardLayout == AppDashboardLayout.COMPACT
    val snap = weekSnapshots[realToday] ?: DayLogSnapshot()
    val todayState = profileState.copy(
        consumedCalories = snap.consumedCalories,
        burnedCalories = snap.burnedCalories,
        consumedProtein = snap.consumedProtein,
        consumedCarbs = snap.consumedCarbs,
        consumedFats = snap.consumedFats
    )
    val logItems = rememberCombinedLogs(
        foodLogs = snap.foodLogs,
        exerciseLogs = snap.exerciseLogs,
        waterLogs = if (waterTrackingEnabled) waterLogs else emptyList(),
    )
    var actionItem by remember { mutableStateOf<LogRowItem?>(null) }
    var editWaterLog by remember { mutableStateOf<WaterLog?>(null) }
    var editQuickAddKind by remember { mutableStateOf<WaterDrinkKind?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // Extra bottom inset so the last log calories clear the +Log FAB and stay scrollable.
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = 16.dp + LogFabClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            if (compact) {
                CompactCalorieHeaderCard(
                    state = todayState,
                    onClick = onOpenWeekHistory,
                    waterTrackingEnabled = waterTrackingEnabled,
                    waterConsumedMl = waterConsumedMl,
                    waterGoalMl = waterGoalMl,
                    waterQuickAddMl = waterQuickAddMl,
                    waterLogs = waterLogs,
                    onAddWater = onAddWater,
                    onChangeWaterQuickAdd = onChangeWaterQuickAdd,
                )
            } else {
                ExtendedCalorieHeaderCard(
                    state = todayState,
                    onClick = onOpenWeekHistory,
                    waterTrackingEnabled = waterTrackingEnabled,
                    waterConsumedMl = waterConsumedMl,
                    waterGoalMl = waterGoalMl,
                    waterQuickAddMl = waterQuickAddMl,
                    waterLogs = waterLogs,
                    onAddWater = onAddWater,
                    onLongPressQuickAdd = { editQuickAddKind = it },
                )
            }
        }

        if (isAnalyzing) {
            item {
                LoadingAnimationHost(
                    slot = LoadingAnimationSlot.ANALYZING,
                    animationChoice = animationChoice,
                    label = analyzingModel
                )
            }
        }

        if (!compact) {
            item { MacroRow(todayState) }
        }

        item {
            Text(
                text = stringResource(R.string.dashboard_today_s_log),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (logItems.isEmpty()) {
            item { EmptyLogState() }
        } else {
            items(
                logItems,
                key = {
                    when {
                        it.waterLog != null -> "w-${it.waterLog.id}"
                        it.foodLog != null -> "f-${it.foodLog.id}"
                        it.exerciseLog != null -> "e-${it.exerciseLog.id}"
                        else -> "${it.isFood}-${it.timestamp}-${it.title}"
                    }
                }
            ) { item ->
                LogRow(item, onClick = { actionItem = item })
            }
        }
    }

    actionItem?.let { item ->
        LogActionSheet(
            item = item,
            showClone = !item.isWater,
            onEdit = {
                when {
                    item.isWater -> item.waterLog?.let { editWaterLog = it }
                    else -> item.foodLog?.let(onEditFood)
                }
            },
            onViewExercise = { item.exerciseLog?.let(onViewExercise) },
            onClone = {
                if (item.isFood) item.foodLog?.let(onCloneFood)
                else item.exerciseLog?.let(onCloneExercise)
            },
            onDelete = {
                when {
                    item.isWater -> item.waterLog?.let(onDeleteWater)
                    item.isFood -> item.foodLog?.let(onDeleteFood)
                    else -> item.exerciseLog?.let(onDeleteExercise)
                }
            },
            onDismiss = { actionItem = null }
        )
    }

    editWaterLog?.let { log ->
        EditWaterLogDialog(
            log = log,
            onDismiss = { editWaterLog = null },
            onConfirm = { ml ->
                onEditWater(log, ml)
                editWaterLog = null
            },
        )
    }

    editQuickAddKind?.let { kind ->
        QuickAddAmountDialog(
            kind = kind,
            initialMl = waterQuickAddMl(kind),
            onDismiss = { editQuickAddKind = null },
            onConfirm = { ml ->
                onChangeWaterQuickAdd(kind, ml)
                editQuickAddKind = null
            },
        )
    }
}

@Composable
private fun ExtendedCalorieHeaderCard(
    state: DashboardUiState,
    onClick: () -> Unit,
    waterTrackingEnabled: Boolean = false,
    waterConsumedMl: Int = 0,
    waterGoalMl: Int = AppSettings.DEFAULT_WATER_GOAL_ML,
    waterQuickAddMl: (WaterDrinkKind) -> Int = { it.defaultMl },
    waterLogs: List<WaterLog> = emptyList(),
    onAddWater: (WaterDrinkKind) -> Unit = {},
    onLongPressQuickAdd: (WaterDrinkKind) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PressableCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            elevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (state.isOverTarget) {
                            stringResource(R.string.dashboard_over_target)
                        } else {
                            stringResource(R.string.dashboard_calories_remaining)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    CalorieRing(
                        progress = state.calorieProgress,
                        centerText = state.remainingCalories.toString(),
                        subText = stringResource(R.string.dashboard_kcal_left),
                        modifier = Modifier.size(if (waterTrackingEnabled) 180.dp else 200.dp),
                        remainingKcal = state.remainingCalories,
                        progressColor = if (state.isOverTarget) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HeaderStat(stringResource(R.string.dashboard_eaten_2), state.consumedCalories)
                        HeaderStat(stringResource(R.string.dashboard_exercise), state.burnedCalories)
                        HeaderStat(stringResource(R.string.dashboard_target), state.targetCalories)
                    }
                }
                if (waterTrackingEnabled) {
                    // Match ring + labels + stats so the meter spans the full calorie column.
                    VerticalWaterSidePanel(
                        consumedMl = waterConsumedMl,
                        goalMl = waterGoalMl,
                        waterLogs = waterLogs,
                        modifier = Modifier
                            .width(52.dp)
                            .height(268.dp),
                    )
                }
            }
        }
        if (waterTrackingEnabled) {
            WaterQuickAddRow(
                quickAddMl = waterQuickAddMl,
                onQuickAdd = onAddWater,
                onLongPress = onLongPressQuickAdd,
            )
        }
    }
}

@Composable
private fun CompactCalorieHeaderCard(
    state: DashboardUiState,
    onClick: () -> Unit,
    waterTrackingEnabled: Boolean = false,
    waterConsumedMl: Int = 0,
    waterGoalMl: Int = AppSettings.DEFAULT_WATER_GOAL_ML,
    waterQuickAddMl: (WaterDrinkKind) -> Int = { it.defaultMl },
    waterLogs: List<WaterLog> = emptyList(),
    onAddWater: (WaterDrinkKind) -> Unit = {},
    onChangeWaterQuickAdd: (WaterDrinkKind, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    PressableCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CalorieRing(
                    progress = state.calorieProgress,
                    centerText = state.remainingCalories.toString(),
                    subText = stringResource(R.string.dashboard_kcal_left),
                    topText = if (state.isOverTarget) {
                        stringResource(R.string.dashboard_over_target)
                    } else {
                        null
                    },
                    modifier = Modifier.size(148.dp),
                    strokeWidth = 28f,
                    remainingKcal = state.remainingCalories,
                    progressColor = if (state.isOverTarget) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InlineMacroBar(
                        label = stringResource(R.string.dashboard_protein),
                        consumed = state.consumedProtein,
                        target = state.targetProtein,
                        color = ProteinColor,
                    )
                    InlineMacroBar(
                        label = stringResource(R.string.dashboard_carbs),
                        consumed = state.consumedCarbs,
                        target = state.targetCarbs,
                        color = CarbsColor,
                    )
                    InlineMacroBar(
                        label = stringResource(R.string.dashboard_fats),
                        consumed = state.consumedFats,
                        target = state.targetFats,
                        color = FatsColor,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                HeaderStat(stringResource(R.string.dashboard_eaten_2), state.consumedCalories)
                HeaderStat(stringResource(R.string.dashboard_exercise), state.burnedCalories)
                HeaderStat(stringResource(R.string.dashboard_target), state.targetCalories)
            }
            if (waterTrackingEnabled) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(12.dp))
                DashboardWaterSection(
                    consumedMl = waterConsumedMl,
                    goalMl = waterGoalMl,
                    quickAddMl = waterQuickAddMl,
                    onQuickAdd = onAddWater,
                    onChangeQuickAdd = onChangeWaterQuickAdd,
                    waterLogs = waterLogs,
                )
            }
        }
    }
}

@Composable
private fun InlineMacroBar(
    label: String,
    consumed: Double,
    target: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val progress = if (target <= 0) 0f else (consumed.toFloat() / target).coerceIn(0f, 1f)
    val barCap = if (isMakoStyle()) StrokeCap.Butt else StrokeCap.Round
    val festive = isChristmasStyle()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (festive) MacroOrnament(color)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${consumed.formatMacro()}/${target}g",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(4.dp))
        if (festive) {
            FestiveMacroMeter(progress = progress, color = color)
        } else {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(appShape(3.dp)),
                color = color,
                trackColor = color.copy(alpha = 0.2f),
                strokeCap = barCap,
            )
        }
    }
}

@Composable
private fun MacroRow(state: DashboardUiState) {
    // Single flipped label — only one card can be flipped at a time.
    // Tapping the same card again flips it back.
    var flippedLabel by remember { mutableStateOf<String?>(null) }

    val proteinLabel = stringResource(R.string.dashboard_protein)
    val carbsLabel = stringResource(R.string.dashboard_carbs)
    val fatsLabel = stringResource(R.string.dashboard_fats)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val festive = isChristmasStyle()
        MacroCard(
            label = proteinLabel,
            remaining = state.remainingProtein,
            consumed = state.consumedProtein,
            target = state.targetProtein,
            color = ProteinColor,
            isFlipped = flippedLabel == proteinLabel,
            onTap = { flippedLabel = if (flippedLabel == proteinLabel) null else proteinLabel },
            modifier = Modifier.weight(1f)
        )
        MacroCard(
            label = carbsLabel,
            remaining = state.remainingCarbs,
            consumed = state.consumedCarbs,
            target = state.targetCarbs,
            color = CarbsColor,
            isFlipped = flippedLabel == carbsLabel,
            onTap = { flippedLabel = if (flippedLabel == carbsLabel) null else carbsLabel },
            modifier = Modifier.weight(1f)
        )
        MacroCard(
            label = fatsLabel,
            remaining = state.remainingFats,
            consumed = state.consumedFats,
            target = state.targetFats,
            color = FatsColor,
            isFlipped = flippedLabel == fatsLabel,
            onTap = { flippedLabel = if (flippedLabel == fatsLabel) null else fatsLabel },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MacroCard(
    label: String,
    remaining: Double,
    consumed: Double,
    target: Int,
    color: Color,
    isFlipped: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val festive = isChristmasStyle()
    val progress = if (target <= 0) 0f else (consumed.toFloat() / target).coerceIn(0f, 1f)
    val barCap = if (isMakoStyle()) StrokeCap.Butt else StrokeCap.Round

    // Animate Y-rotation: 0° = front, 180° = back
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "macro-flip-$label"
    )

    // When rotation passes 90° we show the back face (with horizontal mirror correction)
    val showBack = rotation > 90f

    Card(
        modifier = modifier
            .festiveSnowCap(enabled = festive, depth = 7.dp, taper = 10.dp, shape = MaterialTheme.shapes.medium)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density   // perspective depth
            },
        colors = CardDefaults.cardColors(
            containerColor = when {
                showBack -> color.copy(alpha = 0.15f)
                festive -> color.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = onTap
    ) {
        if (!showBack) {
            // ── FRONT: remaining + progress bar ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${remaining.formatMacro()}g",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.dashboard_left),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                MacroMeter(festive = festive, progress = progress, color = color, barCap = barCap)
            }
        } else {
            // ── BACK: consumed amount (mirror the X axis so text reads correctly) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { rotationY = 180f }   // un-mirror text
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = color
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${consumed.formatMacro()}g",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    text = stringResource(R.string.dashboard_eaten),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                MacroMeter(festive = festive, progress = progress, color = color, barCap = barCap)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.dashboard_g, target.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MacroMeter(festive: Boolean, progress: Float, color: Color, barCap: StrokeCap) {
    if (festive) {
        FestiveMacroMeter(progress = progress, color = color, modifier = Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(appShape(3.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.2f),
            strokeCap = barCap,
        )
    }
}

/** A hanging bauble in the macro colour. */
@Composable
private fun MacroOrnament(color: Color) {
    Canvas(Modifier.size(12.dp)) {
        drawCircle(color.copy(alpha = 0.22f), size.minDimension * 0.46f, center)
        drawCircle(color, size.minDimension * 0.34f, center)
        drawCircle(
            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f),
            size.minDimension * 0.1f,
            center + androidx.compose.ui.geometry.Offset(-size.minDimension * 0.1f, -size.minDimension * 0.1f),
        )
    }
}

/** Week history: stacked calorie bars (P/C/F) + selected day's log entries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekHistoryScreen(
    weekDates: List<String>,
    selectedDate: String,
    realToday: String,
    weekSnapshots: Map<String, DayLogSnapshot>,
    profileState: DashboardUiState,
    isAnalyzing: Boolean,
    analyzingModel: String? = null,
    animationChoice: String = AppSettings.LOADING_ANIM_RANDOM,
    onSelectDate: (String) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onEditFood: (FoodLog) -> Unit,
    onDeleteFood: (FoodLog) -> Unit,
    onCloneFood: (FoodLog) -> Unit,
    onViewExercise: (ExerciseLog) -> Unit,
    onDeleteExercise: (ExerciseLog) -> Unit,
    onCloneExercise: (ExerciseLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val dates = weekDates.ifEmpty { DateUtils.rollingWeekDates(realToday) }
    val selectedIndex = dates.indexOf(selectedDate).coerceAtLeast(0)
    val snap = weekSnapshots[selectedDate] ?: DayLogSnapshot()
    val logItems = rememberCombinedLogs(snap.foodLogs, snap.exerciseLogs)
    var actionItem by remember(selectedDate) { mutableStateOf<LogRowItem?>(null) }

    val isCurrentWeek = dates.lastOrNull() == realToday
    val thisWeekLabel = stringResource(R.string.dashboard_week)
    val weekLabel = remember(dates, isCurrentWeek, thisWeekLabel) {
        if (isCurrentWeek) thisWeekLabel else DateUtils.weekRangeLabel(dates)
    }
    val canGoNextWeek = dates.lastOrNull() != null && dates.last() < realToday

    val barDays = remember(dates, weekSnapshots) {
        dates.map { date ->
            val day = weekSnapshots[date] ?: DayLogSnapshot()
            WeekDayMacroBar(
                date = date,
                weekdayLabel = DateUtils.shortWeekday(date).take(3),
                calories = day.consumedCalories,
                proteinG = day.consumedProtein,
                carbsG = day.consumedCarbs,
                fatsG = day.consumedFats
            )
        }
    }

    val dayLabel = DateUtils.dayTitle(selectedDate, realToday)
    val logTitle = when (dayLabel) {
        "Today" -> stringResource(R.string.dashboard_today_s_log)
        "Yesterday" -> stringResource(R.string.dashboard_yesterday_s_log)
        else -> stringResource(R.string.dashboard_log, dayLabel)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = 16.dp + LogFabClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            WeekRangeNavigator(
                label = weekLabel,
                rangeSubtitle = if (isCurrentWeek) DateUtils.weekRangeLabel(dates) else null,
                canGoPrev = true,
                canGoNext = canGoNextWeek,
                onPrev = { onShiftWeek(-1) },
                onNext = { onShiftWeek(1) }
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isCurrentWeek) {
                            stringResource(R.string.dashboard_calories_week)
                        } else {
                            stringResource(R.string.dashboard_calories, weekLabel)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.dashboard_tap_a_bar_for_macros_selects),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    WeekMacroLegend()
                    Spacer(Modifier.height(8.dp))
                    WeekMacroBarChart(
                        days = barDays,
                        selectedDate = selectedDate,
                        onSelectDate = onSelectDate,
                        proteinColor = ProteinColor,
                        carbsColor = CarbsColor,
                        fatsColor = FatsColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                }
            }
        }

        item {
            WeekDateNavigator(
                date = selectedDate,
                canGoPrev = selectedIndex > 0,
                canGoNext = selectedIndex < dates.lastIndex,
                onPrev = { dates.getOrNull(selectedIndex - 1)?.let(onSelectDate) },
                onNext = { dates.getOrNull(selectedIndex + 1)?.let(onSelectDate) }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                HeaderStat(stringResource(R.string.dashboard_eaten_2), snap.consumedCalories)
                HeaderStat(stringResource(R.string.dashboard_burned), snap.burnedCalories)
                HeaderStat(stringResource(R.string.dashboard_target), profileState.targetCalories)
            }
        }

        if (isAnalyzing) {
            item {
                LoadingAnimationHost(
                    slot = LoadingAnimationSlot.ANALYZING,
                    animationChoice = animationChoice,
                    label = analyzingModel
                )
            }
        }

        item {
            Text(
                text = logTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (logItems.isEmpty()) {
            item { EmptyLogState() }
        } else {
            items(
                logItems,
                key = { "${it.isFood}-${it.timestamp}-${it.title}-${it.foodLog?.id}-${it.exerciseLog?.id}" }
            ) { item ->
                LogRow(item, onClick = { actionItem = item })
            }
        }
    }

    actionItem?.let { item ->
        LogActionSheet(
            item = item,
            showClone = true,
            onEdit = { item.foodLog?.let(onEditFood) },
            onViewExercise = { item.exerciseLog?.let(onViewExercise) },
            onClone = {
                if (item.isFood) item.foodLog?.let(onCloneFood)
                else item.exerciseLog?.let(onCloneExercise)
            },
            onDelete = {
                if (item.isFood) item.foodLog?.let(onDeleteFood)
                else item.exerciseLog?.let(onDeleteExercise)
            },
            onDismiss = { actionItem = null }
        )
    }
}

@Composable
private fun WeekMacroLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LegendDot(stringResource(R.string.dashboard_protein), ProteinColor)
        LegendDot(stringResource(R.string.dashboard_carbs), CarbsColor)
        LegendDot(stringResource(R.string.dashboard_fats), FatsColor)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isChristmasStyle()) {
            MacroOrnament(color)
        } else {
            Surface(
                modifier = Modifier.size(10.dp),
                shape = appShape(5.dp),
                color = color
            ) {}
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WeekRangeNavigator(
    label: String,
    rangeSubtitle: String?,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        IconButton(onClick = onPrev, enabled = canGoPrev) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.dashboard_previous_week),
                tint = if (canGoPrev) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (rangeSubtitle != null) {
                Text(
                    text = rangeSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.dashboard_next_week),
                tint = if (canGoNext) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
        }
    }
}

@Composable
private fun WeekDateNavigator(
    date: String,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        IconButton(onClick = onPrev, enabled = canGoPrev) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.dashboard_previous_day),
                tint = if (canGoPrev) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = DateUtils.displayDateCompact(date),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
        }
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.dashboard_next_day),
                tint = if (canGoNext) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogActionSheet(
    item: LogRowItem,
    showClone: Boolean,
    onEdit: () -> Unit,
    onViewExercise: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    // Finish the sheet exit animation before running the action. Opening a Dialog in the same
    // frame the sheet is yanked from composition causes a first-tap flash / no-op glitch.
    fun runAfterHide(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                onDismiss()
                action()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
            when {
                item.isWater -> {
                    ActionRow(
                        Icons.Filled.Edit,
                        stringResource(R.string.dashboard_edit_water),
                        onClick = { runAfterHide(onEdit) }
                    )
                }
                item.isFood -> {
                    ActionRow(
                        Icons.Filled.Edit,
                        stringResource(R.string.dashboard_edit_meal_foods),
                        onClick = { runAfterHide(onEdit) }
                    )
                }
                else -> {
                    ActionRow(
                        Icons.Filled.FitnessCenter,
                        stringResource(R.string.dashboard_view_edit_exercises),
                        onClick = { runAfterHide(onViewExercise) }
                    )
                }
            }
            if (showClone) {
                ActionRow(
                    Icons.Filled.ContentCopy,
                    stringResource(R.string.dashboard_clone_item),
                    onClick = { runAfterHide(onClone) }
                )
            }
            val hcImported = item.exerciseLog?.isFromHealthConnect() == true
            if (hcImported) {
                Text(
                    text = stringResource(R.string.dashboard_hc_imported_managed_elsewhere),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
            } else {
                ActionRow(
                    icon = Icons.Filled.DeleteOutline,
                    label = stringResource(R.string.dashboard_remove_from_log),
                    onClick = { runAfterHide(onDelete) },
                    tint = MaterialTheme.colorScheme.error,
                    destructive = true,
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    destructive: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(
                onHaptic = { if (destructive) it.reject() else it.click() },
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun HeaderStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LogRow(item: LogRowItem, onClick: () -> Unit) {
    PressableCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val waterKind = item.waterLog?.let {
                WaterDrinkKind.fromStored(it.drinkKind).logKind
            }
            val accent = when {
                waterKind != null -> drinkKindAccent(waterKind)
                item.isFood -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.tertiary
            }
            Surface(
                shape = appShape(20.dp),
                color = accent.copy(alpha = 0.15f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            waterKind != null -> drinkKindIcon(waterKind)
                            item.isFood -> LogItemIcons.forFood(item.iconTopic)
                            else -> LogItemIcons.forExercise(item.iconTopic)
                        },
                        contentDescription = null,
                        tint = accent
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = when {
                    item.isWater -> "+${WaterFormat.formatMl(item.calories, LocalUnitSystem.current)}"
                    item.isFood -> "+${item.calories}"
                    else -> "-${item.calories}"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun EmptyLogState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.dashboard_no_entries_yet),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.dashboard_tap_log_to_add_food_or),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun rememberCombinedLogs(
    foodLogs: List<FoodLog>,
    exerciseLogs: List<ExerciseLog>,
    waterLogs: List<WaterLog> = emptyList(),
): List<LogRowItem> {
    val waterTitles = waterLogs.associate { log ->
        log.id to drinkKindLabel(WaterDrinkKind.fromStored(log.drinkKind).logKind)
    }
    val timeFmt = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault())
    }
    return remember(foodLogs, exerciseLogs, waterLogs, waterTitles) {
        val food = foodLogs.map {
            LogRowItem(
                title = it.dishName,
                subtitle = "${it.proteinG.formatMacro()}p · ${it.carbsG.formatMacro()}c · ${it.fatsG.formatMacro()}f",
                calories = it.calories,
                timestamp = it.timestamp,
                isFood = true,
                iconTopic = it.iconTopic,
                foodLog = it
            )
        }.sortedByDescending { it.timestamp }
        val exercise = exerciseLogs.map {
            LogRowItem(
                title = it.activityName,
                subtitle = "${it.durationMinutes} min",
                calories = it.caloriesBurned,
                timestamp = it.timestamp,
                isFood = false,
                iconTopic = it.iconTopic,
                exerciseLog = it
            )
        }.sortedByDescending { it.timestamp }
        // One rolled-up row per drink kind; always listed below food.
        val kindOrder = WaterDrinkKind.entries.associateWith { it.ordinal }
        val water = waterLogs
            // One row per log-kind (glass+bottle share water); keep oldest id for stable delete.
            .groupBy { WaterDrinkKind.fromStored(it.drinkKind).logKind }
            .values
            .map { group ->
                val primary = group.minBy { it.id }
                primary.copy(
                    amountMl = group.sumOf { it.amountMl },
                    timestamp = group.maxOf { it.timestamp },
                    drinkKind = WaterDrinkKind.fromStored(primary.drinkKind).logKind.name,
                )
            }
            .sortedWith(
                compareBy<WaterLog> {
                    kindOrder[WaterDrinkKind.fromStored(it.drinkKind).logKind] ?: Int.MAX_VALUE
                }.thenByDescending { it.timestamp }
            )
            .map {
                LogRowItem(
                    title = waterTitles[it.id].orEmpty(),
                    subtitle = timeFmt.format(Date(it.timestamp)),
                    calories = it.amountMl,
                    timestamp = it.timestamp,
                    isFood = false,
                    waterLog = it,
                )
            }
        food + water + exercise
    }
}
