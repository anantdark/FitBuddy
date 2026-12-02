package com.anant.fitbuddy.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Fixed festive accents, readable on both Christmas schemes and any other palette. */
object ChristmasColors {
    val Cranberry = Color(0xFFD7263D)
    val Evergreen = Color(0xFF2FA866)
    val Gold = Color(0xFFF2C14E)
    val Snow = Color(0xFFF7FBFF)
    val IceBlue = Color(0xFF6EC6FF)
    val Wire = Color(0xFF1C3326)

    /** Classic string-of-lights order; cells cycle through it. */
    val Bulbs = listOf(Cranberry, Gold, Evergreen, IceBlue)
}

/** Snowy morning: warm snow-paper surfaces, cranberry primary, evergreen + gold accents. */
val ChristmasLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFFB3172F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDADB),
    onPrimaryContainer = Color(0xFF40000B),
    secondary = Color(0xFF1E6B45),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB7F0CC),
    onSecondaryContainer = Color(0xFF002112),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDF9E),
    onTertiaryContainer = Color(0xFF261A00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF8F3),
    onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFBF8F3),
    onSurface = Color(0xFF1F1B16),
    surfaceVariant = Color(0xFFE9E1D6),
    onSurfaceVariant = Color(0xFF4E463C),
    outline = Color(0xFF80766B),
    outlineVariant = Color(0xFFD2C6B8),
    inverseSurface = Color(0xFF34302A),
    inverseOnSurface = Color(0xFFF8EFE6),
    inversePrimary = Color(0xFFFFB3B5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1EA),
    surfaceContainer = Color(0xFFF1EBE3),
    surfaceContainerHigh = Color(0xFFEBE4DB),
    surfaceContainerHighest = Color(0xFFE5DDD3),
)

/** Silent night: deep pine surfaces, snow text, vivid cranberry primary with gold highlights. */
val ChristmasDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF5964),
    onPrimary = Color(0xFF3B0009),
    primaryContainer = Color(0xFFA0142B),
    onPrimaryContainer = Color(0xFFFFDADB),
    secondary = Color(0xFF6FD99C),
    onSecondary = Color(0xFF003920),
    secondaryContainer = Color(0xFF1F4D33),
    onSecondaryContainer = Color(0xFFC8F5D5),
    tertiary = Color(0xFFF2C14E),
    onTertiary = Color(0xFF3A2A00),
    tertiaryContainer = Color(0xFF5A4300),
    onTertiaryContainer = Color(0xFFFFE08A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B1510),
    onBackground = Color(0xFFEEF5EF),
    surface = Color(0xFF0B1510),
    onSurface = Color(0xFFEEF5EF),
    surfaceVariant = Color(0xFF2A4334),
    onSurfaceVariant = Color(0xFFB5C9BB),
    outline = Color(0xFF6F8A78),
    outlineVariant = Color(0xFF34503F),
    inverseSurface = Color(0xFFEEF5EF),
    inverseOnSurface = Color(0xFF1A2A20),
    inversePrimary = Color(0xFFB3172F),
    surfaceContainerLowest = Color(0xFF07100B),
    surfaceContainerLow = Color(0xFF101D16),
    surfaceContainer = Color(0xFF13231A),
    surfaceContainerHigh = Color(0xFF1A2E22),
    surfaceContainerHighest = Color(0xFF22392B),
)

/**
 * Material 3 Expressive spring tokens: spatial specs overshoot, effects specs stay critically
 * damped so colors and alpha never bounce. material3 1.4 keeps its MotionScheme internal, so
 * Christmas components read these directly.
 */
/** True when the user asked for calmer decorative motion (Settings → Themes). */
val LocalReduceMotion = androidx.compose.runtime.compositionLocalOf { false }

object ExpressiveMotion {
    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)

    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)

    fun <T> slowSpatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)

    fun <T> defaultEffects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)

    fun <T> fastEffects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)
}
