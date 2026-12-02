package com.example.zenith.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ShapePill
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithBorderSubtle
import com.example.zenith.ui.theme.ZenithMotion
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithSurfaceVar
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics

/**
 * A 44 dp pill with equal-width tabs (Day/Week/Month, Today/Week/Month/All time).
 * The selection pill slides under the chosen label (320 ms) and the switch gives a light tick.
 */
@Composable
fun <T> ZenithSegmentedControl(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHaptics()
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val gap = 4.dp
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(ShapePill)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapePill)
            .padding(4.dp)
    ) {
        val count = options.size.coerceAtLeast(1)
        val segment = (maxWidth - gap * (count - 1)) / count
        val index = options.indexOf(selected).coerceAtLeast(0)
        val pillX by animateDpAsState(
            targetValue = (segment + gap) * index,
            animationSpec = tween(if (reduced) 0 else ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized),
            label = "segmentPill"
        )
        Box(
            Modifier
                .offset(x = pillX)
                .width(segment)
                .fillMaxHeight()
                .clip(ShapePill)
                .background(ZenithPlatinum)
        )
        Row(
            modifier = Modifier.fillMaxSize().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val textColor by animateColorAsState(
                    if (isSelected) ZenithBlack else ZenithMuted, tween(ZenithMotion.QUICK), label = "segmentText"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(ShapePill)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = {
                            if (!isSelected) haptics(ZenithHaptic.Tick)
                            onSelect(option)
                        })
                ) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor
                    )
                }
            }
        }
    }
}
