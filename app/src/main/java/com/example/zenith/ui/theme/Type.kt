package com.example.zenith.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.zenith.R

// ─────────────────────────────────────────────────────────────────────────────
// ZENITH TYPOGRAPHY
//
// Two faces, both open-licence font files bundled in res/font (licences in assets/licenses):
//   • Manrope (variable weight) for everything you read.
//   • Michroma, an extended squared face close to the wordmark's letters, for the timer.
// Rule: nothing in the app is smaller than 12 sp (see DesignTokensTest).
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: FontWeight) = Font(
    resId = R.font.manrope,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val ZenithBodyFontFamily = FontFamily(
    manrope(FontWeight.ExtraLight),
    manrope(FontWeight.Light),
    manrope(FontWeight.Normal),
    manrope(FontWeight.Medium),
    manrope(FontWeight.SemiBold),
    manrope(FontWeight.Bold)
)

val ZenithTimerFontFamily = FontFamily(Font(R.font.michroma_regular, FontWeight.Normal))

private val body = ZenithBodyFontFamily

val ZenithTypography = Typography(

    // ── Display: big numbers ──────────────────────────────────────────
    displayLarge  = TextStyle(fontFamily = body, fontWeight = FontWeight.ExtraLight, fontSize = 68.sp, lineHeight = 76.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.ExtraLight, fontSize = 48.sp, lineHeight = 56.sp, letterSpacing = (-0.5).sp),
    displaySmall  = TextStyle(fontFamily = body, fontWeight = FontWeight.Light,      fontSize = 36.sp, lineHeight = 44.sp),

    // ── Headlines: screen and section titles ──────────────────────────
    headlineLarge  = TextStyle(fontFamily = body, fontWeight = FontWeight.Light, fontSize = 28.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Light, fontSize = 24.sp, lineHeight = 32.sp),
    headlineSmall  = TextStyle(fontFamily = body, fontWeight = FontWeight.Light, fontSize = 20.sp, lineHeight = 28.sp),

    // ── Titles: card titles, list rows, stat values ───────────────────
    titleLarge  = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall  = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),

    // ── Body ──────────────────────────────────────────────────────────
    bodyLarge  = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall  = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),

    // ── Labels: chips, buttons, tabs, captions ────────────────────────
    labelLarge  = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.5.sp),
    labelSmall  = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium,   fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp)
)

// The timer in the wordmark's language: wide, flat, squared digits. Tabular so the digits
// never jitter as they change.
val ZenithTimerTextStyle = TextStyle(
    fontFamily = ZenithTimerFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 84.sp,
    lineHeight = 84.sp,
    letterSpacing = 2.sp,
    fontFeatureSettings = "tnum"
)
