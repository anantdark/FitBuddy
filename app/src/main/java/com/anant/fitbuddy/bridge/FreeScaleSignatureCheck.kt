package com.anant.fitbuddy.bridge

import android.content.pm.PackageManager
import android.content.pm.Signature
import java.security.MessageDigest

/**
 * Pins FreeScale's signing certificates so the measurement bridge only exchanges data with the
 * genuine FreeScale app. Package names alone are not trusted: any app can claim a package name,
 * so the caller's signing certificate must match the pinned SHA-256 digest.
 *
 * Digests are public certificate fingerprints, not secrets.
 */
object FreeScaleSignatureCheck {

    const val RELEASE_PACKAGE = "com.anant.freescale"
    const val DEBUG_PACKAGE = "com.anant.freescale.debug"

    /** FreeScale release keystore (`freescale-release.jks`, alias `freescale`). */
    private const val RELEASE_CERT_SHA256 =
        "da3a01750a51637e37e89c38c4a25fc09b02e6916e2e72d49ccefd303f76e864"

    /** Default Android debug keystore used for FreeScale debug builds (`~/.android/debug.keystore`). */
    private const val DEBUG_CERT_SHA256 =
        "a3614c18c484e394c544d1205d3bc47529b0f1f903b35562472442fad0eb3727"

    private val pinnedDigests: Map<String, Set<String>> = mapOf(
        RELEASE_PACKAGE to setOf(RELEASE_CERT_SHA256),
        DEBUG_PACKAGE to setOf(DEBUG_CERT_SHA256),
    )

    val allowedPackages: Set<String> get() = pinnedDigests.keys

    /** True when [packageName] is a pinned FreeScale package and one of its certificates matches. */
    fun isTrusted(packageName: String, certSha256Hex: Collection<String>): Boolean {
        val expected = pinnedDigests[packageName] ?: return false
        return certSha256Hex.any { it.lowercase() in expected }
    }

    /** Installed package [packageName] is a genuine FreeScale build (signature check, not name only). */
    fun isInstalledAndTrusted(packageManager: PackageManager, packageName: String): Boolean {
        if (packageName !in pinnedDigests) return false
        val signers = try {
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo
                ?.apkContentsSigners
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } ?: return false
        return isTrusted(packageName, signers.map(::certSha256Hex))
    }

    internal fun certSha256Hex(signature: Signature): String =
        MessageDigest.getInstance("SHA-256")
            .digest(signature.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
