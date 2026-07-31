package com.example.zenith.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.navigation.Screen
import com.example.zenith.ui.navigation.bottomNavScreens
import com.example.zenith.ui.theme.*

// ─────────────────────────────────────────────────────────────────────────────
// ZenithBottomNav — Liquid glass floating navigation bar
//
// The glass effect is built from 4 layers drawn with drawBehind:
//
//   Layer 1 — Dark translucent fill       (the frosted base)
//   Layer 2 — Gradient sweep top → bottom (adds depth)
//   Layer 3 — Top edge highlight line     (the glass rim)
//   Layer 4 — Outer border stroke         (definition)
//
// True backdrop blur requires API 31+ RenderEffect. This layered approach
// gives an excellent glass illusion on all API levels.
//
// What you'll learn here:
//   • drawBehind — draw custom Canvas graphics behind a composable
//   • graphicsLayer — apply scale/alpha transforms without triggering recompose
//   • MutableInteractionSource — suppress ripple on custom clickables
//   • animateFloatAsState — animate a single float value on state change
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ZenithBottomNav(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    val navBarInsets = WindowInsets.navigationBars
    val navBarHeight = navBarInsets.asPaddingValues().calculateBottomPadding()
    // Outer container — full width, centers the pill
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Push the nav bar up by the system nav bar height
            .padding(bottom = navBarHeight)
            .padding(horizontal = 0.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        // The glass pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50.dp))
                .glassBackground()              // custom modifier below
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            bottomNavScreens.forEach { screen ->
                NavItem(
                    screen       = screen,
                    isSelected   = currentRoute == screen.route,
                    onNavigate   = onNavigate
                )
            }
        }
    }
}

// ── Single nav item ───────────────────────────────────────────────────────────

@Composable
private fun NavItem(
    screen: Screen,
    isSelected: Boolean,
    onNavigate: (String) -> Unit
) {
    // Animate icon + label color
    val iconColor by animateColorAsState(
        targetValue  = if (isSelected) ZenithPlatinum else ZenithMuted,
        animationSpec = tween(durationMillis = 200),
        label        = "navIconColor"
    )

    // Animate scale — selected item is very slightly larger
    val scale by animateFloatAsState(
        targetValue  = if (isSelected) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 200),
        label        = "navScale"
    )

    // Background for selected item — a subtle platinum pill behind the icon
    val itemBackground by animateColorAsState(
        targetValue  = if (isSelected) ZenithBorderSubtle else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label        = "navItemBg"
    )

    // MutableInteractionSource with no indication suppresses the default
    // ripple so we can control the exact pressed look ourselves
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(40.dp))
            .background(itemBackground)
            .clickable(
                interactionSource = interactionSource,
                indication        = null    // no ripple — we handle visuals
            ) { onNavigate(screen.route) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment   = Alignment.CenterHorizontally,
        verticalArrangement   = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector         = screen.icon,
            contentDescription  = screen.label,
            tint                = iconColor,
            modifier            = Modifier.size(22.dp)
        )

        // Label only visible when selected
        if (isSelected) {
            Text(
                text       = screen.label,
                fontSize   = 10.sp,
                fontWeight = FontWeight.Medium,
                color      = iconColor,
                letterSpacing = 0.5.sp
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// GLASS BACKGROUND MODIFIER
//
// A Modifier extension function — this is how you create reusable
// custom modifiers in Compose. Any composable can call .glassBackground()
// and get the layered glass look applied to it.
//
// drawBehind gives us a Canvas scoped to the composable's bounds.
// We draw 4 layers in order — each one adds to the glass illusion.
// ─────────────────────────────────────────────────────────────────────────────

private fun Modifier.glassBackground(): Modifier = this.drawBehind {

    val cornerRadius = CornerRadius(50.dp.toPx())
    val rect = androidx.compose.ui.geometry.RoundRect(
        left   = 0f,
        top    = 0f,
        right  = size.width,
        bottom = size.height,
        cornerRadius = cornerRadius
    )
    val path = androidx.compose.ui.graphics.Path().apply {
        addRoundRect(rect)
    }

    // Layer 1 — Dark translucent base (the frosted glass body)
    drawPath(
        path  = path,
        color = Color(0xCC0A0A0B)   // 80% opaque black
    )

    // Layer 2 — Subtle gradient from slightly lighter top → pure dark bottom
    // Creates the depth illusion of light catching the glass top
    drawPath(
        path  = path,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0x18FFFFFF),   // 10% white at top
                Color(0x00FFFFFF)    // fully transparent at bottom
            ),
            startY = 0f,
            endY   = size.height
        )
    )

    // Layer 3 — Top edge highlight (the glass rim catching light)
    drawLine(
        color       = Color(0x30FFFFFF),   // 19% white
        start       = Offset(cornerRadius.x, 0f),
        end         = Offset(size.width - cornerRadius.x, 0f),
        strokeWidth = 1.dp.toPx()
    )

    // Layer 4 — Full border stroke (definition + separation from content)
    drawPath(
        path   = path,
        color  = Color(0x18FFFFFF),   // 10% white border
        style  = Stroke(width = 1.dp.toPx())
    )
}