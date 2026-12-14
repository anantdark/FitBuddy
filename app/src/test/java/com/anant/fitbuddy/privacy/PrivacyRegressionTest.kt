package com.anant.fitbuddy.privacy

import com.anant.fitbuddy.bridge.FreeScaleSignatureCheck
import com.anant.fitbuddy.crash.CrashReporter
import com.anant.fitbuddy.crash.HeartbeatInfo
import com.anant.fitbuddy.data.backup.crypto.BackupPasswordValidator
import com.anant.fitbuddy.data.backup.mongo.MongoBackupRepository
import com.anant.fitbuddy.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Automated privacy regression suite (GDPR / LINDDUN).
 * Runs in CI on every PR and push to catch privacy regressions early.
 */
class PrivacyRegressionTest {

    @Test
    fun heartbeatInfo_hasNoPersonalNameField() {
        val nameFields = HeartbeatInfo::class.java.declaredFields
            .map { it.name }
            .filter { Regex("(?i)name|first|last|user").containsMatchIn(it) }
        assertTrue(
            "HeartbeatInfo must not carry personal name fields, found: $nameFields",
            nameFields.isEmpty()
        )
    }

    @Test
    fun appSettings_hasNoSentryUsernameProperty() {
        val hasSentryUsername = AppSettings::class.java.declaredMethods
            .any { it.name.equals("getSentryUsername", ignoreCase = true) }
        assertFalse("AppSettings must not expose sentryUsername", hasSentryUsername)
    }

    @Test
    fun heartbeat_isNotSent_whenCrashReportingDisabled() {
        CrashReporter.setReportingEnabled(false)
        val sent = CrashReporter.sendHeartbeat(
            HeartbeatInfo(aiProvider = "OPENROUTER", recordCount = 10)
        )
        assertFalse("Heartbeat must not be sent when crash reporting is disabled", sent)
    }

    @Test
    fun cloudBackupTtl_defaultIs365Days_supporterIs730Days() {
        assertEquals(365, MongoBackupRepository.DEFAULT_TTL_DAYS)
        assertEquals(730, MongoBackupRepository.SUPPORTER_TTL_DAYS)

        val base = Instant.parse("2026-12-15T00:00:00Z")
        val defaultExpiry = Instant.parse(
            MongoBackupRepository.computeExpiresAtIso(
                base.toEpochMilli(),
                MongoBackupRepository.DEFAULT_TTL_DAYS
            )
        )
        val supporterExpiry = Instant.parse(
            MongoBackupRepository.computeExpiresAtIso(
                base.toEpochMilli(),
                MongoBackupRepository.SUPPORTER_TTL_DAYS
            )
        )
        assertEquals(365L, ChronoUnit.DAYS.between(base, defaultExpiry))
        assertEquals(730L, ChronoUnit.DAYS.between(base, supporterExpiry))
    }

    @Test
    fun backupPasswordValidator_rejectsDictionaryAndAcceptsPassphrase() {
        assertNotNull(BackupPasswordValidator.validate("P@ssw0rd2026!"))
        assertNotNull(BackupPasswordValidator.validate("FitBuddy2026!"))
        assertNotNull(BackupPasswordValidator.validate("Elephant2026!"))
        assertNull(BackupPasswordValidator.validate("purple-lantern-river-94"))
        assertNull(BackupPasswordValidator.validate("k9\$mP2!vQ8xL"))
    }

    @Test
    fun freeScaleBridge_rejectsForgedCertificate() {
        val fakeDigest = "0000000000000000000000000000000000000000000000000000000000000000"
        assertFalse(
            FreeScaleSignatureCheck.isTrusted(
                FreeScaleSignatureCheck.RELEASE_PACKAGE,
                listOf(fakeDigest)
            )
        )
    }

    @Test
    fun insecureHttpWarning_flagsPublicHttpOnly() {
        assertTrue(AppSettings.isInsecureRemoteHttpUrl("http://example.com:1234"))
        assertTrue(AppSettings.isInsecureRemoteHttpUrl("http://api.example.org/v1"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl("https://api.openai.com"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl("http://192.168.1.10:11434"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl("http://10.0.0.5:1234"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl("http://172.20.1.1:8080"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl("http://localhost:11434"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl("http://ollama.local:11434"))
        assertFalse(AppSettings.isInsecureRemoteHttpUrl(""))
    }

    @Test
    fun networkSecurityConfig_enforcesHttpsForCloudDomains() {
        val candidates = listOf(
            File("src/main/res/xml/network_security_config.xml"),
            File("app/src/main/res/xml/network_security_config.xml")
        )
        val configFile = candidates.firstOrNull { it.exists() }
        assertNotNull("network_security_config.xml must exist", configFile)
        val xml = configFile!!.readText()
        assertTrue(xml.contains("""cleartextTrafficPermitted="false""""))
        listOf("openrouter.ai", "googleapis.com", "openai.com", "ollama.com", "vercel.app").forEach { domain ->
            assertTrue("Expected $domain in network_security_config.xml", xml.contains(domain))
        }
    }
}
