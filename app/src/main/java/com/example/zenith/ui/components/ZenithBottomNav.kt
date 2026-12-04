package com.example.zenith.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.navigation.Screen
import com.example.zenith.domain.onboarding.TourTarget
import com.example.zenith.ui.components.tour.tourTarget
import com.example.zenith.ui.navigation.bottomNavScreens
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics

// ─────────────────────────────────────────────────────────────────────────────
// ZenithBottomNav — floating pill with four tabs.
//
// A tonal surface with a hairline border (no glass or shadows). The selected tab gets a soft
// white wash; every tab always shows its 12 sp label and is at least 48 dp tall.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ZenithBottomNav(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = ZenithSpacing.gutter)
            .padding(top = 8.dp, bottom = 22.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(ShapePill)
                .background(ZenithSurfaceVar.copy(alpha = 0.92f), ShapePill)
                .border(1.dp, ZenithBorderMid, ShapePill)
                .padding(6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            bottomNavScreens.forEach { screen ->
                NavItem(
                    screen = screen,
                    label = stringResource(screen.labelRes),
                    isSelected = currentRoute == screen.route,
                    onNavigate = onNavigate,
                    modifier = Modifier.weight(1f).fillMaxHeight().then(tourModifier(screen))
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    screen: Screen,
    label: String,
    isSelected: Boolean,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHaptics()
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) ZenithPlatinum else ZenithMuted,
        animationSpec = tween(durationMillis = 200),
        label = "navContent"
    )
    val wash by animateColorAsState(
        targetValue = if (isSelected) Color.White.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "navWash"
    )

    // Announced as a tab ("Home, tab, selected") with the default ripple.
    Column(
        modifier = modifier
            .clip(ShapePill)
            .background(wash)
            .selectable(selected = isSelected, role = Role.Tab, onClick = {
                if (!isSelected) haptics(ZenithHaptic.Tick)
                onNavigate(screen.route)
            }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        // The label names the tab, so the icon itself is decorative.
        Icon(
            imageVector = screen.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ZenithNavRail — the same four tabs as a vertical rail, for tablets and landscape.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ZenithNavRail(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(96.dp)
            .background(ZenithSurface)
            .drawBehind {
                drawLine(ZenithBorderSubtle, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
            }
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 12.dp, vertical = 32.dp)
            .selectableGroup(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val haptics = rememberHaptics()
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.example.zenith.R.drawable.ic_zenith_logo_white),
            contentDescription = stringResource(com.example.zenith.R.string.app_name),
            modifier = Modifier.width(68.dp).padding(bottom = 22.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth
        )
        bottomNavScreens.forEach { screen ->
            val selected = currentRoute == screen.route
            val color by animateColorAsState(
                targetValue = if (selected) ZenithPlatinum else ZenithMuted,
                animationSpec = tween(durationMillis = 200),
                label = "railContent"
            )
            Column(
                modifier = Modifier
                    .then(tourModifier(screen))
                    .size(width = 72.dp, height = 64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = {
                        if (!selected) haptics(ZenithHaptic.Tick)
                        onNavigate(screen.route)
                    }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
            ) {
                Icon(screen.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                Text(
                    text = stringResource(screen.railLabelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

// The tour points at the Analytics and Leaderboard tabs.
private fun tourModifier(screen: Screen): Modifier = when (screen) {
    Screen.Analytics -> Modifier.tourTarget(TourTarget.NAV_ANALYTICS)
    Screen.Leaderboard -> Modifier.tourTarget(TourTarget.NAV_LEADERBOARD)
    else -> Modifier
}
