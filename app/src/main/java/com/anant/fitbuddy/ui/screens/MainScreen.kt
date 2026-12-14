package com.anant.fitbuddy.ui.screens

import com.anant.fitbuddy.R

import androidx.compose.ui.res.stringResource

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.anant.fitbuddy.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.anant.fitbuddy.ui.components.AppNavigationBarItem
import com.anant.fitbuddy.ui.components.AppExtendedFab
import com.anant.fitbuddy.ui.components.ChristmasLightsGarland
import com.anant.fitbuddy.ui.components.festiveSnowCap
import com.anant.fitbuddy.ui.theme.isFestiveTheme
import com.anant.fitbuddy.ui.components.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import android.content.ClipData
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateListOf
import com.anant.fitbuddy.BuildConfig
import com.anant.fitbuddy.data.remote.UpdateChannel
import com.anant.fitbuddy.MainActivity
import com.anant.fitbuddy.reminders.DonationReminderReceiver
import com.anant.fitbuddy.util.SystemToast
import com.anant.fitbuddy.data.database.MealPreset
import com.anant.fitbuddy.data.model.FoodDraft
import com.anant.fitbuddy.data.model.FoodEntryDraft
import com.anant.fitbuddy.data.model.IngredientDraft
import com.anant.fitbuddy.data.model.MealDraft
import com.anant.fitbuddy.data.model.ScannedProduct
import com.anant.fitbuddy.data.model.snapshot
import com.anant.fitbuddy.data.model.toFoodDraft
import com.anant.fitbuddy.data.model.toFoodEntry
import com.anant.fitbuddy.data.model.toMealDraft
import com.anant.fitbuddy.data.region.AppRegion
import com.anant.fitbuddy.data.region.RegionPacks
import com.anant.fitbuddy.ui.components.AnantEasterEggDialog
import com.anant.fitbuddy.ui.components.GlyphShimmerCycle
import com.anant.fitbuddy.ui.haptics.rememberAppHaptics
import com.anant.fitbuddy.ui.util.rememberDismissKeyboard
import com.anant.fitbuddy.ui.viewmodel.MainViewModel
import com.anant.fitbuddy.ui.viewmodel.MAX_PHOTO_LOG_IMAGES
import com.anant.fitbuddy.util.ImageUtils
import com.anant.fitbuddy.util.OpenFoodFactsLauncher
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

private enum class Tab(
    @param:androidx.annotation.StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    PROGRESS(R.string.main_progress, Icons.Filled.Insights),
    DASHBOARD(R.string.main_dashboard, Icons.Filled.Dashboard),
    BODY(R.string.main_body, Icons.Filled.MonitorWeight),
}

private enum class ScanFlow { SAVE_FOOD, ADD_TO_MEAL }

/** Where a [FoodReviewDialog] confirmation should route the edited food. */
private enum class FoodEditorTarget {
    /** AI / photo flow — log as a one-food meal. */
    LOG_MEAL,
    /** Add or replace a row in the meal builder. */
    MEAL_BUILDER,
    /** Replace a row in the meal review dialog. */
    MEAL_REVIEW,
    /** Manual create from the saved-food library — persist only. */
    SAVE_LIBRARY
}

private fun blankFoodDraft(dishName: String, ingredientName: String): FoodDraft =
    FoodDraft(
        dishName = dishName,
        timestamp = System.currentTimeMillis(),
        ingredients = listOf(
            IngredientDraft.fromAbsolute(ingredientName, 100, 0, 0.0, 0.0, 0.0)
        )
    )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    openLogHubRequest: Boolean = false,
    onOpenLogHubConsumed: () -> Unit = {},
    openLogActionRequest: String? = null,
    openPresetIdRequest: Int? = null,
    openPresetKindRequest: String? = null,
    onOpenLogActionConsumed: () -> Unit = {},
    openDonateReminderRequest: Boolean = false,
    onOpenDonateReminderConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val blankFoodName = stringResource(R.string.main_new_food)
    val blankIngredientName = stringResource(R.string.main_ingredient)
    val dismissKeyboard = rememberDismissKeyboard()
    val haptics = rememberAppHaptics()

    val photoDraft by viewModel.photoDraft.collectAsStateWithLifecycle()
    val photoQueue by viewModel.photoQueue.collectAsStateWithLifecycle()
    var showPhotoQueue by remember { mutableStateOf(false) }
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val weekDates by viewModel.weekDates.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val realToday by viewModel.realToday.collectAsStateWithLifecycle()
    val weekSnapshots by viewModel.weekSnapshots.collectAsStateWithLifecycle()
    val todayWaterLogs by viewModel.todayWaterLogs.collectAsStateWithLifecycle()
    val todayWaterMl by viewModel.todayWaterMl.collectAsStateWithLifecycle()
    val weeklyFood by viewModel.weeklyFood.collectAsStateWithLifecycle()
    val monthlyFood by viewModel.monthlyFood.collectAsStateWithLifecycle()
    val weeklyExercise by viewModel.weeklyExercise.collectAsStateWithLifecycle()
    val monthlyExercise by viewModel.monthlyExercise.collectAsStateWithLifecycle()
    val sixMonthExercise by viewModel.sixMonthExercise.collectAsStateWithLifecycle()
    val monthlyEndDate by viewModel.monthlyEndDate.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val regionPack = remember(settings.region) {
        RegionPacks.packOrIndia(AppRegion.fromStored(settings.region))
    }
    val hasSettingsSnapshot by viewModel.hasSettingsSnapshot.collectAsStateWithLifecycle()
    val modelsState by viewModel.models.collectAsStateWithLifecycle()
    val textModelsState by viewModel.textModels.collectAsStateWithLifecycle()
    val openRouterOAuthBusy by viewModel.openRouterOAuthBusy.collectAsStateWithLifecycle()
    val mongoBackupBusy by viewModel.mongoBackupBusy.collectAsStateWithLifecycle()
    val cloudAttestUi by viewModel.cloudAttestUi.collectAsStateWithLifecycle()
    val attestTokenUi by viewModel.attestTokenUi.collectAsStateWithLifecycle()
    val healthConnectSyncBusy by viewModel.healthConnectSyncBusy.collectAsStateWithLifecycle()
    val mealPresets by viewModel.mealPresets.collectAsStateWithLifecycle()
    val savedFoods by viewModel.savedFoods.collectAsStateWithLifecycle()
    val measurements by viewModel.bodyMeasurements.collectAsStateWithLifecycle()
    val latestMeasurement by viewModel.latestMeasurement.collectAsStateWithLifecycle()
    val targetPlanState by viewModel.targetPlanState.collectAsStateWithLifecycle()
    val progressInsightState by viewModel.progressInsightState.collectAsStateWithLifecycle()
    val isAiOnline by viewModel.isAiOnline.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val workoutLogState by viewModel.workoutLogState.collectAsStateWithLifecycle()
    val editingWorkout by viewModel.editingWorkout.collectAsStateWithLifecycle()
    val exercisePickerExercises by viewModel.exercisePickerExercises.collectAsStateWithLifecycle()
    val exerciseUsages by viewModel.exerciseUsages.collectAsStateWithLifecycle()
    val exerciseCatalogBodyParts by viewModel.exerciseCatalogBodyParts.collectAsStateWithLifecycle()
    val exerciseCatalogEquipments by viewModel.exerciseCatalogEquipments.collectAsStateWithLifecycle()
    val pinnedWorkoutBodyPartFilters by viewModel.pinnedWorkoutBodyPartFilters.collectAsStateWithLifecycle()
    val pinnedWorkoutEquipmentFilters by viewModel.pinnedWorkoutEquipmentFilters.collectAsStateWithLifecycle()
    val exerciseCatalogLoading by viewModel.exerciseCatalogLoading.collectAsStateWithLifecycle()
    val customExerciseClassifying by viewModel.customExerciseClassifying.collectAsStateWithLifecycle()
    val gifSuggestion by viewModel.gifSuggestion.collectAsStateWithLifecycle()
    val workoutInferring by viewModel.workoutInferring.collectAsStateWithLifecycle()
    val workoutNaming by viewModel.workoutNaming.collectAsStateWithLifecycle()
    val barcodeLookupLoading by viewModel.barcodeLookupLoading.collectAsStateWithLifecycle()
    val donationReminderVisible by viewModel.donationReminderVisible.collectAsStateWithLifecycle()
    val alreadyPaidPromptVisible by viewModel.alreadyPaidPromptVisible.collectAsStateWithLifecycle()
    val openDonationDialogRequested by viewModel.openDonationDialogRequested.collectAsStateWithLifecycle()
    val newDonorsThankYou by viewModel.newDonorsThankYou.collectAsStateWithLifecycle()
    val donorGallery by viewModel.donorGallery.collectAsStateWithLifecycle()
    val lastSeenDonorDonationDate by viewModel.lastSeenDonorDonationDate.collectAsStateWithLifecycle()
    val isSupporter by viewModel.isSupporter.collectAsStateWithLifecycle()

    val keepScreenAwake = analysisState.isLoading ||
        analysisState.isReanalyzing ||
        targetPlanState.isLoading ||
        progressInsightState.isLoading
    val rootView = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(rootView, keepScreenAwake) {
        rootView.keepScreenOn = keepScreenAwake
        onDispose { rootView.keepScreenOn = false }
    }

    var donationColorIndex by rememberSaveable {
        mutableStateOf(initialDonationHeartColorIndex())
    }
    val currentDonationHeartColor = donationHeartColor(donationColorIndex)
    var selectedTab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    // Tabs are composed once on first visit and then kept alive (just hidden) so switching back
    // and forth is instant and doesn't lose scroll/animation/unsaved-edit state or re-run
    // expensive first-composition work (e.g. the Progress tab's charts) every time.
    var visitedTabs by remember { mutableStateOf(setOf(selectedTab)) }
    LaunchedEffect(selectedTab) {
        visitedTabs = visitedTabs + selectedTab
        if (selectedTab == Tab.DASHBOARD) {
            viewModel.refreshToToday()
        }
    }
    LaunchedEffect(Unit) { viewModel.onDashboardLaunched() }

    val lifecycleOwner = LocalLifecycleOwner.current
    var awaitingInitialDonationStart by remember(lifecycleOwner) {
        mutableStateOf(!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (awaitingInitialDonationStart) {
                        awaitingInitialDonationStart = false
                    } else {
                        donationColorIndex = nextDonationHeartColorIndex(donationColorIndex)
                        GlyphShimmerCycle.advance()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshToToday()
                    viewModel.refreshKeptProgressChatFlag()
                    viewModel.maybeShowEveningDonateReminder()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showSettings by remember { mutableStateOf(false) }
    var showDonationDialog by rememberSaveable { mutableStateOf(false) }
    var showTelegramJoinDialog by rememberSaveable { mutableStateOf(false) }
    var shimmerTelegramIcon by remember { mutableStateOf(true) }
    var showProgressChat by remember { mutableStateOf(false) }
    var showWeekHistory by remember { mutableStateOf(false) }
    var showLogHub by remember { mutableStateOf(false) }
    LaunchedEffect(openLogHubRequest) {
        if (openLogHubRequest) {
            showLogHub = true
            onOpenLogHubConsumed()
        }
    }
    LaunchedEffect(openDonateReminderRequest) {
        if (openDonateReminderRequest) {
            viewModel.onDonateReminderNotificationOpened()
            onOpenDonateReminderConsumed()
        }
    }
    LaunchedEffect(openDonationDialogRequested) {
        if (openDonationDialogRequested) {
            showDonationDialog = true
            viewModel.consumeOpenDonationDialogRequest()
        }
    }
    var showTextDialog by remember { mutableStateOf(false) }
    var showMealPresetSheet by remember { mutableStateOf(false) }
    var showSavedFoodSheet by remember { mutableStateOf(false) }
    var savedFoodSheetMode by remember { mutableStateOf(SavedFoodSheetMode.PICK_FOR_MEAL) }
    var showWorkoutDialog by remember { mutableStateOf(false) }
    var showMealBuilder by remember { mutableStateOf(false) }
    var showBarcodeScan by remember { mutableStateOf(false) }
    var scanFlow by remember { mutableStateOf<ScanFlow?>(null) }
    var pendingProduct by remember { mutableStateOf<ScannedProduct?>(null) }
    var unavailableBarcode by remember { mutableStateOf<String?>(null) }
    val mealItems = remember { mutableStateListOf<FoodEntryDraft>() }
    var mealBuilderInitial by remember { mutableStateOf<MealDraft?>(null) }
    var foodEditorTarget by remember { mutableStateOf(FoodEditorTarget.LOG_MEAL) }
    /** Builder-only index; meal-review nested edit uses [AnalysisUiState.editingMealFoodIndex]. */
    var mealBuilderFoodEditIndex by remember { mutableStateOf<Int?>(null) }
    /** True when meal review came from Build a meal (save preset, do not log today). */
    var mealReviewSavesAsPreset by remember { mutableStateOf(false) }
    /** Non-null while editing an existing saved meal preset via the meal builder/review flow. */
    var editingMealPreset by remember { mutableStateOf<MealPreset?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    // Export password dialog state
    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var exportConfirmPassword by remember { mutableStateOf("") }
    // Import password dialog state (for encrypted backups)
    var importPasswordPromptUri by remember { mutableStateOf<Uri?>(null) }
    var importPassword by remember { mutableStateOf("") }
    var importPasswordError by remember { mutableStateOf<String?>(null) }
    var importPasswordAttempts by remember { mutableStateOf(0) }
    var importPasswordContinuation by remember {
        mutableStateOf<CancellableContinuation<CharArray?>?>(null)
    }
    // Cloud restore password dialog state (shown only when Support-ID decryption fails)
    var cloudRestorePasswordPrompt by remember { mutableStateOf(false) }
    var cloudRestorePassword by remember { mutableStateOf("") }
    var cloudRestorePasswordError by remember { mutableStateOf<String?>(null) }
    var cloudRestorePasswordContinuation by remember {
        mutableStateOf<CancellableContinuation<CharArray?>?>(null)
    }
    var showAnantEasterEgg by remember { mutableStateOf(false) }

    // Reset preset-only flag when a fresh AI / clone meal draft opens (not from builder).
    LaunchedEffect(analysisState.mealDraft, analysisState.editingFoodLogId, showMealBuilder) {
        val draft = analysisState.mealDraft
        if (draft == null) return@LaunchedEffect
        if (showMealBuilder) return@LaunchedEffect
        if (editingMealPreset != null) return@LaunchedEffect
        // Builder sets mealReviewSavesAsPreset before openMealReview; AI/edit/clone log to day.
        if (analysisState.editingFoodLogId != null) {
            mealReviewSavesAsPreset = false
        }
    }

    // Editing a single-food log opens FoodReview as a log/update confirm.
    // Do not override MEAL_REVIEW / MEAL_BUILDER — nested food edits keep those targets so
    // confirm writes back into the meal instead of logging a duplicate FoodLog.
    LaunchedEffect(analysisState.foodDraft, analysisState.editingFoodLogId, analysisState.mealDraft) {
        if (analysisState.foodDraft != null &&
            analysisState.editingFoodLogId != null &&
            analysisState.mealDraft == null
        ) {
            foodEditorTarget = FoodEditorTarget.LOG_MEAL
        }
        if (analysisState.foodDraft != null &&
            analysisState.mealDraft != null &&
            analysisState.editingMealFoodIndex != null
        ) {
            foodEditorTarget = FoodEditorTarget.MEAL_REVIEW
        }
    }

    val scope = rememberCoroutineScope()

    // The camera app can push us out of memory; the target path is saved so the full-size
    // capture is still picked up after the process is recreated.
    var pendingCameraFile by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val file = pendingCameraFile?.let(::File)
        pendingCameraFile = null
        if (file != null) {
            scope.launch(Dispatchers.Default) {
                if (saved && file.length() > 0) {
                    ImageUtils.uriToJpeg(context, Uri.fromFile(file))
                        ?.let { viewModel.addPhotosToDraft(listOf(it)) }
                }
                file.delete()
            }
        }
    }

    // Some devices (custom ROMs, no camera app) throw ActivityNotFoundException on
    // IMAGE_CAPTURE. Resolve first; catch as a last resort so the app never crashes.
    fun launchCameraPreview() {
        val capture = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (capture.resolveActivity(context.packageManager) == null) {
            SystemToast.show(context, context.getString(R.string.main_no_camera_app_available_use_gallery))
            return
        }
        try {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = file.absolutePath
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            SystemToast.show(context, context.getString(R.string.main_no_camera_app_available_use_gallery))
        }
    }

    // TakePicture starts IMAGE_CAPTURE, which requires CAMERA at runtime on
    // Android 6+. Launching without it crashes with SecurityException (permission denial).
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA) { granted ->
        if (granted) {
            viewModel.notifyExternalMediaLaunch()
            launchCameraPreview()
        } else {
            SystemToast.show(context, context.getString(R.string.main_camera_permission_not_allowed))
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTO_LOG_IMAGES)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.Default) {
                val photos = uris.mapNotNull { ImageUtils.uriToJpeg(context, it) }
                if (photos.isNotEmpty()) viewModel.addPhotosToDraft(photos)
            }
        }
    }

    LaunchedEffect(openLogActionRequest) {
        val action = openLogActionRequest ?: return@LaunchedEffect
        when (action) {
            MainActivity.LOG_ACTION_CAMERA -> {
                showLogHub = false
                viewModel.notifyExternalMediaLaunch()
                if (cameraPermission.status.isGranted) {
                    launchCameraPreview()
                } else {
                    cameraPermission.launchPermissionRequest()
                }
            }
            MainActivity.LOG_ACTION_TEXT -> {
                showLogHub = false
                showTextDialog = true
            }
            MainActivity.LOG_ACTION_PRESETS -> {
                showLogHub = false
                if (openPresetKindRequest == MainActivity.PRESET_KIND_FOOD) {
                    savedFoodSheetMode = SavedFoodSheetMode.LOG_TO_DAY
                    showSavedFoodSheet = true
                } else {
                    showMealPresetSheet = true
                }
            }
            MainActivity.LOG_ACTION_SAVED_FOOD -> {
                showLogHub = false
                savedFoodSheetMode = SavedFoodSheetMode.LOG_TO_DAY
                showSavedFoodSheet = true
            }
            MainActivity.LOG_ACTION_BARCODE -> {
                showLogHub = false
                scanFlow = ScanFlow.SAVE_FOOD
                showBarcodeScan = true
            }
            MainActivity.LOG_ACTION_HUB -> showLogHub = true
            else -> showLogHub = true
        }
        // openPresetIdRequest reserved for future picker highlight.
        onOpenLogActionConsumed()
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { pendingImportUri = it } }

    // Surface transient outcomes (logged / errors) via system Toast, then clear.
    LaunchedEffect(analysisState.userMessage) {
        analysisState.userMessage?.let { message ->
            SystemToast.show(context, message)
            viewModel.consumeUserMessage()
        }
    }

    // One delayed silent update check per process when the toggle is on.
    var startupUpdateChecked by remember { mutableStateOf(false) }
    LaunchedEffect(hasSettingsSnapshot, settings.autoCheckUpdates) {
        if (!hasSettingsSnapshot || !settings.autoCheckUpdates || startupUpdateChecked) return@LaunchedEffect
        startupUpdateChecked = true
        delay(1_500)
        viewModel.checkForUpdates(BuildConfig.VERSION_CODE, silent = true)
    }

    if (showSettings) {
        BackHandler { showSettings = false }
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.donate_settings)) },
                    navigationIcon = {
                        IconButton(onClick = { showSettings = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.backup_back))
                        }
                    }
                )
            },
        ) { innerPadding ->
            SettingsScreen(
                settings = settings,
                profile = dashboardState.profile,
                modelsState = modelsState,
                textModelsState = textModelsState,
                onLoadModels = { provider, apiKey, force, baseUrl, includePaid ->
                    viewModel.loadFreeVisionModels(provider, apiKey, force, baseUrl, includePaid)
                },
                onLoadTextModels = { provider, apiKey, force, baseUrl, includePaid ->
                    viewModel.loadFreeTextModels(provider, apiKey, force, baseUrl, includePaid)
                },
                onSave = { viewModel.saveSettings(it, announce = true) },
                onSaveQuiet = { viewModel.saveSettings(it, announce = false) },
                onSavePermanentProfile = viewModel::savePermanentProfile,
                onRegionChange = viewModel::setRegion,
                onUnitSystemChange = { viewModel.saveSettings(settings.copy(unitSystem = it.name), announce = false) },
                onConnectOpenRouter = viewModel::startOpenRouterOAuth,
                onDisconnectOpenRouter = viewModel::disconnectOpenRouterOAuth,
                openRouterOAuthBusy = openRouterOAuthBusy,
                onDynamicColorChange = { enabled ->
                    viewModel.saveSettings(settings.copy(dynamicColor = enabled))
                },
                onExport = { showExportDialog = true },
                onImport = { importLauncher.launch(arrayOf("application/json")) },
                onEasterEggTriggered = {
                    showAnantEasterEgg = true
                    viewModel.markEasterEggDiscovered()
                },
                onAnantTapHint = { remaining ->
                    SystemToast.show(
                        context,
                        context.getString(R.string.main_taps_go, remaining),
                    )
                },
                onAnantTapHintDismiss = { },
                onAnantTapWhenUnlocked = {
                    SystemToast.show(context, context.getString(R.string.main_don_t_be_greedy))
                },
                onResetEasterEggData = {
                    viewModel.resetEasterEggData()
                    showAnantEasterEgg = false
                },
                updateState = updateState,
                onCheckForUpdates = { viewModel.checkForUpdates(BuildConfig.VERSION_CODE) },
                onAutoCheckUpdatesChange = { enabled ->
                    viewModel.saveSettings(settings.copy(autoCheckUpdates = enabled))
                },
                onCrashReportingChange = { enabled ->
                    viewModel.setCrashReportingEnabled(enabled)
                },
                onHealthConnectEnabledChange = viewModel::setHealthConnectEnabled,
                onHealthConnectAutoSyncChange = viewModel::setHealthConnectAutoSync,
                onHealthConnectMetricsChange = viewModel::updateHealthConnectMetrics,
                onHealthConnectSync = { viewModel.syncHealthConnect(announce = true) },
                healthConnectSyncBusy = healthConnectSyncBusy,
                onStartDiagnosticLogging = {
                    viewModel.setDiagnosticLoggingEnabled(true)
                },
                onStopAndExportDiagnosticLog = {
                    val ok = viewModel.stopDiagnosticLoggingAndExport(context)
                    SystemToast.show(
                        context,
                        if (ok) {
                            context.getString(R.string.main_choose_an_app_to_share_the)
                        } else {
                            context.getString(R.string.main_no_diagnostic_log_yet)
                        },
                    )
                },
                onHeartDoubleTapHeartbeat = viewModel::sendHeartbeatFromLoveTap,
                onSupportIdCopied = {
                    SystemToast.show(
                        context,
                        context.getString(R.string.donate_reminder_support_id_copied),
                    )
                },
                onDeveloperUnlockHint = { remaining ->
                    SystemToast.show(
                        context,
                        context.getString(R.string.main_taps_go, remaining),
                    )
                },
                onDeveloperUnlockHintDismiss = { },
                onDeveloperModeToggled = { unlocked ->
                    viewModel.setDeveloperModeUnlocked(unlocked)
                    SystemToast.show(
                        context,
                        if (unlocked) {
                            context.getString(R.string.main_developer_settings_unlocked)
                        } else {
                            context.getString(R.string.main_developer_settings_hidden)
                        },
                    )
                },
                onClearModelCooldowns = viewModel::clearModelCooldowns,
                onApplyBuiltInModelDefaults = viewModel::applyBuiltInModelDefaults,
                onShowTestUpdatePrompt = viewModel::showTestUpdatePrompt,
                onShowTestDonateNotification = {
                    val ok = DonationReminderReceiver.postDonationNotification(context, isTest = true)
                    SystemToast.show(
                        context,
                        if (ok) {
                            context.getString(R.string.main_donate_test_notification_sent)
                        } else {
                            context.getString(R.string.main_couldn_t_send_notification)
                        },
                    )
                },
                onShowTestDonateReminderDialog = viewModel::showTestDonationReminderDialog,
                onShowTestDonationDialog = {
                    showSettings = false
                    viewModel.showTestDonationDialog()
                },
                isSupporter = isSupporter,
                onDonate = {
                    showSettings = false
                    showDonationDialog = true
                },
                lastSeenDonorDonationDate = lastSeenDonorDonationDate,
                onRefreshLastSeenDonorDonationDate = viewModel::refreshLastSeenDonorDonationDate,
                onClearLastSeenDonorDonationDate = viewModel::clearLastSeenDonorDonationDate,
                onSetLastSeenDonorDonationDateToLatest = viewModel::setLastSeenDonorDonationDateToLatest,
                onSetLastSeenDonorDonationDate = viewModel::setLastSeenDonorDonationDate,
                onResetDonateReminderTimers = viewModel::resetDonationReminderTimers,
                onRestartOnboarding = viewModel::restartOnboardingForTesting,
                onTestNotificationSent = { ok ->
                    SystemToast.show(
                        context,
                        if (ok) {
                            context.getString(R.string.main_test_notification_sent)
                        } else {
                            context.getString(R.string.main_couldn_t_send_notification)
                        },
                    )
                },
                onPermissionDenied = { message ->
                    SystemToast.show(context, message)
                },
                mongoBackupBusy = mongoBackupBusy,
                onCloudBackupEnabledChange = viewModel::setCloudBackupEnabled,
                onPrepareCloudBackupEnable = viewModel::prepareCloudBackupEnable,
                onEnableCloudBackup = viewModel::enableCloudBackup,
                onCloudAutoUploadChange = viewModel::setCloudAutoUploadEnabled,
                onMongoUpload = viewModel::uploadMongoBackup,
                onForceNewCloudChunk = viewModel::forceNewCloudBackupChunk,
                cloudAttestUi = cloudAttestUi,
                onEnsureCloudAttest = viewModel::ensureCloudAttestation,
                onRetryCloudAttest = viewModel::retryCloudAttestation,
                attestTokenUi = attestTokenUi,
                onPeekAttestToken = viewModel::peekAttestToken,
                onApplyAttestToken = viewModel::applyAttestToken,
                onRefreshAttestToken = viewModel::refreshAttestToken,
                onMongoDownload = { supportId ->
                    viewModel.downloadMongoBackup(supportId) {
                        // Provider runs off the main thread; publish the prompt + continuation on
                        // the main thread so the dialog recomposes and the restore doesn't hang.
                        withContext(Dispatchers.Main) {
                            suspendCancellableCoroutine { cont ->
                                cloudRestorePasswordContinuation = cont
                                cloudRestorePasswordError =
                                    context.getString(
                                        R.string.main_incorrect_password_enter_password_set_backup,
                                    )
                                cloudRestorePasswordPrompt = true
                            }
                        }
                    }
                },
                onRegenerateSupportId = viewModel::regenerateSupportId,
                onChangeCloudPassword = viewModel::changeCloudPassword,
                modifier = Modifier.padding(innerPadding)
            )
        }
        }
    } else if (showProgressChat) {
        ProgressCoachChatScreen(
            state = progressInsightState,
            isAiConfigured = isAiOnline,
            onBack = {
                viewModel.keepProgressChat()
                showProgressChat = false
            },
            onSendMessage = viewModel::sendProgressChatMessage
        )
    } else {
        // Keep the main tab scaffold composed while Week history is open. Replacing it in an
        // if/else disposed every visited tab (Progress charts etc.) and made Back feel lagged.
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                Column {
                if (selectedTab == Tab.DASHBOARD && settings.hasUserName) {
                    TopAppBar(
                        title = {
                            val festive = isFestiveTheme()
                            Column {
                                Text(dashboardGreeting(context, settings.displayFirstName, festive = festive))
                                if (festive) {
                                    Text(
                                        text = christmasCountdown(context),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            MainTopBarTelegramButton(
                                onClick = { showTelegramJoinDialog = true },
                                shimmer = shimmerTelegramIcon,
                                onShimmerFinished = { shimmerTelegramIcon = false },
                            )
                        },
                        actions = {
                            MainTopBarActions(
                                donationColor = currentDonationHeartColor,
                                onDonate = { showDonationDialog = true },
                                onSettings = { showSettings = true },
                                queuedCount = photoQueue.size,
                                onQueue = { showPhotoQueue = true },
                            )
                        }
                    )
                } else {
                    CenterAlignedTopAppBar(
                        title = { Text(stringResource(selectedTab.labelRes)) },
                        navigationIcon = {
                            MainTopBarTelegramButton(
                                onClick = { showTelegramJoinDialog = true },
                                shimmer = shimmerTelegramIcon,
                                onShimmerFinished = { shimmerTelegramIcon = false },
                            )
                        },
                        actions = {
                            MainTopBarActions(
                                donationColor = currentDonationHeartColor,
                                onDonate = { showDonationDialog = true },
                                onSettings = { showSettings = true },
                                queuedCount = photoQueue.size,
                                onQueue = { showPhotoQueue = true },
                            )
                        }
                    )
                }
                if (isFestiveTheme()) {
                    ChristmasLightsGarland()
                }
                }
            },
            bottomBar = {
                NavigationBar(
                    modifier = Modifier.festiveSnowCap(
                        enabled = isFestiveTheme(),
                        depth = 11.dp,
                    )
                ) {
                    Tab.entries.forEach { tab ->
                        AppNavigationBarItem(
                            selected = selectedTab == tab,
                            festiveVariant = tab.ordinal,
                            onClick = {
                                dismissKeyboard()
                                selectedTab = tab
                            },
                            icon = {
                                Icon(tab.icon, contentDescription = stringResource(tab.labelRes))
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab == Tab.DASHBOARD && !showWeekHistory) {
                    AppExtendedFab(
                        onClick = {
                            dismissKeyboard()
                            haptics.confirm()
                            showLogHub = true
                        },
                        icon = Icons.Filled.Add,
                        text = stringResource(R.string.log_log),
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                Tab.entries.forEach { tab ->
                    if (tab !in visitedTabs) return@forEach
                    val isSelected = tab == selectedTab
                    // Keep visited tabs composed for instant switches, but never measure them at
                    // 0×0 — Progress/Body use fixed-size charts (e.g. height(240.dp)) whose min
                    // constraints exceed a zero max and crash Compose layout.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (isSelected) 1f else 0f)
                            .graphicsLayer { alpha = if (isSelected) 1f else 0f }
                    ) {
                        when (tab) {
                            Tab.DASHBOARD -> DashboardHomeScreen(
                                realToday = realToday,
                                weekSnapshots = weekSnapshots,
                                profileState = dashboardState,
                                isAnalyzing = analysisState.isLoading ||
                                    settings.forceShowLoadingAnimations,
                                analyzingModel = analysisState.analyzingModel,
                                animationChoice = settings.analyzingAnimationChoice,
                                dashboardLayout = settings.dashboardLayout,
                                waterTrackingEnabled = settings.waterTrackingEnabled,
                                waterConsumedMl = todayWaterMl,
                                waterGoalMl = settings.waterGoalMl,
                                waterQuickAddMl = settings::quickAddMl,
                                waterLogs = todayWaterLogs,
                                onAddWater = viewModel::addWaterIntake,
                                onChangeWaterQuickAdd = viewModel::setWaterQuickAddMl,
                                onDeleteWater = viewModel::deleteWaterLog,
                                onEditWater = viewModel::updateWaterLogAmount,
                                onOpenWeekHistory = {
                                    viewModel.refreshToToday()
                                    showWeekHistory = true
                                },
                                onEditFood = viewModel::editFoodLog,
                                onDeleteFood = viewModel::deleteFoodLog,
                                onCloneFood = viewModel::cloneFoodLogToToday,
                                onViewExercise = viewModel::openWorkoutDetails,
                                onDeleteExercise = viewModel::deleteExerciseLog,
                                onCloneExercise = viewModel::cloneWorkoutToToday
                            )

                            Tab.PROGRESS -> AnalyticsScreen(
                                weeklyFood = weeklyFood,
                                monthlyFood = monthlyFood,
                                weeklyExercise = weeklyExercise,
                                monthlyExercise = monthlyExercise,
                                sixMonthExercise = sixMonthExercise,
                                measurements = measurements,
                                targetCaloriesForDate = { date ->
                                    dashboardState.profile?.targetsForDate(date)?.kcal
                                        ?: dashboardState.targetCalories
                                },
                                goal = dashboardState.profile?.goal ?: "RECOMP",
                                monthlyEndDate = monthlyEndDate,
                                realToday = realToday,
                                progressInsightState = progressInsightState,
                                isAiConfigured = isAiOnline,
                                aiProviderLabel = stringResource(settings.provider.displayNameRes()),
                                animationChoice = settings.insightAnimationChoice,
                                forceShowAnimation = settings.forceShowLoadingAnimations,
                                onShiftMonth = viewModel::shiftAnalyticsMonth,
                                onRequestInsight = viewModel::requestProgressInsight,
                                onContinueChat = {
                                    viewModel.continueKeptProgressChat { ok ->
                                        if (ok) showProgressChat = true
                                    }
                                },
                                onOpenChat = {
                                    viewModel.openProgressChatFromInsight()
                                    showProgressChat = true
                                },
                                onDismissInsight = viewModel::dismissProgressInsight
                            )

                            Tab.BODY -> BodyScreen(
                                profile = dashboardState.profile,
                                latestMeasurement = latestMeasurement,
                                measurements = measurements,
                                targetPlanState = targetPlanState,
                                isAiConfigured = isAiOnline,
                                animationChoice = settings.insightAnimationChoice,
                                forceShowAnimation = settings.forceShowLoadingAnimations,
                                onSave = viewModel::saveProfile,
                                onSaveTargets = viewModel::saveDailyTargets,
                                onAddMeasurement = viewModel::addMeasurement,
                                onDeleteMeasurement = viewModel::deleteMeasurement,
                                onRequestTargetPlan = viewModel::requestTargetPlan,
                                onApplyTargetPlan = viewModel::applyTargetPlan,
                                onDismissTargetPlan = viewModel::dismissTargetPlan
                            )
                        }
                    }
                }
            }
        }

            if (showWeekHistory) {
                BackHandler {
                    showWeekHistory = false
                    viewModel.refreshToToday()
                }
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f),
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            title = { Text(stringResource(R.string.main_week_history)) },
                            navigationIcon = {
                                IconButton(onClick = {
                                    showWeekHistory = false
                                    viewModel.refreshToToday()
                                }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.backup_back)
                                    )
                                }
                            },
                            actions = {
                                MainTopBarTelegramButton(
                                    onClick = { showTelegramJoinDialog = true },
                                    shimmer = shimmerTelegramIcon,
                                    onShimmerFinished = { shimmerTelegramIcon = false },
                                )
                                MainTopBarActions(
                                    donationColor = currentDonationHeartColor,
                                    onDonate = { showDonationDialog = true },
                                    onSettings = { showSettings = true },
                                )
                            }
                        )
                    },
                    floatingActionButton = {
                        AppExtendedFab(
                            onClick = {
                                dismissKeyboard()
                                haptics.confirm()
                                showLogHub = true
                            },
                            icon = Icons.Filled.Add,
                            text = stringResource(R.string.log_log),
                        )
                    }
                ) { innerPadding ->
                    WeekHistoryScreen(
                        weekDates = weekDates,
                        selectedDate = selectedDate,
                        realToday = realToday,
                        weekSnapshots = weekSnapshots,
                        profileState = dashboardState,
                        isAnalyzing = analysisState.isLoading ||
                            settings.forceShowLoadingAnimations,
                        analyzingModel = analysisState.analyzingModel,
                        animationChoice = settings.analyzingAnimationChoice,
                        onSelectDate = viewModel::selectDate,
                        onShiftWeek = viewModel::shiftHistoryWeek,
                        onEditFood = viewModel::editFoodLog,
                        onDeleteFood = viewModel::deleteFoodLog,
                        onCloneFood = viewModel::cloneFoodLogToToday,
                        onViewExercise = viewModel::openWorkoutDetails,
                        onDeleteExercise = viewModel::deleteExerciseLog,
                        onCloneExercise = viewModel::cloneWorkoutToToday,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }

        }
    }

    // Debug onboarding skips the name step; don't block the dashboard with a name prompt.
    if (hasSettingsSnapshot && !settings.hasUserName && !BuildConfig.DEBUG) {
        NamePromptDialog(onSave = viewModel::saveUserName)
    }

    if (showAnantEasterEgg) {
        AnantEasterEggDialog(onDismiss = { showAnantEasterEgg = false })
    }

    if (photoDraft.visible) {
        PhotoLogSheet(
            draft = photoDraft,
            onAddCamera = {
                viewModel.notifyExternalMediaLaunch()
                if (cameraPermission.status.isGranted) {
                    launchCameraPreview()
                } else {
                    cameraPermission.launchPermissionRequest()
                }
            },
            onAddGallery = {
                viewModel.notifyExternalMediaLaunch()
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemovePhoto = viewModel::removePhotoFromDraft,
            onNoteChange = viewModel::setPhotoDraftNote,
            onSend = {
                foodEditorTarget = FoodEditorTarget.LOG_MEAL
                mealBuilderFoodEditIndex = null
                viewModel.sendPhotoDraft()
            },
            onQueue = viewModel::queuePhotoDraft,
            onDismiss = viewModel::dismissPhotoDraft
        )
    }

    if (showPhotoQueue) {
        if (photoQueue.isEmpty()) showPhotoQueue = false
        PhotoQueueSheet(
            items = photoQueue,
            thumbnails = viewModel::queuedThumbnail,
            onRun = { id ->
                showPhotoQueue = false
                foodEditorTarget = FoodEditorTarget.LOG_MEAL
                mealBuilderFoodEditIndex = null
                viewModel.runQueuedPhoto(id)
            },
            onEdit = { id ->
                showPhotoQueue = false
                viewModel.editQueuedPhoto(id)
            },
            onDelete = viewModel::deleteQueuedPhoto,
            onDismiss = { showPhotoQueue = false }
        )
    }

    if (showLogHub) {
        LogHubSheet(
            onDismiss = { showLogHub = false },
            onLogPhoto = {
                showLogHub = false
                viewModel.notifyExternalMediaLaunch()
                if (cameraPermission.status.isGranted) {
                    launchCameraPreview()
                } else {
                    cameraPermission.launchPermissionRequest()
                }
            },
            onLogGallery = {
                showLogHub = false
                viewModel.notifyExternalMediaLaunch()
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onLogText = {
                showLogHub = false
                showTextDialog = true
            },
            onScanBarcode = {
                showLogHub = false
                scanFlow = ScanFlow.SAVE_FOOD
                showBarcodeScan = true
            },
            onLogSavedMeal = {
                showLogHub = false
                showMealPresetSheet = true
            },
            onLogSavedFood = {
                showLogHub = false
                savedFoodSheetMode = SavedFoodSheetMode.LOG_TO_DAY
                showSavedFoodSheet = true
            },
            onLogWorkout = {
                showLogHub = false
                showWorkoutDialog = true
            }
        )
    }

    if (showMealPresetSheet) {
        MealPresetPickerSheet(
            presets = mealPresets,
            onPick = { preset ->
                viewModel.logMealPreset(preset)
                showMealPresetSheet = false
            },
            onEdit = { preset ->
                showMealPresetSheet = false
                editingMealPreset = preset
                mealItems.clear()
                mealItems.addAll(preset.foods?.map { it.toFoodEntry() }.orEmpty())
                mealBuilderInitial = preset.toMealDraft()
                showMealBuilder = true
            },
            onDelete = viewModel::deleteMealPreset,
            onCreate = {
                showMealPresetSheet = false
                editingMealPreset = null
                mealItems.clear()
                mealBuilderInitial = null
                showMealBuilder = true
            },
            onDismiss = { showMealPresetSheet = false }
        )
    }

    if (showSavedFoodSheet) {
        SavedFoodPickerSheet(
            foods = savedFoods,
            mode = savedFoodSheetMode,
            onPick = { food ->
                when (savedFoodSheetMode) {
                    SavedFoodSheetMode.PICK_FOR_MEAL -> {
                        mealItems.add(food.toFoodEntry())
                        viewModel.touchSavedFood(food)
                    }
                    SavedFoodSheetMode.LOG_TO_DAY -> viewModel.logSavedFood(food)
                }
                showSavedFoodSheet = false
            },
            onDelete = viewModel::deleteSavedFood,
            onEdit = viewModel::updateSavedFood,
            onCreate = {
                showSavedFoodSheet = false
                when (savedFoodSheetMode) {
                    SavedFoodSheetMode.PICK_FOR_MEAL -> {
                        foodEditorTarget = FoodEditorTarget.MEAL_BUILDER
                        mealBuilderFoodEditIndex = null
                        viewModel.openFoodEditor(blankFoodDraft(blankFoodName, blankIngredientName))
                    }
                    SavedFoodSheetMode.LOG_TO_DAY -> {
                        foodEditorTarget = FoodEditorTarget.SAVE_LIBRARY
                        mealBuilderFoodEditIndex = null
                        viewModel.openFoodEditor(blankFoodDraft(blankFoodName, blankIngredientName))
                    }
                }
            },
            onDismiss = { showSavedFoodSheet = false }
        )
    }

    if (showMealBuilder) {
        MealBuilderDialog(
            initialDraft = mealBuilderInitial,
            items = mealItems,
            onReview = { draft ->
                val ts = mealBuilderInitial?.timestamp ?: viewModel.activeDayTimestamp()
                val snapshot = draft.copy(timestamp = ts).snapshot()
                // New builds and preset edits save as preset; editing a logged meal updates that log.
                mealReviewSavesAsPreset = mealBuilderInitial == null || editingMealPreset != null
                showMealBuilder = false
                mealBuilderInitial = null
                mealItems.clear()
                viewModel.openMealReview(snapshot)
            },
            onCreateFood = {
                foodEditorTarget = FoodEditorTarget.MEAL_BUILDER
                mealBuilderFoodEditIndex = null
                viewModel.openFoodEditor(blankFoodDraft(blankFoodName, blankIngredientName))
            },
            onEditFood = { index ->
                foodEditorTarget = FoodEditorTarget.MEAL_BUILDER
                mealBuilderFoodEditIndex = index
                viewModel.openFoodEditor(mealItems[index].toFoodDraft())
            },
            onScanProduct = {
                scanFlow = ScanFlow.ADD_TO_MEAL
                showBarcodeScan = true
            },
            onPickPreset = {
                savedFoodSheetMode = SavedFoodSheetMode.PICK_FOR_MEAL
                showSavedFoodSheet = true
            },
            onDismiss = {
                showMealBuilder = false
                mealBuilderInitial = null
                editingMealPreset = null
                mealItems.clear()
                viewModel.dismissMealDraft()
            }
        )
    }

    if (showBarcodeScan) {
        BarcodeScanDialog(
            isLookingUp = barcodeLookupLoading,
            barcodeExample = regionPack.barcodeExample,
            onBarcode = { code ->
                viewModel.lookupBarcode(
                    barcode = code,
                    onSuccess = { product ->
                        showBarcodeScan = false
                        pendingProduct = product
                    },
                    onProductUnavailable = {
                        showBarcodeScan = false
                        unavailableBarcode = it
                    }
                )
            },
            onDismiss = {
                showBarcodeScan = false
                scanFlow = null
            },
            onCameraPermissionDenied = {
                SystemToast.show(context, context.getString(R.string.main_camera_permission_not_allowed))
            }
        )
    }

    unavailableBarcode?.let { barcode ->
        OpenFoodFactsProductUnavailableDialog(
            barcode = barcode,
            onDismiss = {
                unavailableBarcode = null
                showBarcodeScan = true
            }
        )
    }

    pendingProduct?.let { product ->
        val isMealAdd = scanFlow == ScanFlow.ADD_TO_MEAL
        ScannedProductDialog(
            product = product,
            isSaving = false,
            primaryLabel = if (isMealAdd) stringResource(R.string.main_add_to_meal) else "Save food",
            onPrimary = { confirmed ->
                when (scanFlow) {
                    ScanFlow.ADD_TO_MEAL -> mealItems.add(confirmed.toFoodEntry())
                    ScanFlow.SAVE_FOOD, null -> viewModel.saveScannedProductAsSavedFood(confirmed)
                }
                pendingProduct = null
                scanFlow = null
            },
            secondaryLabel = if (isMealAdd) null else stringResource(R.string.main_log_today),
            onSecondary = if (isMealAdd) {
                null
            } else {
                { confirmed ->
                    viewModel.logScannedProduct(confirmed)
                    pendingProduct = null
                    scanFlow = null
                }
            },
            onDismiss = {
                pendingProduct = null
                scanFlow = null
            }
        )
    }

    if (showDonationDialog) {
        DonationDialog(
            onDismiss = { showDonationDialog = false },
            onShowDonors = {
                showDonationDialog = false
                viewModel.openDonorGallery()
            },
        )
    }

    if (showTelegramJoinDialog) {
        TelegramJoinDialog(
            onDismiss = { showTelegramJoinDialog = false },
        )
    }

    if (donationReminderVisible) {
        DonationReminderDialog(
            onSoftDismiss = viewModel::dismissDonationReminderSoft,
            onAlreadyPaid = viewModel::onDonationReminderAlreadyPaid,
            onPay = viewModel::onDonationReminderPay,
        )
    }

    if (alreadyPaidPromptVisible) {
        AlreadyPaidDonorPrompt(
            supportId = settings.supportId,
            developerEmail = DEVELOPER_EMAIL,
            onDismiss = viewModel::dismissAlreadyPaidPrompt,
        )
    }

    if (newDonorsThankYou.isNotEmpty()) {
        NewDonorsThankYouDialog(
            donors = newDonorsThankYou,
            onDismiss = viewModel::dismissNewDonorsThankYou,
        )
    }

    donorGallery?.let { donors ->
        DonorsGalleryDialog(
            donors = donors,
            onDismiss = viewModel::dismissDonorGallery,
        )
    }

    gifSuggestion?.let { suggestion ->
        GifSuggestionDialog(
            suggestion = suggestion,
            onAccept = viewModel::acceptGifSuggestion,
            onDeny = viewModel::dismissGifSuggestion,
        )
    }

    if (showWorkoutDialog) {
        WorkoutLogDialog(
            state = workoutLogState,
            pickerExercises = exercisePickerExercises,
            exerciseUsages = exerciseUsages,
            bodyPartFilters = exerciseCatalogBodyParts,
            equipmentFilters = exerciseCatalogEquipments,
            pinnedBodyPartFilters = pinnedWorkoutBodyPartFilters,
            pinnedEquipmentFilters = pinnedWorkoutEquipmentFilters,
            catalogLoading = exerciseCatalogLoading,
            isClassifyingCustom = customExerciseClassifying,
            isInferringExercises = workoutInferring,
            isNamingWorkout = workoutNaming,
            isAiOnline = isAiOnline,
            onClassifyCustom = viewModel::classifyCustomExercise,
            onDeleteCustomExercise = viewModel::deleteCustomExercise,
            onInferExercises = viewModel::inferExercisesFromDescription,
            onSuggestName = viewModel::suggestWorkoutName,
            onRecordPick = viewModel::recordExercisePick,
            onToggleFavorite = viewModel::setExerciseFavorite,
            onPromoteBodyPartFilter = viewModel::promoteWorkoutBodyPartFilter,
            onPromoteEquipmentFilter = viewModel::promoteWorkoutEquipmentFilter,
            onSave = viewModel::logWorkoutSession,
            onDismiss = {
                showWorkoutDialog = false
                viewModel.consumeWorkoutSaved()
            }
        )
    }

    editingWorkout?.let { editing ->
        WorkoutLogDialog(
            state = workoutLogState,
            initialDraft = editing.draft,
            initialTimestamp = editing.timestamp,
            realToday = realToday,
            pickerExercises = exercisePickerExercises,
            exerciseUsages = exerciseUsages,
            bodyPartFilters = exerciseCatalogBodyParts,
            equipmentFilters = exerciseCatalogEquipments,
            pinnedBodyPartFilters = pinnedWorkoutBodyPartFilters,
            pinnedEquipmentFilters = pinnedWorkoutEquipmentFilters,
            catalogLoading = exerciseCatalogLoading,
            isClassifyingCustom = customExerciseClassifying,
            isInferringExercises = workoutInferring,
            isNamingWorkout = workoutNaming,
            isAiOnline = isAiOnline,
            onClassifyCustom = viewModel::classifyCustomExercise,
            onDeleteCustomExercise = viewModel::deleteCustomExercise,
            onInferExercises = viewModel::inferExercisesFromDescription,
            onSuggestName = viewModel::suggestWorkoutName,
            onRecordPick = viewModel::recordExercisePick,
            onToggleFavorite = viewModel::setExerciseFavorite,
            onPromoteBodyPartFilter = viewModel::promoteWorkoutBodyPartFilter,
            onPromoteEquipmentFilter = viewModel::promoteWorkoutEquipmentFilter,
            onSave = viewModel::saveEditingWorkout,
            onDismiss = viewModel::dismissWorkoutDetails
        )
    }

    if (showTextDialog) {
        TextLogDialog(
            foodLogHint = regionPack.foodLogHint,
            aiProviderLabel = stringResource(settings.provider.displayNameRes()),
            onDismiss = { showTextDialog = false },
            onSubmit = { text ->
                showTextDialog = false
                foodEditorTarget = FoodEditorTarget.LOG_MEAL
                mealBuilderFoodEditIndex = null
                viewModel.analyzeText(text)
            }
        )
    }

    analysisState.clarificationMessage?.let { message ->
        ClarificationDialog(
            message = message,
            onDismiss = viewModel::dismissClarification,
            onSubmit = viewModel::submitClarification
        )
    }

    // Meal review uses VM mealDraft only (no local mirror). Hide while meal builder is open.
    val mealReviewDraft = analysisState.mealDraft
    if (mealReviewDraft != null && !showMealBuilder) {
        val draft = mealReviewDraft
        val editingMeal = analysisState.editingFoodLogId != null
        val editingPreset = editingMealPreset != null
        val saveAsPresetOnly = mealReviewSavesAsPreset && !editingMeal
        MealReviewDialog(
            draft = draft,
            isEditing = editingMeal || editingPreset,
            saveAsPresetOnly = saveAsPresetOnly,
            isReanalyzing = analysisState.isReanalyzing,
            isAiOnline = isAiOnline,
            reviewMessage = analysisState.reviewMessage,
            onReviewMessageShown = viewModel::consumeReviewMessage,
            onConfirm = { confirmed ->
                viewModel.confirmMeal(confirmed)
                mealReviewSavesAsPreset = false
                editingMealPreset = null
            },
            onSaveAsPreset = { mealDraft ->
                val existing = editingMealPreset
                if (existing != null) {
                    viewModel.updateMealPreset(existing, mealDraft)
                    SystemToast.show(context, context.getString(R.string.main_updated, mealDraft.name))
                } else {
                    viewModel.saveMealDraftAsPreset(mealDraft)
                    SystemToast.show(context, context.getString(R.string.main_saved_meal_preset, mealDraft.name))
                }
                if (saveAsPresetOnly) {
                    mealReviewSavesAsPreset = false
                    editingMealPreset = null
                    viewModel.dismissMealDraft()
                }
            },
            onEditFood = { index, _ ->
                foodEditorTarget = FoodEditorTarget.MEAL_REVIEW
                viewModel.editMealDraftFood(index)
            },
            onRemoveFood = viewModel::removeMealDraftFood,
            onQuantityChange = viewModel::setMealDraftFoodQuantity,
            onAddFood = {
                foodEditorTarget = FoodEditorTarget.MEAL_REVIEW
                viewModel.openFoodEditor(
                    blankFoodDraft(blankFoodName, blankIngredientName),
                    mealFoodIndex = null
                )
            },
            onReanalyze = viewModel::reanalyzeMeal,
            onNameChange = viewModel::setMealDraftName,
            onTimestampChange = viewModel::setMealDraftTimestamp,
            onDismiss = {
                mealReviewSavesAsPreset = false
                editingMealPreset = null
                viewModel.dismissMealDraft()
            }
        )
    }

    analysisState.foodDraft?.let { draft ->
        val nestedInMeal = foodEditorTarget == FoodEditorTarget.MEAL_REVIEW
        val editingNestedFood = nestedInMeal && analysisState.editingMealFoodIndex != null
        FoodReviewDialog(
            draft = draft,
            isReanalyzing = analysisState.isReanalyzing,
            reviewMessage = analysisState.reviewMessage,
            onReviewMessageShown = viewModel::consumeReviewMessage,
            title = when (foodEditorTarget) {
                FoodEditorTarget.MEAL_REVIEW ->
                    if (editingNestedFood) stringResource(R.string.food_review_edit_food)
                    else stringResource(R.string.food_review_add_food)
                else -> stringResource(R.string.food_review_food)
            },
            showLogDate = foodEditorTarget == FoodEditorTarget.LOG_MEAL,
            isAiOnline = isAiOnline,
            confirmLabel = when (foodEditorTarget) {
                FoodEditorTarget.SAVE_LIBRARY -> stringResource(R.string.main_save_food)
                FoodEditorTarget.MEAL_BUILDER -> stringResource(R.string.main_add_to_meal)
                FoodEditorTarget.MEAL_REVIEW ->
                    if (editingNestedFood) stringResource(R.string.food_review_done)
                    else stringResource(R.string.main_add_to_meal)
                FoodEditorTarget.LOG_MEAL ->
                    if (analysisState.editingFoodLogId != null) {
                        stringResource(R.string.main_update_food)
                    } else {
                        stringResource(R.string.food_review_log_food)
                    }
            },
            showSaveAsPreset = foodEditorTarget == FoodEditorTarget.LOG_MEAL,
            onConfirm = { confirmed ->
                when (foodEditorTarget) {
                    FoodEditorTarget.LOG_MEAL -> {
                        mealReviewSavesAsPreset = false
                        viewModel.confirmFood(confirmed)
                    }
                    FoodEditorTarget.MEAL_BUILDER -> {
                        val entry = confirmed.toFoodEntry()
                        val idx = mealBuilderFoodEditIndex
                        if (idx != null && idx in mealItems.indices) {
                            mealItems[idx] = entry
                        } else {
                            mealItems.add(entry)
                        }
                        mealBuilderFoodEditIndex = null
                        viewModel.dismissFoodDraft()
                    }
                    FoodEditorTarget.MEAL_REVIEW -> {
                        if (analysisState.editingMealFoodIndex != null) {
                            viewModel.applyMealFoodEdit(confirmed)
                        } else {
                            viewModel.addMealDraftFood(confirmed.toFoodEntry())
                            viewModel.dismissFoodDraft()
                        }
                    }
                    FoodEditorTarget.SAVE_LIBRARY -> {
                        viewModel.saveDraftAsSavedFood(confirmed)
                        SystemToast.show(
                            context,
                            context.getString(R.string.main_saved_food_library, confirmed.dishName)
                        )
                        viewModel.dismissFoodDraft()
                    }
                }
            },
            onSaveAsPreset = viewModel::saveDraftAsSavedFood,
            onReanalyze = viewModel::reanalyzeFood,
            onDismiss = {
                mealBuilderFoodEditIndex = null
                viewModel.dismissFoodDraft()
            }
        )
    }

    analysisState.rawAiJson?.let { json ->
        val clipboard = LocalClipboard.current
        AlertDialog(
            onDismissRequest = viewModel::consumeRawAiJson,
            title = { Text(stringResource(R.string.main_raw_ai_json)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(json, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::consumeRawAiJson) { Text(stringResource(R.string.donate_close)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(ClipData.newPlainText("raw_ai_json", json))
                            )
                        }
                        SystemToast.show(context, context.getString(R.string.main_copied))
                    }
                ) { Text(stringResource(R.string.main_copy)) }
            }
        )
    }

    analysisState.errorDialogMessage?.let { message ->
        AiErrorDialog(
            title = analysisState.errorDialogTitle ?: stringResource(R.string.main_something_went_wrong),
            message = message,
            onDismiss = viewModel::dismissErrorDialog
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(stringResource(R.string.main_replace_all_data)) },
            text = {
                Text(
                    stringResource(R.string.main_importing_this_backup_will_replace_your)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val importUri = uri
                    pendingImportUri = null
                    importPassword = ""
                    importPasswordError = null
                    importPasswordAttempts = 0
                    viewModel.importData(importUri) {
                        // The provider runs on Dispatchers.IO (BackupManager.importFrom), so publish
                        // the prompt state and capture the continuation on the main thread —
                        // otherwise the dialog never recomposes and the import hangs forever.
                        withContext(Dispatchers.Main) {
                            suspendCancellableCoroutine { cont ->
                                importPasswordContinuation = cont
                                importPasswordError =
                                    if (importPasswordAttempts > 0) {
                                        context.getString(R.string.main_incorrect_password)
                                    } else {
                                        null
                                    }
                                importPasswordPromptUri = importUri
                            }
                        }
                    }
                }) { Text(stringResource(R.string.main_replace)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // Export dialog: optional password with confirmation (8–128, masked)
    if (showExportDialog) {
        val exportIsBlank = exportPassword.isEmpty() || exportPassword.all { it.isWhitespace() }
        val exportPasswordsMatch = exportPassword == exportConfirmPassword
        val exportIssue = if (exportIsBlank) null else com.anant.fitbuddy.data.backup.crypto.BackupPasswordValidator.validate(exportPassword)
        val exportValidationError = when {
            exportIssue == com.anant.fitbuddy.data.backup.crypto.BackupPasswordValidator.Issue.TOO_SHORT ->
                stringResource(R.string.backup_password_too_short)
            exportIssue == com.anant.fitbuddy.data.backup.crypto.BackupPasswordValidator.Issue.TOO_LONG ->
                stringResource(R.string.backup_password_too_long)
            exportIssue == com.anant.fitbuddy.data.backup.crypto.BackupPasswordValidator.Issue.TOO_COMMON ->
                stringResource(R.string.backup_password_too_common)
            exportIssue == com.anant.fitbuddy.data.backup.crypto.BackupPasswordValidator.Issue.TOO_SIMPLE ->
                stringResource(R.string.backup_password_too_simple)
            !exportIsBlank && exportConfirmPassword.isNotEmpty() && !exportPasswordsMatch ->
                stringResource(R.string.main_passwords_do_not_match)
            else -> null
        }
        val canExport = exportValidationError == null && (exportIsBlank || exportPasswordsMatch)
        AlertDialog(
            onDismissRequest = {
                showExportDialog = false
                exportPassword = ""
                exportConfirmPassword = ""
            },
            title = { Text(stringResource(R.string.main_share_backup)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.main_optionally_protect_this_backup_with_a),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.size(12.dp))
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text(stringResource(R.string.main_password_optional)) },
                        singleLine = true,
                        visualTransformation =
                            androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        isError = exportValidationError != null &&
                            exportValidationError != stringResource(R.string.main_passwords_do_not_match),
                        supportingText = exportValidationError?.let { error ->
                            { Text(error, color = MaterialTheme.colorScheme.error) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exportIsBlank) {
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.backup_export_unencrypted_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Spacer(Modifier.size(8.dp))
                        OutlinedTextField(
                            value = exportConfirmPassword,
                            onValueChange = { exportConfirmPassword = it },
                            label = { Text(stringResource(R.string.main_confirm_password)) },
                            singleLine = true,
                            visualTransformation =
                                androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            isError = exportConfirmPassword.isNotEmpty() && !exportPasswordsMatch,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pw = exportPassword
                        val password = if (pw.isNotEmpty()) pw.toCharArray() else null
                        viewModel.exportData(context, password)
                        exportPassword = ""
                        exportConfirmPassword = ""
                        showExportDialog = false
                    },
                    enabled = canExport
                ) {
                    Text(
                        stringResource(
                            if (exportIsBlank) R.string.backup_export_share_unencrypted
                            else R.string.backup_export_share_encrypted
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    exportPassword = ""
                    exportConfirmPassword = ""
                }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // Import password dialog: shown only when the backup is encrypted (up to 5 attempts)
    if (importPasswordPromptUri != null) {
        AlertDialog(
            onDismissRequest = {
                importPasswordContinuation?.resumeWith(Result.success(null))
                importPasswordContinuation = null
                importPasswordPromptUri = null
                importPassword = ""
                importPasswordError = null
            },
            title = { Text(stringResource(R.string.main_password_required)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.main_this_backup_is_encrypted_enter_the),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (importPasswordAttempts > 0 && importPasswordError != null) {
                        Spacer(Modifier.size(4.dp))
                        Text(
                            importPasswordError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.size(12.dp))
                    OutlinedTextField(
                        value = importPassword,
                        onValueChange = { importPassword = it },
                        label = { Text(stringResource(R.string.main_password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importPasswordAttempts > 0) {
                        Spacer(Modifier.size(4.dp))
                        Text(
                            stringResource(R.string.main_attempt_5, (importPasswordAttempts + 1).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pw = importPassword.toCharArray()
                        importPassword = ""
                        importPasswordAttempts++
                        importPasswordPromptUri = null
                        importPasswordContinuation?.resumeWith(Result.success(pw))
                        importPasswordContinuation = null
                    },
                    enabled = importPassword.isNotEmpty()
                ) { Text(stringResource(R.string.main_unlock)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    importPasswordContinuation?.resumeWith(Result.success(null))
                    importPasswordContinuation = null
                    importPasswordPromptUri = null
                    importPassword = ""
                    importPasswordError = null
                }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // Cloud restore password dialog: shown only when Support-ID decryption fails
    if (cloudRestorePasswordPrompt) {
        AlertDialog(
            onDismissRequest = {
                cloudRestorePasswordContinuation?.resumeWith(Result.success(null))
                cloudRestorePasswordContinuation = null
                cloudRestorePasswordPrompt = false
                cloudRestorePassword = ""
                cloudRestorePasswordError = null
            },
            title = { Text(stringResource(R.string.main_password_required)) },
            text = {
                Column {
                    Text(
                        cloudRestorePasswordError ?: stringResource(R.string.main_enter_password_cloud_backup),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (cloudRestorePasswordError != null)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.size(12.dp))
                    OutlinedTextField(
                        value = cloudRestorePassword,
                        onValueChange = { cloudRestorePassword = it },
                        label = { Text(stringResource(R.string.main_password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pw = cloudRestorePassword.toCharArray()
                        cloudRestorePassword = ""
                        cloudRestorePasswordPrompt = false
                        cloudRestorePasswordError = null
                        cloudRestorePasswordContinuation?.resumeWith(Result.success(pw))
                        cloudRestorePasswordContinuation = null
                    },
                    enabled = cloudRestorePassword.isNotEmpty()
                ) { Text(stringResource(R.string.main_unlock)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    cloudRestorePasswordContinuation?.resumeWith(Result.success(null))
                    cloudRestorePasswordContinuation = null
                    cloudRestorePasswordPrompt = false
                    cloudRestorePassword = ""
                    cloudRestorePasswordError = null
                }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    /** GitHub: open APK download URL. F-Droid: open client / website. */
    fun proceedWithUpdate(downloadUrl: String) {
        if (updateState.updateInfo?.channel == UpdateChannel.FDROID) {
            viewModel.openFdroidUpdate(context)
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            viewModel.onUpdateDownloadOpened()
        } catch (e: Exception) {
            viewModel.failOpenUpdateDownload(
                e.message?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.main_could_not_open_download_link)
            )
        }
    }

    // After Export backup & update succeeds with a fresh backup timestamp, continue the update.
    LaunchedEffect(
        updateState.backupCompleted,
        updateState.pendingDownloadUrlAfterBackup,
        settings.lastSuccessfulBackupAt
    ) {
        val url = updateState.pendingDownloadUrlAfterBackup ?: return@LaunchedEffect
        if (!updateState.backupCompleted) return@LaunchedEffect
        if (!settings.hasFreshSuccessfulBackup()) return@LaunchedEffect
        proceedWithUpdate(url)
    }

    UpdatePromptDialogs(
        updateState = updateState,
        cloudBackupEnabled = settings.cloudBackupEnabled,
        onDismissUpdatePrompt = viewModel::dismissUpdatePrompt,
        onExportBackupAndUpdate = { downloadUrl ->
            viewModel.beginExportBackupAndUpdate(context, downloadUrl)
        },
        onSkipBackupAndUpdate = ::proceedWithUpdate,
    )
}

@Composable
private fun OpenFoodFactsProductUnavailableDialog(
    barcode: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val offInstalled = remember(context) { OpenFoodFactsLauncher.isInstalled(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null) },
        title = { Text(stringResource(R.string.main_product_not_found)) },
        text = {
            Text(
                stringResource(
                    if (offInstalled) {
                        R.string.main_barcode_read_but_open_food_facts_open_app
                    } else {
                        R.string.main_barcode_read_but_open_food_facts_has
                    },
                    barcode
                )
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    OpenFoodFactsLauncher.open(context, barcode)
                }
            ) {
                Text(
                    stringResource(
                        if (offInstalled) {
                            R.string.main_open_open_food_facts
                        } else {
                            R.string.main_install_add
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.main_keep_scanning)) }
        }
    )
}

@Composable
private fun AiErrorDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null) },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_ok)) }
        }
    )
}

@Composable
private fun TextLogDialog(
    foodLogHint: String,
    aiProviderLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var showPrivacyPreview by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_describe_it)) },
        text = {
            Column {
                Text(
                    foodLogHint,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.main_food_or_activity)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                TextButton(
                    onClick = { showPrivacyPreview = !showPrivacyPreview },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text(
                        text = stringResource(R.string.privacy_preview_toggle),
                        style = androidx.compose.material3.MaterialTheme.typography.labelMedium
                    )
                }
                if (showPrivacyPreview) {
                    Text(
                        text = stringResource(R.string.privacy_preview_meal_body, aiProviderLabel),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.privacy_preview_free_tier_note),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(text.trim()) },
                enabled = text.isNotBlank()
            ) { Text(stringResource(R.string.main_analyze)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun ClarificationDialog(
    message: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var answer by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_quick_question)) },
        text = {
            Column {
                Text(message)
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text(stringResource(R.string.main_your_answer)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(answer.trim()) },
                enabled = answer.isNotBlank()
            ) { Text(stringResource(R.string.main_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

private fun christmasCountdown(context: android.content.Context): String {
    val today = java.time.LocalDate.now()
    var christmas = java.time.LocalDate.of(today.year, 12, 25)
    if (today.isAfter(christmas)) {
        return if (today.monthValue == 12) {
            context.getString(R.string.christmas_countdown_holidays)
        } else {
            christmas = christmas.plusYears(1)
            countdownDays(context, christmas, today)
        }
    }
    return when (val days = java.time.temporal.ChronoUnit.DAYS.between(today, christmas).toInt()) {
        0 -> context.getString(R.string.christmas_countdown_today)
        1 -> context.getString(R.string.christmas_countdown_tomorrow)
        else -> context.resources.getQuantityString(R.plurals.christmas_countdown_days, days, days)
    }
}

private fun countdownDays(
    context: android.content.Context,
    christmas: java.time.LocalDate,
    today: java.time.LocalDate,
): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, christmas).toInt()
    return context.resources.getQuantityString(R.plurals.christmas_countdown_days, days, days)
}

private fun dashboardGreeting(
    context: android.content.Context,
    firstName: String,
    festive: Boolean = false,
): String {
    val now = java.util.Calendar.getInstance()
    val hour = now.get(java.util.Calendar.HOUR_OF_DAY)
    val period = when {
        festive && now.get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER ->
            context.getString(R.string.main_merry_christmas)
        festive -> context.getString(R.string.main_happy_holidays)
        hour in 5..11 -> context.getString(R.string.main_good_morning)
        hour in 12..16 -> context.getString(R.string.main_good_afternoon)
        hour in 17..20 -> context.getString(R.string.main_good_evening)
        else -> context.getString(R.string.main_good_night)
    }
    val name = firstName.trim()
    return if (name.isEmpty()) period else "$period, $name"
}

@Composable
private fun NamePromptDialog(onSave: (firstName: String, lastName: String) -> Unit) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    val canSave = firstName.trim().isNotEmpty()
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.main_what_s_your_name)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.main_we_ll_use_your_first_name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text(stringResource(R.string.main_first_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text(stringResource(R.string.main_last_name_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(firstName.trim(), lastName.trim()) },
                enabled = canSave
            ) { Text(stringResource(R.string.food_save)) }
        }
    )
}
