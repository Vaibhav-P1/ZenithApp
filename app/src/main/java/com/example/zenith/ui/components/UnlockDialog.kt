package com.example.zenith.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.zenith.R
import com.example.zenith.domain.model.Achievement
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

// The moment an achievement unlocks (Part 5, canvas board "Unlock"): the badge springs in with
// an emerald ring burst and eight sparks. With animations off the badge simply appears.
@Composable
fun UnlockDialog(achievement: Achievement, onDismiss: () -> Unit) {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val haptics = rememberHaptics()
    val badge = remember { Animatable(if (reduced) 1f else 0f) }
    val burst = remember { Animatable(if (reduced) 1f else 0f) }
    val text = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        haptics(ZenithHaptic.Confirm)
        if (!reduced) {
            launch { badge.animateTo(1f, ZenithMotion.springSoft()) }
            launch { burst.animateTo(1f, tween(900, delayMillis = 200, easing = ZenithMotion.Emphasized)) }
            text.animateTo(1f, tween(ZenithMotion.EMPHASIZED, delayMillis = 420, easing = ZenithMotion.Emphasized))
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(ZenithBlack.copy(alpha = 0.88f))
                .padding(horizontal = 32.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                if (!reduced) {
                    Canvas(Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2, size.height / 2)
                        val p = burst.value
                        val fade = (1f - p).coerceIn(0f, 1f)
                        drawCircle(ZenithEmerald.copy(alpha = 0.6f * fade), radius = 56.dp.toPx() * (0.6f + p), center = c, style = Stroke(2.dp.toPx()))
                        drawCircle(ZenithAmber.copy(alpha = 0.5f * fade), radius = 56.dp.toPx() * (0.5f + 0.9f * p), center = c, style = Stroke(1.dp.toPx()))
                        repeat(8) { i ->
                            val angle = Math.toRadians(i * 45.0 - 90.0)
                            val d = 110.dp.toPx() * p
                            drawCircle(
                                (if (i % 2 == 0) ZenithEmerald else ZenithAmber).copy(alpha = fade),
                                radius = 2.dp.toPx(),
                                center = Offset(c.x + d * cos(angle).toFloat(), c.y + d * sin(angle).toFloat())
                            )
                        }
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(112.dp)
                        .graphicsLayer {
                            scaleX = 0.3f + 0.7f * badge.value
                            scaleY = 0.3f + 0.7f * badge.value
                            rotationZ = -25f * (1f - badge.value)
                            alpha = badge.value.coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(ZenithEmerald.copy(alpha = 0.30f), ZenithEmerald.copy(alpha = 0.08f))))
                        .border(1.dp, ZenithEmerald.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = ZenithEmerald, modifier = Modifier.size(48.dp))
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = text.value
                    translationY = (1f - text.value) * 12.dp.toPx()
                }
            ) {
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.unlock_label), style = MaterialTheme.typography.labelMedium, color = ZenithEmerald)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(achievement.titleRes),
                    style = MaterialTheme.typography.headlineLarge,
                    color = ZenithPlatinum,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(achievement.descriptionRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ZenithSilver,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                val source = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(source)
                        .height(52.dp)
                        .clip(ShapePill)
                        .background(ZenithPlatinum)
                        .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onDismiss)
                ) {
                    Text(
                        stringResource(R.string.unlock_ok),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ZenithBlack
                    )
                }
            }
        }
    }
}
