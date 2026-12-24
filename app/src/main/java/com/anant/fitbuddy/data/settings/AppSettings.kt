package com.anant.fitbuddy.data.settings

import android.content.Context
import androidx.annotation.StringRes
import com.anant.fitbuddy.BuildConfig
import com.anant.fitbuddy.R
import com.anant.fitbuddy.data.backup.mongo.MongoUriVault
import com.anant.fitbuddy.data.database.WaterDrinkKind
import com.anant.fitbuddy.data.healthconnect.HealthConnectMetricPrefs
import com.anant.fitbuddy.data.remote.dto.ModelCatalogModality

/** Static color palette when Material You (dynamic color) is off. */
enum class AppColorTheme {
    BRAND,
    CATPPUCCIN_LATTE,
    CATPPUCCIN_FRAPPE,
    CATPPUCCIN_MACCHIATO,
    CATPPUCCIN_MOCHA,
    /** Cranberry, evergreen and gold; snowy-morning light or silent-night dark. */
    CHRISTMAS;

    @StringRes
    fun displayNameRes(): Int = when (this) {
        BRAND -> R.string.settings_fitbuddy
        CATPPUCCIN_LATTE -> R.string.settings_catppuccin_latte
        CATPPUCCIN_FRAPPE -> R.string.settings_catppuccin_frapp
        CATPPUCCIN_MACCHIATO -> R.string.settings_catppuccin_macchiato
        CATPPUCCIN_MOCHA -> R.string.settings_catppuccin_mocha
        CHRISTMAS -> R.string.settings_christmas
    }

    /** Latte is light; other Catppuccin flavors are dark. Brand and Christmas follow the system. */
    fun forcesDark(): Boolean? = when (this) {
        BRAND, CHRISTMAS -> null
        CATPPUCCIN_LATTE -> false
        CATPPUCCIN_FRAPPE,
        CATPPUCCIN_MACCHIATO,
        CATPPUCCIN_MOCHA -> true
    }
}

/** App-wide typeface preference. */
enum class AppFontOption {
    DEFAULT,
    JERSEY_25,
    /** Rounded, friendly Fredoka — the Christmas theme's typeface. */
    FREDOKA;

    @StringRes
    fun displayNameRes(): Int = when (this) {
        DEFAULT -> R.string.settings_system_default
        JERSEY_25 -> R.string.settings_mako
        FREDOKA -> R.string.settings_christmas
    }
}

/**
 * Component chrome (corners / silhouette). Independent of color theme and font when mixed by
 * hand in Advanced; the theme presets ([AppThemePreset]) set all three together.
 * Mako is sharp, flat panels and controls. Christmas has its own holly-leaf corners. Festive
 * decorations belong to the Christmas color theme, not to any shape.
 */
enum class AppComponentStyle {
    MATERIAL,
    MAKO,
    CHRISTMAS;

    @StringRes
    fun displayNameRes(): Int = when (this) {
        MATERIAL -> R.string.settings_material
        MAKO -> R.string.settings_mako
        CHRISTMAS -> R.string.settings_christmas
    }
}

/** Festive decorations follow the Christmas palette only; shape (corners) never affects them. */
fun festiveThemeActive(dynamicColor: Boolean, colorTheme: AppColorTheme): Boolean =
    !dynamicColor && colorTheme == AppColorTheme.CHRISTMAS

/**
 * Home dashboard density.
 * [EXTENDED] — classic stacked ring + flip macros + card rows (default).
 * [COMPACT] — combined ring + inline macros in one hero card.
 */
enum class AppDashboardLayout {
    EXTENDED,
    COMPACT;

    @StringRes
    fun displayNameRes(): Int = when (this) {
        EXTENDED -> R.string.settings_dashboard_extended
        COMPACT -> R.string.settings_dashboard_compact
    }
}

/** Which LLM backend the app talks to. All use the OpenAI-compatible chat/completions API. */
enum class AiProvider {
    OPENROUTER,
    GEMINI,
    OLLAMA,
    OPENAI,
    /** Any OpenAI-compatible host (LM Studio, vLLM, LocalAI, custom gateways). */
    CUSTOM;

    @StringRes
    fun displayNameRes(): Int = when (this) {
        OPENROUTER -> R.string.settings_openrouter
        GEMINI -> R.string.settings_gemini
        OLLAMA -> R.string.settings_ollama
        OPENAI -> R.string.settings_openai // legacy; migrated to CUSTOM on load
        CUSTOM -> R.string.settings_openai_compatible
    }
}

/**
 * All user-configurable app settings (persisted in DataStore). Endpoint/model/auth are derived
 * from [provider] so the network layer stays provider-agnostic.
 *
 * Each provider may store multiple API keys ([openRouterApiKeys], etc.). [openRouterApiKey] /
 * [geminiApiKey] / [ollamaApiKey] are the **active** key used for the current attempt
 * (first key on load; overridden per-attempt during Auto failover).
 */
data class AppSettings(
    val provider: AiProvider = AiProvider.OPENROUTER,
    val openRouterApiKeys: List<String> = emptyList(),
    val openRouterApiKey: String = "",
    /**
     * Key issued by OpenRouter OAuth PKCE ("Continue with OpenRouter").
     * Tried after all [openRouterApiKeys] during failover.
     */
    val openRouterOAuthKey: String = "",
    val openRouterModel: String = DEFAULT_OPENROUTER_MODEL,
    val openRouterTextModel: String = DEFAULT_OPENROUTER_TEXT_MODEL,
    val geminiApiKeys: List<String> = emptyList(),
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val geminiTextModel: String = DEFAULT_GEMINI_TEXT_MODEL,
    val ollamaBaseUrl: String = DEFAULT_OLLAMA_URL,
    val ollamaModel: String = DEFAULT_OLLAMA_MODEL,
    val ollamaTextModel: String = DEFAULT_OLLAMA_TEXT_MODEL,
    /** When true, talk to ollama.com Cloud instead of a local/LAN server. */
    val ollamaUseCloud: Boolean = false,
    val ollamaApiKeys: List<String> = emptyList(),
    val ollamaApiKey: String = "",
    val openAiApiKeys: List<String> = emptyList(),
    val openAiApiKey: String = "",
    val openAiModel: String = DEFAULT_OPENAI_MODEL,
    val openAiTextModel: String = "",
    /**
     * Base URL for [AiProvider.CUSTOM] (OpenAI-compatible `/v1` host).
     * Defaults to the official OpenAI API; change it for LM Studio, vLLM, Groq, etc.
     */
    val customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL,
    val customModel: String = "",
    val customTextModel: String = "",
    val customApiKeys: List<String> = emptyList(),
    val customApiKey: String = "",
    /**
     * Per-provider flag: when true, failed requests rotate API keys then other models on the
     * same platform. When false, only the selected model is used; API keys still rotate on
     * failure. Never switches platforms automatically. Defaults to true for all providers.
     */
    val aiAutoFailoverByProvider: Map<AiProvider, Boolean> = emptyMap(),
    /**
     * Per-provider flag: when true, model dropdowns include paid models (Pro, etc.).
     * Off by default (free-only). Refresh-models reachability probes are skipped while this
     * is on so paid endpoints are never pinged. OpenAI is always treated as paid.
     */
    val showPaidModelsByProvider: Map<AiProvider, Boolean> = emptyMap(),
    /**
     * Last photo / text models Auto successfully used (with [activeAiProvider]).
     * Shown in green in Settings when Auto is on; the preferred dropdown selection is left
     * unchanged so after rate-limit cooldowns expire Auto tries that model first again.
     * Reset to the preferred provider's models whenever Save AI Settings runs (and that
     * save clears those models' cooldowns so Auto retries the selection immediately).
     * Empty until the first success for that modality (or a settings save).
     */
    val activeAiProvider: AiProvider? = null,
    val activePhotoModel: String = "",
    val activeTextModel: String = "",
    val dynamicColor: Boolean = true,
    /** `METRIC` / `IMPERIAL`, or empty to follow [region] (North America → US, else metric). */
    val unitSystem: String = "",
    /**
     * UI language BCP-47 tag ([AppLanguage.tag]). Defaults to English; empty / unknown → English.
     */
    val appLanguage: String = AppLanguage.DEFAULT_TAG,
    /**
     * Static palette when [dynamicColor] is off. Ignored while Material You is enabled.
     * Defaults to FitBuddy brand greens.
     */
    val colorTheme: AppColorTheme = AppColorTheme.BRAND,
    /** App-wide font; [AppFontOption.DEFAULT] uses the platform sans-serif. */
    val fontOption: AppFontOption = AppFontOption.DEFAULT,
    /**
     * Corner/silhouette style for cards, buttons, sheets, chips, etc.
     * Mixable with [dynamicColor] / [colorTheme] / [fontOption].
     */
    val componentStyle: AppComponentStyle = AppComponentStyle.MATERIAL,
    /** Snowfall over the app while the Christmas theme is active ([isFestive]). */
    val christmasSnowfall: Boolean = true,
    /** Tones down decorative motion (twinkles, sleigh, snow shake, bounces). Off by default. */
    val reduceAnimations: Boolean = false,
    /**
     * Bumped whenever the app changes the theme itself (seasonal windows). A save carrying an older
     * epoch is a stale snapshot and must not overwrite the theme.
     */
    val themeEpoch: Int = 0,
    /** Home dashboard density; defaults to the classic extended layout. */
    val dashboardLayout: AppDashboardLayout = AppDashboardLayout.EXTENDED,
    /**
     * Analyzing-banner wait UI: [LOADING_ANIM_OFF], [LOADING_ANIM_RANDOM], or a registered
     * animation id that supports the analyzing slot.
     */
    val analyzingAnimationChoice: String = LOADING_ANIM_RANDOM,
    /**
     * Insight / AI-targets button wait UI: [LOADING_ANIM_OFF], [LOADING_ANIM_RANDOM], or a
     * registered animation id that supports the insight slot.
     */
    val insightAnimationChoice: String = LOADING_ANIM_RANDOM,
    /**
     * When true, at least one loading slot may show a Canvas animation.
     * Kept aligned with the per-slot choices via [withAnimationsEnabled] /
     * [withAnalyzingAnimationChoice] / [withInsightAnimationChoice].
     */
    val animationsEnabled: Boolean = true,
    /** Soft touch feedback for taps, toggles, and confirms. On by default. */
    val hapticsEnabled: Boolean = true,
    /**
     * When true, FitBuddy checks for a newer APK shortly after startup
     * (GitHub Releases or F-Droid, depending on flavor) and still allows a manual check in Settings.
     * Off by default on debug builds.
     */
    val autoCheckUpdates: Boolean = !BuildConfig.DEBUG,
    /**
     * Device-local display name (not in BackupData v5 / BackupSettings — survives app updates
     * via DataStore only; not restored from backup).
     */
    val firstName: String = "",
    val lastName: String = "",
    /**
     * Anonymous install id for crash support (Sentry user.id). Generated once, never PII.
     * Share this with the developer when reporting a bug.
     */
    val supportId: String = "",
    /**
     * Calendar day (`yyyy-MM-dd`) of the earliest food or exercise log on this install.
     * Empty until the first log; backfilled for existing users. Synced via backup; sent on
     * Sentry heartbeats as `signup_dt` (not on crash User).
     */
    val signupDate: String = "",
    /** When false, Sentry does not send crash events (SDK may still be initialized). Off by default on F-Droid. */
    val crashReportingEnabled: Boolean = !BuildConfig.DEBUG && !BuildConfig.IS_FDROID,
    /**
     * When true, AI connection steps are written to a local diagnostic log the user can export
     * from Settings (no meals, photos, or API keys). Off by default.
     */
    val diagnosticLoggingEnabled: Boolean = false,
    /**
     * Diet/region pack for AI prompts and offline staples: `INDIA`, `US` (North America:
     * US + Canada), `EUROPE`, or `LATIN_AMERICA`.
     * Empty until the user finishes the region selection page (or restores a backup that has it).
     */
    val region: String = "",
    /**
     * Epoch ms when this install last successfully sent a custom-region Sentry request.
     * Non-zero means no further requests are allowed (one per [supportId] / install).
     */
    val regionRequestSentAt: Long = 0L,
    /** Set when the Settings "Created by" easter egg is unlocked. */
    val easterEggDiscovered: Boolean = false,
    /**
     * When true, shows the water intake card on the dashboard and enables the home-screen
     * water widget. Off by default.
     */
    val waterTrackingEnabled: Boolean = false,
    /** Daily water goal in milliliters (used when [waterTrackingEnabled] is on). */
    val waterGoalMl: Int = DEFAULT_WATER_GOAL_ML,
    /** Quick-add amounts for dashboard / widget drink chips (long-press to change). */
    val waterQuickAddMl: Int = WaterDrinkKind.WATER.defaultMl,
    val bottleQuickAddMl: Int = WaterDrinkKind.BOTTLE.defaultMl,
    val coffeeQuickAddMl: Int = WaterDrinkKind.COFFEE.defaultMl,
    val teaQuickAddMl: Int = WaterDrinkKind.TEA.defaultMl,
    /** Daily local notification reminding the user to log meals (AlarmManager; no Play Services). */
    val dailyLogReminderEnabled: Boolean = true,
    /** When true, only post the daily log reminder if no food is logged for the day. */
    val dailyLogReminderSmart: Boolean = false,
    /**
     * When true and calorie targets were set via personalized targets (not manually),
     * automatically recalculate and apply fresh targets every 14 days.
     */
    val autoRecalculateTargetsEnabled: Boolean = true,
    /** ISO `yyyy-MM-dd` of the last biweekly auto-recalculation (blank if never run). */
    val autoRecalculateTargetsLastDate: String = "",
    val dailyLogReminderHour: Int = DEFAULT_REMINDER_HOUR,
    val dailyLogReminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    /**
     * Weekly optional donate nudge (morning notification + evening dialog).
     * Kept on automatically unless this install's Support ID is on the donors list.
     */
    val donationReminderEnabled: Boolean = true,
    /** Epoch ms of last soft-dismiss / cycle close; 0 until first-run seed. */
    val donationLastNudgeAt: Long = 0L,
    val donationLastNotifAt: Long = 0L,
    val donationLastDialogAt: Long = 0L,
    /**
     * Local hour (0–23) at which the app's "day" rolls over. Default 0 = midnight.
     * Logs created before this hour (e.g. 2 AM with offset 3) are attributed to the
     * previous calendar day.
     */
    val dayChangeHour: Int = DEFAULT_DAY_CHANGE_HOUR,
    /** Persisted after Package-name unlock gesture in About. */
    val developerModeUnlocked: Boolean = false,
    /** Developer: bypass live AI and use the offline simulator (text only). */
    val forceOfflineAiSimulator: Boolean = false,
    /** Developer: show last raw AI JSON after analysis. */
    val showRawAiJson: Boolean = false,
    /** Developer/experimental: prompt prefers CLARIFICATION_REQUIRED when portions are ambiguous. */
    val strictClarification: Boolean = false,
    /** Developer: OkHttp BODY logs even on release builds. */
    val verboseHttpLogging: Boolean = false,
    /** Developer: unlock Themes (colors/fonts) without being on the supporters list. */
    val developerUnlockThemes: Boolean = false,
    /**
     * Developer: keep analyzing-banner and insight wait animations visible even when
     * nothing is loading, so they can be previewed without waiting on AI.
     */
    val forceShowLoadingAnimations: Boolean = false,
    /**
     * When true, FitBuddy syncs with Android Health Connect using [healthConnectMetrics].
     * Off by default; requires runtime HC permissions.
     */
    val healthConnectEnabled: Boolean = false,
    /**
     * When true (and [healthConnectEnabled]), FitBuddy syncs in the background on open and
     * mirrors new logs live. Off = Sync now only. Default on.
     */
    val healthConnectAutoSync: Boolean = true,
    /** Per-metric import/export switches (only applied while [healthConnectEnabled] is on). */
    val healthConnectMetrics: HealthConnectMetricPrefs = HealthConnectMetricPrefs(),
    /**
     * When true, uploads/downloads use the build-baked Atlas URI ([MongoUriVault]) and
     * this install's [supportId]. Off by default for guest installs until the user opts in.
     */
    val cloudBackupEnabled: Boolean = false,
    /**
     * When true (and [cloudBackupEnabled]), upload on app startup if the last successful
     * upload was ≥ 12 hours ago. Manual upload always bypasses the debounce.
     */
    val cloudAutoUploadEnabled: Boolean = true,
    /** Non-secret UI flag: true when a custom password was set via change-password (not the Support ID default). */
    val cloudBackupPasswordSet: Boolean = false,
    /** Atlas database name (default [DEFAULT_MONGO_DB_NAME]). Overridable in Developer tools. */
    val mongoDbName: String = DEFAULT_MONGO_DB_NAME,
    /** Atlas collection name (default [DEFAULT_MONGO_COLLECTION]). Overridable in Developer tools. */
    val mongoCollectionName: String = DEFAULT_MONGO_COLLECTION,
    /** Epoch ms of the last cloud upload attempt (0 = never). */
    val mongoLastUploadAt: Long = 0L,
    val mongoLastUploadOk: Boolean = false,
    val mongoLastError: String = "",
    /**
     * Epoch ms of the last successful backup (local export or cloud upload).
     * Used to gate auto-install after "Export backup & update" (must be fresh).
     */
    val lastSuccessfulBackupAt: Long = 0L
) {
    /**
     * Auto failover enabled for [p] (defaults true when not explicitly set).
     * OpenRouter is always off — [DEFAULT_OPENROUTER_MODEL] (`openrouter/free`) routes among
     * free models; FitBuddy only retries API keys on that platform.
     */
    fun autoFailoverFor(p: AiProvider): Boolean =
        if (p == AiProvider.OPENROUTER) false
        else aiAutoFailoverByProvider[p] ?: true

    /** Show paid models enabled for [p] (always true for OpenAI; defaults false otherwise). */
    fun showPaidFor(p: AiProvider): Boolean =
        if (p == AiProvider.OPENAI) true else showPaidModelsByProvider[p] ?: false

    /** Convenience for the active provider. */
    val aiAutoFailover: Boolean get() = autoFailoverFor(provider)
    val showPaidModels: Boolean get() = showPaidFor(provider)

    /** Returns a copy with [p]'s auto-failover flag set to [value]. */
    fun withAutoFailover(p: AiProvider, value: Boolean): AppSettings =
        copy(aiAutoFailoverByProvider = aiAutoFailoverByProvider + (p to value))

    /** Returns a copy with [p]'s show-paid flag set to [value]. */
    fun withShowPaid(p: AiProvider, value: Boolean): AppSettings =
        copy(showPaidModelsByProvider = showPaidModelsByProvider + (p to value))


    val displayFirstName: String
        get() = firstName.trim()

    val isFestive: Boolean
        get() = festiveThemeActive(dynamicColor, colorTheme)

    /** True when a first name has been saved (greeting / name prompt gate). */
    val hasUserName: Boolean
        get() = displayFirstName.isNotEmpty()

    /**
     * Cloud backup implies crash reporting (one-way): enabling cloud turns crash reports on
     * and keeps them on; turning crash reports on never enables cloud.
     */
    fun withCloudBackupCrashReportingGate(): AppSettings =
        if (cloudBackupEnabled && !crashReportingEnabled) {
            copy(crashReportingEnabled = true)
        } else {
            this
        }

    /** True when cloud backup is opted in, the proxy URL is set, and a Support ID exists. */
    val isMongoBackupConfigured: Boolean
        get() = cloudBackupEnabled &&
            supportId.isNotBlank() &&
            MongoUriVault.isAvailable()

    /**
     * True when a successful backup was recorded within [BACKUP_FRESHNESS_FOR_UPDATE_MS]
     * (used before auto-install after Export backup & update).
     */
    fun hasFreshSuccessfulBackup(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastSuccessfulBackupAt <= 0L) return false
        val age = nowMs - lastSuccessfulBackupAt
        return age in 0L..BACKUP_FRESHNESS_FOR_UPDATE_MS
    }

    /** Vision/multimodal model id sent for the active provider (used for photo analysis). */
    val model: String
        get() = when (provider) {
            AiProvider.OPENROUTER -> openRouterModel
            AiProvider.GEMINI -> geminiModel
            AiProvider.OLLAMA -> ollamaModel
            AiProvider.OPENAI -> openAiModel
            AiProvider.CUSTOM -> customModel
        }

    /**
     * Model id used for text-only queries (loose text logs, "recalculate with AI"). Falls back to
     * the vision [model] when no dedicated text model is configured.
     */
    val textModel: String
        get() = when (provider) {
            AiProvider.OPENROUTER -> openRouterTextModel.ifBlank { openRouterModel }
            AiProvider.GEMINI -> geminiTextModel.ifBlank { geminiModel }
            AiProvider.OLLAMA -> ollamaTextModel.ifBlank { ollamaModel }
            AiProvider.OPENAI -> openAiTextModel.ifBlank { openAiModel }
            AiProvider.CUSTOM -> customTextModel.ifBlank { customModel }
        }

    /** Picks the vision model when an image is attached, else the (cheaper) text model. */
    fun modelFor(hasImage: Boolean): String = if (hasImage) model else textModel

    /** Effective Ollama host (cloud fixed URL, or the user-supplied local/LAN base). */
    val ollamaEffectiveBaseUrl: String
        get() = if (ollamaUseCloud) {
            OLLAMA_CLOUD_BASE_URL
        } else {
            ollamaBaseUrl.trim().trimEnd('/')
        }

    /** Effective Custom host (user-supplied OpenAI-compatible base URL). */
    val customEffectiveBaseUrl: String
        get() = normalizeOpenAiCompatBaseUrl(customBaseUrl)

    /** Absolute chat-completions URL for the active provider (used with Retrofit @Url). */
    val chatUrl: String
        get() = when (provider) {
            AiProvider.OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions"
            AiProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
            AiProvider.OLLAMA -> openAiCompatApiUrl(ollamaEffectiveBaseUrl, "chat/completions")
            AiProvider.OPENAI -> "https://api.openai.com/v1/chat/completions"
            AiProvider.CUSTOM -> openAiCompatApiUrl(customEffectiveBaseUrl, "chat/completions")
        }

    /**
     * Authorization header value, or null when the provider needs none.
     * Custom and local Ollama send Bearer only when a key is set (keyless local still works).
     */
    val authHeader: String?
        get() = when (provider) {
            AiProvider.OPENROUTER -> activeKey(AiProvider.OPENROUTER).takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            AiProvider.GEMINI -> activeKey(AiProvider.GEMINI).takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            AiProvider.OLLAMA -> activeKey(AiProvider.OLLAMA).takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            AiProvider.OPENAI -> activeKey(AiProvider.OPENAI).takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            AiProvider.CUSTOM -> activeKey(AiProvider.CUSTOM).takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        }

    /** Manual (pasted) keys only — never includes [openRouterOAuthKey]. */
    fun keysFor(p: AiProvider): List<String> = when (p) {
        AiProvider.OPENROUTER -> openRouterApiKeys.ifEmpty {
            listOfNotNull(openRouterApiKey.takeIf { it.isNotBlank() && it != openRouterOAuthKey })
        }
        AiProvider.GEMINI -> geminiApiKeys.ifEmpty {
            listOfNotNull(geminiApiKey.takeIf { it.isNotBlank() })
        }
        AiProvider.OLLAMA -> ollamaApiKeys.ifEmpty {
            listOfNotNull(ollamaApiKey.takeIf { it.isNotBlank() })
        }
        AiProvider.OPENAI -> openAiApiKeys.ifEmpty {
            listOfNotNull(openAiApiKey.takeIf { it.isNotBlank() })
        }
        AiProvider.CUSTOM -> customApiKeys.ifEmpty {
            listOfNotNull(customApiKey.takeIf { it.isNotBlank() })
        }
    }

    /** OpenRouter request order: pasted keys first, OAuth key last. */
    fun openRouterAttemptKeys(): List<String> {
        val manual = keysFor(AiProvider.OPENROUTER)
        val oauth = openRouterOAuthKey.takeIf { it.isNotBlank() && it !in manual }
        return manual + listOfNotNull(oauth)
    }

    val isOpenRouterOAuthConnected: Boolean
        get() = openRouterOAuthKey.isNotBlank()

    fun activeKey(p: AiProvider): String = when (p) {
        AiProvider.OPENROUTER -> openRouterApiKey.ifBlank {
            openRouterAttemptKeys().firstOrNull().orEmpty()
        }
        AiProvider.GEMINI -> geminiApiKey.ifBlank { geminiApiKeys.firstOrNull().orEmpty() }
        AiProvider.OLLAMA -> ollamaApiKey.ifBlank { ollamaApiKeys.firstOrNull().orEmpty() }
        AiProvider.OPENAI -> openAiApiKey.ifBlank { openAiApiKeys.firstOrNull().orEmpty() }
        AiProvider.CUSTOM -> customApiKey.ifBlank { customApiKeys.firstOrNull().orEmpty() }
    }

    /** In-memory copy with [key] as the active credential for [p] (failover attempt). */
    fun withKey(p: AiProvider, key: String): AppSettings = when (p) {
        AiProvider.OPENROUTER -> copy(provider = p, openRouterApiKey = key)
        AiProvider.GEMINI -> copy(provider = p, geminiApiKey = key)
        AiProvider.OLLAMA -> copy(provider = p, ollamaApiKey = key)
        AiProvider.OPENAI -> copy(provider = p, openAiApiKey = key)
        AiProvider.CUSTOM -> copy(provider = p, customApiKey = key)
    }

    /** In-memory copy targeting [p] with both vision and text model ids set to [modelId]. */
    fun withModel(p: AiProvider, modelId: String): AppSettings = when (p) {
        AiProvider.OPENROUTER -> copy(
            provider = p,
            openRouterModel = modelId,
            openRouterTextModel = modelId
        )
        AiProvider.GEMINI -> copy(
            provider = p,
            geminiModel = modelId,
            geminiTextModel = modelId
        )
        AiProvider.OLLAMA -> copy(
            provider = p,
            ollamaModel = modelId,
            ollamaTextModel = modelId
        )
        AiProvider.OPENAI -> copy(
            provider = p,
            openAiModel = modelId,
            openAiTextModel = modelId
        )
        AiProvider.CUSTOM -> copy(
            provider = p,
            customModel = modelId,
            customTextModel = modelId
        )
    }

    /** True when [p] has enough config to attempt a live call. */
    fun isProviderConfigured(p: AiProvider): Boolean = when (p) {
        AiProvider.OPENROUTER ->
            openRouterAttemptKeys().isNotEmpty() && openRouterModel.isNotBlank()
        AiProvider.GEMINI -> keysFor(p).isNotEmpty() && geminiModel.isNotBlank()
        AiProvider.OLLAMA -> if (ollamaUseCloud) {
            keysFor(p).isNotEmpty() && ollamaModel.isNotBlank()
        } else {
            ollamaBaseUrl.isNotBlank() && ollamaModel.isNotBlank()
        }
        AiProvider.OPENAI -> keysFor(p).isNotEmpty() && openAiModel.isNotBlank()
        AiProvider.CUSTOM -> {
            val url = customEffectiveBaseUrl
            if (url.isBlank() || customModel.isBlank()) return false
            // Official OpenAI requires a key; local/compatible hosts may be keyless.
            if (isOfficialOpenAiBaseUrl(url)) keysFor(p).isNotEmpty() else true
        }
    }

    /** True when the preferred [provider] has enough config to attempt a live call. */
    val isConfigured: Boolean
        get() = isProviderConfigured(provider)

    /** Labels for Settings Auto status (photo and text tracked separately). */
    fun activePhotoModelDisplay(context: Context): String {
        val prov = context.getString((activeAiProvider ?: provider).displayNameRes())
        val id = activePhotoModel.ifBlank { model }.ifBlank { "(none)" }
        return "$prov: $id"
    }

    fun activeTextModelDisplay(context: Context): String {
        val prov = context.getString((activeAiProvider ?: provider).displayNameRes())
        val id = activeTextModel.ifBlank { textModel }.ifBlank { "(none)" }
        return "$prov: $id"
    }

    fun withAnalyzingAnimationChoice(choice: String): AppSettings {
        val analyzing = choice.ifBlank { LOADING_ANIM_RANDOM }
        return copy(
            analyzingAnimationChoice = analyzing,
            animationsEnabled = analyzing != LOADING_ANIM_OFF ||
                insightAnimationChoice != LOADING_ANIM_OFF
        )
    }

    fun withInsightAnimationChoice(choice: String): AppSettings {
        val insight = choice.ifBlank { LOADING_ANIM_RANDOM }
        return copy(
            insightAnimationChoice = insight,
            animationsEnabled = analyzingAnimationChoice != LOADING_ANIM_OFF ||
                insight != LOADING_ANIM_OFF
        )
    }

    /** User-facing master toggle: off → both spinners; on → restore Random where a slot was Off. */
    fun withAnimationsEnabled(enabled: Boolean): AppSettings =
        if (enabled) {
            copy(
                analyzingAnimationChoice = if (analyzingAnimationChoice == LOADING_ANIM_OFF) {
                    LOADING_ANIM_RANDOM
                } else {
                    analyzingAnimationChoice
                },
                insightAnimationChoice = if (insightAnimationChoice == LOADING_ANIM_OFF) {
                    LOADING_ANIM_RANDOM
                } else {
                    insightAnimationChoice
                },
                animationsEnabled = true
            )
        } else {
            copy(
                analyzingAnimationChoice = LOADING_ANIM_OFF,
                insightAnimationChoice = LOADING_ANIM_OFF,
                animationsEnabled = false
            )
        }

    /** Quick-add milliliters for a drink chip (clamped). */
    fun quickAddMl(kind: WaterDrinkKind): Int = when (kind) {
        WaterDrinkKind.WATER -> waterQuickAddMl
        WaterDrinkKind.BOTTLE -> bottleQuickAddMl
        WaterDrinkKind.COFFEE -> coffeeQuickAddMl
        WaterDrinkKind.TEA -> teaQuickAddMl
        WaterDrinkKind.CUSTOM -> kind.defaultMl.coerceAtLeast(1)
    }.coerceIn(QUICK_ADD_ML_MIN, QUICK_ADD_ML_MAX)

    fun withQuickAddMl(kind: WaterDrinkKind, amountMl: Int): AppSettings {
        val ml = amountMl.coerceIn(QUICK_ADD_ML_MIN, QUICK_ADD_ML_MAX)
        return when (kind) {
            WaterDrinkKind.WATER -> copy(waterQuickAddMl = ml)
            WaterDrinkKind.BOTTLE -> copy(bottleQuickAddMl = ml)
            WaterDrinkKind.COFFEE -> copy(coffeeQuickAddMl = ml)
            WaterDrinkKind.TEA -> copy(teaQuickAddMl = ml)
            WaterDrinkKind.CUSTOM -> this
        }
    }

    /**
     * Legacy installs used a dedicated OpenAI provider. Fold them into [AiProvider.CUSTOM]
     * with the official OpenAI base URL so Settings only shows one OpenAI-compatible option.
     * Keys, photo/text models, Auto failover, and active-model markers are preserved.
     */
    fun migratedFromLegacyOpenAiProvider(): AppSettings {
        if (provider != AiProvider.OPENAI) return this
        val keys = keysFor(AiProvider.OPENAI).ifEmpty { customApiKeys }
        val photo = customModel.ifBlank { openAiModel.ifBlank { DEFAULT_CUSTOM_MODEL } }
        val text = customTextModel.ifBlank { openAiTextModel }
        return copy(
            provider = AiProvider.CUSTOM,
            customBaseUrl = customBaseUrl.ifBlank { DEFAULT_CUSTOM_BASE_URL },
            customModel = photo,
            customTextModel = text,
            customApiKeys = keys,
            customApiKey = keys.firstOrNull().orEmpty(),
            aiAutoFailoverByProvider = aiAutoFailoverByProvider +
                (AiProvider.CUSTOM to autoFailoverFor(AiProvider.OPENAI)),
            showPaidModelsByProvider = showPaidModelsByProvider +
                (AiProvider.CUSTOM to true),
            activeAiProvider = if (activeAiProvider == AiProvider.OPENAI) {
                AiProvider.CUSTOM
            } else {
                activeAiProvider
            },
            // Prefer already-migrated active ids; otherwise keep the OpenAI selections.
            activePhotoModel = activePhotoModel.ifBlank { photo },
            activeTextModel = activeTextModel.ifBlank { text.ifBlank { photo } }
        )
    }

    companion object {
        const val LOADING_ANIM_OFF = "off"
        const val LOADING_ANIM_RANDOM = "random"

        /**
         * OpenRouter photo/text default: Free Models Router (capability-aware routing).
         * No app-side failover ladder — OpenRouter picks among free backends.
         */
        const val DEFAULT_OPENROUTER_MODEL = "openrouter/free"
        const val DEFAULT_OPENROUTER_TEXT_MODEL = "openrouter/free"
        /** Photo default — Gemini Flash ladder head. */
        val DEFAULT_GEMINI_MODEL: String
            get() = FailoverLadders.preferredDefault(AiProvider.GEMINI, ModelCatalogModality.PHOTO)
        /** Text default — Gemini TEXT ladder head. */
        val DEFAULT_GEMINI_TEXT_MODEL: String
            get() = FailoverLadders.preferredDefault(AiProvider.GEMINI, ModelCatalogModality.TEXT)
        const val DEFAULT_OLLAMA_URL = "http://192.168.1.10:11434"
        /** Photo default — Ollama PHOTO ladder head. */
        val DEFAULT_OLLAMA_MODEL: String
            get() = FailoverLadders.preferredDefault(AiProvider.OLLAMA, ModelCatalogModality.PHOTO)
        /** Text default — Ollama TEXT ladder head. */
        val DEFAULT_OLLAMA_TEXT_MODEL: String
            get() = FailoverLadders.preferredDefault(AiProvider.OLLAMA, ModelCatalogModality.TEXT)
        const val OLLAMA_CLOUD_BASE_URL = "https://ollama.com"
        val DEFAULT_OPENAI_MODEL: String
            get() = FailoverLadders.preferredDefault(AiProvider.OPENAI, ModelCatalogModality.TEXT)
                .ifBlank { "gpt-4o-mini" }

        /** Prefill for [AiProvider.CUSTOM] — official OpenAI; change for other compatible hosts. */
        const val DEFAULT_CUSTOM_BASE_URL = "https://api.openai.com"

        /** Strips whitespace/trailing slashes and a mistaken `/v1` suffix from OpenAI-compat hosts. */
        fun normalizeOpenAiCompatBaseUrl(raw: String): String =
            raw.trim().trimEnd('/').removeSuffix("/v1")

        /** OpenWebUI-style hosts serve the OpenAI API at `/api/...` with no `/v1` segment. */
        fun openAiCompatApiUrl(base: String, path: String): String =
            if (base.endsWith("/api")) "$base/$path" else "$base/v1/$path"

        /** Default vision model id suggested when pointing Custom at official OpenAI. */
        const val DEFAULT_CUSTOM_MODEL = "gpt-4o"

        /** True for `http://` URLs whose host is not on this device or a private LAN. */
        fun isInsecureRemoteHttpUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (!trimmed.startsWith("http://", ignoreCase = true)) return false
            val host = runCatching { java.net.URI(trimmed).host }.getOrNull()
                ?.lowercase()
                ?: return true
            return !isLocalOrPrivateHost(host)
        }

        private fun isLocalOrPrivateHost(host: String): Boolean {
            if (host == "localhost" || host == "::1" || host.endsWith(".local")) return true
            val octets = host.split('.').mapNotNull { it.toIntOrNull() }
            if (octets.size != 4) return false
            val (a, b) = octets[0] to octets[1]
            return a == 10 ||
                a == 127 ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                (a == 169 && b == 254)
        }

        fun isOfficialOpenAiBaseUrl(url: String): Boolean {
            val host = url.trim().trimEnd('/').lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
            return host == "api.openai.com" || host.startsWith("api.openai.com/")
        }
        const val DEFAULT_WATER_GOAL_ML = 2000
        val WATER_GOAL_OPTIONS_ML: List<Int> = listOf(1500, 2000, 2500, 3000, 3500)
        const val QUICK_ADD_ML_MIN = 50
        const val QUICK_ADD_ML_MAX = 1000
        const val LOG_AMOUNT_ML_MAX = 2000
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_REMINDER_MINUTE = 0
        const val DEFAULT_DAY_CHANGE_HOUR = 0
        /** Debounce window for startup auto-upload (manual upload bypasses this). */
        const val CLOUD_AUTO_UPLOAD_DEBOUNCE_MS: Long = 12L * 60L * 60L * 1000L
        /** Max age of [lastSuccessfulBackupAt] before auto-install after backup-and-update. */
        const val BACKUP_FRESHNESS_FOR_UPDATE_MS: Long = 5L * 60L * 1000L
        const val DEFAULT_MONGO_DB_NAME = "fitbuddy"
        const val DEFAULT_MONGO_COLLECTION = "fitbuddy_backup"

        /** Build settings from key lists, syncing active key to the first entry. */
        fun withKeys(
            openRouterKeys: List<String> = emptyList(),
            geminiKeys: List<String> = emptyList(),
            ollamaKeys: List<String> = emptyList(),
            openAiKeys: List<String> = emptyList(),
            customKeys: List<String> = emptyList(),
            base: AppSettings = AppSettings()
        ): AppSettings = base.copy(
            openRouterApiKeys = openRouterKeys,
            openRouterApiKey = openRouterKeys.firstOrNull().orEmpty(),
            geminiApiKeys = geminiKeys,
            geminiApiKey = geminiKeys.firstOrNull().orEmpty(),
            ollamaApiKeys = ollamaKeys,
            ollamaApiKey = ollamaKeys.firstOrNull().orEmpty(),
            openAiApiKeys = openAiKeys,
            openAiApiKey = openAiKeys.firstOrNull().orEmpty(),
            customApiKeys = customKeys,
            customApiKey = customKeys.firstOrNull().orEmpty()
        )
    }

    /**
     * Keep local AI credentials when a restore/backup payload omitted them.
     * Never replace a non-empty key list / OAuth token with empty.
     */
    fun withAiCredentialsPreferringNonEmpty(local: AppSettings): AppSettings = withKeys(
        openRouterKeys = keysFor(AiProvider.OPENROUTER)
            .ifEmpty { local.keysFor(AiProvider.OPENROUTER) },
        geminiKeys = keysFor(AiProvider.GEMINI).ifEmpty { local.keysFor(AiProvider.GEMINI) },
        ollamaKeys = keysFor(AiProvider.OLLAMA).ifEmpty { local.keysFor(AiProvider.OLLAMA) },
        openAiKeys = keysFor(AiProvider.OPENAI).ifEmpty { local.keysFor(AiProvider.OPENAI) },
        customKeys = keysFor(AiProvider.CUSTOM).ifEmpty { local.keysFor(AiProvider.CUSTOM) },
        base = copy(
            openRouterOAuthKey = openRouterOAuthKey.ifBlank { local.openRouterOAuthKey },
            ollamaBaseUrl = ollamaBaseUrl.ifBlank { local.ollamaBaseUrl },
            customBaseUrl = customBaseUrl.ifBlank { local.customBaseUrl },
        ),
    )
}
