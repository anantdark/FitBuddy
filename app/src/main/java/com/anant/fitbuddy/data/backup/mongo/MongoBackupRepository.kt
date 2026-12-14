package com.anant.fitbuddy.data.backup.mongo

import com.anant.fitbuddy.BuildConfig
import com.anant.fitbuddy.data.backup.BackupData
import com.anant.fitbuddy.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/** One cloud backup chunk document returned by the Vercel proxy. */
data class CloudBackupDoc(
    val supportId: String,
    val chunkId: String,
    val chunkIndex: Int,
    val nextChunkId: String?,
    val tipChunkId: String?,
    val storageVersion: Int,
    val schemaVersion: Int,
    /** Epoch millis (parsed from ISO-8601 or legacy numeric Mongo field). */
    val exportedAt: Long,
    val appPackage: String,
    /** App [BuildConfig.VERSION_NAME] when the chunk was written; blank on older docs. */
    val appVersion: String,
    val deviceName: String,
    val macId: String,
    /** Plaintext record count for this chunk (outside encrypted [payloadJson]). */
    val recordCount: Int,
    val payloadJson: String
)

/**
 * Personal Atlas backup via the fitbuddy-cloud-backup HTTPS proxy. Supports a single legacy
 * document per Support ID and append-only chunk chains (`nextChunkId` / `tipChunkId`).
 */
open class MongoBackupRepository(
    private val http: OkHttpClient = defaultClient()
) {

    /**
     * Legacy tip upload (head = tip). Prefer [uploadChunk] for chain-aware clients.
     */
    open suspend fun upload(
        baseUrl: String,
        apiKey: String,
        databaseName: String,
        collectionName: String,
        supportId: String,
        payloadJson: String,
        exportedAt: Long,
        deviceName: String,
        macId: String,
        recordCount: Int = 0,
        ttlDays: Int = DEFAULT_TTL_DAYS
    ) = uploadChunk(
        baseUrl = baseUrl,
        apiKey = apiKey,
        databaseName = databaseName,
        collectionName = collectionName,
        supportId = supportId,
        chunkId = supportId.trim(),
        chunkIndex = 0,
        nextChunkId = null,
        tipChunkId = supportId.trim(),
        payloadJson = payloadJson,
        exportedAt = exportedAt,
        deviceName = deviceName,
        macId = macId,
        recordCount = recordCount,
        ttlDays = ttlDays
    )

    open suspend fun uploadChunk(
        baseUrl: String,
        apiKey: String,
        databaseName: String,
        collectionName: String,
        supportId: String,
        chunkId: String,
        chunkIndex: Int,
        nextChunkId: String?,
        tipChunkId: String?,
        payloadJson: String,
        exportedAt: Long,
        deviceName: String,
        macId: String,
        recordCount: Int = 0,
        headTipChunkId: String? = null,
        ttlDays: Int = DEFAULT_TTL_DAYS
    ) = withContext(Dispatchers.IO) {
        val id = supportId.trim()
        require(id.isNotBlank()) { "Support ID is blank — cannot upload backup" }
        val dbName = databaseName.trim().ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME }
        val collName = collectionName.trim().ifBlank { AppSettings.DEFAULT_MONGO_COLLECTION }

        val body = JSONObject()
            .put("payloadJson", payloadJson)
            .put("schemaVersion", BackupData.CURRENT_VERSION)
            // ISO-8601 UTC so Atlas / Compass show a readable time (legacy docs used epoch ms).
            .put("exportedAt", formatExportedAtIso(exportedAt))
            .put("ttlDays", ttlDays)
            .put("expiresAt", computeExpiresAtIso(exportedAt, ttlDays))
            .put("appPackage", BuildConfig.APPLICATION_ID)
            .put("appVersion", BuildConfig.VERSION_NAME)
            .put("deviceName", deviceName.trim().take(128))
            .put("macId", macId.trim().take(64))
            .put("chunkId", chunkId.trim())
            .put("chunkIndex", chunkIndex)
            .put("storageVersion", 2)
            .put("nextChunkId", nextChunkId)
            .put("recordCount", recordCount.coerceAtLeast(0))
            .apply {
                if (tipChunkId != null) put("tipChunkId", tipChunkId)
                if (headTipChunkId != null) put("headTipChunkId", headTipChunkId)
            }
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)

        val url = backupUrl(baseUrl, id, dbName, collName)
            .newBuilder()
            .addQueryParameter("chainSupport", "1")
            .addQueryParameter("chunkId", chunkId.trim())
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .put(body)
            .build()

        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error(errorMessage(response.body.string(), response.code))
            }
        }
    }

    /**
     * Downloads one backup chunk. [apiKey] is optional — cloud pulls do not require device
     * attestation (Support ID + on-device encryption are the gate). Uploads still need a Bearer.
     */
    open suspend fun downloadDoc(
        baseUrl: String,
        apiKey: String = "",
        databaseName: String,
        collectionName: String,
        supportId: String,
        chunkId: String? = null
    ): CloudBackupDoc = withContext(Dispatchers.IO) {
        val id = supportId.trim()
        require(id.isNotBlank()) { "Support ID is required to restore" }
        val dbName = databaseName.trim().ifBlank { AppSettings.DEFAULT_MONGO_DB_NAME }
        val collName = collectionName.trim().ifBlank { AppSettings.DEFAULT_MONGO_COLLECTION }
        val resolvedChunk = chunkId?.trim().orEmpty().ifBlank { id }

        val url = backupUrl(baseUrl, id, dbName, collName)
            .newBuilder()
            .addQueryParameter("maxSchemaVersion", BackupData.CURRENT_VERSION.toString())
            .addQueryParameter("chainSupport", "1")
            .addQueryParameter("chunkId", resolvedChunk)
            .build()
        val request = Request.Builder()
            .url(url)
            .apply {
                val token = apiKey.trim()
                if (token.isNotEmpty()) header("Authorization", "Bearer $token")
            }
            .get()
            .build()

        http.newCall(request).execute().use { response ->
            val bodyString = response.body.string()
            if (!response.isSuccessful) {
                error(errorMessage(bodyString, response.code))
            }
            parseDoc(bodyString, id, resolvedChunk)
        }
    }

    /** Pulls the full chunk chain. See [downloadDoc] — attestation Bearer is optional. */
    open suspend fun downloadChain(
        baseUrl: String,
        apiKey: String = "",
        databaseName: String,
        collectionName: String,
        supportId: String
    ): List<CloudBackupDoc> = withContext(Dispatchers.IO) {
        val docs = ArrayList<CloudBackupDoc>()
        var chunkId: String? = supportId.trim()
        val seen = HashSet<String>()
        while (chunkId != null) {
            if (!seen.add(chunkId)) error("Cloud backup chunk chain loop detected")
            val doc = downloadDoc(
                baseUrl, apiKey, databaseName, collectionName, supportId, chunkId
            )
            docs += doc
            chunkId = doc.nextChunkId?.trim()?.takeIf { it.isNotEmpty() }
        }
        docs
    }

    private fun parseDoc(bodyString: String, supportId: String, fallbackChunkId: String): CloudBackupDoc {
        val json = JSONObject(bodyString)
        val payloadJson = json.optString("payloadJson").takeIf { it.isNotBlank() }
            ?: error("Cloud backup is missing payloadJson")
        return CloudBackupDoc(
            supportId = json.optString("supportId").ifBlank { supportId },
            chunkId = json.optString("chunkId").ifBlank { fallbackChunkId },
            chunkIndex = json.optInt("chunkIndex", 0),
            // Android JSONObject.optString coerces JSON null → the literal "null", which would
            // make downloadChain request chunkId=null and 404 ("No cloud backup found…").
            nextChunkId = optionalChunkRef(json, "nextChunkId"),
            tipChunkId = optionalChunkRef(json, "tipChunkId"),
            storageVersion = json.optInt("storageVersion", 1),
            schemaVersion = json.optInt("schemaVersion", 0),
            exportedAt = parseExportedAt(json),
            appPackage = json.optString("appPackage"),
            appVersion = json.optString("appVersion"),
            deviceName = json.optString("deviceName"),
            macId = json.optString("macId"),
            recordCount = json.optInt("recordCount", 0).coerceAtLeast(0),
            payloadJson = payloadJson
        )
    }

    /**
     * Reads an optional chunk-id field. Must use [JSONObject.isNull] — do not use
     * [JSONObject.optString] alone for nullable refs (Android returns `"null"` for JSON null).
     */
    internal fun optionalChunkRef(json: JSONObject, key: String): String? {
        if (!json.has(key) || json.isNull(key)) return null
        val value = json.optString(key).trim()
        if (value.isEmpty() || value.equals("null", ignoreCase = true)) return null
        return value
    }

    /**
     * Accepts ISO-8601 (`2026-11-21T22:34:02.149Z`) and legacy epoch-millis numbers/strings.
     */
    internal fun parseExportedAt(json: JSONObject): Long {
        if (!json.has("exportedAt") || json.isNull("exportedAt")) return 0L
        val raw = json.opt("exportedAt") ?: return 0L
        return when (raw) {
            is Number -> raw.toLong()
            is String -> {
                val s = raw.trim()
                if (s.isEmpty()) 0L
                else {
                    s.toLongOrNull()
                        ?: runCatching { Instant.parse(s).toEpochMilli() }.getOrDefault(0L)
                }
            }
            else -> json.optLong("exportedAt", 0L)
        }
    }

    private fun backupUrl(
        baseUrl: String,
        supportId: String,
        databaseName: String,
        collectionName: String
    ): HttpUrl = "${baseUrl.trimEnd('/')}/api/backup/$supportId".toHttpUrlOrNull()
        ?.newBuilder()
        ?.addQueryParameter("db", databaseName)
        ?.addQueryParameter("collection", collectionName)
        ?.build()
        ?: error("Invalid cloud backup URL: $baseUrl")

    private fun errorMessage(rawBody: String?, code: Int): String {
        val fallback = "Cloud backup request failed (HTTP $code)"
        val body = rawBody?.takeIf { it.isNotBlank() } ?: return fallback
        return runCatching { JSONObject(body).optString("error") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: fallback
    }

    companion object {
        const val DEFAULT_TTL_DAYS = 365
        const val SUPPORTER_TTL_DAYS = 730

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()

        /** UTC ISO-8601 with millis, e.g. `2026-11-21T22:34:02.149Z`. */
        fun formatExportedAtIso(epochMillis: Long): String =
            Instant.ofEpochMilli(epochMillis.coerceAtLeast(0L)).toString()

        /** UTC ISO-8601 expiration timestamp refreshed on each backup upload. */
        fun computeExpiresAtIso(exportedAtMillis: Long, ttlDays: Int = DEFAULT_TTL_DAYS): String =
            Instant.ofEpochMilli(exportedAtMillis.coerceAtLeast(0L))
                .plus(ttlDays.coerceAtLeast(1).toLong(), ChronoUnit.DAYS)
                .toString()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
