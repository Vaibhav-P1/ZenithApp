package com.example.zenith.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// ZENITH TYPOGRAPHY
//
// We use the system default (sans-serif) here so you don't need to bundle
// a font file right now. When you want Inter or DM Sans, replace
// FontFamily.Default with your custom FontFamily and add the .ttf to res/font/.
// ─────────────────────────────────────────────────────────────────────────────

// Later you'll replace this with:
// val InterFamily = FontFamily(
//     Font(R.font.inter_thin,       FontWeight.Thin),
//     Font(R.font.inter_light,      FontWeight.Light),
//     Font(R.font.inter_regular,    FontWeight.Normal),
//     Font(R.font.inter_medium,     FontWeight.Medium),
//     Font(R.font.inter_semibold,   FontWeight.SemiBold),
// )

private val ZenithFontFamily = FontFamily.Default

val ZenithTypography = Typography(

    // ── Timer display — the biggest text in the whole app ─────────────
    // Used for: 02:14:32
    displayLarge = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Thin,       // thin weight = luxury watch feel
        fontSize = 72.sp,
        letterSpacing = 4.sp,
        lineHeight = 80.sp
    ),

    // ── Section headers ───────────────────────────────────────────────
    headlineMedium = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 20.sp,
        letterSpacing = 0.5.sp
    ),

    // ── Card titles, stat values ──────────────────────────────────────
    titleLarge = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        letterSpacing = 0.sp
    ),

    titleMedium = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp
    ),

    // ── Body text ─────────────────────────────────────────────────────
    bodyLarge = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        letterSpacing = 0.sp,
        lineHeight = 22.sp
    ),

    bodyMedium = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        letterSpacing = 0.sp
    ),

    // ── Labels, chips, timestamps ─────────────────────────────────────
    labelLarge = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp          // slightly spaced = premium feel
    ),

    labelSmall = TextStyle(
        fontFamily = ZenithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        letterSpacing = 0.5.sp
    )
)