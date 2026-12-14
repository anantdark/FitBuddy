package com.anant.fitbuddy.data.backup

import com.anant.fitbuddy.BuildConfig
import com.anant.fitbuddy.data.database.WaterDrinkKind
import com.anant.fitbuddy.data.healthconnect.HealthConnectMetricPrefs
import com.anant.fitbuddy.data.healthconnect.sanitized
import com.anant.fitbuddy.data.settings.AiProvider
import com.anant.fitbuddy.data.settings.AppColorTheme
import com.anant.fitbuddy.data.settings.AppComponentStyle
import com.anant.fitbuddy.data.settings.AppDashboardLayout
import com.anant.fitbuddy.data.settings.AppFontOption
import com.anant.fitbuddy.data.settings.AppLanguage
import com.anant.fitbuddy.data.settings.AppSettings
import com.squareup.moshi.JsonClass

/**
 * Serializable slice of [AppSettings] for backup JSON. Includes AI keys so a restore can
 * pick up on another device without re-entering Settings.
 *
 * Intentionally omitted (ephemeral / device-local / build-baked):
 * - model rate-limit cooldowns
 * - [AppSettings.mongoLastUploadAt] / [AppSettings.mongoLastUploadOk] / [AppSettings.mongoLastError]
 * - [AppSettings.lastSuccessfulBackupAt]
 * - Tip content hash (DataStore mongo_tip_content_hash — device-local skip cache)
 * - Atlas connection URI (build-baked via MongoUriVault — never in backup JSON)
 * - Sentry heartbeat day, last-known version code, in-flight OAuth PKCE verifier
 *
 * Active API key strings ([AppSettings.openRouterApiKey] etc.) are derived from the key lists
 * on restore via [AppSettings.withKeys].
 *
 * When adding a user-facing [AppSettings] field, add it here + [from] + [toAppSettings],
 * and extend [com.anant.fitbuddy.data.backup.BackupSettingsTest].
 */
@JsonClass(generateAdapter = true)
data class BackupSettings(
    val provider: String = AiProvider.OPENROUTER.name,
    val openRouterApiKeys: List<String> = emptyList(),
    val openRouterOAuthKey: String = "",
    val openRouterModel: String = AppSettings.DEFAULT_OPENROUTER_MODEL,
    val openRouterTextModel: String = "",
    val geminiApiKeys: List<String> = emptyList(),
    val geminiModel: String = AppSettings.DEFAULT_GEMINI_MODEL,
    val geminiTextModel: String = "",
    val ollamaBaseUrl: String = AppSettings.DEFAULT_OLLAMA_URL,
    val ollamaModel: String = AppSettings.DEFAULT_OLLAMA_MODEL,
    val ollamaTextModel: String = "",
    val ollamaUseCloud: Boolean = false,
    val ollamaApiKeys: List<String> = emptyList(),
    val openAiApiKeys: List<String> = emptyList(),
    val openAiModel: String = AppSettings.DEFAULT_OPENAI_MODEL,
    val openAiTextModel: String = "",
    val customBaseUrl: String = "",
    val customModel: String = "",
    val customTextModel: String = "",
    val customApiKeys: List<String> = emptyList(),
    // Per-provider auto-failover flags (default true).
    val aiAutoFailoverOpenRouter: Boolean = true,
    val aiAutoFailoverGemini: Boolean = true,
    val aiAutoFailoverOllama: Boolean = true,
    val aiAutoFailoverOpenAi: Boolean = true,
    val aiAutoFailoverCustom: Boolean = true,
    // Per-provider show-paid-models flags (default false; OpenAI always treated as paid in-app).
    val showPaidModelsOpenRouter: Boolean = false,
    val showPaidModelsGemini: Boolean = false,
    val showPaidModelsOllama: Boolean = false,
    val showPaidModelsOpenAi: Boolean = true,
    val showPaidModelsCustom: Boolean = false,
    val activeAiProvider: String? = null,
    val activePhotoModel: String = "",
    val activeTextModel: String = "",
    val dynamicColor: Boolean = true,
    val unitSystem: String = "",
    val appLanguage: String = AppLanguage.DEFAULT_TAG,
    val colorTheme: String = AppColorTheme.BRAND.name,
    val fontOption: String = AppFontOption.DEFAULT.name,
    val componentStyle: String = AppComponentStyle.MATERIAL.name,
    val christmasSnowfall: Boolean = true,
    val reduceAnimations: Boolean = false,
    /** Seasonal window whose look was imposed when this backup was taken; blank otherwise. */
    val seasonalWindowId: String = "",
    val dashboardLayout: String = AppDashboardLayout.EXTENDED.name,
    /** Empty = absent; restore falls back to [loadingAnimationChoice] / [animationsEnabled]. */
    val analyzingAnimationChoice: String = "",
    /** Empty = absent; restore falls back to [loadingAnimationChoice] / [animationsEnabled]. */
    val insightAnimationChoice: String = "",
    /** Legacy shared choice; used when per-slot fields are blank. */
    val loadingAnimationChoice: String = "",
    /** Legacy boolean; used only when all choice fields are blank. */
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoCheckUpdates: Boolean = !BuildConfig.DEBUG,
    val supportId: String = "",
    /** Empty on older backups — import leaves blank until first log / backfill. */
    val signupDate: String = "",
    val crashReportingEnabled: Boolean = !BuildConfig.DEBUG && !BuildConfig.IS_FDROID,
    /** Empty on older backups — import leaves region unset so the region page can collect it. */
    val region: String = "",
    /** 0 on older backups — import allows one region request until a send is recorded. */
    val regionRequestSentAt: Long = 0L,
    val easterEggDiscovered: Boolean = false,
    val waterTrackingEnabled: Boolean = false,
    val waterGoalMl: Int = AppSettings.DEFAULT_WATER_GOAL_ML,
    val waterQuickAddMl: Int = WaterDrinkKind.WATER.defaultMl,
    val bottleQuickAddMl: Int = WaterDrinkKind.BOTTLE.defaultMl,
    val coffeeQuickAddMl: Int = WaterDrinkKind.COFFEE.defaultMl,
    val teaQuickAddMl: Int = WaterDrinkKind.TEA.defaultMl,
    val dailyLogReminderEnabled: Boolean = true,
    val dailyLogReminderSmart: Boolean = false,
    val autoRecalculateTargetsEnabled: Boolean = true,
    val dailyLogReminderHour: Int = AppSettings.DEFAULT_REMINDER_HOUR,
    val dailyLogReminderMinute: Int = AppSettings.DEFAULT_REMINDER_MINUTE,
    val donationReminderEnabled: Boolean = true,
    val dayChangeHour: Int = AppSettings.DEFAULT_DAY_CHANGE_HOUR,
    val developerModeUnlocked: Boolean = false,
    val forceOfflineAiSimulator: Boolean = false,
    val showRawAiJson: Boolean = false,
    val strictClarification: Boolean = false,
    val verboseHttpLogging: Boolean = false,
    val developerUnlockThemes: Boolean = false,
    val forceShowLoadingAnimations: Boolean = false,
    /** Off by default; OS permissions are not restored — user may need to re-grant HC access. */
    val healthConnectEnabled: Boolean = false,
    val healthConnectAutoSync: Boolean = true,
    val hcImportWeight: Boolean = true,
    val hcImportHeight: Boolean = true,
    val hcImportBodyFat: Boolean = true,
    val hcImportMuscleMass: Boolean = true,
    val hcImportExercise: Boolean = true,
    val hcImportSteps: Boolean = true,
    val hcImportHydration: Boolean = true,
    val hcImportSleep: Boolean = true,
    val hcExportNutrition: Boolean = true,
    val hcExportWeight: Boolean = true,
    val hcExportHeight: Boolean = true,
    val hcExportBodyFat: Boolean = true,
    val hcExportMuscleMass: Boolean = true,
    val hcExportHydration: Boolean = true,
    val hcExportExercise: Boolean = true,
    val cloudBackupEnabled: Boolean = false,
    val cloudAutoUploadEnabled: Boolean = true,
    val mongoDbName: String = AppSettings.DEFAULT_MONGO_DB_NAME,
    val mongoCollectionName: String = AppSettings.DEFAULT_MONGO_COLLECTION,
    /** @deprecated Ignored on import — Atlas URI is build-baked. Kept for old JSON compatibility. */
    val mongoDbUri: String = "",
) {
    private fun resolvedSlotChoice(slotStored: String, analyzingSlot: Boolean): String {
        if (slotStored.isNotBlank()) return slotStored
        val shared = loadingAnimationChoice.takeIf { it.isNotBlank() }
        if (shared != null) {
            return when (shared) {
                AppSettings.LOADING_ANIM_OFF,
                AppSettings.LOADING_ANIM_RANDOM -> shared
                "solar_system", "tiranga" ->
                    if (analyzingSlot) shared else AppSettings.LOADING_ANIM_RANDOM
                "japan_rowing", "tiranga_insight" ->
                    if (analyzingSlot) AppSettings.LOADING_ANIM_RANDOM else shared
                else -> AppSettings.LOADING_ANIM_RANDOM
            }
        }
        return if (!animationsEnabled) {
            AppSettings.LOADING_ANIM_OFF
        } else {
            AppSettings.LOADING_ANIM_RANDOM
        }
    }

    fun toAppSettings(): AppSettings {
        val provider = runCatching { AiProvider.valueOf(provider) }.getOrDefault(AiProvider.OPENROUTER)
        val activeProvider = activeAiProvider?.let {
            runCatching { AiProvider.valueOf(it) }.getOrNull()
        }
        return AppSettings.withKeys(
            openRouterKeys = openRouterApiKeys,
            geminiKeys = geminiApiKeys,
            ollamaKeys = ollamaApiKeys,
            openAiKeys = openAiApiKeys,
            customKeys = customApiKeys,
            base = AppSettings(
                provider = provider,
                openRouterOAuthKey = openRouterOAuthKey,
                openRouterModel = openRouterModel,
                openRouterTextModel = openRouterTextModel,
                geminiModel = geminiModel,
                geminiTextModel = geminiTextModel,
                ollamaBaseUrl = ollamaBaseUrl,
                ollamaModel = ollamaModel,
                ollamaTextModel = ollamaTextModel,
                ollamaUseCloud = ollamaUseCloud,
                openAiModel = openAiModel,
                openAiTextModel = openAiTextModel,
                customBaseUrl = customBaseUrl,
                customModel = customModel,
                customTextModel = customTextModel,
                aiAutoFailoverByProvider = mapOf(
                    AiProvider.OPENROUTER to aiAutoFailoverOpenRouter,
                    AiProvider.GEMINI to aiAutoFailoverGemini,
                    AiProvider.OLLAMA to aiAutoFailoverOllama,
                    AiProvider.OPENAI to aiAutoFailoverOpenAi,
                    AiProvider.CUSTOM to aiAutoFailoverCustom,
                ),
                showPaidModelsByProvider = mapOf(
                    AiProvider.OPENROUTER to showPaidModelsOpenRouter,
                    AiProvider.GEMINI to showPaidModelsGemini,
                    AiProvider.OLLAMA to showPaidModelsOllama,
                    AiProvider.OPENAI to true, // OpenAI always treated as paid
                    AiProvider.CUSTOM to showPaidModelsCustom,
                ),
                activeAiProvider = activeProvider,
                activePhotoModel = activePhotoModel,
                activeTextModel = activeTextModel,
                dynamicColor = dynamicColor,
                unitSystem = unitSystem,
                appLanguage = AppLanguage.fromStored(appLanguage).tag,
                colorTheme = runCatching { AppColorTheme.valueOf(colorTheme) }
                    .getOrDefault(AppColorTheme.BRAND),
                fontOption = runCatching { AppFontOption.valueOf(fontOption) }
                    .getOrDefault(AppFontOption.DEFAULT),
                componentStyle = when (componentStyle) {
                    "BLOCK" -> AppComponentStyle.MAKO
                    else -> runCatching { AppComponentStyle.valueOf(componentStyle) }
                        .getOrDefault(AppComponentStyle.MATERIAL)
                },
                christmasSnowfall = christmasSnowfall,
                reduceAnimations = reduceAnimations,
                dashboardLayout = runCatching { AppDashboardLayout.valueOf(dashboardLayout) }
                    .getOrDefault(AppDashboardLayout.EXTENDED),
                analyzingAnimationChoice = resolvedSlotChoice(analyzingAnimationChoice, analyzingSlot = true),
                insightAnimationChoice = resolvedSlotChoice(insightAnimationChoice, analyzingSlot = false),
                animationsEnabled = run {
                    val analyzing = resolvedSlotChoice(analyzingAnimationChoice, analyzingSlot = true)
                    val insight = resolvedSlotChoice(insightAnimationChoice, analyzingSlot = false)
                    analyzing != AppSettings.LOADING_ANIM_OFF ||
                        insight != AppSettings.LOADING_ANIM_OFF
                },
                hapticsEnabled = hapticsEnabled,
                // Both flavors have an in-app checker (GitHub Releases vs f-droid.org).
                autoCheckUpdates = autoCheckUpdates,
                supportId = supportId,
                signupDate = signupDate.trim(),
                crashReportingEnabled = crashReportingEnabled,
                region = region.trim(),
                regionRequestSentAt = regionRequestSentAt,
                easterEggDiscovered = easterEggDiscovered,
                waterTrackingEnabled = waterTrackingEnabled,
                waterGoalMl = waterGoalMl.coerceIn(500, 10_000),
                waterQuickAddMl = waterQuickAddMl.coerceIn(
                    AppSettings.QUICK_ADD_ML_MIN,
                    AppSettings.QUICK_ADD_ML_MAX,
                ),
                bottleQuickAddMl = bottleQuickAddMl.coerceIn(
                    AppSettings.QUICK_ADD_ML_MIN,
                    AppSettings.QUICK_ADD_ML_MAX,
                ),
                coffeeQuickAddMl = coffeeQuickAddMl.coerceIn(
                    AppSettings.QUICK_ADD_ML_MIN,
                    AppSettings.QUICK_ADD_ML_MAX,
                ),
                teaQuickAddMl = teaQuickAddMl.coerceIn(
                    AppSettings.QUICK_ADD_ML_MIN,
                    AppSettings.QUICK_ADD_ML_MAX,
                ),
                dailyLogReminderEnabled = dailyLogReminderEnabled,
                dailyLogReminderSmart = dailyLogReminderSmart,
                autoRecalculateTargetsEnabled = autoRecalculateTargetsEnabled,
                dailyLogReminderHour = dailyLogReminderHour.coerceIn(0, 23),
                dailyLogReminderMinute = dailyLogReminderMinute.coerceIn(0, 59),
                donationReminderEnabled = donationReminderEnabled,
                dayChangeHour = dayChangeHour.coerceIn(0, 23),
                developerModeUnlocked = developerModeUnlocked,
                forceOfflineAiSimulator = forceOfflineAiSimulator,
                showRawAiJson = showRawAiJson,
                strictClarification = strictClarification,
                verboseHttpLogging = verboseHttpLogging,
                developerUnlockThemes = developerUnlockThemes,
                forceShowLoadingAnimations = forceShowLoadingAnimations,
                healthConnectEnabled = healthConnectEnabled,
                healthConnectAutoSync = healthConnectAutoSync,
                healthConnectMetrics = HealthConnectMetricPrefs(
                    importWeight = hcImportWeight,
                    importHeight = hcImportHeight,
                    importBodyFat = hcImportBodyFat,
                    importMuscleMass = hcImportMuscleMass,
                    importExercise = hcImportExercise,
                    importSteps = hcImportSteps,
                    importHydration = hcImportHydration,
                    importSleep = hcImportSleep,
                    exportNutrition = hcExportNutrition,
                    exportWeight = hcExportWeight,
                    exportHeight = hcExportHeight,
                    exportBodyFat = hcExportBodyFat,
                    exportMuscleMass = hcExportMuscleMass,
                    exportHydration = hcExportHydration,
                    exportExercise = hcExportExercise,
                ).sanitized(),
                cloudBackupEnabled = cloudBackupEnabled,
                cloudAutoUploadEnabled = cloudAutoUploadEnabled,
                mongoDbName = mongoDbName.ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME },
                mongoCollectionName = mongoCollectionName.ifBlank {
                    AppSettings.DEFAULT_MONGO_COLLECTION
                }
            )
        ).migratedFromLegacyOpenAiProvider()
    }

    companion object {
        fun from(settings: AppSettings): BackupSettings = BackupSettings(
            provider = settings.provider.name,
            openRouterApiKeys = settings.keysFor(AiProvider.OPENROUTER),
            openRouterOAuthKey = settings.openRouterOAuthKey,
            openRouterModel = settings.openRouterModel,
            openRouterTextModel = settings.openRouterTextModel,
            geminiApiKeys = settings.keysFor(AiProvider.GEMINI),
            geminiModel = settings.geminiModel,
            geminiTextModel = settings.geminiTextModel,
            ollamaBaseUrl = settings.ollamaBaseUrl,
            ollamaModel = settings.ollamaModel,
            ollamaTextModel = settings.ollamaTextModel,
            ollamaUseCloud = settings.ollamaUseCloud,
            ollamaApiKeys = settings.keysFor(AiProvider.OLLAMA),
            openAiApiKeys = settings.keysFor(AiProvider.OPENAI),
            openAiModel = settings.openAiModel,
            openAiTextModel = settings.openAiTextModel,
            customBaseUrl = settings.customBaseUrl,
            customModel = settings.customModel,
            customTextModel = settings.customTextModel,
            customApiKeys = settings.keysFor(AiProvider.CUSTOM),
            aiAutoFailoverOpenRouter = settings.autoFailoverFor(AiProvider.OPENROUTER),
            aiAutoFailoverGemini = settings.autoFailoverFor(AiProvider.GEMINI),
            aiAutoFailoverOllama = settings.autoFailoverFor(AiProvider.OLLAMA),
            aiAutoFailoverOpenAi = settings.autoFailoverFor(AiProvider.OPENAI),
            aiAutoFailoverCustom = settings.autoFailoverFor(AiProvider.CUSTOM),
            showPaidModelsOpenRouter = settings.showPaidFor(AiProvider.OPENROUTER),
            showPaidModelsGemini = settings.showPaidFor(AiProvider.GEMINI),
            showPaidModelsOllama = settings.showPaidFor(AiProvider.OLLAMA),
            showPaidModelsOpenAi = true, // OpenAI always treated as paid
            showPaidModelsCustom = settings.showPaidFor(AiProvider.CUSTOM),
            activeAiProvider = settings.activeAiProvider?.name,
            activePhotoModel = settings.activePhotoModel,
            activeTextModel = settings.activeTextModel,
            dynamicColor = settings.dynamicColor,
            unitSystem = settings.unitSystem,
            appLanguage = AppLanguage.fromStored(settings.appLanguage).tag,
            colorTheme = settings.colorTheme.name,
            fontOption = settings.fontOption.name,
            componentStyle = settings.componentStyle.name,
            christmasSnowfall = settings.christmasSnowfall,
            reduceAnimations = settings.reduceAnimations,
            dashboardLayout = settings.dashboardLayout.name,
            analyzingAnimationChoice = settings.analyzingAnimationChoice,
            insightAnimationChoice = settings.insightAnimationChoice,
            loadingAnimationChoice = "",
            animationsEnabled = settings.animationsEnabled,
            hapticsEnabled = settings.hapticsEnabled,
            autoCheckUpdates = settings.autoCheckUpdates,
            supportId = settings.supportId,
            signupDate = settings.signupDate,
            crashReportingEnabled = settings.crashReportingEnabled,
            region = settings.region,
            regionRequestSentAt = settings.regionRequestSentAt,
            easterEggDiscovered = settings.easterEggDiscovered,
            waterTrackingEnabled = settings.waterTrackingEnabled,
            waterGoalMl = settings.waterGoalMl,
            waterQuickAddMl = settings.waterQuickAddMl,
            bottleQuickAddMl = settings.bottleQuickAddMl,
            coffeeQuickAddMl = settings.coffeeQuickAddMl,
            teaQuickAddMl = settings.teaQuickAddMl,
            dailyLogReminderEnabled = settings.dailyLogReminderEnabled,
            dailyLogReminderSmart = settings.dailyLogReminderSmart,
            autoRecalculateTargetsEnabled = settings.autoRecalculateTargetsEnabled,
            dailyLogReminderHour = settings.dailyLogReminderHour,
            dailyLogReminderMinute = settings.dailyLogReminderMinute,
            donationReminderEnabled = settings.donationReminderEnabled,
            dayChangeHour = settings.dayChangeHour,
            developerModeUnlocked = settings.developerModeUnlocked,
            forceOfflineAiSimulator = settings.forceOfflineAiSimulator,
            showRawAiJson = settings.showRawAiJson,
            strictClarification = settings.strictClarification,
            verboseHttpLogging = settings.verboseHttpLogging,
            developerUnlockThemes = settings.developerUnlockThemes,
            forceShowLoadingAnimations = settings.forceShowLoadingAnimations,
            healthConnectEnabled = settings.healthConnectEnabled,
            healthConnectAutoSync = settings.healthConnectAutoSync,
            hcImportWeight = settings.healthConnectMetrics.importWeight,
            hcImportHeight = settings.healthConnectMetrics.importHeight,
            hcImportBodyFat = settings.healthConnectMetrics.importBodyFat,
            hcImportMuscleMass = settings.healthConnectMetrics.importMuscleMass,
            hcImportExercise = settings.healthConnectMetrics.importExercise,
            hcImportSteps = settings.healthConnectMetrics.importSteps,
            hcImportHydration = settings.healthConnectMetrics.importHydration,
            hcImportSleep = settings.healthConnectMetrics.importSleep,
            hcExportNutrition = settings.healthConnectMetrics.exportNutrition,
            hcExportWeight = settings.healthConnectMetrics.exportWeight,
            hcExportHeight = settings.healthConnectMetrics.exportHeight,
            hcExportBodyFat = settings.healthConnectMetrics.exportBodyFat,
            hcExportMuscleMass = settings.healthConnectMetrics.exportMuscleMass,
            hcExportHydration = settings.healthConnectMetrics.exportHydration,
            hcExportExercise = settings.healthConnectMetrics.exportExercise,
            cloudBackupEnabled = settings.cloudBackupEnabled,
            cloudAutoUploadEnabled = settings.cloudAutoUploadEnabled,
            mongoDbName = settings.mongoDbName.ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME },
            mongoCollectionName = settings.mongoCollectionName.ifBlank {
                AppSettings.DEFAULT_MONGO_COLLECTION
            },
            mongoDbUri = ""
        )
    }
}
