package com.anant.fitbuddy.data.backup.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupPasswordValidatorTest {

    @Test
    fun rejectsShortPasswords() {
        assertEquals(
            BackupPasswordValidator.Issue.TOO_SHORT,
            BackupPasswordValidator.validate("k9\$mP2!vQ8x")
        )
    }

    @Test
    fun rejectsDictionaryAndLeetspeakPasswords() {
        assertEquals(
            BackupPasswordValidator.Issue.TOO_COMMON,
            BackupPasswordValidator.validate("P@ssw0rd2026!")
        )
        assertEquals(
            BackupPasswordValidator.Issue.TOO_COMMON,
            BackupPasswordValidator.validate("FitBuddy2026!")
        )
        assertEquals(
            BackupPasswordValidator.Issue.TOO_COMMON,
            BackupPasswordValidator.validate("Qwerty99!Abc")
        )
        assertEquals(
            BackupPasswordValidator.Issue.TOO_COMMON,
            BackupPasswordValidator.validate("Abcd9876!Xyz")
        )
    }

    @Test
    fun rejectsSingleWordPlusYearOrDigits() {
        assertEquals(
            BackupPasswordValidator.Issue.TOO_SIMPLE,
            BackupPasswordValidator.validate("Elephant2026!")
        )
    }

    @Test
    fun acceptsHighEntropyMixedPassword() {
        assertNull(BackupPasswordValidator.validate("k9\$mP2!vQ8xL"))
    }

    @Test
    fun acceptsMultiWordPassphrase() {
        assertNull(BackupPasswordValidator.validate("correct horse battery staple"))
        assertNull(BackupPasswordValidator.validate("purple-lantern-river-94"))
    }
}
