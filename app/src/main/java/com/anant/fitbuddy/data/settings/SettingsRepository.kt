package com.anant.fitbuddy.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.anant.fitbuddy.BuildConfig
import com.anant.fitbuddy.data.backup.mongo.CloudProxyAuth
import com.anant.fitbuddy.data.database.WaterDrinkKind
import com.anant.fitbuddy.data.healthconnect.HealthConnectMetricPrefs
import com.anant.fitbuddy.data.healthconnect.sanitized
import com.anant.fitbuddy.data.model.WorkoutFilterOrdering
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Reads/writes [AppSettings] via DataStore. First-run defaults seed from BuildConfig (local.properties). */
class SettingsRepository(context: Context) {

    private val dataStore: DataStore<Preferences> = SettingsDataStore.create(context)

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        val orKeys = parseApiKeys(
            prefs[KEY_OR_KEY] ?: BuildConfig.OPENROUTER_API_KEY.takeIf { it.isNotBlank() }
        )
        val geminiKeys = parseApiKeys(prefs[KEY_GEMINI_KEY])
        val ollamaKeys = parseApiKeys(prefs[KEY_OLLAMA_API_KEY])
        val openAiKeys = parseApiKeys(prefs[KEY_OPENAI_API_KEY])
        val customKeys = parseApiKeys(prefs[KEY_CUSTOM_API_KEY])
        val analyzingAnim = migrateSlotAnimationChoice(
            slotStored = prefs[KEY_ANALYZING_ANIMATION_CHOICE],
            legacyShared = prefs[KEY_LOADING_ANIMATION_CHOICE],
            legacyEnabled = prefs[KEY_ANIMATIONS_ENABLED],
            analyzingSlot = true
        )
        val insightAnim = migrateSlotAnimationChoice(
            slotStored = prefs[KEY_INSIGHT_ANIMATION_CHOICE],
            legacyShared = prefs[KEY_LOADING_ANIMATION_CHOICE],
            legacyEnabled = prefs[KEY_ANIMATIONS_ENABLED],
            analyzingSlot = false
        )
        AppSettings(
            provider = runCatching { AiProvider.valueOf(prefs[KEY_PROVIDER] ?: "") }
                .getOrDefault(AiProvider.OPENROUTER),
            openRouterApiKeys = orKeys,
            openRouterApiKey = orKeys.firstOrNull().orEmpty(),
            openRouterOAuthKey = prefs[KEY_OR_OAUTH_KEY].orEmpty(),
            openRouterModel = sanitizeModelIdFor(
                AiProvider.OPENROUTER,
                prefs[KEY_OR_MODEL] ?: BuildConfig.AI_MODEL.ifBlank { AppSettings.DEFAULT_OPENROUTER_MODEL },
                AppSettings.DEFAULT_OPENROUTER_MODEL
            ),
            openRouterTextModel = sanitizeModelIdFor(
                AiProvider.OPENROUTER,
                prefs[KEY_OR_TEXT_MODEL]
                    ?: if (prefs[KEY_PROVIDER] == null) AppSettings.DEFAULT_OPENROUTER_TEXT_MODEL else "",
                ""
            ),
            geminiApiKeys = geminiKeys,
            geminiApiKey = geminiKeys.firstOrNull().orEmpty(),
            geminiModel = sanitizeModelIdFor(
                AiProvider.GEMINI,
                prefs[KEY_GEMINI_MODEL] ?: AppSettings.DEFAULT_GEMINI_MODEL,
                AppSettings.DEFAULT_GEMINI_MODEL
            ),
            geminiTextModel = sanitizeModelIdFor(
                AiProvider.GEMINI,
                prefs[KEY_GEMINI_TEXT_MODEL]
                    ?: if (prefs[KEY_PROVIDER] == null) AppSettings.DEFAULT_GEMINI_TEXT_MODEL else "",
                ""
            ),
            ollamaBaseUrl = prefs[KEY_OLLAMA_URL] ?: AppSettings.DEFAULT_OLLAMA_URL,
            ollamaModel = sanitizeModelIdFor(
                AiProvider.OLLAMA,
                prefs[KEY_OLLAMA_MODEL] ?: AppSettings.DEFAULT_OLLAMA_MODEL,
                AppSettings.DEFAULT_OLLAMA_MODEL
            ),
            ollamaTextModel = sanitizeModelIdFor(
                AiProvider.OLLAMA,
                prefs[KEY_OLLAMA_TEXT_MODEL]
                    ?: if (prefs[KEY_PROVIDER] == null) AppSettings.DEFAULT_OLLAMA_TEXT_MODEL else "",
                ""
            ),
            ollamaUseCloud = prefs[KEY_OLLAMA_USE_CLOUD] ?: false,
            ollamaApiKeys = ollamaKeys,
            ollamaApiKey = ollamaKeys.firstOrNull().orEmpty(),
            openAiApiKeys = openAiKeys,
            openAiApiKey = openAiKeys.firstOrNull().orEmpty(),
            openAiModel = sanitizeModelIdFor(
                AiProvider.OPENAI,
                prefs[KEY_OPENAI_MODEL] ?: AppSettings.DEFAULT_OPENAI_MODEL,
                AppSettings.DEFAULT_OPENAI_MODEL
            ),
            openAiTextModel = sanitizeModelIdFor(
                AiProvider.OPENAI,
                prefs[KEY_OPENAI_TEXT_MODEL] ?: "",
                ""
            ),
            customBaseUrl = prefs[KEY_CUSTOM_URL] ?: "",
            customModel = sanitizeModelIdFor(
                AiProvider.CUSTOM,
                prefs[KEY_CUSTOM_MODEL] ?: "",
                ""
            ),
            customTextModel = sanitizeModelIdFor(
                AiProvider.CUSTOM,
                prefs[KEY_CUSTOM_TEXT_MODEL] ?: "",
                ""
            ),
            customApiKeys = customKeys,
            customApiKey = customKeys.firstOrNull().orEmpty(),
            aiAutoFailoverByProvider = buildMap {
                val legacyFailover = prefs[KEY_AI_AUTO_FAILOVER] ?: true
                for (p in AiProvider.entries) {
                    val key = autoFailoverKey(p)
                    put(p, prefs[key] ?: legacyFailover)
                }
            },
            showPaidModelsByProvider = buildMap {
                val legacyPaid = prefs[KEY_SHOW_PAID_MODELS] ?: false
                for (p in AiProvider.entries) {
                    val key = showPaidKey(p)
                    put(p, prefs[key] ?: if (p == AiProvider.OPENAI) true else legacyPaid)
                }
            },
            activeAiProvider = prefs[KEY_ACTIVE_AI_PROVIDER]?.let {
                runCatching { AiProvider.valueOf(it) }.getOrNull()
            },
            activePhotoModel = run {
                val raw = prefs[KEY_ACTIVE_PHOTO_MODEL] ?: prefs[KEY_ACTIVE_AI_MODEL] ?: ""
                val prov = prefs[KEY_ACTIVE_AI_PROVIDER]?.let {
                    runCatching { AiProvider.valueOf(it) }.getOrNull()
                }
                if (prov != null && raw.isNotBlank() && !isPlausibleModelIdFor(prov, raw)) "" else raw
            },
            activeTextModel = run {
                val raw = prefs[KEY_ACTIVE_TEXT_MODEL] ?: ""
                val prov = prefs[KEY_ACTIVE_AI_PROVIDER]?.let {
                    runCatching { AiProvider.valueOf(it) }.getOrNull()
                }
                if (prov != null && raw.isNotBlank() && !isPlausibleModelIdFor(prov, raw)) "" else raw
            },
            dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: true,
            unitSystem = prefs[KEY_UNIT_SYSTEM].orEmpty(),
            appLanguage = AppLanguage.fromStored(prefs[KEY_APP_LANGUAGE]).tag,
            colorTheme = prefs[KEY_COLOR_THEME]?.let {
                runCatching { AppColorTheme.valueOf(it) }.getOrNull()
            } ?: AppColorTheme.BRAND,
            fontOption = prefs[KEY_FONT_OPTION]?.let {
                runCatching { AppFontOption.valueOf(it) }.getOrNull()
            } ?: AppFontOption.DEFAULT,
            componentStyle = prefs[KEY_COMPONENT_STYLE]?.let { raw ->
                when (raw) {
                    "BLOCK" -> AppComponentStyle.MAKO // renamed Block → Mako
                    else -> runCatching { AppComponentStyle.valueOf(raw) }.getOrNull()
                }
            } ?: AppComponentStyle.MATERIAL,
            christmasSnowfall = prefs[KEY_CHRISTMAS_SNOWFALL] ?: true,
            reduceAnimations = prefs[KEY_REDUCE_ANIMATIONS] ?: false,
            themeEpoch = prefs[KEY_THEME_EPOCH] ?: 0,
            dashboardLayout = prefs[KEY_DASHBOARD_LAYOUT]?.let {
                runCatching { AppDashboardLayout.valueOf(it) }.getOrNull()
            } ?: AppDashboardLayout.EXTENDED,
            analyzingAnimationChoice = analyzingAnim,
            insightAnimationChoice = insightAnim,
            animationsEnabled = analyzingAnim != AppSettings.LOADING_ANIM_OFF ||
                insightAnim != AppSettings.LOADING_ANIM_OFF,
            hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
            autoCheckUpdates = prefs[KEY_AUTO_CHECK_UPDATES] ?: !BuildConfig.DEBUG,
            supportId = prefs[KEY_SUPPORT_ID].orEmpty(),
            signupDate = prefs[KEY_SIGNUP_DATE].orEmpty(),
            crashReportingEnabled = prefs[KEY_CRASH_REPORTING] ?: (!BuildConfig.DEBUG && !BuildConfig.IS_FDROID),
            diagnosticLoggingEnabled = prefs[KEY_DIAGNOSTIC_LOGGING] ?: false,
            region = prefs[KEY_REGION].orEmpty(),
            regionRequestSentAt = prefs[KEY_REGION_REQUEST_SENT_AT] ?: 0L,
            easterEggDiscovered = prefs[KEY_EASTER_EGG] ?: false,
            waterTrackingEnabled = prefs[KEY_WATER_TRACKING] ?: false,
            waterGoalMl = (prefs[KEY_WATER_GOAL_ML] ?: AppSettings.DEFAULT_WATER_GOAL_ML)
                .coerceIn(500, 10_000),
            waterQuickAddMl = (prefs[KEY_WATER_QUICK_ML] ?: WaterDrinkKind.WATER.defaultMl)
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX),
            bottleQuickAddMl = (prefs[KEY_BOTTLE_QUICK_ML] ?: WaterDrinkKind.BOTTLE.defaultMl)
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX),
            coffeeQuickAddMl = (prefs[KEY_COFFEE_QUICK_ML] ?: WaterDrinkKind.COFFEE.defaultMl)
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX),
            teaQuickAddMl = (prefs[KEY_TEA_QUICK_ML] ?: WaterDrinkKind.TEA.defaultMl)
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX),
            dailyLogReminderEnabled = prefs[KEY_DAILY_LOG_REMINDER] ?: true,
            dailyLogReminderSmart = prefs[KEY_DAILY_LOG_REMINDER_SMART] ?: false,
            autoRecalculateTargetsEnabled = prefs[KEY_AUTO_RECALCULATE_TARGETS] ?: true,
            autoRecalculateTargetsLastDate = prefs[KEY_AUTO_RECALCULATE_TARGETS_LAST_DATE] ?: "",
            dailyLogReminderHour = (prefs[KEY_DAILY_LOG_REMINDER_HOUR]
                ?: AppSettings.DEFAULT_REMINDER_HOUR).coerceIn(0, 23),
            dailyLogReminderMinute = (prefs[KEY_DAILY_LOG_REMINDER_MINUTE]
                ?: AppSettings.DEFAULT_REMINDER_MINUTE).coerceIn(0, 59),
            donationReminderEnabled = prefs[KEY_DONATION_REMINDER] ?: true,
            donationLastNudgeAt = prefs[KEY_DONATION_LAST_NUDGE_AT] ?: 0L,
            donationLastNotifAt = prefs[KEY_DONATION_LAST_NOTIF_AT] ?: 0L,
            donationLastDialogAt = prefs[KEY_DONATION_LAST_DIALOG_AT] ?: 0L,
            dayChangeHour = (prefs[KEY_DAY_CHANGE_HOUR]
                ?: AppSettings.DEFAULT_DAY_CHANGE_HOUR).coerceIn(0, 23),
            developerModeUnlocked = prefs[KEY_DEVELOPER_UNLOCKED] ?: false,
            forceOfflineAiSimulator = prefs[KEY_FORCE_OFFLINE_AI] ?: false,
            showRawAiJson = prefs[KEY_SHOW_RAW_AI_JSON] ?: false,
            strictClarification = prefs[KEY_STRICT_CLARIFICATION] ?: false,
            verboseHttpLogging = prefs[KEY_VERBOSE_HTTP] ?: false,
            developerUnlockThemes = prefs[KEY_DEVELOPER_UNLOCK_THEMES] ?: false,
            forceShowLoadingAnimations = prefs[KEY_FORCE_SHOW_LOADING_ANIMS] ?: false,
            healthConnectEnabled = prefs[KEY_HEALTH_CONNECT_ENABLED] ?: false,
            healthConnectAutoSync = prefs[KEY_HEALTH_CONNECT_AUTO_SYNC] ?: true,
            healthConnectMetrics = HealthConnectMetricPrefs(
                importWeight = prefs[KEY_HC_IMPORT_WEIGHT] ?: true,
                importHeight = prefs[KEY_HC_IMPORT_HEIGHT] ?: true,
                importBodyFat = prefs[KEY_HC_IMPORT_BODY_FAT] ?: true,
                importMuscleMass = prefs[KEY_HC_IMPORT_MUSCLE_MASS] ?: true,
                importExercise = prefs[KEY_HC_IMPORT_EXERCISE] ?: true,
                importSteps = prefs[KEY_HC_IMPORT_STEPS] ?: true,
                importHydration = prefs[KEY_HC_IMPORT_HYDRATION] ?: true,
                importSleep = prefs[KEY_HC_IMPORT_SLEEP] ?: true,
                exportNutrition = prefs[KEY_HC_EXPORT_NUTRITION] ?: true,
                exportWeight = prefs[KEY_HC_EXPORT_WEIGHT] ?: true,
                exportHeight = prefs[KEY_HC_EXPORT_HEIGHT] ?: true,
                exportBodyFat = prefs[KEY_HC_EXPORT_BODY_FAT] ?: true,
                exportMuscleMass = prefs[KEY_HC_EXPORT_MUSCLE_MASS] ?: true,
                exportHydration = prefs[KEY_HC_EXPORT_HYDRATION] ?: true,
                exportExercise = prefs[KEY_HC_EXPORT_EXERCISE] ?: true,
            ).sanitized(),
            // TEMPORARY: CloudProxyAuth.ALLOW_CLOUD_IN_DEBUG lets debug builds keep the toggle.
            cloudBackupEnabled = CloudProxyAuth.cloudUploadsAllowed() &&
                (prefs[KEY_CLOUD_BACKUP_ENABLED] ?: false),
            cloudAutoUploadEnabled = CloudProxyAuth.cloudUploadsAllowed() &&
                (prefs[KEY_CLOUD_AUTO_UPLOAD] ?: true),
            cloudBackupPasswordSet = prefs[KEY_CLOUD_BACKUP_PASSWORD_SET] ?: false,
            mongoDbName = prefs[KEY_MONGO_DB_NAME]?.ifBlank { null }
                ?: AppSettings.DEFAULT_MONGO_DB_NAME,
            mongoCollectionName = prefs[KEY_MONGO_COLLECTION]?.ifBlank { null }
                ?: AppSettings.DEFAULT_MONGO_COLLECTION,
            mongoLastUploadAt = prefs[KEY_MONGO_LAST_UPLOAD_AT] ?: 0L,
            mongoLastUploadOk = prefs[KEY_MONGO_LAST_UPLOAD_OK] ?: false,
            mongoLastError = prefs[KEY_MONGO_LAST_ERROR].orEmpty(),
            lastSuccessfulBackupAt = prefs[KEY_LAST_SUCCESSFUL_BACKUP_AT] ?: 0L,
            firstName = prefs[KEY_FIRST_NAME].orEmpty(),
            lastName = prefs[KEY_LAST_NAME].orEmpty()
        ).migratedFromLegacyOpenAiProvider().withCloudBackupCrashReportingGate()
    }

    /**
     * One-shot DataStore rewrite: if the removed [AiProvider.OPENAI] is still stored,
     * persist the in-memory [AppSettings.migratedFromLegacyOpenAiProvider] result so keys,
     * models, and provider survive without the user opening Settings → Save.
     */
    suspend fun persistLegacyOpenAiMigrationIfNeeded() {
        val rawProvider = dataStore.data.first()[KEY_PROVIDER] ?: return
        if (rawProvider != AiProvider.OPENAI.name) return
        save(settings.first())
    }

    /** Ensures a stable anonymous support id exists; returns it. */
    suspend fun ensureSupportId(): String {
        val existing = dataStore.data.first()[KEY_SUPPORT_ID].orEmpty()
        if (existing.isNotBlank()) return existing
        val id = java.util.UUID.randomUUID().toString()
        dataStore.edit { prefs -> prefs[KEY_SUPPORT_ID] = id }
        return id
    }

    /** Replaces the Support ID (crash reporting + cloud backup document key). Clears signup date. */
    suspend fun regenerateSupportId(): String {
        val id = java.util.UUID.randomUUID().toString()
        dataStore.edit { prefs ->
            prefs[KEY_SUPPORT_ID] = id
            prefs.remove(KEY_SIGNUP_DATE)
        }
        return id
    }

    /** Forces [supportId] when non-blank (e.g. after cloud restore). */
    suspend fun setSupportId(supportId: String) {
        val id = supportId.trim()
        if (id.isBlank()) return
        dataStore.edit { prefs -> prefs[KEY_SUPPORT_ID] = id }
    }

    /**
     * Persists [signupDate] (`yyyy-MM-dd`) once. No-op when blank or when a signup date is
     * already stored (first-entry / restore wins).
     */
    suspend fun setSignupDateIfEmpty(signupDate: String): String? {
        val date = signupDate.trim()
        if (date.isBlank()) return null
        var stored: String? = null
        dataStore.edit { prefs ->
            val existing = prefs[KEY_SIGNUP_DATE].orEmpty()
            if (existing.isNotBlank()) {
                stored = existing
            } else {
                prefs[KEY_SIGNUP_DATE] = date
                stored = date
            }
        }
        return stored
    }

    /** UTC calendar day `yyyy-MM-dd` of the last Sentry heartbeat, or null. */
    suspend fun lastHeartbeatUtcDay(): String? =
        dataStore.data.first()[KEY_LAST_HEARTBEAT_DAY]

    suspend fun markHeartbeatSent(utcDay: String) {
        dataStore.edit { prefs -> prefs[KEY_LAST_HEARTBEAT_DAY] = utcDay }
    }

    /** Drop obsolete Sentry routing prefs (force/latch) from older installs. */
    suspend fun clearLegacySentryRoutingPrefs() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_FORCE_SENTRY_PROXY)
            prefs.remove(KEY_FORCE_SENTRY_PROXY_LEGACY)
            prefs.remove(KEY_SENTRY_PROXY_DAY)
            // Short-lived flag from an earlier one-shot migration; safe to drop.
            prefs.remove(booleanPreferencesKey("crash_reporting_existing_opted_in"))
        }
    }

    suspend fun setCrashReportingEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_CRASH_REPORTING] = enabled }
    }

    /**
     * Last [BuildConfig.VERSION_CODE] seen on this install (device-local).
     * Null until the first launch that records it — used to detect upgrades.
     */
    suspend fun lastKnownVersionCode(): Int? =
        dataStore.data.first()[KEY_LAST_KNOWN_VERSION_CODE]

    suspend fun setLastKnownVersionCode(versionCode: Int) {
        dataStore.edit { prefs -> prefs[KEY_LAST_KNOWN_VERSION_CODE] = versionCode }
    }

    suspend fun cachedDonorsJson(): String? =
        dataStore.data.first()[KEY_CACHED_DONORS_JSON]

    suspend fun setCachedDonorsJson(json: String) {
        dataStore.edit { prefs -> prefs[KEY_CACHED_DONORS_JSON] = json }
    }

    /**
     * ISO `yyyy-MM-dd` of the latest donor donation the user has already been shown.
     * Thank-you uses donations strictly after this date. Blank = never advanced.
     */
    suspend fun lastSeenDonorDonationDate(): String? {
        val raw = dataStore.data.first()[KEY_LAST_SEEN_DONOR_DONATION_DATE].orEmpty().trim()
        return raw.takeIf { it.isNotEmpty() }
    }

    suspend fun setLastSeenDonorDonationDate(isoDate: String) {
        val normalized = isoDate.trim()
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SEEN_DONOR_DONATION_DATE] = normalized
        }
    }

    suspend fun clearLastSeenDonorDonationDate() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LAST_SEEN_DONOR_DONATION_DATE)
        }
    }

    /** Advances last-seen to [isoDate] only when it is strictly later than the stored value. */
    suspend fun advanceLastSeenDonorDonationDate(isoDate: String) {
        val next = isoDate.trim()
        if (next.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_LAST_SEEN_DONOR_DONATION_DATE].orEmpty().trim()
            if (current.isEmpty() || next > current) {
                prefs[KEY_LAST_SEEN_DONOR_DONATION_DATE] = next
            }
        }
    }

    /**
     * Version code at which we last re-enabled the donate reminder on upgrade.
     * Null on fresh installs.
     */
    suspend fun lastDonationReminderVersionCode(): Int? =
        dataStore.data.first()[KEY_DONATION_REMINDER_VERSION]

    suspend fun setLastDonationReminderVersionCode(versionCode: Int) {
        dataStore.edit { prefs -> prefs[KEY_DONATION_REMINDER_VERSION] = versionCode }
    }

    /** Patch-only — never rewrite the full settings blob (avoids wiping AI keys). */
    /**
     * Applies or undoes any [ThemeWindow] for [today] in one atomic edit. Safe to call whenever the
     * app starts or resumes; it only writes when something changes.
     */
    suspend fun reconcileSeasonalTheme(today: LocalDate, windows: List<ThemeWindow> = SeasonalThemeWindows.all) {
        dataStore.edit { prefs ->
            val look = prefs.toThemeLook()
            val before = prefs[KEY_SEASONAL_THEME_STATE]
            val usedBefore = prefs[KEY_SEASONAL_THEME_USED].orEmpty().split(',').filter { it.isNotBlank() }.toSet()
            val result = SeasonalThemeEngine.reconcile(
                look = look,
                state = SeasonalThemeState.decode(before),
                used = usedBefore,
                date = today,
                windows = windows,
            )
            if (result.used != usedBefore) prefs[KEY_SEASONAL_THEME_USED] = result.used.sorted().joinToString(",")
            if (result.look != look) {
                prefs[KEY_DYNAMIC_COLOR] = result.look.dynamicColor
                prefs[KEY_COLOR_THEME] = result.look.colorTheme.name
                prefs[KEY_COMPONENT_STYLE] = result.look.componentStyle.name
                prefs[KEY_FONT_OPTION] = result.look.fontOption.name
                prefs[KEY_THEME_EPOCH] = (prefs[KEY_THEME_EPOCH] ?: 0) + 1
            }
            val after = result.state?.encode()
            if (after != before) {
                if (after == null) prefs.remove(KEY_SEASONAL_THEME_STATE) else prefs[KEY_SEASONAL_THEME_STATE] = after
            }
        }
    }

    private fun Preferences.toThemeLook() = ThemeLook(
        dynamicColor = this[KEY_DYNAMIC_COLOR] ?: true,
        colorTheme = this[KEY_COLOR_THEME]?.let { runCatching { AppColorTheme.valueOf(it) }.getOrNull() }
            ?: AppColorTheme.BRAND,
        componentStyle = this[KEY_COMPONENT_STYLE]?.let { raw ->
            if (raw == "BLOCK") AppComponentStyle.MAKO
            else runCatching { AppComponentStyle.valueOf(raw) }.getOrNull()
        } ?: AppComponentStyle.MATERIAL,
        fontOption = this[KEY_FONT_OPTION]?.let { runCatching { AppFontOption.valueOf(it) }.getOrNull() }
            ?: AppFontOption.DEFAULT,
    )

    /** Just what the first frame needs; also feeds [ThemeCache]. */
    val themeSnapshot: Flow<ThemeSnapshot> = dataStore.data.map { prefs ->
        ThemeSnapshot(
            look = prefs.toThemeLook(),
            state = SeasonalThemeState.decode(prefs[KEY_SEASONAL_THEME_STATE]),
            used = prefs[KEY_SEASONAL_THEME_USED].orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
            christmasSnowfall = prefs[KEY_CHRISTMAS_SNOWFALL] ?: true,
            reduceAnimations = prefs[KEY_REDUCE_ANIMATIONS] ?: false,
        )
    }.distinctUntilChanged()

    /** The window whose look is currently imposed and not yet reverted, if any. */
    suspend fun seasonalPendingWindowId(): String? =
        SeasonalThemeState.decode(dataStore.data.first()[KEY_SEASONAL_THEME_STATE])?.windowId

    /**
     * A backup taken while a window's look was imposed carries that look; restoring it must not
     * leave the look behind for good, so mark the window pending again and let it revert on time.
     */
    suspend fun restoreSeasonalPending(windowId: String) {
        if (windowId.isBlank()) return
        dataStore.edit { prefs ->
            prefs[KEY_SEASONAL_THEME_STATE] = SeasonalThemeState(windowId).encode()
            val used = prefs[KEY_SEASONAL_THEME_USED].orEmpty().split(',').filter { it.isNotBlank() }.toSet()
            prefs[KEY_SEASONAL_THEME_USED] = (used + windowId).sorted().joinToString(",")
        }
    }

    suspend fun setDonationReminderEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_DONATION_REMINDER] = enabled }
    }

    /** Patch-only — never rewrite the full settings blob (avoids wiping AI keys). */
    suspend fun setDonationLastNudgeAt(atMillis: Long) {
        dataStore.edit { prefs -> prefs[KEY_DONATION_LAST_NUDGE_AT] = atMillis }
    }

    /**
     * Read-modify-write using the latest DataStore snapshot (not a possibly-stale
     * ViewModel [StateFlow] default). Prefer this over `save(settings.value.copy(...))`.
     */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        save(transform(settings.first()))
    }

    /** Active model cooldowns (expired entries already pruned). Survives process death. */
    suspend fun modelCooldowns(): Map<String, Long> {
        val prefs = dataStore.data.first()
        return decodeModelCooldowns(prefs[KEY_MODEL_COOLDOWNS])
    }

    /**
     * Marks [modelId] on [provider] as unavailable until the next UTC midnight.
     * No-op if [error] is not a rate/quota limit. Survives app restarts; after UTC day
     * rollover, Auto failover tries the highest models again.
     */
    suspend fun markModelCooldown(
        provider: AiProvider,
        modelId: String,
        error: Throwable,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (modelId.isBlank() || !ModelCooldownPolicy.isRateLimitError(error)) return
        val until = ModelCooldownPolicy.cooldownUntilEpochMs(nowEpochMs)
        dataStore.edit { prefs ->
            val current = decodeModelCooldowns(prefs[KEY_MODEL_COOLDOWNS], nowEpochMs).toMutableMap()
            val key = ModelCooldown.keyOf(provider, modelId)
            val existing = current[key] ?: 0L
            current[key] = maxOf(existing, until)
            prefs[KEY_MODEL_COOLDOWNS] = encodeModelCooldowns(current)
        }
    }

    /** Clears all persisted model rate-limit cooldowns (developer tooling). */
    suspend fun clearModelCooldowns() {
        dataStore.edit { prefs -> prefs.remove(KEY_MODEL_COOLDOWNS) }
    }

    /**
     * Records the model last used successfully for photo or text (green “active” lines in
     * Settings). Does not change the preferred dropdown selection — after rate-limit
     * cooldowns expire, Auto tries that preferred model first again.
     * Ignores ids that don't belong to [provider] (e.g. Gemini Studio ids on OpenRouter).
     */
    suspend fun setActiveAiModel(provider: AiProvider, modelId: String, forPhoto: Boolean) {
        if (modelId.isBlank() || !isPlausibleModelIdFor(provider, modelId)) return
        dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_AI_PROVIDER] = provider.name
            if (forPhoto) {
                prefs[KEY_ACTIVE_PHOTO_MODEL] = modelId
            } else {
                prefs[KEY_ACTIVE_TEXT_MODEL] = modelId
            }
        }
    }

    suspend fun save(settings: AppSettings) {
        // Persist the gated copy so turning cloud off later leaves crash reports on.
        val settings = settings.withCloudBackupCrashReportingGate()
        dataStore.edit { prefs ->
            prefs[KEY_PROVIDER] = settings.provider.name
            prefs[KEY_OR_KEY] = joinApiKeys(settings.keysFor(AiProvider.OPENROUTER))
            prefs[KEY_OR_OAUTH_KEY] = settings.openRouterOAuthKey
            prefs[KEY_OR_MODEL] = settings.openRouterModel
            prefs[KEY_OR_TEXT_MODEL] = settings.openRouterTextModel
            prefs[KEY_GEMINI_KEY] = joinApiKeys(settings.keysFor(AiProvider.GEMINI))
            prefs[KEY_GEMINI_MODEL] = settings.geminiModel
            prefs[KEY_GEMINI_TEXT_MODEL] = settings.geminiTextModel
            prefs[KEY_OLLAMA_URL] = settings.ollamaBaseUrl
            prefs[KEY_OLLAMA_MODEL] = settings.ollamaModel
            prefs[KEY_OLLAMA_TEXT_MODEL] = settings.ollamaTextModel
            prefs[KEY_OLLAMA_USE_CLOUD] = settings.ollamaUseCloud
            prefs[KEY_OLLAMA_API_KEY] = joinApiKeys(settings.keysFor(AiProvider.OLLAMA))
            prefs[KEY_OPENAI_API_KEY] = joinApiKeys(settings.keysFor(AiProvider.OPENAI))
            prefs[KEY_OPENAI_MODEL] = settings.openAiModel
            prefs[KEY_OPENAI_TEXT_MODEL] = settings.openAiTextModel
            prefs[KEY_CUSTOM_URL] = settings.customBaseUrl
            prefs[KEY_CUSTOM_MODEL] = settings.customModel
            prefs[KEY_CUSTOM_TEXT_MODEL] = settings.customTextModel
            prefs[KEY_CUSTOM_API_KEY] = joinApiKeys(settings.keysFor(AiProvider.CUSTOM))
            prefs[KEY_AI_AUTO_FAILOVER] = settings.aiAutoFailover // legacy compat
            prefs[KEY_SHOW_PAID_MODELS] = settings.showPaidModels // legacy compat
            for (p in AiProvider.entries) {
                prefs[autoFailoverKey(p)] = settings.autoFailoverFor(p)
                prefs[showPaidKey(p)] = settings.showPaidFor(p)
            }
            // A snapshot read before the last seasonal switch must not undo it.
            if (settings.themeEpoch == (prefs[KEY_THEME_EPOCH] ?: 0)) {
                prefs[KEY_DYNAMIC_COLOR] = settings.dynamicColor
                prefs[KEY_COLOR_THEME] = settings.colorTheme.name
                prefs[KEY_FONT_OPTION] = settings.fontOption.name
                prefs[KEY_COMPONENT_STYLE] = settings.componentStyle.name
            }
            prefs[KEY_UNIT_SYSTEM] = settings.unitSystem
            prefs[KEY_APP_LANGUAGE] = AppLanguage.fromStored(settings.appLanguage).tag
            prefs[KEY_CHRISTMAS_SNOWFALL] = settings.christmasSnowfall
            prefs[KEY_REDUCE_ANIMATIONS] = settings.reduceAnimations
            prefs[KEY_DASHBOARD_LAYOUT] = settings.dashboardLayout.name
            prefs[KEY_ANALYZING_ANIMATION_CHOICE] = settings.analyzingAnimationChoice
            prefs[KEY_INSIGHT_ANIMATION_CHOICE] = settings.insightAnimationChoice
            prefs[KEY_ANIMATIONS_ENABLED] =
                settings.analyzingAnimationChoice != AppSettings.LOADING_ANIM_OFF ||
                    settings.insightAnimationChoice != AppSettings.LOADING_ANIM_OFF
            prefs[KEY_HAPTICS_ENABLED] = settings.hapticsEnabled
            prefs[KEY_AUTO_CHECK_UPDATES] = settings.autoCheckUpdates
            prefs[KEY_CRASH_REPORTING] = settings.crashReportingEnabled
            prefs[KEY_DIAGNOSTIC_LOGGING] = settings.diagnosticLoggingEnabled
            prefs[KEY_REGION] = settings.region.trim()
            prefs[KEY_REGION_REQUEST_SENT_AT] = settings.regionRequestSentAt
            if (settings.supportId.isNotBlank()) {
                prefs[KEY_SUPPORT_ID] = settings.supportId
            }
            if (settings.signupDate.isNotBlank()) {
                prefs[KEY_SIGNUP_DATE] = settings.signupDate.trim()
            } else {
                prefs.remove(KEY_SIGNUP_DATE)
            }
            prefs[KEY_EASTER_EGG] = settings.easterEggDiscovered
            prefs[KEY_WATER_TRACKING] = settings.waterTrackingEnabled
            prefs[KEY_WATER_GOAL_ML] = settings.waterGoalMl.coerceIn(500, 10_000)
            prefs[KEY_WATER_QUICK_ML] = settings.waterQuickAddMl
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX)
            prefs[KEY_BOTTLE_QUICK_ML] = settings.bottleQuickAddMl
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX)
            prefs[KEY_COFFEE_QUICK_ML] = settings.coffeeQuickAddMl
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX)
            prefs[KEY_TEA_QUICK_ML] = settings.teaQuickAddMl
                .coerceIn(AppSettings.QUICK_ADD_ML_MIN, AppSettings.QUICK_ADD_ML_MAX)
            prefs[KEY_DAILY_LOG_REMINDER] = settings.dailyLogReminderEnabled
            prefs[KEY_DAILY_LOG_REMINDER_SMART] = settings.dailyLogReminderSmart
            prefs[KEY_AUTO_RECALCULATE_TARGETS] = settings.autoRecalculateTargetsEnabled
            prefs[KEY_AUTO_RECALCULATE_TARGETS_LAST_DATE] = settings.autoRecalculateTargetsLastDate
            prefs[KEY_DAILY_LOG_REMINDER_HOUR] = settings.dailyLogReminderHour.coerceIn(0, 23)
            prefs[KEY_DAILY_LOG_REMINDER_MINUTE] = settings.dailyLogReminderMinute.coerceIn(0, 59)
            prefs[KEY_DONATION_REMINDER] = settings.donationReminderEnabled
            prefs[KEY_DONATION_LAST_NUDGE_AT] = settings.donationLastNudgeAt
            prefs[KEY_DONATION_LAST_NOTIF_AT] = settings.donationLastNotifAt
            prefs[KEY_DONATION_LAST_DIALOG_AT] = settings.donationLastDialogAt
            prefs[KEY_DAY_CHANGE_HOUR] = settings.dayChangeHour.coerceIn(0, 23)
            prefs[KEY_DEVELOPER_UNLOCKED] = settings.developerModeUnlocked
            prefs[KEY_FORCE_OFFLINE_AI] = settings.forceOfflineAiSimulator
            prefs[KEY_SHOW_RAW_AI_JSON] = settings.showRawAiJson
            prefs[KEY_STRICT_CLARIFICATION] = settings.strictClarification
            prefs[KEY_VERBOSE_HTTP] = settings.verboseHttpLogging
            // Drop obsolete Sentry routing prefs if still present from older installs.
            prefs.remove(KEY_FORCE_SENTRY_PROXY)
            prefs.remove(KEY_FORCE_SENTRY_PROXY_LEGACY)
            prefs.remove(KEY_SENTRY_PROXY_DAY)
            prefs[KEY_DEVELOPER_UNLOCK_THEMES] = settings.developerUnlockThemes
            prefs[KEY_FORCE_SHOW_LOADING_ANIMS] = settings.forceShowLoadingAnimations
            prefs[KEY_HEALTH_CONNECT_ENABLED] = settings.healthConnectEnabled
            prefs[KEY_HEALTH_CONNECT_AUTO_SYNC] = settings.healthConnectAutoSync
            val hc = settings.healthConnectMetrics.sanitized()
            prefs[KEY_HC_IMPORT_WEIGHT] = hc.importWeight
            prefs[KEY_HC_IMPORT_HEIGHT] = hc.importHeight
            prefs[KEY_HC_IMPORT_BODY_FAT] = hc.importBodyFat
            prefs[KEY_HC_IMPORT_MUSCLE_MASS] = hc.importMuscleMass
            prefs[KEY_HC_IMPORT_EXERCISE] = hc.importExercise
            prefs[KEY_HC_IMPORT_STEPS] = hc.importSteps
            prefs[KEY_HC_IMPORT_HYDRATION] = hc.importHydration
            prefs[KEY_HC_IMPORT_SLEEP] = hc.importSleep
            prefs[KEY_HC_EXPORT_NUTRITION] = hc.exportNutrition
            prefs[KEY_HC_EXPORT_WEIGHT] = hc.exportWeight
            prefs[KEY_HC_EXPORT_HEIGHT] = hc.exportHeight
            prefs[KEY_HC_EXPORT_BODY_FAT] = hc.exportBodyFat
            prefs[KEY_HC_EXPORT_MUSCLE_MASS] = hc.exportMuscleMass
            prefs[KEY_HC_EXPORT_HYDRATION] = hc.exportHydration
            prefs[KEY_HC_EXPORT_EXERCISE] = hc.exportExercise
            prefs[KEY_CLOUD_BACKUP_ENABLED] =
                CloudProxyAuth.cloudUploadsAllowed() && settings.cloudBackupEnabled
            prefs[KEY_CLOUD_AUTO_UPLOAD] =
                CloudProxyAuth.cloudUploadsAllowed() && settings.cloudAutoUploadEnabled
            prefs[KEY_CLOUD_BACKUP_PASSWORD_SET] = settings.cloudBackupPasswordSet
            prefs[KEY_MONGO_DB_NAME] = settings.mongoDbName.ifBlank {
                AppSettings.DEFAULT_MONGO_DB_NAME
            }
            prefs[KEY_MONGO_COLLECTION] = settings.mongoCollectionName.ifBlank {
                AppSettings.DEFAULT_MONGO_COLLECTION
            }
            prefs[KEY_FIRST_NAME] = settings.firstName.trim()
            prefs[KEY_LAST_NAME] = settings.lastName.trim()
            // Save resets Auto "active" lines to the preferred models (platform change,
            // Local↔Cloud, dropdown edits). Also clear those models' rate-limit cooldowns
            // so Auto actually tries the selection the green lines now promise — otherwise
            // Save could show 31B as active while photo analysis still skipped to 26B.
            prefs[KEY_ACTIVE_AI_PROVIDER] = settings.provider.name
            val photo = settings.model
            if (photo.isNotBlank() && isPlausibleModelIdFor(settings.provider, photo)) {
                prefs[KEY_ACTIVE_PHOTO_MODEL] = photo
            } else {
                prefs.remove(KEY_ACTIVE_PHOTO_MODEL)
            }
            val textRaw = when (settings.provider) {
                AiProvider.OPENROUTER -> settings.openRouterTextModel
                AiProvider.GEMINI -> settings.geminiTextModel
                AiProvider.OLLAMA -> settings.ollamaTextModel
                AiProvider.OPENAI -> settings.openAiTextModel
                AiProvider.CUSTOM -> settings.customTextModel
            }.trim()
            val text = textRaw.ifBlank { settings.textModel }
            if (text.isNotBlank() && isPlausibleModelIdFor(settings.provider, text)) {
                prefs[KEY_ACTIVE_TEXT_MODEL] = text
            } else {
                prefs.remove(KEY_ACTIVE_TEXT_MODEL)
            }
            val cooled = decodeModelCooldowns(prefs[KEY_MODEL_COOLDOWNS]).toMutableMap()
            var cooledChanged = false
            for (id in setOf(photo, text).filter { it.isNotBlank() }) {
                if (cooled.remove(ModelCooldown.keyOf(settings.provider, id)) != null) {
                    cooledChanged = true
                }
            }
            if (cooledChanged) {
                if (cooled.isEmpty()) {
                    prefs.remove(KEY_MODEL_COOLDOWNS)
                } else {
                    prefs[KEY_MODEL_COOLDOWNS] = encodeModelCooldowns(cooled)
                }
            }
        }
    }

    /** Records the outcome of a MongoDB cloud upload without touching AI active-model keys. */
    suspend fun setMongoUploadStatus(ok: Boolean, error: String = "", at: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[KEY_MONGO_LAST_UPLOAD_AT] = at
            prefs[KEY_MONGO_LAST_UPLOAD_OK] = ok
            prefs[KEY_MONGO_LAST_ERROR] = error.take(500)
            if (ok) {
                prefs[KEY_LAST_SUCCESSFUL_BACKUP_AT] = at
            }
        }
    }

    /**
     * SHA-256 hex of the last successfully uploaded tip plaintext (exportedAt-normalized).
     * Device-local; not included in [AppSettings] / backup JSON.
     */
    suspend fun getMongoTipContentHash(): String =
        dataStore.data.first()[KEY_MONGO_TIP_CONTENT_HASH].orEmpty()

    suspend fun setMongoTipContentHash(hash: String) {
        dataStore.edit { prefs ->
            val trimmed = hash.trim()
            if (trimmed.isEmpty()) prefs.remove(KEY_MONGO_TIP_CONTENT_HASH)
            else prefs[KEY_MONGO_TIP_CONTENT_HASH] = trimmed
        }
    }

    /** Opaque JSON for [com.anant.fitbuddy.data.backup.FrozenBackupIndex] (device-local). */
    suspend fun getFrozenBackupIndexJson(): String =
        dataStore.data.first()[KEY_FROZEN_BACKUP_INDEX].orEmpty()

    suspend fun setFrozenBackupIndexJson(json: String) {
        dataStore.edit { prefs ->
            val trimmed = json.trim()
            if (trimmed.isEmpty()) prefs.remove(KEY_FROZEN_BACKUP_INDEX)
            else prefs[KEY_FROZEN_BACKUP_INDEX] = trimmed
        }
    }


    /**
     * Marks a successful local (or other) backup. Returns the recorded epoch ms.
     * Cloud uploads go through [setMongoUploadStatus] with ok=true instead.
     */
    suspend fun recordSuccessfulBackup(at: Long = System.currentTimeMillis()): Long {
        dataStore.edit { prefs -> prefs[KEY_LAST_SUCCESSFUL_BACKUP_AT] = at }
        return at
    }

    /** Non-secret UI flag: records whether a custom cloud password is set (vs Support ID default). */
    suspend fun setCloudBackupPasswordSet(value: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_CLOUD_BACKUP_PASSWORD_SET] = value }
    }

    /**
     * Stores (or clears, when [blob] is null) the Keystore-encrypted custom backup password blob.
     * This is device-local and deliberately excluded from [AppSettings] / backup exports.
     */
    suspend fun setCloudBackupPasswordBlob(blob: String?) {
        dataStore.edit { prefs ->
            if (blob.isNullOrBlank()) {
                prefs.remove(KEY_CLOUD_BACKUP_PW_BLOB)
            } else {
                prefs[KEY_CLOUD_BACKUP_PW_BLOB] = blob
            }
        }
    }

    /** Reads the encrypted custom backup password blob, or null when none is stored. */
    suspend fun getCloudBackupPasswordBlob(): String? =
        dataStore.data.first()[KEY_CLOUD_BACKUP_PW_BLOB]?.ifBlank { null }

    /** Persists an OAuth-issued OpenRouter key without touching manual API keys. */
    suspend fun setOpenRouterOAuthKey(key: String) {
        dataStore.edit { prefs ->
            prefs[KEY_OR_OAUTH_KEY] = key
            prefs[KEY_PROVIDER] = AiProvider.OPENROUTER.name
        }
    }

    suspend fun clearOpenRouterOAuthKey() {
        dataStore.edit { prefs -> prefs[KEY_OR_OAUTH_KEY] = "" }
    }

    /** PKCE verifier for an in-flight OpenRouter OAuth — survives process death in the Custom Tab. */
    suspend fun setPendingOpenRouterPkceVerifier(verifier: String) {
        dataStore.edit { prefs -> prefs[KEY_OR_OAUTH_PKCE_VERIFIER] = verifier }
    }

    /** Returns and clears any pending PKCE verifier. */
    suspend fun takePendingOpenRouterPkceVerifier(): String? {
        val prefs = dataStore.data.first()
        val verifier = prefs[KEY_OR_OAUTH_PKCE_VERIFIER]?.takeIf { it.isNotBlank() } ?: return null
        dataStore.edit { it.remove(KEY_OR_OAUTH_PKCE_VERIFIER) }
        return verifier
    }

    /**
     * Workout picker filter chips the user long-pressed to the front (most recent first).
     * Device-local UI preference — not part of cloud backup payloads.
     */
    val pinnedWorkoutBodyPartFilters: Flow<List<String>> =
        dataStore.data.map { decodePinnedFilters(it[KEY_PINNED_WORKOUT_BODY_PARTS]) }

    val pinnedWorkoutEquipmentFilters: Flow<List<String>> =
        dataStore.data.map { decodePinnedFilters(it[KEY_PINNED_WORKOUT_EQUIPMENTS]) }

    suspend fun promoteWorkoutBodyPartFilter(label: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PINNED_WORKOUT_BODY_PARTS] = encodePinnedFilters(
                WorkoutFilterOrdering.promotePin(
                    decodePinnedFilters(prefs[KEY_PINNED_WORKOUT_BODY_PARTS]),
                    label
                )
            )
        }
    }

    suspend fun promoteWorkoutEquipmentFilter(label: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PINNED_WORKOUT_EQUIPMENTS] = encodePinnedFilters(
                WorkoutFilterOrdering.promotePin(
                    decodePinnedFilters(prefs[KEY_PINNED_WORKOUT_EQUIPMENTS]),
                    label
                )
            )
        }
    }

    suspend fun setAutoRecalculateTargetsLastDate(date: String) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_RECALCULATE_TARGETS_LAST_DATE] = date.trim()
        }
    }

    private companion object {
        fun decodePinnedFilters(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split('\u001e').map { it.trim() }.filter { it.isNotEmpty() }
        }

        fun encodePinnedFilters(labels: List<String>): String =
            labels.joinToString("\u001e")
        val KEY_PROVIDER = stringPreferencesKey("ai_provider")
        val KEY_OR_KEY = stringPreferencesKey("openrouter_api_key")
        val KEY_OR_OAUTH_KEY = stringPreferencesKey("openrouter_oauth_key")
        val KEY_OR_OAUTH_PKCE_VERIFIER = stringPreferencesKey("openrouter_oauth_pkce_verifier")
        val KEY_OR_MODEL = stringPreferencesKey("openrouter_model")
        val KEY_OR_TEXT_MODEL = stringPreferencesKey("openrouter_text_model")
        val KEY_GEMINI_KEY = stringPreferencesKey("gemini_api_key")
        val KEY_GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val KEY_GEMINI_TEXT_MODEL = stringPreferencesKey("gemini_text_model")
        val KEY_OLLAMA_URL = stringPreferencesKey("ollama_base_url")
        val KEY_OLLAMA_MODEL = stringPreferencesKey("ollama_model")
        val KEY_OLLAMA_TEXT_MODEL = stringPreferencesKey("ollama_text_model")
        val KEY_OLLAMA_USE_CLOUD = booleanPreferencesKey("ollama_use_cloud")
        val KEY_OLLAMA_API_KEY = stringPreferencesKey("ollama_api_key")
        val KEY_OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val KEY_OPENAI_MODEL = stringPreferencesKey("openai_model")
        val KEY_OPENAI_TEXT_MODEL = stringPreferencesKey("openai_text_model")
        val KEY_CUSTOM_URL = stringPreferencesKey("custom_base_url")
        val KEY_CUSTOM_MODEL = stringPreferencesKey("custom_model")
        val KEY_CUSTOM_TEXT_MODEL = stringPreferencesKey("custom_text_model")
        val KEY_CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val KEY_AI_AUTO_FAILOVER = booleanPreferencesKey("ai_auto_failover") // legacy
        val KEY_SHOW_PAID_MODELS = booleanPreferencesKey("show_paid_models")  // legacy
        fun autoFailoverKey(p: AiProvider) =
            booleanPreferencesKey("ai_auto_failover_${p.name.lowercase()}")
        fun showPaidKey(p: AiProvider) =
            booleanPreferencesKey("show_paid_models_${p.name.lowercase()}")
        val KEY_ACTIVE_AI_PROVIDER = stringPreferencesKey("active_ai_provider")
        val KEY_ACTIVE_AI_MODEL = stringPreferencesKey("active_ai_model") // legacy
        val KEY_ACTIVE_PHOTO_MODEL = stringPreferencesKey("active_photo_model")
        val KEY_ACTIVE_TEXT_MODEL = stringPreferencesKey("active_text_model")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val KEY_COLOR_THEME = stringPreferencesKey("color_theme")
        val KEY_FONT_OPTION = stringPreferencesKey("font_option")
        val KEY_COMPONENT_STYLE = stringPreferencesKey("component_style")
        val KEY_CHRISTMAS_SNOWFALL = booleanPreferencesKey("christmas_snowfall")
        val KEY_REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")
        val KEY_SEASONAL_THEME_USED = stringPreferencesKey("seasonal_theme_used")
        val KEY_SEASONAL_THEME_STATE = stringPreferencesKey("seasonal_theme_state")
        val KEY_THEME_EPOCH = intPreferencesKey("theme_epoch")
        val KEY_DASHBOARD_LAYOUT = stringPreferencesKey("dashboard_layout")
        val KEY_ANALYZING_ANIMATION_CHOICE = stringPreferencesKey("analyzing_animation_choice")
        val KEY_INSIGHT_ANIMATION_CHOICE = stringPreferencesKey("insight_animation_choice")
        /** Legacy single-choice key; read for migration only. */
        val KEY_LOADING_ANIMATION_CHOICE = stringPreferencesKey("loading_animation_choice")
        val KEY_ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val KEY_AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")

        /**
         * Prefer per-slot stored value; else migrate from legacy shared choice / boolean.
         * Unknown fixed ids that do not match [analyzingSlot] become Random.
         */
        fun migrateSlotAnimationChoice(
            slotStored: String?,
            legacyShared: String?,
            legacyEnabled: Boolean?,
            analyzingSlot: Boolean
        ): String {
            if (!slotStored.isNullOrBlank()) return slotStored
            val shared = legacyShared?.takeIf { it.isNotBlank() }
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
            return if (legacyEnabled == false) {
                AppSettings.LOADING_ANIM_OFF
            } else {
                AppSettings.LOADING_ANIM_RANDOM
            }
        }
        val KEY_SUPPORT_ID = stringPreferencesKey("support_id")
        val KEY_SIGNUP_DATE = stringPreferencesKey("signup_date")
        val KEY_CRASH_REPORTING = booleanPreferencesKey("crash_reporting_enabled")
        val KEY_DIAGNOSTIC_LOGGING = booleanPreferencesKey("diagnostic_logging_enabled")
        val KEY_REGION = stringPreferencesKey("app_region")
        val KEY_UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_REGION_REQUEST_SENT_AT = longPreferencesKey("region_request_sent_at")
        val KEY_LAST_HEARTBEAT_DAY = stringPreferencesKey("sentry_last_heartbeat_utc_day")
        // Legacy keys — removed on load/save; kept only so clearLegacySentryRoutingPrefs can drop them.
        val KEY_SENTRY_PROXY_DAY = stringPreferencesKey("sentry_proxy_mode_utc_day")
        val KEY_FORCE_SENTRY_PROXY = booleanPreferencesKey("force_sentry_proxy_mode_manual")
        val KEY_FORCE_SENTRY_PROXY_LEGACY = booleanPreferencesKey("force_sentry_proxy_mode")
        val KEY_LAST_KNOWN_VERSION_CODE = intPreferencesKey("last_known_version_code")
        val KEY_EASTER_EGG = booleanPreferencesKey("easter_egg_discovered")
        val KEY_WATER_TRACKING = booleanPreferencesKey("water_tracking_enabled")
        val KEY_WATER_GOAL_ML = intPreferencesKey("water_goal_ml")
        val KEY_WATER_QUICK_ML = intPreferencesKey("water_quick_add_ml")
        val KEY_BOTTLE_QUICK_ML = intPreferencesKey("bottle_quick_add_ml")
        val KEY_COFFEE_QUICK_ML = intPreferencesKey("coffee_quick_add_ml")
        val KEY_TEA_QUICK_ML = intPreferencesKey("tea_quick_add_ml")
        val KEY_MODEL_COOLDOWNS = stringPreferencesKey("ai_model_cooldowns")
        val KEY_DAILY_LOG_REMINDER = booleanPreferencesKey("daily_log_reminder_enabled")
        val KEY_DAILY_LOG_REMINDER_SMART = booleanPreferencesKey("daily_log_reminder_smart")
        val KEY_AUTO_RECALCULATE_TARGETS = booleanPreferencesKey("auto_recalculate_targets_enabled")
        val KEY_AUTO_RECALCULATE_TARGETS_LAST_DATE = stringPreferencesKey("auto_recalculate_targets_last_date")
        val KEY_DAILY_LOG_REMINDER_HOUR = intPreferencesKey("daily_log_reminder_hour")
        val KEY_DAILY_LOG_REMINDER_MINUTE = intPreferencesKey("daily_log_reminder_minute")
        val KEY_DONATION_REMINDER = booleanPreferencesKey("donation_reminder_enabled")
        val KEY_DONATION_LAST_NUDGE_AT = longPreferencesKey("donation_last_nudge_at")
        val KEY_DONATION_LAST_NOTIF_AT = longPreferencesKey("donation_last_notif_at")
        val KEY_DONATION_LAST_DIALOG_AT = longPreferencesKey("donation_last_dialog_at")
        val KEY_CACHED_DONORS_JSON = stringPreferencesKey("cached_donors_json")
        val KEY_LAST_SEEN_DONOR_DONATION_DATE =
            stringPreferencesKey("last_seen_donor_donation_date")
        val KEY_DONATION_REMINDER_VERSION = intPreferencesKey("donation_reminder_version_code")
        val KEY_DAY_CHANGE_HOUR = intPreferencesKey("day_change_hour")
        val KEY_DEVELOPER_UNLOCKED = booleanPreferencesKey("developer_mode_unlocked")
        val KEY_FORCE_OFFLINE_AI = booleanPreferencesKey("force_offline_ai_simulator")
        val KEY_SHOW_RAW_AI_JSON = booleanPreferencesKey("show_raw_ai_json")
        val KEY_STRICT_CLARIFICATION = booleanPreferencesKey("strict_clarification")
        val KEY_VERBOSE_HTTP = booleanPreferencesKey("verbose_http_logging")
        val KEY_DEVELOPER_UNLOCK_THEMES = booleanPreferencesKey("developer_unlock_themes")
        val KEY_FORCE_SHOW_LOADING_ANIMS = booleanPreferencesKey("force_show_loading_animations")
        val KEY_HEALTH_CONNECT_ENABLED = booleanPreferencesKey("health_connect_enabled")
        val KEY_HEALTH_CONNECT_AUTO_SYNC = booleanPreferencesKey("health_connect_auto_sync")
        val KEY_HC_IMPORT_WEIGHT = booleanPreferencesKey("hc_import_weight")
        val KEY_HC_IMPORT_HEIGHT = booleanPreferencesKey("hc_import_height")
        val KEY_HC_IMPORT_BODY_FAT = booleanPreferencesKey("hc_import_body_fat")
        val KEY_HC_IMPORT_MUSCLE_MASS = booleanPreferencesKey("hc_import_muscle_mass")
        val KEY_HC_IMPORT_EXERCISE = booleanPreferencesKey("hc_import_exercise")
        val KEY_HC_IMPORT_STEPS = booleanPreferencesKey("hc_import_steps")
        val KEY_HC_IMPORT_HYDRATION = booleanPreferencesKey("hc_import_hydration")
        val KEY_HC_IMPORT_SLEEP = booleanPreferencesKey("hc_import_sleep")
        val KEY_HC_EXPORT_NUTRITION = booleanPreferencesKey("hc_export_nutrition")
        val KEY_HC_EXPORT_WEIGHT = booleanPreferencesKey("hc_export_weight")
        val KEY_HC_EXPORT_HEIGHT = booleanPreferencesKey("hc_export_height")
        val KEY_HC_EXPORT_BODY_FAT = booleanPreferencesKey("hc_export_body_fat")
        val KEY_HC_EXPORT_MUSCLE_MASS = booleanPreferencesKey("hc_export_muscle_mass")
        val KEY_HC_EXPORT_HYDRATION = booleanPreferencesKey("hc_export_hydration")
        val KEY_HC_EXPORT_EXERCISE = booleanPreferencesKey("hc_export_exercise")
        val KEY_CLOUD_BACKUP_ENABLED = booleanPreferencesKey("cloud_backup_enabled")
        val KEY_CLOUD_AUTO_UPLOAD = booleanPreferencesKey("cloud_auto_upload_enabled")
        val KEY_CLOUD_BACKUP_PASSWORD_SET = booleanPreferencesKey("cloud_backup_password_set")
        // Keystore-encrypted custom backup password. Device-local; never in AppSettings/backups.
        val KEY_CLOUD_BACKUP_PW_BLOB = stringPreferencesKey("cloud_backup_pw_blob")
        val KEY_MONGO_DB_NAME = stringPreferencesKey("mongo_db_name")
        val KEY_MONGO_COLLECTION = stringPreferencesKey("mongo_collection_name")
        val KEY_MONGO_LAST_UPLOAD_AT = longPreferencesKey("mongo_last_upload_at")
        val KEY_MONGO_LAST_UPLOAD_OK = booleanPreferencesKey("mongo_last_upload_ok")
        val KEY_MONGO_LAST_ERROR = stringPreferencesKey("mongo_last_error")
        val KEY_MONGO_TIP_CONTENT_HASH = stringPreferencesKey("mongo_tip_content_hash")
        val KEY_FROZEN_BACKUP_INDEX = stringPreferencesKey("frozen_backup_index_json")
        val KEY_LAST_SUCCESSFUL_BACKUP_AT = longPreferencesKey("last_successful_backup_at")
        // Device-local only — not in BackupSettings / BackupData v5.
        val KEY_FIRST_NAME = stringPreferencesKey("user_first_name")
        val KEY_LAST_NAME = stringPreferencesKey("user_last_name")
        val KEY_PINNED_WORKOUT_BODY_PARTS = stringPreferencesKey("pinned_workout_body_parts")
        val KEY_PINNED_WORKOUT_EQUIPMENTS = stringPreferencesKey("pinned_workout_equipments")
    }
}
