package com.anant.fitbuddy.bridge

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeScaleSignatureCheckTest {

    private val releaseDigest = "da3a01750a51637e37e89c38c4a25fc09b02e6916e2e72d49ccefd303f76e864"
    private val debugDigest = "a3614c18c484e394c544d1205d3bc47529b0f1f903b35562472442fad0eb3727"
    private val attackerDigest = "0000000000000000000000000000000000000000000000000000000000000000"

    @Test
    fun releasePackageWithReleaseCertificateIsTrusted() {
        assertTrue(FreeScaleSignatureCheck.isTrusted(FreeScaleSignatureCheck.RELEASE_PACKAGE, listOf(releaseDigest)))
    }

    @Test
    fun debugPackageWithDebugCertificateIsTrusted() {
        assertTrue(FreeScaleSignatureCheck.isTrusted(FreeScaleSignatureCheck.DEBUG_PACKAGE, listOf(debugDigest)))
    }

    @Test
    fun releasePackageSignedWithDifferentKeyIsRejected() {
        assertFalse(FreeScaleSignatureCheck.isTrusted(FreeScaleSignatureCheck.RELEASE_PACKAGE, listOf(attackerDigest)))
        assertFalse(FreeScaleSignatureCheck.isTrusted(FreeScaleSignatureCheck.RELEASE_PACKAGE, listOf(debugDigest)))
    }

    @Test
    fun debugPackageWithReleaseCertificateIsRejected() {
        assertFalse(FreeScaleSignatureCheck.isTrusted(FreeScaleSignatureCheck.DEBUG_PACKAGE, listOf(releaseDigest)))
    }

    @Test
    fun unknownPackageIsRejectedEvenWithPinnedCertificate() {
        assertFalse(FreeScaleSignatureCheck.isTrusted("com.evil.freescale", listOf(releaseDigest)))
    }

    @Test
    fun emptyCertificateListIsRejected() {
        assertFalse(FreeScaleSignatureCheck.isTrusted(FreeScaleSignatureCheck.RELEASE_PACKAGE, emptyList()))
    }

    @Test
    fun digestComparisonIsCaseInsensitive() {
        assertTrue(
            FreeScaleSignatureCheck.isTrusted(
                FreeScaleSignatureCheck.RELEASE_PACKAGE,
                listOf(releaseDigest.uppercase())
            )
        )
    }
}
