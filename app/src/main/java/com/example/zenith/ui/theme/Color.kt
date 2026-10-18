package com.example.zenith.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────────────────────
// ZENITH COLOR SYSTEM — "Platinum Dark"
//
// Philosophy: No color competes with the content.
// Amber = streak energy. Emerald = achievement unlocked.
// Everything else is grayscale — cold, surgical, premium.
// ─────────────────────────────────────────────────────────────────────────────

// ── Backgrounds ──────────────────────────────────────────────────────────────
val ZenithBlack       = Color(0xFF0A0A0B)   // true app background
val ZenithSurface     = Color(0xFF111113)   // bottom sheets, cards base
val ZenithSurfaceVar  = Color(0xFF1A1A1E)   // elevated cards, chips
val ZenithContainerHigh = Color(0xFF222227) // sheets, menus, snackbars (one step above SurfaceVar)

// ── Borders / Dividers ───────────────────────────────────────────────────────
val ZenithBorderSubtle  = Color(0x12FFFFFF) // 7% white  — resting card border
val ZenithBorderMid     = Color(0x1FFFFFFF) // 12% white — hover/focus border
val ZenithBorderStrong  = Color(0x40FFFFFF) // 25% white — active border

// ── Primary (Platinum) ───────────────────────────────────────────────────────
val ZenithPlatinum    = Color(0xFFE8E8F0)   // primary text, active icons, timer
val ZenithSilver      = Color(0xFFA8A8B8)   // secondary text, inactive icons (8.5:1 on black)
val ZenithMuted       = Color(0xFF8E8EA0)   // hints, placeholders, timestamps (6:1, meets AA)

// ── Glow / Aura ──────────────────────────────────────────────────────────────
// These are used on Canvas for the timer's living aura.
// Not used as background fills — only for drawCircle / drawArc alpha.
val ZenithGlowCore    = Color(0xFFFFFFFF)   // particle cores
val ZenithGlowSoft    = Color(0x1EFFFFFF)   // 12% — breathing ring resting
val ZenithGlowActive  = Color(0x4DFFFFFF)   // 30% — breathing ring recording

// ── Semantic ─────────────────────────────────────────────────────────────────
val ZenithAmber       = Color(0xFFF5A623)   // streaks, fire, warmth
val ZenithAmberDim    = Color(0x33F5A623)   // amber glow behind streak badge
val ZenithEmerald     = Color(0xFF34C97A)   // achievements, success
val ZenithEmeraldDim  = Color(0x2634C97A)   // emerald glow behind badge
val ZenithRose        = Color(0xFFE05C6A)   // stop button, danger
val ZenithRoseDim     = Color(0x26E05C6A)   // rose glow

// ── Bottom Nav Glass ─────────────────────────────────────────────────────────
val ZenithNavBackground = Color(0x0DFFFFFF) // 5% white — frosted glass base
val ZenithNavBorder     = Color(0x1AFFFFFF) // 10% white — top edge line