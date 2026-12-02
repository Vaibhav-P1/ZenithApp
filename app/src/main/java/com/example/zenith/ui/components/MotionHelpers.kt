package com.example.zenith.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ZenithMotion

/** A number that counts up from 0 on first show and glides to new values (700 ms). */
@Composable
fun animatedCount(target: Int): Int {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val value = remember { Animatable(if (reduced) target.toFloat() else 0f) }
    LaunchedEffect(target) {
        if (reduced) value.snapTo(target.toFloat())
        else value.animateTo(target.toFloat(), tween(ZenithMotion.DATA, easing = ZenithMotion.Emphasized))
    }
    return value.value.toInt()
}

/** A 0..1 bar fill that grows from empty on first show (800 ms), [order] staggers it by 80 ms. */
@Composable
fun animatedFill(target: Float, order: Int = 0): Float {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val value = remember { Animatable(if (reduced) target else 0f) }
    LaunchedEffect(target) {
        if (reduced) value.snapTo(target)
        else value.animateTo(target, tween(800, delayMillis = 200 + order * 80, easing = ZenithMotion.Emphasized))
    }
    return value.value
}
