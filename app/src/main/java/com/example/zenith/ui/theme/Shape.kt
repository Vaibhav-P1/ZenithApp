package com.example.zenith.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// ─────────────────────────────────────────────────────────────────────────────
// ZENITH SHAPES
//
// Consistent corner radii across the app.
// Learn this pattern — it's how Material 3 handles global shape theming.
// ─────────────────────────────────────────────────────────────────────────────

val ZenithShapes = Shapes(
    // Small: chips, badges, small buttons
    small  = RoundedCornerShape(8.dp),

    // Medium: stat cards, category selector
    medium = RoundedCornerShape(16.dp),

    // Large: bottom sheets, session cards
    large  = RoundedCornerShape(24.dp),

    // ExtraLarge: full-screen sheets
    extraLarge = RoundedCornerShape(32.dp)
)

// These are also available as standalone values anywhere in the app
val ShapeSmall      = RoundedCornerShape(8.dp)
val ShapeMedium     = RoundedCornerShape(16.dp)
val ShapeLarge      = RoundedCornerShape(24.dp)
val ShapePill       = RoundedCornerShape(50.dp)   // fully rounded — chips, nav items