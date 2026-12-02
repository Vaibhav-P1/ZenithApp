package com.example.zenith.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics

// Shown once per account after its first sign-in (Part 5, canvas board "GoalSetup").
// Dismissing it keeps the default goal, which is saved so the sheet does not come back.
@Composable
fun GoalSetupSheet(initialMinutes: Int, onConfirm: (Int) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(initialMinutes) }
    val haptics = rememberHaptics()
    val set = { m: Int ->
        val clamped = DailyGoalLimits.clamp(m)
        if (clamped != minutes) haptics(ZenithHaptic.Tick)
        minutes = clamped
    }

    ZenithSheet(
        title = stringResource(R.string.goal_setup_title),
        onDismiss = { onConfirm(DailyGoalLimits.DEFAULT_MINUTES) }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth()
        ) {
            StepButton(Icons.Rounded.Remove, stringResource(R.string.goal_setup_less)) { set(minutes - DailyGoalLimits.STEP_MINUTES) }
            GoalRing(minutes)
            StepButton(Icons.Rounded.Add, stringResource(R.string.goal_setup_more)) { set(minutes + DailyGoalLimits.STEP_MINUTES) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(30, 60, 90, 120).forEach { preset ->
                val chosen = preset == minutes
                val bg by androidx.compose.animation.animateColorAsState(
                    if (chosen) ZenithPlatinum else ZenithSurface, tween(ZenithMotion.QUICK), label = "presetBg"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(ShapePill)
                        .background(bg)
                        .then(if (chosen) Modifier else Modifier.border(1.dp, ZenithBorderMid, ShapePill))
                        .clickable(role = Role.RadioButton) { set(preset) }
                        .semantics { selected = chosen }
                ) {
                    Text(
                        formatGoal(preset),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (chosen) ZenithBlack else ZenithSilver
                    )
                }
            }
        }

        Text(
            stringResource(R.string.goal_setup_hint),
            style = MaterialTheme.typography.bodySmall,
            color = ZenithMuted,
            modifier = Modifier.fillMaxWidth()
        )

        val source = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(source)
                .height(56.dp)
                .clip(ShapePill)
                .background(ZenithPlatinum)
                .clickable(interactionSource = source, indication = null, role = Role.Button) {
                    haptics(ZenithHaptic.Confirm)
                    onConfirm(minutes)
                }
        ) {
            Text(
                stringResource(R.string.goal_setup_confirm),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ZenithBlack
            )
        }
    }
}

@Composable
private fun GoalRing(minutes: Int) {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val fraction by animateFloatAsState(
        targetValue = (minutes / 240f).coerceIn(0.04f, 1f),
        animationSpec = if (reduced) tween(0) else tween(520, easing = ZenithMotion.Emphasized),
        label = "goalRing"
    )
    val label = formatGoal(minutes)
    val description = stringResource(R.string.goal_setup_a11y, label)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(148.dp).semantics { contentDescription = description }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val s = 6.dp.toPx()
            val topLeft = Offset(s / 2, s / 2)
            val arc = Size(size.width - s, size.height - s)
            drawArc(ZenithBorderMid, 0f, 360f, false, topLeft, arc, style = Stroke(s))
            drawArc(ZenithAmber, -90f, 360f * fraction, false, topLeft, arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.headlineMedium, color = ZenithPlatinum)
            Text(stringResource(R.string.goal_setup_per_day), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(1.dp, ZenithBorderMid, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Icon(icon, contentDescription = null, tint = ZenithSilver, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun formatGoal(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> stringResource(R.string.history_duration_m, m)
        m == 0 -> stringResource(R.string.goal_setup_hours, h)
        else -> stringResource(R.string.history_duration_hm, h, m)
    }
}
