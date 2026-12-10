package com.anant.fitbuddy.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anant.fitbuddy.R
import com.anant.fitbuddy.data.settings.AppFontOption

val Jersey25FontFamily = FontFamily(
    Font(R.font.jersey25_regular, FontWeight.Normal)
)

/** Variable Fredoka; each weight pins the `wght` axis. */
@OptIn(ExperimentalTextApi::class)
val FredokaFontFamily = FontFamily(
    listOf(
        FontWeight.Normal to 400,
        FontWeight.Medium to 500,
        FontWeight.SemiBold to 600,
        FontWeight.Bold to 700,
    ).map { (weight, axis) ->
        Font(
            R.font.fredoka_variable,
            weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(axis)),
        )
    }
)

fun appFontFamily(option: AppFontOption): FontFamily = when (option) {
    AppFontOption.DEFAULT -> FontFamily.Default
    AppFontOption.JERSEY_25 -> Jersey25FontFamily
    AppFontOption.FREDOKA -> FredokaFontFamily
}

fun appTypography(fontFamily: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = base.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp
        ),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily),
    )
}

/** Default typography (system font) — kept for previews / callers that omit a font option. */
val Typography = appTypography(FontFamily.Default)
