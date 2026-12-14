package com.anant.fitbuddy.data.backup.crypto

/**
 * Enforces strong, dictionary-resistant passwords when creating a new backup encryption password.
 * Existing backups with older passwords can always still be decrypted on restore.
 */
object BackupPasswordValidator {

    const val MIN_LENGTH = 12
    const val PASSPHRASE_LENGTH = 16
    const val MAX_LENGTH = 128

    enum class Issue {
        TOO_SHORT,
        TOO_LONG,
        TOO_COMMON,
        TOO_SIMPLE
    }

    private val DICTIONARY_ROOTS = setOf(
        "password", "passw0rd", "passphrase", "fitbuddy", "fitness", "workout", "calorie",
        "health", "tracker", "backup", "secret", "default", "welcome", "letmein", "admin",
        "administrator", "root", "qwerty", "qwertyuiop", "asdfgh", "zxcvbn", "iloveyou",
        "dragon", "monkey", "master", "shadow", "sunshine", "princess", "football", "baseball",
        "soccer", "basketball", "superman", "batman", "spiderman", "pokemon", "starwars",
        "trustno", "freedom", "whatever", "android", "google", "samsung", "iphone", "apple",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "january", "february", "march", "april", "june", "july", "august", "september",
        "october", "november", "december", "summer", "winter", "spring", "autumn"
    )

    private val KEYBOARD_ROWS = listOf(
        "qwertyuiop", "asdfghjkl", "zxcvbnm", "1234567890"
    )

    /** Returns `null` if the password is strong enough, or the first [Issue] to fix. */
    fun validate(password: String): Issue? {
        if (password.length < MIN_LENGTH) return Issue.TOO_SHORT
        if (password.length > MAX_LENGTH) return Issue.TOO_LONG

        if (password.toSet().size < 6) return Issue.TOO_COMMON

        val normalized = normalizeLeetspeak(password)
        val alphaOnly = normalized.filter { it.isLetter() }
        if (alphaOnly.length >= 4 && DICTIONARY_ROOTS.any { root ->
                alphaOnly == root || (alphaOnly.contains(root) && alphaOnly.length <= root.length + 2)
            }
        ) {
            return Issue.TOO_COMMON
        }

        if (hasSequentialRun(normalized, runLen = 4) || hasKeyboardWalk(normalized, runLen = 4)) {
            return Issue.TOO_COMMON
        }

        // Reject single-word + trailing digits/symbols (e.g. "Elephant2026!" or "Sunshine99!")
        val words = password.trim().split(Regex("[\\s\\-_]+")).filter { it.isNotEmpty() }
        if (words.size >= 3 && words.toSet().size >= 3 && password.length >= PASSPHRASE_LENGTH) {
            return null
        }

        val classes = listOf(
            password.any { it.isLowerCase() },
            password.any { it.isUpperCase() },
            password.any { it.isDigit() },
            password.any { !it.isLetterOrDigit() }
        ).count { it }

        val looksLikeSingleWordPlusSuffix =
            Regex("^[A-Za-z]+[^A-Za-z]{0,5}$").matches(password)
        if (looksLikeSingleWordPlusSuffix) {
            return Issue.TOO_SIMPLE
        }

        return if (classes >= 3 && password.toSet().size >= 8) null else Issue.TOO_SIMPLE
    }

    private fun normalizeLeetspeak(input: String): String = buildString(input.length) {
        for (ch in input.lowercase()) {
            append(
                when (ch) {
                    '@', '4' -> 'a'
                    '0' -> 'o'
                    '1', '!' -> 'i'
                    '3' -> 'e'
                    '5', '$' -> 's'
                    '7' -> 't'
                    else -> ch
                }
            )
        }
    }

    private fun hasSequentialRun(s: String, runLen: Int): Boolean {
        if (s.length < runLen) return false
        var asc = 1
        var desc = 1
        for (i in 1 until s.length) {
            val diff = s[i] - s[i - 1]
            if (diff == 1) {
                asc++
                desc = 1
            } else if (diff == -1) {
                desc++
                asc = 1
            } else {
                asc = 1
                desc = 1
            }
            if (asc >= runLen || desc >= runLen) return true
        }
        return false
    }

    private fun hasKeyboardWalk(s: String, runLen: Int): Boolean {
        if (s.length < runLen) return false
        for (row in KEYBOARD_ROWS) {
            val rev = row.reversed()
            for (i in 0..row.length - runLen) {
                val sub = row.substring(i, i + runLen)
                val subRev = rev.substring(i, i + runLen)
                if (s.contains(sub) || s.contains(subRev)) return true
            }
        }
        return false
    }
}
