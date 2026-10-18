package com.example.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithRose
import com.example.zenith.ui.theme.ZenithSpacing
import com.example.zenith.ui.theme.ZenithSurfaceVar

enum class ZenithButtonStyle { Primary, Secondary, Destructive }

// The one pill button: 48 dp tall, readable label, ripple, announced as a button.
@Composable
fun ZenithButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ZenithButtonStyle = ZenithButtonStyle.Primary,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(50.dp)
    val container = if (style == ZenithButtonStyle.Primary) Modifier.background(ZenithPlatinum, shape) else Modifier
    val border = when (style) {
        ZenithButtonStyle.Primary -> Modifier
        ZenithButtonStyle.Secondary -> Modifier.border(1.dp, ZenithBorderMid, shape)
        ZenithButtonStyle.Destructive -> Modifier.border(1.dp, ZenithRose.copy(alpha = 0.55f), shape)
    }
    val contentColor = when (style) {
        ZenithButtonStyle.Primary -> ZenithBlack
        ZenithButtonStyle.Secondary -> ZenithPlatinum
        ZenithButtonStyle.Destructive -> ZenithRose
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .height(ZenithSpacing.minTouchTarget)
            .defaultMinSize(minWidth = ZenithSpacing.minTouchTarget)
            .clip(shape)
            .then(container)
            .then(border)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = ZenithSpacing.xl)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor
        )
    }
}

// A selectable pill (subject, filter). Looks 36 dp tall but the tap area is 48 dp.
@Composable
fun ZenithChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(50.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(36.dp)
                .clip(shape)
                .background(if (selected) ZenithPlatinum else ZenithSurfaceVar, shape)
                .then(if (selected) Modifier else Modifier.border(1.dp, ZenithBorderMid, shape))
                .padding(horizontal = ZenithSpacing.lg)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ZenithBlack else ZenithPlatinum
            )
        }
    }
}
