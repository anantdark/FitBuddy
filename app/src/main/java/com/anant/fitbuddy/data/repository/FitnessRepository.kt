package com.anant.fitbuddy.data.repository

import android.net.Uri
import android.util.Base64
import android.util.Log
import com.anant.fitbuddy.BuildConfig
import com.anant.fitbuddy.data.backup.BackupChunkIds
import com.anant.fitbuddy.data.backup.BackupChunkMerger
import com.anant.fitbuddy.data.backup.BackupContentHasher
import com.anant.fitbuddy.data.backup.BackupData
import com.anant.fitbuddy.data.backup.BackupErrorMessages
import com.anant.fitbuddy.data.backup.BackupImportResult
import com.anant.fitbuddy.data.backup.BackupManager
import com.anant.fitbuddy.data.backup.BackupTipBuilder
import com.anant.fitbuddy.data.backup.CloudUploadResult
import com.anant.fitbuddy.data.backup.FrozenBackupIndex
import com.anant.fitbuddy.data.backup.FrozenBackupIndexJson
import com.anant.fitbuddy.data.backup.crypto.BackupFormat
import com.anant.fitbuddy.data.backup.crypto.BackupPasswordStore
import com.anant.fitbuddy.data.backup.crypto.OpenResult
import com.anant.fitbuddy.data.backup.mongo.CloudProxyAuth
import com.anant.fitbuddy.data.backup.mongo.MongoBackupRepository
import com.anant.fitbuddy.data.backup.mongo.MongoUriVault
import com.anant.fitbuddy.data.remote.NetworkModule
import com.anant.fitbuddy.data.database.BodyMeasurement
import com.anant.fitbuddy.data.database.BodyMeasurementDao
import com.anant.fitbuddy.data.database.ExerciseDailySummary
import com.anant.fitbuddy.data.database.ExerciseLog
import com.anant.fitbuddy.data.database.ExerciseLogDao
import com.anant.fitbuddy.data.database.FoodDailySummary
import com.anant.fitbuddy.data.database.FoodLog
import com.anant.fitbuddy.data.database.FoodLogDao
import com.anant.fitbuddy.data.database.MealFood
import com.anant.fitbuddy.data.database.MealFoodDao
import com.anant.fitbuddy.data.database.MealPreset
import com.anant.fitbuddy.data.database.MealPresetDao
import com.anant.fitbuddy.data.database.SavedFood
import com.anant.fitbuddy.data.database.SavedFoodDao
import com.anant.fitbuddy.data.database.FoodTotals
import com.anant.fitbuddy.data.database.ExercisePreset
import com.anant.fitbuddy.data.database.ExercisePresetDao
import com.anant.fitbuddy.data.database.ExerciseUsage
import com.anant.fitbuddy.data.database.ExerciseUsageDao
import com.anant.fitbuddy.data.database.UserProfile
import com.anant.fitbuddy.data.database.UserProfileDao
import com.anant.fitbuddy.data.database.WaterDrinkKind
import com.anant.fitbuddy.data.database.WaterLog
import com.anant.fitbuddy.data.database.WaterLogDao
import com.anant.fitbuddy.data.database.WorkoutExercise
import com.anant.fitbuddy.data.database.WorkoutExerciseDao
import com.anant.fitbuddy.data.database.WorkoutSession
import com.anant.fitbuddy.data.database.WorkoutSessionDao
import com.anant.fitbuddy.data.model.CatalogExercise
import com.anant.fitbuddy.data.model.CustomCatalogEntry
import com.anant.fitbuddy.data.model.Equipment
import com.anant.fitbuddy.data.model.ExerciseLoggingMode
import com.anant.fitbuddy.data.model.GifSuggestion
import com.anant.fitbuddy.data.model.GifSuggestionSource
import com.anant.fitbuddy.data.remote.gymgifs.GymGifsCatalogRepository
import com.anant.fitbuddy.data.model.NutritionTargetHistory
import com.anant.fitbuddy.data.model.mergeCatalogWithCustoms
import com.anant.fitbuddy.data.model.ExerciseDraft
import com.anant.fitbuddy.data.model.classifyCustomExerciseOffline
import com.anant.fitbuddy.data.model.parseLoggingMode
import com.anant.fitbuddy.data.model.resolveLoggingMode
import com.anant.fitbuddy.data.model.toStorageValue
import com.anant.fitbuddy.data.model.FitnessTrackerResponse
import com.anant.fitbuddy.data.model.ExerciseAnalysis
import com.anant.fitbuddy.data.model.FoodAnalysis
import com.anant.fitbuddy.data.model.FoodEntryDraft
import com.anant.fitbuddy.data.model.FoodDraft
import com.anant.fitbuddy.data.model.MealDraft
import com.anant.fitbuddy.data.region.AppRegion
import com.anant.fitbuddy.data.region.IndiaRegionPack
import com.anant.fitbuddy.data.region.RegionPack
import com.anant.fitbuddy.data.region.RegionPacks
import com.anant.fitbuddy.data.region.RegionalDish
import com.anant.fitbuddy.data.model.asSingleFoodDraftOrNull
import com.anant.fitbuddy.data.model.toFoodDraft
import com.anant.fitbuddy.data.model.toFoodEntry
import com.anant.fitbuddy.data.model.toMealDraft
import com.anant.fitbuddy.data.model.toPresetMealFood
import com.anant.fitbuddy.util.roundQty
import kotlin.math.roundToInt
import com.anant.fitbuddy.data.model.Ingredient
import com.anant.fitbuddy.data.model.IngredientDraft
import com.anant.fitbuddy.data.model.LoggedIngredient
import com.anant.fitbuddy.data.model.LogIconTopic
import com.anant.fitbuddy.data.model.Macros
import com.anant.fitbuddy.data.model.ModelOption
import com.anant.fitbuddy.data.model.ProgressChatTurn
import com.anant.fitbuddy.data.model.ProgressInsightResponse
import com.anant.fitbuddy.data.model.TargetPlanOptions
import com.anant.fitbuddy.data.model.TargetPlanResponse
import com.anant.fitbuddy.data.model.WorkoutCaloriesResponse
import com.anant.fitbuddy.data.model.WorkoutDraft
import com.anant.fitbuddy.data.model.ScannedProduct
import com.anant.fitbuddy.data.remote.OpenFoodFactsDataSource
import com.anant.fitbuddy.data.remote.RemoteAiDataSource
import com.anant.fitbuddy.data.remote.exercisedb.ExerciseCatalogRepository
import com.anant.fitbuddy.data.settings.AiProvider
import com.anant.fitbuddy.data.settings.AppSettings
import com.anant.fitbuddy.data.settings.FailoverLadders
import com.anant.fitbuddy.util.DeviceIdentity
import com.anant.fitbuddy.util.DiagnosticLogger
import com.anant.fitbuddy.data.healthconnect.HealthConnectSync
import com.anant.fitbuddy.data.healthconnect.HealthConnectSyncResult
import com.anant.fitbuddy.data.healthconnect.HealthConnectWellnessContext
import com.anant.fitbuddy.data.settings.ModelCooldown
import com.anant.fitbuddy.data.settings.ModelCooldownPolicy
import com.anant.fitbuddy.data.settings.SettingsRepository
import com.anant.fitbuddy.data.settings.isPlausibleModelIdFor
import com.anant.fitbuddy.data.remote.dto.ModelCatalogModality
import com.anant.fitbuddy.util.DateUtils
import com.anant.fitbuddy.util.FoodQuantityParser
import com.anant.fitbuddy.util.WorkoutCalorieEstimator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class FitnessRepository(
    private val userProfileDao: UserProfileDao,
    private val foodLogDao: FoodLogDao,
    private val mealFoodDao: MealFoodDao,
    private val exerciseLogDao: ExerciseLogDao,
    private val savedFoodDao: SavedFoodDao,
    private val mealPresetDao: MealPresetDao,
    private val exercisePresetDao: ExercisePresetDao,
    private val exerciseUsageDao: ExerciseUsageDao,
    private val bodyMeasurementDao: BodyMeasurementDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val workoutExerciseDao: WorkoutExerciseDao,
    private val waterLogDao: WaterLogDao,
    private val exerciseCatalogRepository: ExerciseCatalogRepository,
    private val gymGifsCatalogRepository: GymGifsCatalogRepository,
    private val remoteAiDataSource: RemoteAiDataSource,
    private val openFoodFactsDataSource: OpenFoodFactsDataSource,
    private val settingsRepository: SettingsRepository,
    private val backupManager: BackupManager,
    private val healthConnectSync: HealthConnectSync? = null,
    private val mongoBackupRepository: MongoBackupRepository = MongoBackupRepository(),
    private val onLocalDataChanged: (() -> Unit)? = null,
) {
    val activeProfile: Flow<UserProfile?> = userProfileDao.getProfile()

    private fun notifyLocalDataChanged() {
        onLocalDataChanged?.invoke()
    }

    /** True when a profile with age/weight/height already exists (past first-run onboarding). */
    suspend fun hasBasicsConfiguredProfile(): Boolean =
        userProfileDao.getProfileOnce()?.hasBasicsConfigured() == true

    /** Total user-created records across food logs, exercise logs, and measurements. */
    suspend fun getTotalRecordCount(): Int =
        foodLogDao.count() + exerciseLogDao.count() + bodyMeasurementDao.count()

    /** True when the user has logged at least one meal or workout (gates cloud uploads). */
    suspend fun hasFoodOrExerciseLogs(): Boolean =
        foodLogDao.count() + exerciseLogDao.count() > 0

    /** Earliest food or exercise `dateString`, or null when neither table has rows. */
    suspend fun earliestFoodOrExerciseDate(): String? =
        DateUtils.minDate(
            foodLogDao.getEarliestDateString(),
            exerciseLogDao.getEarliestDateString()
        )

    /**
     * Mints [AppSettings.signupDate] from the earliest food/exercise log when unset.
     * Safe to call often (no-op once a date is stored). Heartbeats read it from settings.
     */
    suspend fun ensureSignupDateFromLogs() {
        val existing = settingsRepository.settings.first().signupDate.trim()
        if (existing.isNotEmpty()) return
        val earliest = earliestFoodOrExerciseDate() ?: return
        settingsRepository.setSignupDateIfEmpty(earliest)
    }

    val savedFoods: Flow<List<SavedFood>> = savedFoodDao.getAll()
    val mealPresets: Flow<List<MealPreset>> = mealPresetDao.getAll()
    val exercisePresets: Flow<List<ExercisePreset>> = exercisePresetDao.getAllPresets()
    val exerciseUsages: Flow<List<ExerciseUsage>> = exerciseUsageDao.getAll()

    /** Full picker list: ExerciseDB catalog (or offline seed) merged with AI customs. */
    val exercisePickerExercises: Flow<List<CatalogExercise>> = combine(
        exerciseCatalogRepository.exercises,
        exercisePresets
    ) { catalog, presets ->
        mergeCatalogWithCustoms(
            catalog,
            presets.map {
                CustomCatalogEntry(
                    name = it.name,
                    equipment = it.equipment,
                    loggingMode = parseLoggingMode(it.loggingMode),
                    gifUrl = it.gifUrl,
                    catalogExerciseId = it.catalogExerciseId,
                    instructions = it.instructions.orEmpty()
                )
            }
        )
    }

    val exerciseCatalogBodyParts: Flow<List<String>> = exerciseCatalogRepository.bodyParts
    val exerciseCatalogEquipments: Flow<List<String>> = exerciseCatalogRepository.equipments
    val exerciseCatalogLoading: Flow<Boolean> = exerciseCatalogRepository.isLoading

    /** Records a pick so Recent / Frequent sections stay accurate. */
    suspend fun recordExerciseUsage(name: String, exerciseId: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        val existing = exerciseUsageDao.findByName(trimmed)
        if (existing != null) {
            exerciseUsageDao.insert(
                existing.copy(
                    exerciseId = exerciseId ?: existing.exerciseId,
                    lastUsedAt = now,
                    useCount = existing.useCount + 1
                )
            )
        } else {
            exerciseUsageDao.insert(
                ExerciseUsage(
                    name = trimmed,
                    exerciseId = exerciseId,
                    lastUsedAt = now,
                    useCount = 1,
                    isFavorite = false
                )
            )
        }
    }

    /** Toggles favourite for an exercise (creates a usage row if needed). */
    suspend fun setExerciseFavorite(
        name: String,
        exerciseId: String? = null,
        favorite: Boolean
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = exerciseUsageDao.findByName(trimmed)
        if (existing != null) {
            exerciseUsageDao.insert(
                existing.copy(
                    exerciseId = exerciseId ?: existing.exerciseId,
                    isFavorite = favorite
                )
            )
        } else {
            exerciseUsageDao.insert(
                ExerciseUsage(
                    name = trimmed,
                    exerciseId = exerciseId,
                    lastUsedAt = 0L,
                    useCount = 0,
                    isFavorite = favorite
                )
            )
        }
    }

    // --- Body measurements ------------------------------------------------------------------

    val bodyMeasurements: Flow<List<BodyMeasurement>> = bodyMeasurementDao.getAll()
    val latestMeasurement: Flow<BodyMeasurement?> = bodyMeasurementDao.getLatest()

    /** Saves a reading and mirrors the actual latest reading's weight onto the profile. */
    suspend fun addMeasurement(measurement: BodyMeasurement) {
        bodyMeasurementDao.insertAndSync(measurement, System.currentTimeMillis())
        // Re-read by timestamp so we have the Room id for Health Connect clientRecordId.
        bodyMeasurementDao.getByTimestamp(measurement.timestamp)?.let {
            healthConnectSync?.mirrorMeasurement(it)
        }
    }

    /**
     * Insert or replace by [BodyMeasurement.timestamp]. Returns true if a new row was inserted.
     */
    suspend fun upsertMeasurementByTimestamp(measurement: BodyMeasurement): Boolean {
        val inserted = bodyMeasurementDao.upsertByTimestampAndSync(
            measurement = measurement,
            lastUpdatedTimestamp = System.currentTimeMillis()
        )
        bodyMeasurementDao.getByTimestamp(measurement.timestamp)?.let {
            healthConnectSync?.mirrorMeasurement(it)
        }
        return inserted
    }

    suspend fun getAllMeasurementsOnce(): List<BodyMeasurement> =
        bodyMeasurementDao.getAllOnce()

    /**
     * Removes a body reading. Health Connect–imported rows are not deletable (Android forbids
     * deleting another app's HC records); returns false when blocked.
     */
    suspend fun deleteMeasurement(measurement: BodyMeasurement): Boolean {
        if (measurement.isFromHealthConnect()) return false
        bodyMeasurementDao.deleteAndSync(measurement, System.currentTimeMillis())
        healthConnectSync?.deleteMeasurement(measurement)
        return true
    }

    /** Wellness snapshot from Health Connect (hydration / sleep) for AI context. */
    suspend fun healthConnectWellnessContext(): HealthConnectWellnessContext =
        healthConnectSync?.wellnessContext() ?: HealthConnectWellnessContext()

    // --- Water intake -----------------------------------------------------------------------

    fun getWaterLogsForDate(dateString: String): Flow<List<WaterLog>> =
        waterLogDao.getByDate(dateString)

    fun getWaterTotalMlForDate(dateString: String): Flow<Int> =
        waterLogDao.getTotalMlForDate(dateString)

    suspend fun getWaterTotalMlForDateOnce(dateString: String): Int =
        waterLogDao.getTotalMlForDateOnce(dateString)

    /**
     * Adds [amountMl] toward today's (or [dateString]'s) total for [drinkKind].
     * Same log-kind on the same day is one row (glass + bottle both count as water).
     * Mirrors the cumulative volume to Health Connect when hydration export is enabled.
     */
    suspend fun addWaterLog(
        amountMl: Int,
        drinkKind: WaterDrinkKind = WaterDrinkKind.WATER,
        dateString: String? = null,
        timestampMs: Long = System.currentTimeMillis(),
    ): WaterLog? {
        val ml = amountMl.coerceAtLeast(1)
        val settings = settingsRepository.settings.first()
        val date = dateString ?: DateUtils.today(settings.dayChangeHour)
        val storedKind = drinkKind.logKind
        // Bottle shares the water bucket — pull in any legacy BOTTLE rows too.
        val mergeKinds = if (storedKind == WaterDrinkKind.WATER) {
            listOf(WaterDrinkKind.WATER.name, WaterDrinkKind.BOTTLE.name)
        } else {
            listOf(storedKind.name)
        }
        val existingRows = mergeKinds
            .flatMap { waterLogDao.getAllForDateAndKind(date, it) }
            .sortedBy { it.id }
        if (existingRows.isNotEmpty()) {
            val primary = existingRows.first()
            val mergedTotal = existingRows.sumOf { it.amountMl } + ml
            val updated = primary.copy(
                amountMl = mergedTotal,
                drinkKind = storedKind.name,
                timestamp = timestampMs,
            )
            waterLogDao.update(updated)
            // Collapse duplicates (and legacy bottle rows) into the primary water/coffee/tea row.
            existingRows.drop(1).forEach { dup ->
                waterLogDao.delete(dup)
                if (dup.id > 0) {
                    healthConnectSync?.deleteHydration(dup.id.toLong())
                }
            }
            notifyLocalDataChanged()
            healthConnectSync?.mirrorHydration(
                entryId = updated.id.toLong(),
                milliliters = updated.amountMl.toDouble(),
                timestampMs = timestampMs,
            )
            return updated
        }
        val row = WaterLog(
            amountMl = ml,
            drinkKind = storedKind.name,
            timestamp = timestampMs,
            dateString = date,
        )
        val id = waterLogDao.insert(row).toInt()
        notifyLocalDataChanged()
        if (id > 0) {
            healthConnectSync?.mirrorHydration(
                entryId = id.toLong(),
                milliliters = ml.toDouble(),
                timestampMs = timestampMs,
            )
            return row.copy(id = id)
        }
        return null
    }

    suspend fun deleteWaterLog(log: WaterLog) {
        val storedKind = WaterDrinkKind.fromStored(log.drinkKind).logKind
        val mergeKinds = if (storedKind == WaterDrinkKind.WATER) {
            listOf(WaterDrinkKind.WATER.name, WaterDrinkKind.BOTTLE.name)
        } else {
            listOf(storedKind.name)
        }
        val rows = mergeKinds
            .flatMap { waterLogDao.getAllForDateAndKind(log.dateString, it) }
            .ifEmpty { listOf(log) }
        rows.forEach { row ->
            waterLogDao.delete(row)
            if (row.id > 0) {
                healthConnectSync?.deleteHydration(row.id.toLong())
            }
        }
        notifyLocalDataChanged()
    }

    /** Sets the logged amount for a drink bucket (same-day merge kind). */
    suspend fun updateWaterLogAmount(log: WaterLog, amountMl: Int): WaterLog? {
        val ml = amountMl.coerceAtLeast(1)
        val storedKind = WaterDrinkKind.fromStored(log.drinkKind).logKind
        val mergeKinds = if (storedKind == WaterDrinkKind.WATER) {
            listOf(WaterDrinkKind.WATER.name, WaterDrinkKind.BOTTLE.name)
        } else {
            listOf(storedKind.name)
        }
        val existingRows = mergeKinds
            .flatMap { waterLogDao.getAllForDateAndKind(log.dateString, it) }
            .sortedBy { it.id }
            .ifEmpty { listOf(log) }
        val primary = existingRows.first()
        val updated = primary.copy(
            amountMl = ml,
            drinkKind = storedKind.name,
            timestamp = System.currentTimeMillis(),
        )
        waterLogDao.update(updated)
        existingRows.drop(1).forEach { dup ->
            waterLogDao.delete(dup)
            if (dup.id > 0) {
                healthConnectSync?.deleteHydration(dup.id.toLong())
            }
        }
        notifyLocalDataChanged()
        if (updated.id > 0) {
            healthConnectSync?.mirrorHydration(
                entryId = updated.id.toLong(),
                milliliters = updated.amountMl.toDouble(),
                timestampMs = updated.timestamp,
            )
        }
        return updated
    }

    // --- AI planning ------------------------------------------------------------------------

    /** Lets AI select only among locally generated safe plans and add a nonnumeric coaching note. */
    suspend fun designTargets(
        contextJson: String,
        options: TargetPlanOptions
    ): TargetPlanResponse {
        val fallback = options.defaultPlan
        val settings = settingsRepository.settings.first()
        if (!settings.isConfigured) return fallback

        val decision = runCatching {
            withAiFailover(settings) { configured ->
                remoteAiDataSource.designTargets(configured, contextJson)
            }.first
        }.getOrNull() ?: return fallback

        val selectedPlan = options.planFor(decision.candidateId) ?: return fallback
        val coachingNote = decision.rationale.trim().takeIf { note ->
            note.length in 20..300 && note.none(Char::isDigit)
        } ?: return selectedPlan
        return selectedPlan.copy(
            rationale = "${selectedPlan.rationale} Coaching note: $coachingNote"
        )
    }

    /** Asks the AI to summarise progress and give recommendations from compressed trend data. */
    suspend fun summarizeProgress(compressedMetrics: String): ProgressInsightResponse {
        val settings = settingsRepository.settings.first()
        check(settings.isConfigured) {
            "Connect an AI provider in Settings to get AI progress insights."
        }
        val (result, _) = withAiFailover(settings) { s ->
            remoteAiDataSource.summarizeProgress(s, compressedMetrics)
        }
        return result
    }

    /** Follow-up progress coach chat using full progress JSON in the system prompt. */
    suspend fun chatProgressInsight(
        contextJson: String,
        history: List<ProgressChatTurn>
    ): String {
        val settings = settingsRepository.settings.first()
        check(settings.isConfigured) {
            "Connect an AI provider in Settings to chat about your progress."
        }
        val (result, _) = withAiFailover(settings) { s ->
            remoteAiDataSource.chatProgressCoach(s, contextJson, history)
        }
        return result
    }

    // --- Backup -----------------------------------------------------------------------------

    /**
     * Exports a local backup to [uri], optionally sealing it with [password] (null/blank writes the
     * legacy raw form; non-blank writes an encrypted envelope). Records a successful backup only
     * AFTER a successful export: if [BackupManager.exportTo] throws (seal/encryption or write
     * failure), the exception propagates and [SettingsRepository.recordSuccessfulBackup] never runs
     * (Requirements 1.5, 10.2).
     */
    suspend fun exportData(uri: Uri, password: CharArray? = null): Int {
        val count = backupManager.exportTo(uri, password)
        settingsRepository.recordSuccessfulBackup()
        return count
    }

    /**
     * Writes a backup into app cache and returns the file + record count for a share sheet.
     */
    suspend fun exportDataToShareFile(password: CharArray? = null): Pair<java.io.File, Int> {
        val result = backupManager.exportToShareCache(password)
        settingsRepository.recordSuccessfulBackup()
        return result
    }

    /**
     * Imports a local backup from [uri]. The [passwordProvider] is invoked only when the file is an
     * encrypted envelope (default returns null, i.e. no password). Returns the [BackupImportResult]
     * directly so callers can surface distinct messages and drive up-to-5-attempt retries for
     * WrongPassword / Corrupt / Unrecognized / PasswordRequired (Requirements 2.4). Every
     * non-success outcome leaves existing on-device data unchanged.
     */
    suspend fun importData(
        uri: Uri,
        passwordProvider: suspend () -> CharArray? = { null }
    ): BackupImportResult = backupManager.importFrom(uri, passwordProvider)

    /**
     * Uploads a BackupData v5 JSON snapshot to the build-baked Atlas cluster.
     * Requires [AppSettings.cloudBackupEnabled] and a non-blank Support ID.
     */
    /**
     * Password used to seal an upload: the stored custom password when [AppSettings.cloudBackupPasswordSet]
     * is on, otherwise the Support ID. If a custom password is flagged but can't be recovered on this
     * device, this throws rather than silently downgrading the cloud copy to Support-ID protection.
     */
    private suspend fun cloudBackupTtlDays(supportId: String): Int {
        val isSupporter = runCatching {
            val repo = com.anant.fitbuddy.data.donors.DonorListRepository(settingsRepository)
            repo.containsSupportId(repo.cachedOrEmpty(), supportId)
        }.getOrDefault(false)
        return if (isSupporter) {
            MongoBackupRepository.SUPPORTER_TTL_DAYS
        } else {
            MongoBackupRepository.DEFAULT_TTL_DAYS
        }
    }

    private suspend fun resolveUploadPassword(settings: AppSettings, supportId: String): CharArray {
        if (settings.cloudBackupPasswordSet) {
            val stored = settingsRepository.getCloudBackupPasswordBlob()
                ?.let { BackupPasswordStore.decrypt(it) }
            if (stored != null && stored.isNotEmpty()) return stored
            error(
                "Backup password isn't available on this device. Re-enter it in " +
                    "Settings → cloud backup password before uploading."
            )
        }
        return supportId.toCharArray()
    }

    /**
     * Persists [password] (encrypted, device-local) and flags a custom cloud password so later
     * uploads seal with it instead of the Support ID. Best-effort — failures never fail the caller.
     */
    private suspend fun persistCustomCloudPassword(password: CharArray) {
        runCatching {
            settingsRepository.setCloudBackupPasswordBlob(BackupPasswordStore.encrypt(password))
            settingsRepository.setCloudBackupPasswordSet(true)
        }
    }

    /**
     * Clears any stored custom cloud password so later uploads fall back to the Support ID. Called
     * after restoring a backup that is Support-ID-protected / unencrypted, so the device's saved
     * password always matches the protection of the backup it just restored. Best-effort.
     */
    private suspend fun clearCustomCloudPassword() {
        runCatching {
            settingsRepository.setCloudBackupPasswordBlob(null)
            settingsRepository.setCloudBackupPasswordSet(false)
        }
    }

    /**
     * Uploads a sealed BackupData tip to the cloud (append-only chunk chain).
     *
     * @param force when false (auto-upload), skip the PUT if tip plaintext matches the last
     *   uploaded content hash. Manual Upload now / pre-update backup should pass true.
     * @param forceNewChunk when true (developer tools), freeze all tip log rows into the current
     *   tip chunk and append a new tip — even if sealed size is under [BackupData.MAX_TIP_SEALED_BYTES].
     */
    suspend fun uploadMongoBackup(
        force: Boolean = false,
        forceNewChunk: Boolean = false
    ): CloudUploadResult {
        if (!CloudProxyAuth.cloudUploadsAllowed()) {
            error("Cloud backup uploads are disabled in debug builds")
        }
        val settings = settingsRepository.settings.first()
        if (!settings.cloudBackupEnabled) {
            error("Cloud backup is disabled")
        }
        if (!MongoUriVault.isAvailable()) {
            error("Cloud backup is not available in this build")
        }
        val supportId = settings.supportId.ifBlank { settingsRepository.ensureSupportId() }
        if (!BackupChunkIds.isValidSupportId(supportId)) {
            error("Support ID is invalid for cloud chunk backups")
        }
        // Don't upload until the user has logged at least one meal or workout
        // (profile/weight from onboarding alone is not enough).
        if (!hasFoodOrExerciseLogs()) {
            return CloudUploadResult(
                recordCount = 0,
                skipped = true,
                skippedNoActivity = true
            )
        }
        return try {
            val full = backupManager.buildBackupData()
            var frozen = loadFrozenIndex()
            var tip = BackupTipBuilder.buildTip(full, frozen)
            val tipHash = BackupContentHasher.hash(tip, backupManager::encode)
            val count = backupManager.countRecords(full)
            if (!force && !forceNewChunk) {
                val previous = settingsRepository.getMongoTipContentHash()
                if (previous.isNotEmpty() && previous == tipHash) {
                    settingsRepository.setMongoUploadStatus(ok = true)
                    return CloudUploadResult(recordCount = count, skipped = true)
                }
            }

            val passwordChars = resolveUploadPassword(settings, supportId)
            try {
                suspend fun seal(data: BackupData): String =
                    backupManager.crypto.seal(backupManager.encode(data), passwordChars.copyOf())

                suspend fun sealedByteSize(data: BackupData): Int =
                    seal(data).toByteArray(Charsets.UTF_8).size

                var sealedTip = seal(tip)
                val shouldRollover = forceNewChunk ||
                    sealedTip.toByteArray(Charsets.UTF_8).size > BackupData.MAX_TIP_SEALED_BYTES
                if (shouldRollover) {
                    val (frozenSegment, newTip) = if (forceNewChunk) {
                        BackupTipBuilder.forceRollover(tip)
                    } else {
                        BackupTipBuilder.partitionForRollover(
                            tip = tip,
                            maxSealedBytes = BackupData.MAX_TIP_SEALED_BYTES
                        ) { candidate -> sealedByteSize(candidate) }
                    }
                    val oldTipId = frozen.tipChunkId.ifBlank { supportId }
                    val oldIndex = BackupChunkIds.parseChunkIndex(oldTipId, supportId) ?: 0
                    val newIndex = maxOf(frozen.nextChunkIndex, oldIndex + 1)
                    val newTipId = BackupChunkIds.chunkId(supportId, newIndex)
                    val sealedFrozen = seal(frozenSegment.copy(exportedAt = tip.exportedAt))
                    tip = newTip
                    sealedTip = seal(tip)

                    val dbName = settings.mongoDbName.ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME }
                    val collName = settings.mongoCollectionName.ifBlank {
                        AppSettings.DEFAULT_MONGO_COLLECTION
                    }
                    val deviceName = DeviceIdentity.deviceName(backupManager.appContext)
                    val macId = DeviceIdentity.macId(backupManager.appContext)
                    val ttlDays = cloudBackupTtlDays(supportId)

                    mongoBackupRepository.uploadChunk(
                        baseUrl = MongoUriVault.baseUrl(),
                        apiKey = CloudProxyAuth.bearer(),
                        databaseName = dbName,
                        collectionName = collName,
                        supportId = supportId,
                        chunkId = oldTipId,
                        chunkIndex = oldIndex,
                        nextChunkId = newTipId,
                        tipChunkId = if (oldTipId == supportId) newTipId else null,
                        payloadJson = sealedFrozen,
                        exportedAt = tip.exportedAt,
                        deviceName = deviceName,
                        macId = macId,
                        recordCount = backupManager.countRecords(frozenSegment),
                        headTipChunkId = newTipId,
                        ttlDays = ttlDays
                    )
                    mongoBackupRepository.uploadChunk(
                        baseUrl = MongoUriVault.baseUrl(),
                        apiKey = CloudProxyAuth.bearer(),
                        databaseName = dbName,
                        collectionName = collName,
                        supportId = supportId,
                        chunkId = newTipId,
                        chunkIndex = newIndex,
                        nextChunkId = null,
                        tipChunkId = null,
                        payloadJson = sealedTip,
                        exportedAt = tip.exportedAt,
                        deviceName = deviceName,
                        macId = macId,
                        recordCount = backupManager.countRecords(tip),
                        headTipChunkId = newTipId,
                        ttlDays = ttlDays
                    )
                    frozen = BackupTipBuilder.indexAfterFreezing(
                        previous = frozen,
                        frozenSegment = frozenSegment,
                        newTipChunkId = newTipId,
                        nextChunkIndex = newIndex + 1
                    )
                    saveFrozenIndex(frozen)
                    settingsRepository.setMongoTipContentHash(
                        BackupContentHasher.hash(tip, backupManager::encode)
                    )
                    settingsRepository.setMongoUploadStatus(ok = true)
                    return CloudUploadResult(
                        recordCount = count,
                        skipped = false,
                        newTipChunkId = newTipId
                    )
                } else {
                    val tipId = frozen.tipChunkId.ifBlank { supportId }
                    val tipIndex = BackupChunkIds.parseChunkIndex(tipId, supportId) ?: 0
                    val ttlDays = cloudBackupTtlDays(supportId)
                    mongoBackupRepository.uploadChunk(
                        baseUrl = MongoUriVault.baseUrl(),
                        apiKey = CloudProxyAuth.bearer(),
                        databaseName = settings.mongoDbName.ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME },
                        collectionName = settings.mongoCollectionName.ifBlank {
                            AppSettings.DEFAULT_MONGO_COLLECTION
                        },
                        supportId = supportId,
                        chunkId = tipId,
                        chunkIndex = tipIndex,
                        nextChunkId = null,
                        tipChunkId = if (tipId == supportId) supportId else null,
                        payloadJson = sealedTip,
                        exportedAt = tip.exportedAt,
                        deviceName = DeviceIdentity.deviceName(backupManager.appContext),
                        macId = DeviceIdentity.macId(backupManager.appContext),
                        recordCount = backupManager.countRecords(tip),
                        headTipChunkId = if (tipId != supportId) tipId else null,
                        ttlDays = ttlDays
                    )
                    if (frozen.tipChunkId.isBlank()) {
                        saveFrozenIndex(frozen.copy(tipChunkId = supportId))
                    }
                    settingsRepository.setMongoTipContentHash(tipHash)
                }
            } finally {
                passwordChars.fill('\u0000')
            }
            settingsRepository.setMongoUploadStatus(ok = true)
            CloudUploadResult(recordCount = count, skipped = false)
        } catch (e: Exception) {
            settingsRepository.setMongoUploadStatus(
                ok = false,
                error = e.message ?: e.javaClass.simpleName
            )
            throw e
        }
    }

    private suspend fun loadFrozenIndex(): FrozenBackupIndex =
        FrozenBackupIndexJson.decode(
            NetworkModule.moshi,
            settingsRepository.getFrozenBackupIndexJson()
        )

    private suspend fun saveFrozenIndex(index: FrozenBackupIndex) {
        settingsRepository.setFrozenBackupIndexJson(
            FrozenBackupIndexJson.encode(NetworkModule.moshi, index)
        )
    }

    /**
     * Restores the cloud backup for [supportId] (single doc or chunk chain). Decrypts each
     * envelope (Support-ID first, then [passwordProvider]), merges segments, then imports.
     * On any failure path, existing data is left unchanged.
     */
    suspend fun downloadMongoBackup(
        supportId: String,
        passwordProvider: suspend () -> CharArray? = { null }
    ): Int {
        if (!MongoUriVault.isAvailable()) {
            error("Cloud backup is not available in this build")
        }
        val id = supportId.trim()
        if (id.isBlank()) {
            error("Support ID is required to restore")
        }
        val settings = settingsRepository.settings.first()
        val dbName = settings.mongoDbName.ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME }
        val collName = settings.mongoCollectionName.ifBlank { AppSettings.DEFAULT_MONGO_COLLECTION }
        // Pulls do not require device attestation — Support ID + encrypted payload is enough.
        // Uploads still go through CloudProxyAuth.bearer().
        val chain = mongoBackupRepository.downloadChain(
            baseUrl = MongoUriVault.baseUrl(),
            databaseName = dbName,
            collectionName = collName,
            supportId = id
        )
        if (chain.isEmpty()) error("No cloud backup found for Support ID $id")

        var resolvedPassword: CharArray? = null
        var usedCustomPassword = false
        try {
            val segments = ArrayList<BackupData>(chain.size)
            for ((index, doc) in chain.withIndex()) {
                val opened = openCloudPayload(
                    payloadJson = doc.payloadJson,
                    supportId = id,
                    passwordProvider = if (index == 0) passwordProvider else ({
                        resolvedPassword?.copyOf()
                    }),
                    onOpenedWithSupportId = {
                        usedCustomPassword = false
                    },
                    onOpenedWithCustomPassword = { pw ->
                        usedCustomPassword = true
                        resolvedPassword?.fill('\u0000')
                        resolvedPassword = pw.copyOf()
                    }
                )
                val data = NetworkModule.moshi.adapter(BackupData::class.java).fromJson(opened)
                    ?: error("Cloud backup chunk is not valid BackupData")
                segments += data
            }
            val merged = BackupChunkMerger.merge(segments)
            val count = backupManager.importFromJson(backupManager.encode(merged))
            if (usedCustomPassword) {
                resolvedPassword?.let { persistCustomCloudPassword(it) }
            } else {
                clearCustomCloudPassword()
            }
            // Reset local frozen index; next upload rebuilds tip from Room.
            saveFrozenIndex(
                FrozenBackupIndex(
                    nextChunkIndex = chain.size.coerceAtLeast(1),
                    tipChunkId = chain.last().chunkId
                )
            )
            settingsRepository.setMongoTipContentHash(
                BackupContentHasher.hash(
                    BackupTipBuilder.buildTip(merged, loadFrozenIndex()),
                    backupManager::encode
                )
            )
            // Legacy single plaintext head: migrate to sealed Support-ID tip when possible.
            // Debug builds never push — even this one-shot migration rewrite.
            if (CloudProxyAuth.cloudUploadsAllowed() &&
                chain.size == 1 &&
                backupManager.crypto.classify(chain[0].payloadJson) == BackupFormat.LEGACY_PLAIN
            ) {
                try {
                    val passwordChars = id.toCharArray()
                    val sealedPayload = try {
                        backupManager.crypto.seal(backupManager.encode(merged), passwordChars)
                    } finally {
                        passwordChars.fill('\u0000')
                    }
                    mongoBackupRepository.upload(
                        baseUrl = MongoUriVault.baseUrl(),
                        apiKey = CloudProxyAuth.bearer(),
                        databaseName = dbName,
                        collectionName = collName,
                        supportId = id,
                        payloadJson = sealedPayload,
                        exportedAt = System.currentTimeMillis(),
                        deviceName = DeviceIdentity.deviceName(backupManager.appContext),
                        macId = DeviceIdentity.macId(backupManager.appContext),
                        recordCount = backupManager.countRecords(merged)
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Legacy cloud backup migration failed; will retry on next upload", e)
                }
            }
            return count
        } finally {
            resolvedPassword?.fill('\u0000')
        }
    }

    private suspend fun openCloudPayload(
        payloadJson: String,
        supportId: String,
        passwordProvider: suspend () -> CharArray?,
        onOpenedWithSupportId: () -> Unit,
        onOpenedWithCustomPassword: (CharArray) -> Unit
    ): String {
        return when (backupManager.crypto.classify(payloadJson)) {
            BackupFormat.LEGACY_PLAIN -> {
                onOpenedWithSupportId()
                payloadJson
            }
            BackupFormat.PLAIN_WRAPPED -> {
                when (val result = backupManager.crypto.open(payloadJson, null)) {
                    is OpenResult.Success -> {
                        onOpenedWithSupportId()
                        result.payloadJson
                    }
                    else -> error(BackupErrorMessages.BACKUP_CORRUPT)
                }
            }
            BackupFormat.ENCRYPTED -> {
                val supportIdChars = supportId.toCharArray()
                val autoResult = try {
                    backupManager.crypto.open(payloadJson, supportIdChars)
                } finally {
                    supportIdChars.fill('\u0000')
                }
                when (autoResult) {
                    is OpenResult.Success -> {
                        onOpenedWithSupportId()
                        autoResult.payloadJson
                    }
                    OpenResult.WrongPassword -> {
                        val userPassword = passwordProvider()
                        if (userPassword == null || userPassword.isEmpty()) {
                            error("Password required to restore this backup")
                        }
                        try {
                            when (val prompted = backupManager.crypto.open(payloadJson, userPassword)) {
                                is OpenResult.Success -> {
                                    onOpenedWithCustomPassword(userPassword)
                                    prompted.payloadJson
                                }
                                OpenResult.WrongPassword -> error(BackupErrorMessages.INCORRECT_PASSWORD)
                                OpenResult.Corrupt -> error(BackupErrorMessages.BACKUP_CORRUPT)
                                OpenResult.Unreadable -> error(BackupErrorMessages.NOT_VALID_BACKUP)
                            }
                        } finally {
                            // Caller may have copied; still wipe this instance.
                            userPassword.fill('\u0000')
                        }
                    }
                    OpenResult.Corrupt -> error(BackupErrorMessages.BACKUP_CORRUPT)
                    OpenResult.Unreadable -> error(BackupErrorMessages.NOT_VALID_BACKUP)
                }
            }
            BackupFormat.UNKNOWN -> error(BackupErrorMessages.NOT_VALID_BACKUP)
        }
    }

    /**
     * Re-encrypts the current data snapshot with [newPassword] and uploads to replace the cloud
     * document. A null/empty/all-whitespace password falls back to the Support ID (Requirement 11.3)
     * and clears any stored custom password. Non-blank passwords must be 8–128 characters
     * (Requirement 11.4) and are persisted **encrypted** via [BackupPasswordStore] (Android Keystore,
     * device-local, never in exported/cloud backups) so later manual/auto uploads keep using them
     * instead of downgrading to Support-ID protection. On any failure, the cloud backup and the
     * stored password both remain unchanged (Requirement 11.5).
     *
     * Multi-chunk backups: downloads the chain, re-seals every chunk with the new password, and
     * PUTs each node (tip-only rule does not apply).
     */
    suspend fun changeCloudPassword(newPassword: CharArray?) {
        if (!CloudProxyAuth.cloudUploadsAllowed()) {
            error("Cloud backup uploads are disabled in debug builds")
        }
        // Validate: non-blank password must be 8–128 characters
        val isBlank = newPassword == null || newPassword.isEmpty() || newPassword.all { it.isWhitespace() }
        if (!isBlank && (newPassword.size < 8 || newPassword.size > 128)) {
            throw IllegalArgumentException("Password must be 8–128 characters")
        }
        if (!MongoUriVault.isAvailable()) {
            error("Cloud backup is not available in this build")
        }
        val settings = settingsRepository.settings.first()
        val supportId = settings.supportId.ifBlank { settingsRepository.ensureSupportId() }
        val dbName = settings.mongoDbName.ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME }
        val collName = settings.mongoCollectionName.ifBlank { AppSettings.DEFAULT_MONGO_COLLECTION }

        val oldPassword = resolveUploadPassword(settings, supportId)
        val effectivePassword = if (isBlank) supportId.toCharArray() else newPassword.copyOf()
        try {
            // Pull without attestation; Bearer is only required for the reseal uploads below.
            val chain = runCatching {
                mongoBackupRepository.downloadChain(
                    baseUrl = MongoUriVault.baseUrl(),
                    databaseName = dbName,
                    collectionName = collName,
                    supportId = supportId
                )
            }.getOrDefault(emptyList())
            val apiKey = CloudProxyAuth.bearer()
            val ttlDays = cloudBackupTtlDays(supportId)

            if (chain.size > 1) {
                for (doc in chain) {
                    val plain = when (
                        val opened = backupManager.crypto.open(doc.payloadJson, oldPassword.copyOf())
                    ) {
                        is OpenResult.Success -> opened.payloadJson
                        else -> error(BackupErrorMessages.INCORRECT_PASSWORD)
                    }
                    val resealed = backupManager.crypto.seal(plain, effectivePassword.copyOf())
                    val chunkRecordCount = doc.recordCount.takeIf { it > 0 }
                        ?: runCatching {
                            NetworkModule.moshi.adapter(BackupData::class.java)
                                .fromJson(plain)
                                ?.let { backupManager.countRecords(it) }
                        }.getOrNull() ?: 0
                    mongoBackupRepository.uploadChunk(
                        baseUrl = MongoUriVault.baseUrl(),
                        apiKey = apiKey,
                        databaseName = dbName,
                        collectionName = collName,
                        supportId = supportId,
                        chunkId = doc.chunkId,
                        chunkIndex = doc.chunkIndex,
                        nextChunkId = doc.nextChunkId,
                        tipChunkId = doc.tipChunkId,
                        payloadJson = resealed,
                        exportedAt = doc.exportedAt,
                        deviceName = doc.deviceName.ifBlank {
                            DeviceIdentity.deviceName(backupManager.appContext)
                        },
                        macId = doc.macId.ifBlank { DeviceIdentity.macId(backupManager.appContext) },
                        recordCount = chunkRecordCount,
                        ttlDays = ttlDays
                    )
                }
            } else {
                val data = backupManager.buildBackupData()
                val payloadJson = backupManager.encode(data)
                val sealedPayload = backupManager.crypto.seal(payloadJson, effectivePassword.copyOf())
                mongoBackupRepository.upload(
                    baseUrl = MongoUriVault.baseUrl(),
                    apiKey = apiKey,
                    databaseName = dbName,
                    collectionName = collName,
                    supportId = supportId,
                    payloadJson = sealedPayload,
                    exportedAt = data.exportedAt,
                    deviceName = DeviceIdentity.deviceName(backupManager.appContext),
                    macId = DeviceIdentity.macId(backupManager.appContext),
                    recordCount = backupManager.countRecords(data)
                )
                settingsRepository.setMongoTipContentHash(
                    BackupContentHasher.hash(data, backupManager::encode)
                )
            }
            if (isBlank) {
                settingsRepository.setCloudBackupPasswordBlob(null)
            } else {
                settingsRepository.setCloudBackupPasswordBlob(
                    BackupPasswordStore.encrypt(effectivePassword)
                )
            }
            settingsRepository.setCloudBackupPasswordSet(!isBlank)
            settingsRepository.setMongoUploadStatus(ok = true)
        } finally {
            oldPassword.fill('\u0000')
            effectivePassword.fill('\u0000')
            newPassword?.fill('\u0000')
        }
    }

    /**
     * True when startup auto-upload should run: cloud + auto toggles on, vault present,
     * at least one food or workout log, and last upload older than
     * [AppSettings.CLOUD_AUTO_UPLOAD_DEBOUNCE_MS] (or never).
     */
    suspend fun shouldAutoUploadNow(
        settings: AppSettings,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!CloudProxyAuth.cloudUploadsAllowed()) return false
        if (!settings.cloudBackupEnabled || !settings.cloudAutoUploadEnabled) return false
        if (!MongoUriVault.isAvailable()) return false
        if (settings.supportId.isBlank()) return false
        if (!hasFoodOrExerciseLogs()) return false
        val last = settings.mongoLastUploadAt
        if (last <= 0L) return true
        return nowMs - last >= AppSettings.CLOUD_AUTO_UPLOAD_DEBOUNCE_MS
    }

    fun getFoodLogsForDate(dateString: String): Flow<List<FoodLog>> = foodLogDao.getFoodLogsByDate(dateString)

    suspend fun hasFoodLoggedForDate(dateString: String): Boolean = foodLogDao.countForDate(dateString) > 0

    fun getExerciseLogsForDate(dateString: String): Flow<List<ExerciseLog>> = exerciseLogDao.getExerciseLogsByDate(dateString)

    fun getExerciseBurnToday(dateString: String): Flow<Int?> = exerciseLogDao.getTotalBurnedForDate(dateString)

    /** One query for all of today's food calories + macros (replaces four SUM observers). */
    fun getFoodTotalsToday(dateString: String): Flow<FoodTotals> = foodLogDao.getFoodTotalsForDate(dateString)

    fun getFoodSummariesBetween(startDate: String, endDate: String): Flow<List<FoodDailySummary>> =
        foodLogDao.getFoodSummariesBetween(startDate, endDate)

    fun getExerciseSummariesBetween(startDate: String, endDate: String): Flow<List<ExerciseDailySummary>> =
        exerciseLogDao.getExerciseSummariesBetween(startDate, endDate)

    /** All logged food days (newest first) for AI progress insights. */
    suspend fun getAllFoodDailySummaries(): List<FoodDailySummary> =
        foodLogDao.getAllFoodDailySummaries()

    /** All logged exercise days (newest first) for AI progress insights. */
    suspend fun getAllExerciseDailySummaries(): List<ExerciseDailySummary> =
        exerciseLogDao.getAllExerciseDailySummaries()

    /** All body readings (newest first) for AI progress insights. */
    suspend fun getAllBodyMeasurementsOnce(): List<BodyMeasurement> =
        bodyMeasurementDao.getAllOnce()

    suspend fun saveProfile(profile: UserProfile) {
        userProfileDao.insertOrUpdateProfileWithLatestWeight(profile)
        if (profile.heightCm > 0) {
            healthConnectSync?.mirrorHeight(profile.heightCm)
        }
    }

    /**
     * Persists [profile], recording a nutrition-target change-point for [effectiveFromDate]
     * when [recordNutritionTargets] is true. Empty history is seeded from the prior profile
     * (or [profile] if none) so past days keep pre-change values.
     */
    suspend fun saveProfileRecordingTargets(
        profile: UserProfile,
        effectiveFromDate: String,
        recordNutritionTargets: Boolean
    ) {
        val existing = userProfileDao.getProfileOnce()
        val priorHistory = existing?.nutritionTargetHistory.orEmpty()
        val priorFallback = existing?.currentTargetPeriod() ?: profile.currentTargetPeriod()
        val withHistory = when {
            recordNutritionTargets -> profile.copy(
                nutritionTargetHistory = NutritionTargetHistory.recordChange(
                    history = priorHistory,
                    effectiveFromDate = effectiveFromDate,
                    kcal = profile.dailyTargetCalories,
                    proteinG = profile.targetProteinG,
                    carbsG = profile.targetCarbsG,
                    fatsG = profile.targetFatsG,
                    fallbackCurrent = priorFallback
                )
            )
            priorHistory.isNotEmpty() -> profile.copy(nutritionTargetHistory = priorHistory)
            else -> profile.withSeededTargetHistory()
        }
        userProfileDao.insertOrUpdateProfileWithLatestWeight(withHistory)
    }

    suspend fun updateDailyTargets(
        dailyTargetCalories: Int,
        targetProteinG: Int,
        targetCarbsG: Int,
        targetFatsG: Int,
        effectiveFromDate: String
    ): Boolean {
        val existing = userProfileDao.getProfileOnce() ?: return false
        val history = NutritionTargetHistory.recordChange(
            history = existing.nutritionTargetHistory,
            effectiveFromDate = effectiveFromDate,
            kcal = dailyTargetCalories,
            proteinG = targetProteinG,
            carbsG = targetCarbsG,
            fatsG = targetFatsG,
            fallbackCurrent = existing.currentTargetPeriod()
        )
        return userProfileDao.updateDailyTargets(
            dailyTargetCalories = dailyTargetCalories,
            targetProteinG = targetProteinG,
            targetCarbsG = targetCarbsG,
            targetFatsG = targetFatsG,
            nutritionTargetHistory = history,
            lastUpdatedTimestamp = System.currentTimeMillis()
        ) > 0
    }

    suspend fun updateBodyProfile(
        goal: String,
        activityLevel: String
    ): Boolean = userProfileDao.updateBodyProfile(
        goal = goal,
        activityLevel = activityLevel,
        lastUpdatedTimestamp = System.currentTimeMillis()
    ) > 0

    suspend fun deleteFood(log: FoodLog) {
        foodLogDao.deleteFoodLog(log)
        healthConnectSync?.deleteNutrition(log.id)
        notifyLocalDataChanged()
    }

    /** Pull/push Health Connect data according to per-metric toggles. */
    suspend fun syncHealthConnect(force: Boolean = true): HealthConnectSyncResult =
        healthConnectSync?.syncNow(force = force)
            ?: HealthConnectSyncResult(error = "Health Connect is unavailable")

    /**
     * Deleting an exercise log also removes its workout session + exercises, if it was mirrored
     * from one. Health Connect–imported rows are not deletable (Android forbids deleting another
     * app's HC records); returns false when blocked.
     */
    suspend fun deleteExercise(log: ExerciseLog): Boolean {
        if (log.isFromHealthConnect()) return false
        workoutSessionDao.getByExerciseLogId(log.id)?.let { session ->
            workoutExerciseDao.deleteForSession(session.id)
            workoutSessionDao.delete(session)
        }
        exerciseLogDao.deleteExerciseLog(log)
        healthConnectSync?.deleteExercise(log.id)
        notifyLocalDataChanged()
        return true
    }

    // --- Workout sessions -------------------------------------------------------------------

    /** A previously logged workout session plus its exercises, for viewing/editing. */
    data class WorkoutSessionDetails(
        val session: WorkoutSession,
        val exercises: List<WorkoutExercise>
    )

    /**
     * Looks up the workout session mirrored to [exerciseLogId] (if the exercise entry was logged
     * via the structured workout dialog rather than photo/text/preset) along with its exercises,
     * so the UI can show/edit the sets, reps and weight that were actually logged.
     */
    suspend fun getWorkoutDetails(exerciseLogId: Int): WorkoutSessionDetails? {
        val session = workoutSessionDao.getByExerciseLogId(exerciseLogId) ?: return null
        val exercises = workoutExerciseDao.getForSession(session.id).first()
        return WorkoutSessionDetails(session, exercises)
    }

    /**
     * Persists a workout session + its exercises, estimates calories burned with a local MET
     * formula using [weightKg], then mirrors the result into [ExerciseLog] so it counts toward
     * daily burn totals/dashboard/progress like any other exercise entry.
     */
    suspend fun logWorkoutSession(
        draft: WorkoutDraft,
        weightKg: Double,
        timestamp: Long = System.currentTimeMillis()
    ): WorkoutCaloriesResponse {
        val named = resolveWorkoutNameIfDefault(draft)
        val enriched = enrichWorkoutDraftBodyParts(named)
        val result = WorkoutCalorieEstimator.estimate(enriched, weightKg)
            .copy(sessionName = enriched.name)

        val dateString = DateUtils.format(timestamp)

        val sessionId = workoutSessionDao.insert(
            WorkoutSession(
                name = enriched.name,
                timestamp = timestamp,
                dateString = dateString,
                durationMinutes = enriched.durationMinutes
            )
        ).toInt()

        workoutExerciseDao.insertAll(enriched.exercises.toWorkoutExercises(sessionId))

        val exerciseLogId = exerciseLogDao.insertAll(
            listOf(
                ExerciseLog(
                    activityName = enriched.name,
                    timestamp = timestamp,
                    dateString = dateString,
                    caloriesBurned = result.caloriesBurned,
                    durationMinutes = result.durationMinutes,
                    iconTopic = LogIconTopic.normalizeExercise(result.iconTopic)
                )
            )
        ).first().toInt()

        workoutSessionDao.insert(
            WorkoutSession(
                id = sessionId,
                name = enriched.name,
                timestamp = timestamp,
                dateString = dateString,
                durationMinutes = result.durationMinutes,
                caloriesBurned = result.caloriesBurned,
                exerciseLogId = exerciseLogId
            )
        )
        ensureSignupDateFromLogs()
        exerciseLogDao.getById(exerciseLogId)?.let { healthConnectSync?.mirrorExercise(it) }
        notifyLocalDataChanged()

        return result
    }

    /**
     * Updates a previously logged workout session's name/duration/exercises in place and
     * re-estimates calories burned, mirroring the new total onto the linked [ExerciseLog] row
     * (identified by [exerciseLogId], if any) so dashboard/progress totals stay in sync.
     */
    suspend fun updateWorkoutSession(
        sessionId: Int,
        exerciseLogId: Int?,
        draft: WorkoutDraft,
        weightKg: Double,
        timestamp: Long? = null
    ): WorkoutCaloriesResponse {
        val existingSession = workoutSessionDao.getById(sessionId)
            ?: error("This workout no longer exists")

        val named = resolveWorkoutNameIfDefault(draft)
        val enriched = enrichWorkoutDraftBodyParts(named)
        val result = WorkoutCalorieEstimator.estimate(enriched, weightKg)
            .copy(sessionName = enriched.name)

        workoutExerciseDao.deleteForSession(sessionId)
        workoutExerciseDao.insertAll(enriched.exercises.toWorkoutExercises(sessionId))

        workoutSessionDao.insert(
            existingSession.copy(
                name = enriched.name,
                timestamp = timestamp ?: existingSession.timestamp,
                dateString = timestamp?.let(DateUtils::format) ?: existingSession.dateString,
                durationMinutes = result.durationMinutes,
                caloriesBurned = result.caloriesBurned
            )
        )

        if (exerciseLogId != null) {
            exerciseLogDao.getById(exerciseLogId)?.let { existingLog ->
                val updated = existingLog.copy(
                    activityName = enriched.name,
                    timestamp = timestamp ?: existingLog.timestamp,
                    dateString = timestamp?.let(DateUtils::format) ?: existingLog.dateString,
                    caloriesBurned = result.caloriesBurned,
                    durationMinutes = result.durationMinutes,
                    iconTopic = LogIconTopic.normalizeExercise(result.iconTopic)
                )
                exerciseLogDao.insertExerciseLog(updated)
                healthConnectSync?.mirrorExercise(updated)
            }
        }

        return result
    }

    /**
     * Upgrades a simple AI-logged [ExerciseLog] (no underlying session) into a structured workout
     * by creating a [WorkoutSession] + exercises and linking it to the existing log row. Re-estimates
     * calories from the new exercise structure and updates the ExerciseLog accordingly.
     */
    suspend fun upgradeExerciseLogToWorkout(
        exerciseLogId: Int,
        draft: WorkoutDraft,
        weightKg: Double,
        timestamp: Long? = null
    ): WorkoutCaloriesResponse {
        val existingLog = exerciseLogDao.getById(exerciseLogId)
            ?: error("This exercise log no longer exists")

        val named = resolveWorkoutNameIfDefault(draft)
        val enriched = enrichWorkoutDraftBodyParts(named)
        val result = WorkoutCalorieEstimator.estimate(enriched, weightKg)
            .copy(sessionName = enriched.name)

        val sessionId = workoutSessionDao.insert(
            WorkoutSession(
                name = enriched.name,
                timestamp = timestamp ?: existingLog.timestamp,
                dateString = timestamp?.let(DateUtils::format) ?: existingLog.dateString,
                durationMinutes = result.durationMinutes,
                caloriesBurned = result.caloriesBurned,
                exerciseLogId = exerciseLogId
            )
        ).toInt()

        workoutExerciseDao.insertAll(enriched.exercises.toWorkoutExercises(sessionId))

        val updatedLog = existingLog.copy(
            activityName = enriched.name,
            timestamp = timestamp ?: existingLog.timestamp,
            dateString = timestamp?.let(DateUtils::format) ?: existingLog.dateString,
            caloriesBurned = result.caloriesBurned,
            durationMinutes = result.durationMinutes,
            iconTopic = LogIconTopic.normalizeExercise(result.iconTopic)
        )
        exerciseLogDao.insertExerciseLog(updatedLog)
        healthConnectSync?.mirrorExercise(updatedLog)

        return result
    }

    /** Fills missing [ExerciseDraft.bodyParts] from the ExerciseDB catalog by name. */
    private fun enrichWorkoutDraftBodyParts(draft: WorkoutDraft): WorkoutDraft {
        val catalog = exerciseCatalogRepository.exercises.value
        if (catalog.isEmpty()) return draft
        val byName = catalog.associateBy { it.name.lowercase() }
        return draft.copy(
            exercises = draft.exercises.map { ex ->
                if (ex.bodyParts.isNotEmpty()) return@map ex
                val hit = byName[ex.name.lowercase()] ?: return@map ex
                ex.copy(
                    bodyParts = hit.bodyParts,
                    gifUrl = ex.gifUrl ?: hit.gifUrl
                )
            }
        )
    }

    /**
     * When the session title is still the placeholder [WorkoutDraft.DEFAULT_NAME], ask AI for
     * a short name from the exercise list. Keeps the default if AI is offline / fails.
     */
    private suspend fun resolveWorkoutNameIfDefault(draft: WorkoutDraft): WorkoutDraft {
        if (!draft.hasDefaultName() || draft.exercises.isEmpty()) return draft
        val settings = settingsRepository.settings.first()
        if (!settings.isConfigured) return draft
        val suggested = runCatching {
            suggestWorkoutName(draft.exercises.map { it.name })
        }.getOrNull()?.trim().orEmpty()
        if (suggested.isBlank() || suggested.equals(WorkoutDraft.DEFAULT_NAME, ignoreCase = true)) {
            return draft
        }
        return draft.copy(name = suggested)
    }

    private fun List<ExerciseDraft>.toWorkoutExercises(sessionId: Int) =
        mapIndexed { index, ex ->
            WorkoutExercise(
                sessionId = sessionId,
                name = ex.name,
                sets = ex.sets,
                reps = ex.reps,
                weightKg = ex.weightKg,
                orderIndex = index,
                equipment = ex.equipment,
                durationMinutes = ex.durationMinutes,
                distanceKm = ex.distanceKm,
                durationSeconds = ex.durationSeconds
            )
        }

    /**
     * Single entry point used by the ViewModel. Sends the loose text (and optional photo)
     * along with the locally computed user-state context to the AI, then routes the reply.
     *
     * Falls back to the bundled offline simulator when no API key is configured (text only).
     * When the preferred provider is configured: Auto rotates keys then models on that platform
     * only; if all fail, returns [AnalysisOutcome.Error] (user must change platform manually).
     */
    suspend fun analyze(
        userText: String,
        images: List<ByteArray>,
        userStateContextJson: String,
        forceEstimate: Boolean = false,
        customTimestamp: Long? = null,
        onModelActive: ((String) -> Unit)? = null
    ): AnalysisOutcome {
        val settings = settingsRepository.settings.first()
        val forceOffline = settings.developerModeUnlocked && settings.forceOfflineAiSimulator
        val hasImages = images.isNotEmpty()
        val modality = if (hasImages) "photo" else "text"
        DiagnosticLogger.log(
            "analyze",
            "start",
            mapOf(
                "modality" to modality,
                "provider" to settings.provider.name,
                "model" to settings.modelFor(hasImages),
                "photos" to images.size.toString(),
                "host" to DiagnosticLogger.hostOf(settings.chatUrl),
                "configured" to settings.isConfigured.toString(),
                "force_offline" to forceOffline.toString()
            )
        )

        // Preferred provider configured: live AI with same-platform key/model failover.
        // Surface real failures instead of silently faking a result (silent offline fallback
        // made every photo come back as the simulator's "Mixed Plate").
        if (settings.isConfigured && !forceOffline) {
            return try {
                val dataUrls = images.map {
                    "data:image/jpeg;base64," + Base64.encodeToString(it, Base64.NO_WRAP)
                }
                val (response, failoverNote) = withAiFailover(
                    settings,
                    preferVisionModels = hasImages,
                    onModelActive = onModelActive
                ) { active ->
                    remoteAiDataSource.analyze(
                        active, userText, userStateContextJson, dataUrls, forceEstimate
                    )
                }
                val outcome = processResponse(response, customTimestamp = customTimestamp, userText = userText)
                    .withFailoverNote(failoverNote)
                DiagnosticLogger.log(
                    "analyze",
                    "ok",
                    mapOf(
                        "modality" to modality,
                        "status" to response.status,
                        "failover" to (failoverNote ?: "none")
                    )
                )
                outcome
            } catch (e: Exception) {
                val message = formatAiConnectionError(e)
                DiagnosticLogger.log(
                    "analyze",
                    "error",
                    mapOf(
                        "modality" to modality,
                        "message" to message,
                        "cause" to e.javaClass.simpleName
                    )
                )
                AnalysisOutcome.Error(message)
            }
        }

        // Not configured / forced offline: the offline simulator cannot read images.
        if (hasImages) {
            val message = if (forceOffline) {
                "Force offline simulator can't analyse photos. Turn it off or use text."
            } else {
                "Connect an AI provider in Settings to analyse food photos."
            }
            DiagnosticLogger.log("analyze", "error", mapOf("modality" to modality, "message" to message))
            return AnalysisOutcome.Error(message)
        }

        return try {
            val region = AppRegion.fromStored(settings.region) ?: AppRegion.INDIA
            val outcome = processResponse(
                simulateAIService(userText, inferMode(userText, false), region),
                customTimestamp = customTimestamp,
                userText = userText
            )
            DiagnosticLogger.log("analyze", "ok", mapOf("modality" to modality, "mode" to "offline_sim"))
            outcome
        } catch (e: Exception) {
            val message = e.message ?: "Analysis failed"
            DiagnosticLogger.log("analyze", "error", mapOf("modality" to modality, "message" to message))
            AnalysisOutcome.Error(message)
        }
    }

    /** Last raw AI JSON from the remote layer (developer "Show raw AI JSON"). */
    fun lastRawAiJson(): String? = remoteAiDataSource.lastRawJson

    /**
     * Reads the payload `status` and routes the data, returning a clean outcome.
     * - SUCCESS -> [AnalysisOutcome.FoodReady] when exactly one food,
     *   else [AnalysisOutcome.MealReady] (two or more foods)
     * - EXERCISE_LOGGED -> insert exercise, return [AnalysisOutcome.ExerciseSaved]
     * - CLARIFICATION_REQUIRED -> surface the question to the UI
     */
    suspend fun processResponse(
        response: FitnessTrackerResponse,
        customTimestamp: Long? = null,
        userText: String = ""
    ): AnalysisOutcome {
        val timestamp = customTimestamp ?: System.currentTimeMillis()
        val dateString = DateUtils.format(timestamp)

        return when (response.status) {
            "SUCCESS" -> {
                val food = response.foodAnalysis
                    ?: return AnalysisOutcome.Error("Missing food analysis in response")
                val meal = buildMealDraft(food, timestamp, userText)
                if (meal.foods.isEmpty()) {
                    return AnalysisOutcome.Error("Missing foods in food analysis")
                }
                val foodDraft = meal.asSingleFoodDraftOrNull()
                if (foodDraft != null) {
                    AnalysisOutcome.FoodReady(foodDraft)
                } else {
                    AnalysisOutcome.MealReady(meal)
                }
            }

            "EXERCISE_LOGGED" -> {
                val exercise = response.exerciseAnalysis
                val activityName = exercise?.activityDetected
                val caloriesBurned = exercise?.caloriesBurned
                if (activityName == null || caloriesBurned == null) {
                    return AnalysisOutcome.Error("Missing exercise analysis in response")
                }
                val durationMinutes = exercise.durationMinutes ?: 30
                val newId = exerciseLogDao.insertAll(
                    listOf(
                        ExerciseLog(
                            activityName = activityName,
                            timestamp = timestamp,
                            dateString = dateString,
                            caloriesBurned = caloriesBurned,
                            durationMinutes = durationMinutes,
                            iconTopic = LogIconTopic.normalizeExercise(exercise.iconTopic)
                        )
                    )
                ).first().toInt()
                ensureSignupDateFromLogs()
                exerciseLogDao.getById(newId)?.let { healthConnectSync?.mirrorExercise(it) }
                notifyLocalDataChanged()
                AnalysisOutcome.ExerciseSaved(activityName, caloriesBurned)
            }

            "CLARIFICATION_REQUIRED" -> AnalysisOutcome.NeedsClarification(
                response.clarificationMessage ?: "Could you add a few more details?"
            )

            "NOT_IDENTIFIED" -> AnalysisOutcome.NotIdentified(
                response.clarificationMessage ?: "Couldn't identify any food in this item."
            )

            else -> AnalysisOutcome.Error("Unexpected status: ${response.status}")
        }
    }

    /**
     * Converts an AI [FoodAnalysis] into an editable [MealDraft]. Prefers the multi-food
     * `foods[]` schema; falls back to legacy single-dish `dish_name` + `ingredients`.
     */
    private fun buildMealDraft(food: FoodAnalysis, timestamp: Long, userText: String = ""): MealDraft {
        val icon = LogIconTopic.normalizeFood(food.iconTopic)
        val foodsPayload = food.foods?.filter { it.name.isNotBlank() }?.takeIf { it.isNotEmpty() }
        if (foodsPayload != null) {
            val entries = foodsPayload.map { item ->
                FoodEntryDraft(
                    name = item.name.trim(),
                    servings = item.servings.roundQty().coerceAtLeast(0.1),
                    ingredients = mapIngredients(
                        raw = item.ingredients,
                        userText = userText,
                        fallbackName = item.name.trim(),
                        fallbackMacros = null
                    )
                )
            }
            val mealName = food.mealName?.trim()?.takeIf { it.isNotEmpty() }
                ?: entries.singleOrNull()?.name
                ?: "Meal"
            return MealDraft(
                name = mealName,
                timestamp = timestamp,
                foods = entries,
                iconTopic = icon
            )
        }

        // Legacy single-dish response.
        val dishName = food.dishName?.trim()?.takeIf { it.isNotEmpty() }
            ?: food.mealName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Meal"
        val ingredients = mapIngredients(
            raw = food.ingredients,
            userText = userText,
            fallbackName = "Estimated serving",
            fallbackMacros = food.macros
        )
        return MealDraft(
            name = dishName,
            timestamp = timestamp,
            foods = listOf(
                FoodEntryDraft(
                    name = dishName,
                    servings = 1.0,
                    ingredients = ingredients
                )
            ),
            iconTopic = icon
        )
    }

    private fun mapIngredients(
        raw: List<Ingredient>?,
        userText: String,
        fallbackName: String,
        fallbackMacros: Macros?
    ): List<IngredientDraft> {
        val mapped = raw
            ?.filter { it.weightG > 0 || it.calories > 0 }
            ?.takeIf { it.isNotEmpty() }
            ?.map { ing ->
                val quantity = FoodQuantityParser.quantityForIngredient(
                    userText = userText,
                    ingredientName = ing.name,
                    aiQuantity = ing.quantity
                )
                // AI weight_g / macros are for the full ingredient line (all units combined).
                // Store base-unit rates by splitting across quantity when quantity > 1.
                IngredientDraft.fromAbsolute(
                    name = ing.name,
                    weightG = ing.weightG.coerceAtLeast(1),
                    calories = ing.calories,
                    protein = ing.proteinG,
                    carbs = ing.carbsG,
                    fats = ing.fatsG,
                    quantity = quantity
                )
            }
        if (mapped != null) return mapped
        val macros = fallbackMacros
        return listOf(
            IngredientDraft.fromAbsolute(
                name = fallbackName,
                weightG = 250,
                calories = macros?.calories ?: 0,
                protein = macros?.proteinG ?: 0.0,
                carbs = macros?.carbsG ?: 0.0,
                fats = macros?.fatsG ?: 0.0
            )
        )
    }

    /** OpenRouter vision models for the Settings dropdown (free, or free+paid). */
    suspend fun fetchFreeVisionModels(
        apiKey: String,
        includePaid: Boolean = false
    ): List<ModelOption> =
        remoteAiDataSource.fetchFreeVisionModels(apiKey, includePaid)

    /** OpenRouter chat models for the text-query model dropdown. */
    suspend fun fetchFreeModels(
        apiKey: String,
        includePaid: Boolean = false
    ): List<ModelOption> =
        remoteAiDataSource.fetchFreeModels(apiKey, includePaid)

    /** Vision-capable Gemini models for the Settings dropdown. */
    suspend fun fetchGeminiVisionModels(
        apiKey: String,
        includePaid: Boolean = false
    ): List<ModelOption> =
        remoteAiDataSource.fetchGeminiVisionModels(apiKey, includePaid)

    /** Gemini chat models for the text-query model dropdown. */
    suspend fun fetchGeminiTextModels(
        apiKey: String,
        includePaid: Boolean = false
    ): List<ModelOption> =
        remoteAiDataSource.fetchGeminiTextModels(apiKey, includePaid)

    /** Vision-capable models from an Ollama / OpenAI-compatible host. */
    suspend fun fetchOllamaVisionModels(
        baseUrl: String,
        apiKey: String = "",
        ladderProvider: AiProvider = AiProvider.OLLAMA,
    ): List<ModelOption> =
        remoteAiDataSource.fetchOllamaVisionModels(baseUrl, apiKey, ladderProvider)

    /** Text/chat models from an Ollama / OpenAI-compatible host. */
    suspend fun fetchOllamaTextModels(
        baseUrl: String,
        apiKey: String = "",
        ladderProvider: AiProvider = AiProvider.OLLAMA,
    ): List<ModelOption> =
        remoteAiDataSource.fetchOllamaTextModels(baseUrl, apiKey, ladderProvider)

    /** Vision-capable OpenAI models for the Settings dropdown. */
    suspend fun fetchOpenAiVisionModels(apiKey: String): List<ModelOption> =
        remoteAiDataSource.fetchOpenAiVisionModels(apiKey)

    /** OpenAI chat models for the text-query model dropdown. */
    suspend fun fetchOpenAiTextModels(apiKey: String): List<ModelOption> =
        remoteAiDataSource.fetchOpenAiTextModels(apiKey)


    /**
     * Drops models that do not answer chat with HTTP 200 or 429 (Refresh-models reachability).
     */
    suspend fun filterReachableModels(
        models: List<ModelOption>,
        chatUrl: String,
        authHeader: String?
    ): List<ModelOption> =
        remoteAiDataSource.filterReachableModels(models, chatUrl, authHeader)

    /**
     * Persists a user-confirmed (possibly edited) meal to Room using its live totals. Pass a
     * non-zero [id] to update an existing log in place (REPLACE conflict strategy); the default
     * (0) auto-generates a new row.
     */
    /**
     * Persists a user-confirmed meal (one or more foods) to Room. Pass a non-zero [id] to update
     * an existing meal in place; the default (0) inserts a new row.
     */
    suspend fun saveMealDraft(draft: MealDraft, id: Int = 0) {
        val mealLog = FoodLog(
            id = id,
            dishName = draft.name,
            timestamp = draft.timestamp,
            dateString = DateUtils.format(draft.timestamp),
            calories = draft.totalCalories,
            proteinG = draft.totalProtein,
            carbsG = draft.totalCarbs,
            fatsG = draft.totalFats,
            iconTopic = draft.iconTopic?.let(LogIconTopic::normalizeFood)
        )
        val mealId = if (id != 0) {
            foodLogDao.insertFoodLog(mealLog)
            id
        } else {
            foodLogDao.insertFoodLogReturningId(mealLog).toInt()
        }
        mealFoodDao.deleteForMeal(mealId)
        mealFoodDao.insertAll(draft.foods.mapIndexed { index, food -> food.toMealFood(mealId, index) })
        ensureSignupDateFromLogs()
        healthConnectSync?.mirrorNutrition(mealLog.copy(id = mealId))
        notifyLocalDataChanged()
    }

    /** Rebuilds an editable meal draft from a stored log, preserving the food → ingredient tree. */
    suspend fun mealLogToMealDraft(log: FoodLog): MealDraft {
        val foods = mealFoodDao.getForMealOnce(log.id)
        val entries = if (foods.isNotEmpty()) {
            foods.map { it.toFoodEntryDraft() }
        } else {
            listOf(legacyMealFoodFallback(log))
        }
        return MealDraft(
            name = log.dishName,
            timestamp = log.timestamp,
            foods = entries,
            iconTopic = log.iconTopic
        )
    }

    private fun legacyMealFoodFallback(log: FoodLog): FoodEntryDraft = FoodEntryDraft(
        name = log.dishName,
        servings = 1.0,
        ingredients = listOf(
            IngredientDraft.fromAbsolute(
                name = "Estimated serving",
                weightG = 250,
                calories = log.calories,
                protein = log.proteinG,
                carbs = log.carbsG,
                fats = log.fatsG
            )
        )
    )

    private fun FoodEntryDraft.toMealFood(mealLogId: Int, orderIndex: Int): MealFood = MealFood(
        mealLogId = mealLogId,
        name = name,
        servings = servings,
        orderIndex = orderIndex,
        calories = totalCalories,
        proteinG = totalProtein,
        carbsG = totalCarbs,
        fatsG = totalFats,
        ingredients = ingredients.map { LoggedIngredient.fromIngredientDraft(it) },
        presetId = presetId,
        barcode = barcode
    )

    private fun MealFood.toFoodEntryDraft(): FoodEntryDraft = FoodEntryDraft(
        name = name,
        servings = servings,
        ingredients = ingredients
            ?.takeIf { it.isNotEmpty() }
            ?.map { it.toIngredientDraft() }
            ?: listOf(
                IngredientDraft.fromAbsolute(
                    name = "Estimated serving",
                    weightG = 250,
                    calories = calories,
                    protein = proteinG,
                    carbs = carbsG,
                    fats = fatsG
                )
            ),
        presetId = presetId,
        barcode = barcode
    )

    // --- Saved foods & meal presets ---------------------------------------------------------

    /** Saves a single food to the library (for meal building, not dashboard quick-log). */
    suspend fun saveDraftAsSavedFood(draft: FoodDraft) {
        val now = System.currentTimeMillis()
        // Library entries are one base unit; food-level Qty is applied when logging.
        savedFoodDao.insert(
            SavedFood(
                name = draft.dishName,
                calories = draft.baseCalories,
                proteinG = draft.baseProtein,
                carbsG = draft.baseCarbs,
                fatsG = draft.baseFats,
                createdAt = now,
                ingredients = draft.ingredients.map { LoggedIngredient.fromIngredientDraft(it) },
                lastUsedAt = now,
                iconTopic = draft.iconTopic?.let(LogIconTopic::normalizeFood)
            )
        )
        notifyLocalDataChanged()
    }

    /** Saves a full meal as a reusable preset for one-tap dashboard logging. */
    suspend fun saveMealDraftAsPreset(draft: MealDraft) {
        val now = System.currentTimeMillis()
        mealPresetDao.insert(
            MealPreset(
                name = draft.name,
                calories = draft.totalCalories,
                proteinG = draft.totalProtein,
                carbsG = draft.totalCarbs,
                fatsG = draft.totalFats,
                createdAt = now,
                foods = draft.foods.map { it.toPresetMealFood() },
                lastUsedAt = now,
                iconTopic = draft.iconTopic?.let(LogIconTopic::normalizeFood)
            )
        )
        notifyLocalDataChanged()
    }

    /**
     * Replaces an existing meal preset (same [MealPreset.id]), keeping [MealPreset.createdAt] and
     * [MealPreset.lastUsedAt].
     */
    suspend fun updateMealPreset(existing: MealPreset, draft: MealDraft) {
        require(existing.id > 0) { "Meal preset id required for update" }
        mealPresetDao.insert(
            existing.copy(
                name = draft.name,
                calories = draft.totalCalories,
                proteinG = draft.totalProtein,
                carbsG = draft.totalCarbs,
                fatsG = draft.totalFats,
                foods = draft.foods.map { it.toPresetMealFood() },
                iconTopic = draft.iconTopic?.let(LogIconTopic::normalizeFood)
                    ?: existing.iconTopic
            )
        )
        notifyLocalDataChanged()
    }

    suspend fun deleteSavedFood(food: SavedFood) {
        savedFoodDao.delete(food)
        notifyLocalDataChanged()
    }

    suspend fun deleteMealPreset(preset: MealPreset) {
        mealPresetDao.delete(preset)
        notifyLocalDataChanged()
    }

    /** Updates an existing saved food (same id), preserving [SavedFood.lastUsedAt] and barcode. */
    suspend fun updateSavedFood(food: SavedFood) {
        require(food.id > 0) { "Saved food id required for update" }
        savedFoodDao.insert(food)
        notifyLocalDataChanged()
    }

    /** Bumps a saved food to the top of the library (after meal pick or standalone log). */
    suspend fun touchSavedFood(food: SavedFood) {
        if (food.id <= 0) return
        savedFoodDao.touchLastUsed(food.id, System.currentTimeMillis())
    }

    /** Bumps a saved meal to the top of the library after it is logged. */
    suspend fun touchMealPreset(preset: MealPreset) {
        if (preset.id <= 0) return
        mealPresetDao.touchLastUsed(preset.id, System.currentTimeMillis())
    }

    /** Looks up a packaged product by EAN/UPC barcode via Open Food Facts. */
    suspend fun lookupProductByBarcode(barcode: String): ScannedProduct {
        val code = OpenFoodFactsDataSource.normalizeBarcode(barcode)
        require(code.isNotBlank()) { "Invalid barcode" }
        savedFoodDao.findByBarcode(code)?.let { saved ->
            return ScannedProduct(
                barcode = code,
                name = saved.name,
                calories = saved.calories,
                proteinG = saved.proteinG,
                carbsG = saved.carbsG,
                fatsG = saved.fatsG
            )
        }
        return openFoodFactsDataSource.lookupBarcode(code)
    }

    /** Saves a scanned product to the saved-food library. */
    suspend fun saveScannedProductAsSavedFood(product: ScannedProduct) {
        val entry = product.toFoodEntry()
        val now = System.currentTimeMillis()
        savedFoodDao.insert(
            SavedFood(
                name = product.name,
                calories = product.calories,
                proteinG = product.proteinG,
                carbsG = product.carbsG,
                fatsG = product.fatsG,
                createdAt = now,
                barcode = product.barcode,
                ingredients = entry.ingredients.map { LoggedIngredient.fromIngredientDraft(it) },
                lastUsedAt = now
            )
        )
    }

    /** Logs a scanned product to [timestamp]'s day without adding it to the food library. */
    suspend fun logScannedProduct(
        product: ScannedProduct,
        timestamp: Long = System.currentTimeMillis()
    ) {
        saveMealDraft(
            MealDraft(
                name = product.name,
                timestamp = timestamp,
                foods = listOf(product.toFoodEntry())
            )
        )
    }

    /**
     * Normalises [rawName] via AI when configured (else offline heuristics), saves it for the
     * workout picker if new, and returns the canonical exercise entry.
     */
    suspend fun classifyCustomExercise(rawName: String): CatalogExercise {
        val trimmed = rawName.trim()
        require(trimmed.isNotBlank()) { "Exercise name is required" }

        findKnownExercise(trimmed)?.let { return it }

        val settings = settingsRepository.settings.first()
        val knownNames = exercisePickerExercises.first().map { it.name }

        val classified = if (settings.isConfigured) {
            runCatching {
                val (result, _) = withAiFailover(settings) { s ->
                    remoteAiDataSource.classifyExercise(s, trimmed, knownNames)
                }
                result
            }.getOrElse { classifyCustomExerciseOffline(trimmed) }
        } else {
            classifyCustomExerciseOffline(trimmed)
        }

        val name = classified.canonicalName.trim().ifBlank { trimmed }.let(::titleCaseExerciseName)
        var equipment = normaliseEquipment(classified.equipment)
        val loggingMode = resolveLoggingMode(
            name = name,
            equipment = equipment,
            override = parseLoggingMode(classified.loggingMode)
        )
        // Keep equipment consistent with the logging metric.
        if (loggingMode == ExerciseLoggingMode.CARDIO) {
            equipment = Equipment.CARDIO
        } else if (equipment == Equipment.CARDIO && loggingMode != ExerciseLoggingMode.CARDIO) {
            equipment = Equipment.OTHER
        }

        findKnownExercise(name)?.let { known ->
            // Refresh preset mode if we now know a better logging metric for a custom.
            if (known.exerciseId == null && known.loggingModeOverride == null) {
                ensureExercisePreset(name, known.equipmentTag, loggingMode)
            }
            return known.copy(
                loggingModeOverride = known.loggingModeOverride ?: loggingMode
            )
        }

        val exercise = CatalogExercise(
            name = name,
            equipmentTag = equipment,
            loggingModeOverride = loggingMode
        )
        ensureExercisePreset(name, equipment, loggingMode)
        return exercise
    }

    /**
     * Parses a natural-language workout description into [ExerciseDraft] rows via AI.
     * Requires a configured AI provider.
     */
    suspend fun parseWorkoutDescription(description: String): List<ExerciseDraft> {
        val trimmed = description.trim()
        require(trimmed.isNotBlank()) { "Describe the exercises you want to add" }

        val settings = settingsRepository.settings.first()
        check(settings.isConfigured) {
            "Connect an AI provider in Settings to infer exercises from text."
        }

        val knownNames = exercisePickerExercises.first().map { it.name }

        val (parsed, _) = withAiFailover(settings) { s ->
            remoteAiDataSource.parseWorkoutDescription(s, trimmed, knownNames)
        }
        if (parsed.exercises.isEmpty()) {
            throw IllegalStateException("Couldn't find any exercises in that description.")
        }

        return parsed.exercises.map { row ->
            val name = titleCaseExerciseName(row.name.trim().ifBlank { "Exercise" })
            val equipment = normaliseEquipment(row.equipment)
            val loggingMode = resolveLoggingMode(name, equipment)
            ensureExercisePreset(name, equipment, loggingMode)
            recordExerciseUsage(name)
            val isCardio = loggingMode == ExerciseLoggingMode.CARDIO
            val isHold = loggingMode == ExerciseLoggingMode.TIMED_HOLD ||
                loggingMode == ExerciseLoggingMode.TIMED_CARRY
            val catalogHit = exerciseCatalogRepository.exercises.value
                .firstOrNull { it.name.equals(name, ignoreCase = true) }
            val holdSeconds = when {
                !isHold -> null
                row.durationSeconds != null && row.durationSeconds > 0 -> row.durationSeconds
                // Legacy/model slip: hold time sometimes lands in reps (e.g. "3x45 plank")
                row.reps > 1 -> row.reps
                else -> 30
            }
            ExerciseDraft(
                name = name,
                sets = if (isCardio) 1 else row.sets.coerceAtLeast(1),
                reps = if (isCardio || isHold) 1 else row.reps.coerceAtLeast(1),
                weightKg = row.weightKg?.takeIf { it > 0 },
                equipment = equipment,
                durationMinutes = if (isHold) null else row.durationMinutes?.takeIf { it > 0 },
                distanceKm = if (isHold) null else row.distanceKm?.takeIf { it > 0 },
                durationSeconds = holdSeconds,
                loggingModeOverride = loggingMode,
                gifUrl = catalogHit?.gifUrl,
                bodyParts = catalogHit?.bodyParts.orEmpty()
            )
        }
    }

    /**
     * Asks the AI to suggest a short session name (e.g. "Chest & Triceps") based on the
     * exercises in the workout. Returns the suggested name, or throws if AI is not configured.
     */
    suspend fun suggestWorkoutName(exerciseNames: List<String>): String {
        require(exerciseNames.isNotEmpty()) { "Add exercises first" }
        val settings = settingsRepository.settings.first()
        check(settings.isConfigured) {
            "Connect an AI provider in Settings to use AI naming."
        }
        val (result, _) = withAiFailover(settings) { s ->
            remoteAiDataSource.suggestWorkoutName(s, exerciseNames)
        }
        return result.name.trim().ifBlank { WorkoutDraft.DEFAULT_NAME }
    }

    private suspend fun ensureExercisePreset(
        name: String,
        equipment: String,
        loggingMode: ExerciseLoggingMode = resolveLoggingMode(name, equipment)
    ) {
        val inCatalog = exerciseCatalogRepository.exercises.value
            .any { it.name.equals(name, ignoreCase = true) }
        if (inCatalog) return
        val existing = exercisePresetDao.findByName(name)
        val modeValue = loggingMode.toStorageValue()
        if (existing == null) {
            exercisePresetDao.insertPreset(
                ExercisePreset(
                    name = name,
                    equipment = equipment,
                    createdAt = System.currentTimeMillis(),
                    loggingMode = modeValue
                )
            )
        } else if (existing.loggingMode.isNullOrBlank()) {
            exercisePresetDao.insertPreset(existing.copy(loggingMode = modeValue))
        }
    }

    /**
     * Best-effort GIF match for a freshly-classified custom exercise: checks the primary
     * ExerciseDB catalog first, then the GymGifs fallback. Returns null if neither is confident.
     * Caller decides whether to show it to the user and persist via [acceptGifSuggestion].
     */
    suspend fun suggestGifForCustomExercise(name: String): GifSuggestion? {
        exerciseCatalogRepository.findByName(name)?.let { hit ->
            if (hit.gifUrl != null) {
                return GifSuggestion(
                    exerciseName = name,
                    matchedName = hit.name,
                    gifUrl = hit.gifUrl,
                    catalogExerciseId = hit.exerciseId,
                    source = GifSuggestionSource.EXERCISE_DB,
                    instructions = hit.instructions
                )
            }
        }
        val fallback = gymGifsCatalogRepository.findByName(name) ?: return null
        return GifSuggestion(
            exerciseName = name,
            matchedName = fallback.name,
            gifUrl = fallback.gifUrl ?: return null,
            catalogExerciseId = fallback.exerciseId,
            source = GifSuggestionSource.GYM_GIFS,
            instructions = fallback.instructions
        )
    }

    /** Persists a user-accepted [GifSuggestion] onto the matching custom exercise preset. */
    suspend fun acceptGifSuggestion(suggestion: GifSuggestion) {
        val existing = exercisePresetDao.findByName(suggestion.exerciseName) ?: return
        exercisePresetDao.insertPreset(
            existing.copy(
                gifUrl = suggestion.gifUrl,
                catalogExerciseId = suggestion.catalogExerciseId,
                instructions = suggestion.instructions.takeIf { it.isNotEmpty() }
            )
        )
    }

    /** Removes a user-added custom exercise preset. No-op for exercises from the live catalog. */
    suspend fun deleteCustomExercise(name: String) {
        exercisePresetDao.findByName(name)?.let { exercisePresetDao.deletePreset(it) }
    }

    private fun titleCaseExerciseName(raw: String): String =
        raw.split("\\s+".toRegex()).joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }

    private suspend fun findKnownExercise(name: String): CatalogExercise? {
        exerciseCatalogRepository.exercises.value
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.let { return it }
        exercisePresetDao.findByName(name)?.let {
            val mode = parseLoggingMode(it.loggingMode)
                ?: resolveLoggingMode(it.name, it.equipment)
            return CatalogExercise(
                name = it.name,
                equipmentTag = it.equipment,
                exerciseId = it.catalogExerciseId,
                gifUrl = it.gifUrl,
                instructions = it.instructions.orEmpty(),
                loggingModeOverride = mode
            )
        }
        return null
    }

    private fun normaliseEquipment(raw: String): String {
        val trimmed = raw.trim()
        val allowed = listOf(
            Equipment.DUMBBELL,
            Equipment.BENCH,
            Equipment.BARBELL,
            Equipment.BODYWEIGHT,
            Equipment.MACHINE,
            Equipment.CARDIO,
            Equipment.OTHER
        )
        return allowed.firstOrNull { it.equals(trimmed, ignoreCase = true) } ?: Equipment.OTHER
    }

    /** Quick-logs a saved meal preset onto [timestamp]'s calendar day (default: now). */
    suspend fun logMealPreset(
        preset: MealPreset,
        timestamp: Long = System.currentTimeMillis()
    ) {
        saveMealDraft(preset.toMealDraft().copy(timestamp = timestamp))
        touchMealPreset(preset)
    }

    /** Quick-logs a single saved food as a one-food meal onto [timestamp]'s calendar day. */
    suspend fun logSavedFood(
        food: SavedFood,
        timestamp: Long = System.currentTimeMillis()
    ) {
        saveMealDraft(
            MealDraft(
                name = food.name,
                timestamp = timestamp,
                foods = listOf(food.toFoodEntry()),
                iconTopic = food.iconTopic
            )
        )
        touchSavedFood(food)
    }

    /** Heuristic used only by the offline simulator to pick a plausible response type. */
    private fun inferMode(text: String, hasImage: Boolean): String {
        val query = text.lowercase()
        val exerciseKeywords = listOf(
            "walk", "ran", "run", "jog", "gym", "workout", "exercise",
            "yoga", "cricket", "swim", "cycle", "cycling", "lifting", "weight", "play"
        )
        return when {
            exerciseKeywords.any { it in query } -> "EXERCISE_LOGGED"
            text.isBlank() && !hasImage -> "CLARIFICATION_REQUIRED"
            else -> "SUCCESS"
        }
    }

    /**
     * MOCK API Sandbox Engine.
     * Processes input string and produces simulated FitnessTrackerResponses
     * so that the user can immediately play with the AI functionality offline.
     */
    fun simulateAIService(
        input: String,
        mode: String,
        region: AppRegion = AppRegion.INDIA
    ): FitnessTrackerResponse {
        val query = input.lowercase().trim()
        if (mode == "SUCCESS" && region != AppRegion.INDIA) {
            return simulateFromRegionPack(input, query, RegionPacks.pack(region))
        }
        return when (mode) {
            "SUCCESS" -> {
                // Align totals with India pack mid-range priors where possible.
                val s = IndiaRegionPack
                val (dish, c, p, cr, f) = when {
                    "chole" in query || "chana masala" in query || "chole bhature" in query ||
                        "bhature" in query || "bhatura" in query -> {
                        val chole = s.CHOLE_KATORI
                        val bhatura = s.BHATURA
                        val ghee = s.GHEE_TSP
                        Quintet(
                            "Chole Bhature",
                            chole.calories + bhatura.calories + ghee.calories,
                            chole.proteinG + bhatura.proteinG,
                            chole.carbsG + bhatura.carbsG,
                            chole.fatsG + bhatura.fatsG + ghee.fatsG
                        )
                    }
                    "rajma" in query -> {
                        val dal = s.DAL_KATORI.copy(name = "Rajma")
                        val rice = s.RICE_BOWL
                        Quintet(
                            "Rajma Chawal",
                            dal.calories + rice.calories,
                            dal.proteinG + rice.proteinG,
                            dal.carbsG + rice.carbsG,
                            dal.fatsG + rice.fatsG
                        )
                    }
                    "paratha" in query || "parantha" in query -> {
                        val paratha = s.PARATHA
                        val curd = s.CURD_KATORI
                        Quintet(
                            "Aloo Paratha with Curd",
                            paratha.calories + curd.calories,
                            paratha.proteinG + curd.proteinG,
                            paratha.carbsG + curd.carbsG,
                            paratha.fatsG + curd.fatsG
                        )
                    }
                    "kadhi" in query -> Quintet("Kadhi Pakora with Rice", 450, 14, 58, 16)
                    "dal makhani" in query -> {
                        val dal = s.DAL_KATORI.copy(calories = 220, proteinG = 12, carbsG = 24, fatsG = 10)
                        val roti = s.ROTI
                        val ghee = s.GHEE_TSP
                        Quintet(
                            "Dal Makhani with Roti",
                            dal.calories + roti.calories + ghee.calories,
                            dal.proteinG + roti.proteinG,
                            dal.carbsG + roti.carbsG,
                            dal.fatsG + roti.fatsG + ghee.fatsG
                        )
                    }
                    "butter chicken" in query || "murgh makhani" in query ->
                        Quintet("Butter Chicken with Naan", 680, 36, 52, 32)
                    "palak paneer" in query -> {
                        val roti = s.ROTI
                        Quintet(
                            "Palak Paneer with Roti",
                            375 + roti.calories,
                            19 + roti.proteinG,
                            20 + roti.carbsG,
                            22 + roti.fatsG
                        )
                    }
                    "samosa" in query -> {
                        val samosa = s.SAMOSA
                        Quintet(
                            "Samosa (1 piece)",
                            samosa.calories,
                            samosa.proteinG,
                            samosa.carbsG,
                            samosa.fatsG
                        )
                    }
                    "biryani" in query -> Quintet("Chicken Biryani", 540, 28, 62, 18)
                    "paneer" in query -> {
                        val roti = s.ROTI
                        Quintet(
                            "Paneer Butter Masala & Roti",
                            515 + roti.calories,
                            21 + roti.proteinG,
                            50 + roti.carbsG,
                            24 + roti.fatsG
                        )
                    }
                    "lassi" in query -> Quintet("Sweet Lassi", 220, 8, 32, 6)
                    "chai" in query || "tea" in query -> Quintet("Indian Milk Chai", 110, 3, 16, 4)
                    "sabzi" in query || "sabji" in query -> {
                        val roti = s.ROTI
                        val sabzi = s.SABZI_DRY
                        val ghee = s.GHEE_TSP
                        Quintet(
                            "Roti & Mixed Sabzi",
                            roti.calories * 2 + sabzi.calories + ghee.calories,
                            roti.proteinG * 2 + sabzi.proteinG,
                            roti.carbsG * 2 + sabzi.carbsG,
                            roti.fatsG * 2 + sabzi.fatsG + ghee.fatsG
                        )
                    }
                    "dal" in query && "chawal" in query -> {
                        val dal = s.DAL_KATORI
                        val rice = s.RICE_BOWL
                        Quintet(
                            "Dal Chawal",
                            dal.calories + rice.calories,
                            dal.proteinG + rice.proteinG,
                            dal.carbsG + rice.carbsG,
                            dal.fatsG + rice.fatsG
                        )
                    }
                    "dal" in query -> {
                        val dal = s.DAL_KATORI
                        val roti = s.ROTI
                        val ghee = s.GHEE_TSP
                        Quintet(
                            "Dal Tadka with Roti",
                            dal.calories + roti.calories + ghee.calories,
                            dal.proteinG + roti.proteinG,
                            dal.carbsG + roti.carbsG,
                            dal.fatsG + roti.fatsG + ghee.fatsG
                        )
                    }
                    "roti" in query || "chapati" in query || "phulka" in query -> {
                        val roti = s.ROTI
                        val dal = s.DAL_KATORI
                        Quintet(
                            "Wheat Roti & Dal",
                            roti.calories * 2 + dal.calories,
                            roti.proteinG * 2 + dal.proteinG,
                            roti.carbsG * 2 + dal.carbsG,
                            roti.fatsG * 2 + dal.fatsG
                        )
                    }
                    "dosa" in query -> Quintet("Masala Dosa with Chutney", 390, 8, 54, 14)
                    "idli" in query -> Quintet("Idli with Sambhar (2 pcs)", 210, 6, 40, 2)
                    "almond" in query -> {
                        val qty = (FoodQuantityParser.parseSegments(input).firstOrNull()?.quantity ?: 1.0)
                            .roundToInt().coerceAtLeast(1)
                        Quintet(
                            if (qty > 1) "Almonds ($qty)" else "Almond",
                            qty * 7,
                            qty,
                            qty,
                            qty * 6
                        )
                    }
                    else -> Quintet(
                        input.ifBlank { "Indian Thali" }
                            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
                        350, 12, 45, 10
                    )
                }
                FitnessTrackerResponse(
                    status = "SUCCESS",
                    clarificationMessage = null,
                    foodAnalysis = FoodAnalysis(
                        dishName = dish,
                        macros = Macros(c, p.toDouble(), cr.toDouble(), f.toDouble()),
                        ingredients = buildSimIngredients(input, query, c, p, cr, f),
                        iconTopic = simulateFoodIconTopic(query)
                    ),
                    exerciseAnalysis = null
                )
            }
            "EXERCISE_LOGGED" -> {
                val (act, burn, dur, topic) = when {
                    "walk" in query || "walked" in query ->
                        Quad("Brisk Walk", 180, 40, LogIconTopic.WALK)
                    "run" in query || "jog" in query || "jogged" in query ->
                        Quad("Outdoor Running", 450, 35, LogIconTopic.RUN)
                    "gym" in query || "weight" in query || "lifting" in query ->
                        Quad("Weight Training", 240, 45, LogIconTopic.STRENGTH)
                    "yoga" in query ->
                        Quad("Surya Namaskar & Yoga", 150, 30, LogIconTopic.MIND_BODY)
                    "cricket" in query || "play" in query ->
                        Quad("Cricket Match Play", 320, 60, LogIconTopic.SPORT)
                    else -> Quad("Cardio Workout", 280, 30, LogIconTopic.CARDIO)
                }
                FitnessTrackerResponse(
                    status = "EXERCISE_LOGGED",
                    clarificationMessage = null,
                    foodAnalysis = null,
                    exerciseAnalysis = ExerciseAnalysis(
                        activityDetected = act,
                        caloriesBurned = burn,
                        durationMinutes = dur,
                        iconTopic = topic
                    )
                )
            }
            "CLARIFICATION_REQUIRED" -> {
                val message = when {
                    query.isEmpty() -> "What did you consume or what exercise did you perform?"
                    "samosa" in query -> "Did you have 1 single samosa, or a plate of 2?"
                    "biryani" in query -> "Was it veg biryani, or chicken biryani? Also, specify the portion size."
                    "paratha" in query || "parantha" in query ->
                        "Was it aloo, gobi, or plain paratha? How many, and with curd or butter?"
                    "chole" in query || "bhature" in query ->
                        "How many bhaturas, and was it a full chole plate or a small serving?"
                    "chai" in query -> "Was there sugar added to your tea, and did you use full-cream milk?"
                    else -> "Could you specify the quantity or serving portion of '$input' for a precise analysis?"
                }
                FitnessTrackerResponse(
                    status = "CLARIFICATION_REQUIRED",
                    clarificationMessage = message,
                    foodAnalysis = null,
                    exerciseAnalysis = null
                )
            }
            else -> {
                FitnessTrackerResponse("UNKNOWN", "Invalid simulator selection", null, null)
            }
        }
    }

    /** Keyword match against a non-India [RegionPack] staple table for the offline simulator. */
    private fun simulateFromRegionPack(
        input: String,
        query: String,
        pack: RegionPack
    ): FitnessTrackerResponse {
        val hit: RegionalDish? = pack.staples.firstOrNull { dish ->
            dish.keywords.any { kw -> kw in query }
        }
        val dish = hit ?: RegionalDish(
            name = input.ifBlank { "${pack.displayName} meal" }
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
            weightG = 300,
            calories = 450,
            proteinG = 20,
            carbsG = 45,
            fatsG = 18
        )
        return FitnessTrackerResponse(
            status = "SUCCESS",
            clarificationMessage = null,
            foodAnalysis = FoodAnalysis(
                dishName = dish.name,
                macros = Macros(dish.calories, dish.proteinG.toDouble(), dish.carbsG.toDouble(), dish.fatsG.toDouble()),
                iconTopic = simulateFoodIconTopic(query),
                ingredients = listOf(
                    Ingredient(
                        name = dish.name,
                        quantity = 1.0,
                        weightG = dish.weightG,
                        calories = dish.calories,
                        proteinG = dish.proteinG.toDouble(),
                        carbsG = dish.carbsG.toDouble(),
                        fatsG = dish.fatsG.toDouble()
                    )
                )
            ),
            exerciseAnalysis = null
        )
    }

    /**
     * Offline-only: splits a dish's total macros across a plausible ingredient list (name, weight,
     * fraction of macros). The last ingredient absorbs rounding remainder so per-ingredient sums
     * exactly equal the dish totals.
     */
    private fun buildSimIngredients(
        input: String,
        query: String,
        c: Int,
        p: Int,
        cr: Int,
        f: Int
    ): List<Ingredient> {
        // name to (weightG, fractionOfMacros)
        val parts: List<Pair<String, Pair<Int, Double>>> = when {
            "chole" in query || "bhature" in query || "bhatura" in query -> listOf(
                "Chole" to (IndiaRegionPack.CHOLE_KATORI.weightG to 0.38),
                "Bhatura" to (IndiaRegionPack.BHATURA.weightG to 0.52),
                "Ghee/oil" to (IndiaRegionPack.GHEE_TSP.weightG to 0.10)
            )
            "rajma" in query -> listOf(
                "Rajma" to (IndiaRegionPack.DAL_KATORI.weightG to 0.45),
                "Cooked rice" to (IndiaRegionPack.RICE_BOWL.weightG to 0.55)
            )
            "paratha" in query || "parantha" in query -> listOf(
                "Aloo paratha" to (IndiaRegionPack.PARATHA.weightG to 0.70),
                "Curd" to (IndiaRegionPack.CURD_KATORI.weightG to 0.30)
            )
            "kadhi" in query -> listOf(
                "Kadhi pakora" to (200 to 0.55), "Cooked rice" to (150 to 0.45)
            )
            "dal makhani" in query -> listOf(
                "Dal makhani" to (IndiaRegionPack.DAL_KATORI.weightG to 0.60),
                "Wheat roti" to (IndiaRegionPack.ROTI.weightG to 0.28),
                "Ghee/oil" to (IndiaRegionPack.GHEE_TSP.weightG to 0.12)
            )
            "butter chicken" in query || "murgh makhani" in query -> listOf(
                "Butter chicken" to (200 to 0.55), "Naan" to (100 to 0.45)
            )
            "palak paneer" in query -> listOf(
                "Palak paneer" to (180 to 0.70), "Wheat roti" to (70 to 0.30)
            )
            "samosa" in query -> listOf(
                "Samosa" to (IndiaRegionPack.SAMOSA.weightG to 1.0)
            )
            "biryani" in query -> listOf(
                "Basmati rice" to (180 to 0.45), "Chicken" to (90 to 0.40), "Oil & spices" to (20 to 0.15)
            )
            "paneer" in query -> listOf(
                "Paneer" to (100 to 0.40), "Butter gravy" to (120 to 0.35), "Roti" to (60 to 0.25)
            )
            "lassi" in query -> listOf(
                "Curd" to (200 to 0.55), "Sugar" to (20 to 0.35), "Milk" to (50 to 0.10)
            )
            "chai" in query || "tea" in query -> listOf(
                "Milk" to (100 to 0.60), "Sugar" to (10 to 0.30), "Tea decoction" to (90 to 0.10)
            )
            "sabzi" in query || "sabji" in query -> listOf(
                "Wheat roti" to (IndiaRegionPack.ROTI.weightG * 2 to 0.40),
                "Mixed sabzi" to (IndiaRegionPack.SABZI_DRY.weightG to 0.50),
                "Ghee/oil" to (IndiaRegionPack.GHEE_TSP.weightG to 0.10)
            )
            "dal" in query && "chawal" in query -> listOf(
                "Dal tadka" to (IndiaRegionPack.DAL_KATORI.weightG to 0.40),
                "Cooked rice" to (IndiaRegionPack.RICE_BOWL.weightG to 0.60)
            )
            "dal" in query -> listOf(
                "Dal tadka" to (IndiaRegionPack.DAL_KATORI.weightG to 0.50),
                "Wheat roti" to (IndiaRegionPack.ROTI.weightG to 0.38),
                "Ghee/oil" to (IndiaRegionPack.GHEE_TSP.weightG to 0.12)
            )
            "dosa" in query -> listOf(
                "Dosa crepe" to (90 to 0.45), "Potato masala" to (80 to 0.40), "Chutney" to (40 to 0.15)
            )
            "roti" in query || "chapati" in query || "phulka" in query -> listOf(
                "Wheat roti" to (IndiaRegionPack.ROTI.weightG * 2 to 0.45),
                "Dal" to (IndiaRegionPack.DAL_KATORI.weightG to 0.55)
            )
            "idli" in query -> listOf(
                "Idli" to (120 to 0.50), "Sambhar" to (150 to 0.50)
            )
            "almond" in query -> {
                val qty = (FoodQuantityParser.parseSegments(input).firstOrNull()?.quantity ?: 1.0)
                    .roundToInt().coerceAtLeast(1)
                listOf("Almond" to (qty to 1.0))
            }
            else -> {
                val parsed = FoodQuantityParser.parseSegments(input)
                if (parsed.size == 1) {
                    val weight = parsed[0].quantity.roundToInt().coerceAtLeast(1)
                    listOf(parsed[0].name.replaceFirstChar { it.titlecase() } to (weight to 1.0))
                } else {
                    listOf("Estimated serving" to (250 to 1.0))
                }
            }
        }

        var accC = 0; var accP = 0; var accCr = 0; var accF = 0
        return parts.mapIndexed { index, (name, spec) ->
            val (weightOrQty, frac) = spec
            val isLast = index == parts.lastIndex
            val ic = if (isLast) c - accC else Math.round(c * frac).toInt()
            val ip = if (isLast) p - accP else Math.round(p * frac).toInt()
            val icr = if (isLast) cr - accCr else Math.round(cr * frac).toInt()
            val ifa = if (isLast) f - accF else Math.round(f * frac).toInt()
            accC += ic; accP += ip; accCr += icr; accF += ifa

            val isDiscreteSingle = frac >= 1.0 && parts.size == 1 && weightOrQty > 1
            val quantity = if (isDiscreteSingle) weightOrQty.toDouble() else 1.0
            val weightG = weightOrQty

            Ingredient(
                name = name,
                quantity = quantity,
                weightG = weightG,
                calories = ic,
                proteinG = ip.toDouble(),
                carbsG = icr.toDouble(),
                fatsG = ifa.toDouble()
            )
        }
    }

    private data class Quintet<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    /** Coarse topic for the offline simulator only (live path uses AI `icon_topic`). */
    private fun simulateFoodIconTopic(query: String): String = when {
        listOf("chai", "tea", "coffee", "juice", "lassi", "smoothie", "soda").any { it in query } ->
            LogIconTopic.DRINK
        listOf("ice cream", "cake", "sweet", "dessert", "cookie", "mithai").any { it in query } ->
            LogIconTopic.DESSERT
        listOf("roti", "paratha", "naan", "bread", "dosa", "idli", "toast", "pav").any { it in query } ->
            LogIconTopic.BAKERY
        listOf("biryani", "rice", "noodle", "pasta", "soup", "dal", "curry", "sambar").any { it in query } ->
            LogIconTopic.BOWL
        listOf("chicken", "fish", "egg", "mutton", "paneer", "steak").any { it in query } ->
            LogIconTopic.PROTEIN
        listOf("salad", "fruit", "yogurt", "curd", "oat").any { it in query } ->
            LogIconTopic.PRODUCE
        else -> LogIconTopic.MEAL
    }

    /**
     * Tries AI calls within the preferred platform when [AppSettings.aiAutoFailover] is on:
     * same model + next API key → other models. Never switches platforms — if every key/model
     * fails (timeout, rate limit, etc.), the last error is thrown so the user can change
     * platform in Settings.
     * Rate-limited models are skipped until the next UTC midnight (persisted across app
     * restarts). After that, newer requests try the preferred selected model first again.
     * No background retry. Success updates the green “active” model only — not the dropdown.
     * When Auto is off: preferred provider + selected model only; rotates API keys on failure,
     * then surfaces the error (no model or platform change).
     */
    private suspend fun <T> withAiFailover(
        settings: AppSettings,
        preferVisionModels: Boolean = false,
        onModelActive: ((String) -> Unit)? = null,
        block: suspend (AppSettings) -> T
    ): Pair<T, String?> {
        check(settings.isConfigured) { "No AI provider configured" }

        val platform = settings.provider
        val preferredSelected = settings.modelFor(preferVisionModels)
        val keys = attemptKeys(settings, platform)

        if (!settings.aiAutoFailover) {
            var lastError: Exception? = null
            for (key in keys) {
                var activeModel = preferredSelected
                try {
                    val attempt = settings.withKey(platform, key)
                    activeModel = attempt.modelFor(preferVisionModels)
                    onModelActive?.invoke(activeModel)
                    val result = block(attempt)
                    settingsRepository.setActiveAiModel(
                        platform,
                        activeModel,
                        forPhoto = preferVisionModels
                    )
                    return result to null
                } catch (e: Exception) {
                    lastError = e
                    DiagnosticLogger.log(
                        "failover",
                        "key_failed",
                        mapOf(
                            "model" to activeModel,
                            "cause" to e.javaClass.simpleName,
                            "message" to (e.message ?: "")
                        )
                    )
                }
            }
            throw lastError ?: IllegalStateException("Couldn't connect to AI")
        }

        val now = System.currentTimeMillis()
        val cooldowns = settingsRepository.modelCooldowns()
        var lastError: Exception? = null
        val models = modelLadder(settings, platform, preferVisionModels)
            .filter { modelId ->
                val until = cooldowns[ModelCooldown.keyOf(platform, modelId)] ?: 0L
                until <= now
            }
        for (modelId in models) {
            var rateLimitedOnModel = false
            var lastModelError: Exception? = null
            for (key in keys) {
                try {
                    val attempt = settings
                        .withModel(platform, modelId)
                        .withKey(platform, key)
                    onModelActive?.invoke(modelId)
                    val result = block(attempt)
                    settingsRepository.setActiveAiModel(
                        platform,
                        modelId,
                        forPhoto = preferVisionModels
                    )
                    val note = if (
                        modelId != preferredSelected && preferredSelected.isNotBlank()
                    ) {
                        val modality = if (preferVisionModels) "photo" else "text"
                        "Auto failover · $modality model → $modelId"
                    } else {
                        null
                    }
                    return result to note
                } catch (e: Exception) {
                    lastError = e
                    lastModelError = e
                    if (ModelCooldownPolicy.isRateLimitError(e)) rateLimitedOnModel = true
                    DiagnosticLogger.log(
                        "failover",
                        "attempt_failed",
                        mapOf(
                            "model" to modelId,
                            "rate_limited" to rateLimitedOnModel.toString(),
                            "cause" to e.javaClass.simpleName,
                            "message" to (e.message ?: "")
                        )
                    )
                }
            }
            if (rateLimitedOnModel && lastModelError != null) {
                settingsRepository.markModelCooldown(platform, modelId, lastModelError, now)
            }
        }
        throw lastError ?: IllegalStateException("Couldn't connect to AI")
    }

    /**
     * Keys to try for [platform]. Local/custom Ollama (OpenAI-compatible) hosts are usually
     * keyless, but may supply a key (OpenAI, secured LM Studio/vLLM); fall back to a single
     * empty key so keyless hosts still work.
     */
    private fun attemptKeys(settings: AppSettings, platform: AiProvider): List<String> {
        val keys = if (platform == AiProvider.OPENROUTER) {
            settings.openRouterAttemptKeys()
        } else {
            settings.keysFor(platform)
        }
        return keys.ifEmpty { listOf("") }
    }

    /**
     * Auto-failover attempt order from [FailoverLadders]: selected model first, then the
     * config ladder (filtered to the live catalog), then leftover catalog ids.
     * Selected is only leading when it is a plausible id for [platform].
     */
    private suspend fun modelLadder(
        settings: AppSettings,
        platform: AiProvider,
        preferVisionModels: Boolean
    ): List<String> {
        val selectedRaw = settings.copy(provider = platform).modelFor(preferVisionModels)
        val selected = selectedRaw.takeIf { isPlausibleModelIdFor(platform, it) }.orEmpty()
        val listKey = settings.keysFor(platform).firstOrNull().orEmpty()
        val includePaid = settings.showPaidModels
        val catalog = runCatching {
            when (platform) {
                AiProvider.OPENROUTER -> if (preferVisionModels) {
                    remoteAiDataSource.fetchFreeVisionModels(listKey, includePaid)
                } else {
                    remoteAiDataSource.fetchFreeModels(listKey, includePaid)
                }
                AiProvider.GEMINI -> if (preferVisionModels) {
                    remoteAiDataSource.fetchGeminiVisionModels(listKey, includePaid)
                } else {
                    remoteAiDataSource.fetchGeminiTextModels(listKey, includePaid)
                }
                AiProvider.OLLAMA -> {
                    val base = settings.ollamaEffectiveBaseUrl
                    val key = listKey
                    if (preferVisionModels) {
                        remoteAiDataSource.fetchOllamaVisionModels(base, key)
                    } else {
                        remoteAiDataSource.fetchOllamaTextModels(base, key)
                    }
                }
                AiProvider.CUSTOM -> {
                    val base = settings.customEffectiveBaseUrl
                    val key = listKey
                    if (preferVisionModels) {
                        remoteAiDataSource.fetchOllamaVisionModels(
                            base, key, ladderProvider = AiProvider.CUSTOM
                        )
                    } else {
                        remoteAiDataSource.fetchOllamaTextModels(
                            base, key, ladderProvider = AiProvider.CUSTOM
                        )
                    }
                }
                AiProvider.OPENAI -> if (preferVisionModels) {
                    remoteAiDataSource.fetchOpenAiVisionModels(listKey)
                } else {
                    remoteAiDataSource.fetchOpenAiTextModels(listKey)
                }
            }
        }.getOrDefault(emptyList())
            .map { it.id }
            .filter { isPlausibleModelIdFor(platform, it) }

        val modality = if (preferVisionModels) {
            ModelCatalogModality.PHOTO
        } else {
            ModelCatalogModality.TEXT
        }
        return FailoverLadders.buildAttemptOrder(platform, modality, selected, catalog)
            .ifEmpty { listOfNotNull(selected.takeIf { it.isNotBlank() }) }
    }

    private fun formatAiConnectionError(e: Throwable): String {
        val detail = e.message?.takeIf { it.isNotBlank() }
        return detail?.let { "Couldn't connect to AI: $it" }
            ?: "Couldn't connect to AI. Check your network and AI provider settings."
    }

    companion object {
        private const val TAG = "FitnessRepository"
    }
}
