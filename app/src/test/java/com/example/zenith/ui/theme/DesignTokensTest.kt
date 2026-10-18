package com.example.zenith.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The design rules from the redesign, checked as numbers so they cannot quietly regress:
// readable contrast for text, nothing smaller than 12 sp, one scale for the whole app.
class DesignTokensTest {

    // WCAG 2.x relative luminance and contrast ratio.
    private fun channel(c: Float): Double =
        if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun luminance(c: Color): Double =
        0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private val backgrounds = listOf(ZenithBlack, ZenithSurface, ZenithSurfaceVar)

    @Test
    fun primaryTextIsHighContrastOnEveryBackground() {
        backgrounds.forEach { bg ->
            assertTrue("platinum on $bg", contrast(ZenithPlatinum, bg) >= 7.0)
        }
    }

    @Test
    fun secondaryTextMeetsAAOnEveryBackground() {
        backgrounds.forEach { bg ->
            assertTrue("silver on $bg = ${contrast(ZenithSilver, bg)}", contrast(ZenithSilver, bg) >= 4.5)
        }
    }

    @Test
    fun mutedTextMeetsAAOnEveryBackground() {
        backgrounds.forEach { bg ->
            assertTrue("muted on $bg = ${contrast(ZenithMuted, bg)}", contrast(ZenithMuted, bg) >= 4.5)
        }
    }

    @Test
    fun accentAndStatusColoursAreReadableAsText() {
        listOf(ZenithAmber, ZenithEmerald, ZenithRose).forEach { accent ->
            backgrounds.forEach { bg ->
                assertTrue("$accent on $bg = ${contrast(accent, bg)}", contrast(accent, bg) >= 4.5)
            }
        }
    }

    @Test
    fun darkTextOnThePrimaryButtonIsReadable() {
        assertTrue(contrast(ZenithBlack, ZenithPlatinum) >= 7.0)
        assertTrue(contrast(ZenithBlack, ZenithAmber) >= 7.0)
    }

    // ── Type scale ──────────────────────────────────────────────────────────

    private fun scale(): Map<String, TextStyle> = mapOf(
        "displayLarge" to ZenithTypography.displayLarge,
        "displayMedium" to ZenithTypography.displayMedium,
        "displaySmall" to ZenithTypography.displaySmall,
        "headlineLarge" to ZenithTypography.headlineLarge,
        "headlineMedium" to ZenithTypography.headlineMedium,
        "headlineSmall" to ZenithTypography.headlineSmall,
        "titleLarge" to ZenithTypography.titleLarge,
        "titleMedium" to ZenithTypography.titleMedium,
        "titleSmall" to ZenithTypography.titleSmall,
        "bodyLarge" to ZenithTypography.bodyLarge,
        "bodyMedium" to ZenithTypography.bodyMedium,
        "bodySmall" to ZenithTypography.bodySmall,
        "labelLarge" to ZenithTypography.labelLarge,
        "labelMedium" to ZenithTypography.labelMedium,
        "labelSmall" to ZenithTypography.labelSmall,
        "timer" to ZenithTimerTextStyle
    )

    @Test
    fun noTextStyleIsSmallerThanTwelveSp() {
        scale().forEach { (name, style) ->
            assertTrue("$name is ${style.fontSize}", style.fontSize.value >= 12f)
        }
    }

    @Test
    fun theThemeScaleUsesOurFontFamilyNotTheMaterialDefault() {
        scale().filterKeys { it != "timer" }.forEach { (name, style) ->
            assertTrue("$name has no Zenith font family", style.fontFamily === ZenithBodyFontFamily)
        }
    }

    @Test
    fun theTimerUsesTheExtendedDisplayFace() {
        assertTrue(ZenithTimerTextStyle.fontFamily === ZenithTimerFontFamily)
        assertTrue(ZenithTimerFontFamily !== ZenithBodyFontFamily)
    }

    @Test
    fun theScaleNeverGoesBackwardsFromDisplayToLabel() {
        val s = ZenithTypography
        assertTrue(s.displayLarge.fontSize.value >= s.headlineLarge.fontSize.value)
        assertTrue(s.headlineLarge.fontSize.value >= s.titleLarge.fontSize.value)
        assertTrue(s.titleLarge.fontSize.value >= s.bodyLarge.fontSize.value)
        assertTrue(s.bodyLarge.fontSize.value >= s.labelLarge.fontSize.value)
        assertTrue(s.labelLarge.fontSize.value >= s.labelSmall.fontSize.value)
    }

    // ── Spacing tokens ──────────────────────────────────────────────────────

    @Test
    fun spacingFollowsTheFourDpGrid() {
        listOf(
            ZenithSpacing.xs, ZenithSpacing.sm, ZenithSpacing.md, ZenithSpacing.lg,
            ZenithSpacing.xl, ZenithSpacing.xxl
        ).forEach { assertEquals(0f, it.value % 4f, 0.0001f) }
    }

    @Test
    fun minimumTouchTargetIsFortyEightDp() {
        assertEquals(48f, ZenithSpacing.minTouchTarget.value, 0.0001f)
    }
}
