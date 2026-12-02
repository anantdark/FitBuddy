package com.anant.fitbuddy

import android.app.Application
import com.anant.fitbuddy.crash.CrashReporter
import com.anant.fitbuddy.crash.HeartbeatInfo
import com.anant.fitbuddy.crash.HeartbeatKind
import com.anant.fitbuddy.crash.HeartbeatScheduler
import com.anant.fitbuddy.data.backup.BackupManager
import com.anant.fitbuddy.data.backup.crypto.BackupCrypto
import com.anant.fitbuddy.data.backup.mongo.CloudProxyAuth
import com.anant.fitbuddy.data.backup.mongo.MongoBackupScheduler
import com.anant.fitbuddy.data.database.AppDatabase
import com.anant.fitbuddy.data.remote.NetworkModule
import com.anant.fitbuddy.data.remote.OpenFoodFactsDataSource
import com.anant.fitbuddy.data.remote.RemoteAiDataSource
import com.anant.fitbuddy.data.remote.UpdateChecker
import com.anant.fitbuddy.data.remote.exercisedb.ExerciseCatalogRepository
import com.anant.fitbuddy.data.remote.gymgifs.GymGifsCatalogRepository
import com.anant.fitbuddy.data.healthconnect.HealthConnectManager
import com.anant.fitbuddy.data.healthconnect.HealthConnectSync
import com.anant.fitbuddy.data.repository.FitnessRepository
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import android.os.Build
import com.anant.fitbuddy.util.GifFirstFrameDecoder
import com.anant.fitbuddy.data.settings.AppLanguage
import com.anant.fitbuddy.data.settings.AppSettings
import com.anant.fitbuddy.data.settings.SettingsRepository
import com.anant.fitbuddy.reminders.DonationReminderReceiver
import com.anant.fitbuddy.reminders.DonationReminderScheduler
import com.anant.fitbuddy.reminders.ReminderReceiver
import com.anant.fitbuddy.reminders.ReminderScheduler
import com.anant.fitbuddy.util.DiagnosticLogger
import com.anant.fitbuddy.widget.FitBuddyWidgetUpdater
import com.anant.fitbuddy.widget.GlanceTrampolineGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Application-scoped service locator. Everything is created lazily and lives for the whole
 * process, which is exactly the lifetime we want for the DB and the repositories.
 */
class FitBuddyApp : Application(), ImageLoaderFactory {

    companion object {
        /**
         * Last versionCode that did not auto-enable crash reporting on upgrade.
         * Used only by [maybeEnableCrashReportingForUpgraders] — delete both when upgrades
         * from this code (F-Droid 3.2.81 / matching GitHub builds) are no longer relevant.
         */
        private const val CRASH_REPORTING_UPGRADE_OPT_IN_THROUGH = 81
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database by lazy { AppDatabase.getDatabase(this) }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }

    val healthConnectManager: HealthConnectManager by lazy { HealthConnectManager(this) }

    val updateChecker: UpdateChecker by lazy {
        UpdateChecker(
            githubApi = NetworkModule.provideGithubApi(),
            fdroidApi = NetworkModule.provideFdroidApi(),
            okHttpClient = NetworkModule.okHttpClient(),
        )
    }

    val exerciseCatalogRepository: ExerciseCatalogRepository by lazy {
        ExerciseCatalogRepository(this)
    }

    val gymGifsCatalogRepository: GymGifsCatalogRepository by lazy {
        GymGifsCatalogRepository(this)
    }

    val healthConnectSync: HealthConnectSync by lazy {
        HealthConnectSync(
            context = this,
            manager = healthConnectManager,
            settingsRepository = settingsRepository,
            foodLogDao = database.foodLogDao(),
            bodyMeasurementDao = database.bodyMeasurementDao(),
            exerciseLogDao = database.exerciseLogDao(),
            userProfileDao = database.userProfileDao(),
            waterLogDao = database.waterLogDao(),
        )
    }

    val repository: FitnessRepository by lazy {
        FitnessRepository(
            userProfileDao = database.userProfileDao(),
            foodLogDao = database.foodLogDao(),
            mealFoodDao = database.mealFoodDao(),
            exerciseLogDao = database.exerciseLogDao(),
            savedFoodDao = database.savedFoodDao(),
            mealPresetDao = database.mealPresetDao(),
            exercisePresetDao = database.exercisePresetDao(),
            exerciseUsageDao = database.exerciseUsageDao(),
            bodyMeasurementDao = database.bodyMeasurementDao(),
            workoutSessionDao = database.workoutSessionDao(),
            workoutExerciseDao = database.workoutExerciseDao(),
            waterLogDao = database.waterLogDao(),
            exerciseCatalogRepository = exerciseCatalogRepository,
            gymGifsCatalogRepository = gymGifsCatalogRepository,
            remoteAiDataSource = RemoteAiDataSource(
                api = NetworkModule.provideAiApi(),
                moshi = NetworkModule.moshi
            ),
            openFoodFactsDataSource = OpenFoodFactsDataSource(
                api = NetworkModule.provideOpenFoodFactsApi()
            ),
            settingsRepository = settingsRepository,
            backupManager = BackupManager(
                context = this,
                userProfileDao = database.userProfileDao(),
                foodLogDao = database.foodLogDao(),
                mealFoodDao = database.mealFoodDao(),
                exerciseLogDao = database.exerciseLogDao(),
                savedFoodDao = database.savedFoodDao(),
                mealPresetDao = database.mealPresetDao(),
                exercisePresetDao = database.exercisePresetDao(),
                exerciseUsageDao = database.exerciseUsageDao(),
                bodyMeasurementDao = database.bodyMeasurementDao(),
                workoutSessionDao = database.workoutSessionDao(),
                workoutExerciseDao = database.workoutExerciseDao(),
                waterLogDao = database.waterLogDao(),
                settingsRepository = settingsRepository,
                crypto = BackupCrypto(NetworkModule.moshi),
                moshi = NetworkModule.moshi
            ),
            healthConnectSync = healthConnectSync,
            onLocalDataChanged = { FitBuddyWidgetUpdater.notifyDataChanged(this) },
        )
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .components {
                // First-frame GIF decoder must be registered before the animated ones so
                // list thumbs that set PARAM_STATIC_GIF stay static.
                add(GifFirstFrameDecoder.Factory())
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()

    override fun onCreate() {
        super.onCreate()
        // Before any activity: a widget tap can be the thing that starts this process.
        GlanceTrampolineGuard.install(this)
        // Start loading the first-frame theme cache off the main thread.
        getSharedPreferences(com.anant.fitbuddy.data.settings.ThemeCache.NAME, MODE_PRIVATE)
        CloudProxyAuth.install(this)
        FitBuddyWidgetUpdater.requestUpdate(this)
        val settings = runBlocking {
            settingsRepository.ensureSupportId()
            // Fold legacy dedicated OpenAI → OpenAI-compatible before anything reads settings.
            settingsRepository.persistLegacyOpenAiMigrationIfNeeded()
            settingsRepository.clearLegacySentryRoutingPrefs()
            maybeEnableCrashReportingForUpgraders()
            settingsRepository.settings.first()
        }
        // Before any Activity: pin UI language (default English) from DataStore.
        AppLanguage.apply(settings.appLanguage)
        CrashReporter.init(
            app = this,
            enabled = settings.crashReportingEnabled,
            supportId = settings.supportId
        )
        DiagnosticLogger.init(this)
        DiagnosticLogger.setEnabled(
            settings.diagnosticLoggingEnabled,
            settings,
            restartSession = false
        )
        NetworkModule.setVerboseHttpLogging(settings.verboseHttpLogging)
        appScope.launch {
            runCatching { exerciseCatalogRepository.ensureLoaded() }
            // Skip Room until MainActivity resolves a newer-schema downgrade prompt.
            if (AppDatabase.downgradeInfoOrNull(this@FitBuddyApp) == null) {
                // Existing installs: mint signup_date from earliest food/exercise log once.
                runCatching { repository.ensureSignupDateFromLogs() }
            }
        }
        ReminderReceiver.ensureChannel(this)
        DonationReminderReceiver.ensureChannel(this)
        ReminderScheduler.applyFromSettings(this, settings)
        DonationReminderScheduler.applyFromSettings(this, settings)
        // Cancel legacy weekly Atlas alarms (replaced by startup + 12h debounce).
        MongoBackupScheduler.cancel(this)
        appScope.launch {
            settingsRepository.settings
                .map { it.appLanguage }
                .distinctUntilChanged()
                .collect { tag -> AppLanguage.apply(tag) }
        }
        appScope.launch {
            settingsRepository.settings
                .map { s ->
                    Triple(
                        s.dailyLogReminderEnabled,
                        s.dailyLogReminderHour to s.dailyLogReminderMinute,
                        s.verboseHttpLogging
                    )
                }
                .distinctUntilChanged()
                .collect { (enabled, time, verboseHttp) ->
                    val (hour, minute) = time
                    NetworkModule.setVerboseHttpLogging(verboseHttp)
                    if (enabled) {
                        ReminderScheduler.scheduleNext(this@FitBuddyApp, hour, minute)
                    } else {
                        ReminderScheduler.cancel(this@FitBuddyApp)
                    }
                }
        }
        appScope.launch {
            settingsRepository.settings
                .map { s ->
                    s.donationReminderEnabled to s.donationLastNudgeAt
                }
                .distinctUntilChanged()
                .collect { (enabled, _) ->
                    val latest = settingsRepository.settings.first()
                    if (enabled) {
                        DonationReminderScheduler.scheduleNext(this@FitBuddyApp, latest)
                    } else {
                        DonationReminderScheduler.cancel(this@FitBuddyApp)
                    }
                }
        }
        appScope.launch {
            settingsRepository.settings
                .map { it.diagnosticLoggingEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    // User toggles restart via ViewModel; here only sync off / resume-on.
                    if (!enabled) {
                        DiagnosticLogger.setEnabled(false, restartSession = false)
                    } else if (!DiagnosticLogger.isEnabled()) {
                        val s = settingsRepository.settings.first()
                        DiagnosticLogger.setEnabled(true, s, restartSession = false)
                    }
                }
        }
        appScope.launch {
            maybeAutoUploadCloudBackup()
        }
        // Upgrade pulse + daily catch-up run off the main thread; the UTC-midnight alarm
        // covers days the process never starts.
        Thread({
            runBlocking(Dispatchers.IO) {
                maybeSendUpdateHeartbeat()
                maybeSendDailyHeartbeatCatchUp()
            }
        }, "fitbuddy-heartbeat").start()
        HeartbeatScheduler.schedule(this)
    }

    /** Startup auto-upload when opted in and outside the 12h debounce window. */
    private suspend fun maybeAutoUploadCloudBackup() {
        val settings = settingsRepository.settings.first()
        if (!repository.shouldAutoUploadNow(settings)) return
        runCatching { repository.uploadMongoBackup() }
    }

    /**
     * Temporary upgrade opt-in: existing installs from [CRASH_REPORTING_UPGRADE_OPT_IN_THROUGH]
     * or older get crash reporting turned on once. Fresh installs are untouched so onboarding
     * keeps the user's choice. Delete this method (and its call site) when upgrades from that
     * version are no longer relevant.
     */
    private suspend fun maybeEnableCrashReportingForUpgraders() {
        val previous = settingsRepository.lastKnownVersionCode()
        val current = BuildConfig.VERSION_CODE
        when {
            previous == null -> {
                // Older install before version tracking: opt in only if an account already exists.
                val snapshot = settingsRepository.settings.first()
                val hasAccount =
                    runCatching { repository.hasBasicsConfiguredProfile() }.getOrDefault(false) ||
                        snapshot.region.isNotBlank() ||
                        snapshot.signupDate.isNotBlank()
                if (hasAccount) settingsRepository.setCrashReportingEnabled(true)
            }
            previous <= CRASH_REPORTING_UPGRADE_OPT_IN_THROUGH && current > previous -> {
                settingsRepository.setCrashReportingEnabled(true)
            }
        }
    }

    /**
     * On upgrade: one "FitBuddy update heartbeat" (independent of the daily alarm).
     * Fresh installs only seed the stored version code (no update pulse).
     */
    private suspend fun maybeSendUpdateHeartbeat() {
        val settings = settingsRepository.settings.first()
        val info = heartbeatInfo(settings)
        val current = BuildConfig.VERSION_CODE
        val previous = settingsRepository.lastKnownVersionCode()

        if (previous == null) {
            settingsRepository.setLastKnownVersionCode(current)
        } else if (current > previous) {
            if (CrashReporter.sendHeartbeat(info, HeartbeatKind.UPDATE)) {
                settingsRepository.setLastKnownVersionCode(current)
            }
        } else if (current != previous) {
            // Downgrade / same-channel swap — sync without an update pulse.
            settingsRepository.setLastKnownVersionCode(current)
        }
    }

    /**
     * If today's fleet heartbeat has not run yet, send it now. Covers Doze-delayed midnight
     * alarms whenever the app actually starts.
     */
    private suspend fun maybeSendDailyHeartbeatCatchUp() {
        val today = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()
        if (settingsRepository.lastHeartbeatUtcDay() == today) return
        val settings = settingsRepository.settings.first()
        val sent = CrashReporter.sendHeartbeat(heartbeatInfo(settings), HeartbeatKind.DAILY)
        if (sent) {
            settingsRepository.markHeartbeatSent(today)
        }
    }

    private suspend fun heartbeatInfo(settings: AppSettings): HeartbeatInfo {
        val recordCount = runCatching { repository.getTotalRecordCount() }.getOrDefault(0)
        return HeartbeatInfo(
            aiProvider = settings.provider.name,
            recordCount = recordCount,
            isDeveloper = settings.developerModeUnlocked,
            signupDate = settings.signupDate,
            username = settings.sentryUsername
        )
    }
}
