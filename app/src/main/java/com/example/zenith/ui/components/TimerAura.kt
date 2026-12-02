package com.example.zenith.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ZenithGlowCore
import kotlin.math.cos
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// TimerAura — The living aura around the Zenith timer
//
// Three layered effects drawn on a single Canvas:
//
//   Layer 1 — Breathing ring
//     A thin arc that slowly pulses in scale (0.97x → 1.0x).
//     Feels like the timer is alive and breathing.
//
//   Layer 2 — Orbiting particles
//     8 small circles orbiting at varying radii and speeds.
//     Each has its own phase offset so they never look in sync.
//     Drawn using sin/cos to compute circular positions.
//
//   Layer 3 — Shimmer dots
//     24 tiny fixed-angle dots at a larger radius.
//     Their opacity flickers independently — scattered starlight effect.
//
// What you'll learn here:
//   • InfiniteTransition — drives continuous animations without a coroutine
//   • animateFloat — a single float value animated over time
//   • Canvas composable — raw drawing surface in Compose
//   • drawCircle / drawArc — the two main drawing primitives used here
//   • sin() / cos() — converts an angle into x,y coordinates on a circle
//   • Phase offsets — making N things look independent with 1 animation clock
// ─────────────────────────────────────────────────────────────────────────────

// ── Public API ────────────────────────────────────────────────────────────────

// TimerState drives how the aura looks.
// The Home screen passes one of these down to TimerAura.
enum class TimerState {
    IDLE,       // not started — aura is dim and slow
    RUNNING,    // actively recording — aura is bright and alive
    PAUSED      // paused — aura slows and dims, like holding breath
}

@Composable
fun TimerAura(
    modifier: Modifier = Modifier,
    timerState: TimerState = TimerState.IDLE,
    size: Dp = 280.dp                       // total canvas size
) {

    // ── Infinite animation clock ──────────────────────────────────────────
    // InfiniteTransition runs forever — it doesn't need to be triggered.
    // Think of it as a shared clock that drives all our animation values.
    val infiniteTransition = rememberInfiniteTransition(label = "aura")

    // ── Layer 1: Breathing ring scale ────────────────────────────────────
    // animateFloat goes from 0.97 → 1.0 → 0.97 repeatedly.
    // EaseInOutSine makes the pulse feel organic, not mechanical.
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue  = 1.00f,
        animationSpec = infiniteRepeatable(
            animation  = tween(durationMillis = 3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )

    // ── Layer 1: Breathing ring alpha ────────────────────────────────────
    // Ring fades between dim and bright in sync with the scale pulse.
    val breathAlpha by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue  = when (timerState) {
            TimerState.RUNNING -> 0.35f   // bright when recording
            TimerState.PAUSED  -> 0.15f   // dimmer when paused
            TimerState.IDLE    -> 0.12f   // barely visible at rest
        },
        animationSpec = infiniteRepeatable(
            animation  = tween(durationMillis = 3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathAlpha"
    )

    // ── Layer 2: Orbit angle ─────────────────────────────────────────────
    // This goes from 0 → 2π (a full circle in radians) continuously.
    // Each particle uses this + its own phase offset to get its position.
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue  = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (timerState) {
                    TimerState.RUNNING -> 8000    // faster when recording
                    TimerState.PAUSED  -> 16000   // slow drift when paused
                    TimerState.IDLE    -> 12000   // gentle idle
                },
                easing = LinearEasing             // constant speed orbit
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    // ── Layer 3: Shimmer flicker ─────────────────────────────────────────
    // A single 0→1 value. Each shimmer dot reads this + its own phase
    // offset and applies sin() to get an independent flicker.
    val shimmerTick by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue  = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation  = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTick"
    )

    // ── Particle + shimmer definitions ───────────────────────────────────
    // Defined once with remember so they aren't recreated every frame.
    // Each particle has: phaseOffset, orbitRadius, dotSize, baseAlpha

    val orbitParticles = remember { buildOrbitParticles() }
    val shimmerDots    = remember { buildShimmerDots() }

    // "Remove animations" on: the particles and shimmer hold still (a static ring of light).
    val still = LocalMotionPolicy.current == MotionPolicy.Reduced
    val orbit = if (still) 0f else orbitAngle
    val shimmer = if (still) (Math.PI / 2).toFloat() else shimmerTick

    // ── Canvas ───────────────────────────────────────────────────────────
    // The Canvas composable gives us a DrawScope — a drawing surface.
    // Everything inside is GPU-accelerated. Redraws every animation frame.

    Canvas(modifier = modifier.size(size)) {

        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseRadius = this.size.minDimension / 2f   // half of canvas size

        // ── Draw Layer 1: Breathing ring (Disabled to remove big outer circle) ───
        // drawBreathingRing(center, baseRadius * breathScale, breathAlpha)

        // ── Draw Layer 2: Orbiting particles ─────────────────────────────
        orbitParticles.forEach { particle ->
            drawOrbitParticle(
                center      = center,
                particle    = particle,
                orbitAngle  = orbit,
                timerState  = timerState
            )
        }

        // ── Draw Layer 3: Shimmer dots ────────────────────────────────────
        shimmerDots.forEach { dot ->
            drawShimmerDot(
                center      = center,
                dot         = dot,
                shimmerTick = shimmer,
                timerState  = timerState,
                baseRadius  = baseRadius
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DRAWING FUNCTIONS
// Broken into small private functions — each does one job.
// This keeps the Canvas block readable and each effect easy to tweak.
// ─────────────────────────────────────────────────────────────────────────────

// Layer 1 — thin arc that pulses in scale
private fun DrawScope.drawBreathingRing(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    drawCircle(
        color  = ZenithGlowCore,
        radius = radius,
        center = center,
        alpha  = alpha,
        style  = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.5.dp.toPx()     // thin — premium watch-face feel
        )
    )
}

// Layer 2 — one orbiting particle
private fun DrawScope.drawOrbitParticle(
    center: Offset,
    particle: OrbitParticle,
    orbitAngle: Float,
    timerState: TimerState
) {
    // angle for THIS particle = shared orbit angle + its unique phase offset
    // This is why particles look independent even though one clock drives all
    val angle = orbitAngle * particle.speedMultiplier + particle.phaseOffset

    // sin/cos converts angle (radians) → x,y position on a circle
    // This is the core math for anything circular in Compose:
    //   x = centerX + radius * cos(angle)
    //   y = centerY + radius * sin(angle)
    val x = center.x + particle.orbitRadius * cos(angle).toFloat()
    val y = center.y + particle.orbitRadius * sin(angle).toFloat()

    // Alpha depends on timer state — brighter when running
    val alpha = when (timerState) {
        TimerState.RUNNING -> particle.baseAlpha
        TimerState.PAUSED  -> particle.baseAlpha * 0.4f
        TimerState.IDLE    -> particle.baseAlpha * 0.25f
    }

    drawCircle(
        color  = ZenithGlowCore,
        radius = particle.dotSize,
        center = Offset(x, y),
        alpha  = alpha
    )

    // Soft outer glow — a larger, very faint circle behind the particle
    drawCircle(
        color  = ZenithGlowCore,
        radius = particle.dotSize * 3f,
        center = Offset(x, y),
        alpha  = alpha * 0.15f
    )
}

// Layer 3 — one shimmer dot (fixed angle, flickering opacity)
private fun DrawScope.drawShimmerDot(
    center: Offset,
    dot: ShimmerDot,
    shimmerTick: Float,
    timerState: TimerState,
    baseRadius: Float
) {
    if (timerState == TimerState.IDLE) return  // shimmer only shows when active

    // sin() maps the shared tick + dot's phase → a smooth 0..1 flicker
    // Each dot has a unique phaseOffset so they all flicker out of sync
    val flicker = (sin(shimmerTick + dot.phaseOffset).toFloat() + 1f) / 2f

    val alpha = when (timerState) {
        TimerState.RUNNING -> flicker * dot.maxAlpha
        TimerState.PAUSED  -> flicker * dot.maxAlpha * 0.3f
        TimerState.IDLE    -> 0f
    }

    val x = center.x + (baseRadius * dot.radiusRatio) * cos(dot.angle).toFloat()
    val y = center.y + (baseRadius * dot.radiusRatio) * sin(dot.angle).toFloat()

    drawCircle(
        color  = ZenithGlowCore,
        radius = dot.size,
        center = Offset(x, y),
        alpha  = alpha
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// DATA MODELS
// Simple data classes describing each particle/dot.
// Built once in remember { } — never recreated during animation.
// ─────────────────────────────────────────────────────────────────────────────

private data class OrbitParticle(
    val phaseOffset: Float,      // radians — starting angle on the circle
    val orbitRadius: Float,      // px — how far from center
    val dotSize: Float,          // px — particle radius
    val baseAlpha: Float,        // 0..1 — max opacity when RUNNING
    val speedMultiplier: Float   // how fast vs the shared orbit clock
)

private data class ShimmerDot(
    val angle: Float,            // fixed angle in radians
    val radiusRatio: Float,      // fraction of baseRadius — how far out
    val size: Float,             // px — dot radius
    val phaseOffset: Float,      // flicker phase offset
    val maxAlpha: Float          // max opacity
)

// ─────────────────────────────────────────────────────────────────────────────
// BUILDERS
// Generate the particle/dot lists with varied properties.
// Using explicit values (not random) so the aura looks the same every launch.
// ─────────────────────────────────────────────────────────────────────────────

private fun buildOrbitParticles(): List<OrbitParticle> {
    // 8 particles — varied phase, radius, size, speed
    // Inner ring (closer) moves faster; outer ring slower
    return listOf(
        OrbitParticle(phaseOffset = 0.00f,                       orbitRadius = 135f, dotSize = 3.0f, baseAlpha = 0.65f, speedMultiplier = 1.0f),
        OrbitParticle(phaseOffset = (Math.PI * 0.75).toFloat(),  orbitRadius = 142f, dotSize = 2.2f, baseAlpha = 0.50f, speedMultiplier = 0.8f),
        OrbitParticle(phaseOffset = (Math.PI * 1.50).toFloat(),  orbitRadius = 128f, dotSize = 3.5f, baseAlpha = 0.70f, speedMultiplier = 1.2f),
        OrbitParticle(phaseOffset = (Math.PI * 0.25).toFloat(),  orbitRadius = 148f, dotSize = 2.0f, baseAlpha = 0.45f, speedMultiplier = 0.9f),
        OrbitParticle(phaseOffset = (Math.PI * 1.10).toFloat(),  orbitRadius = 125f, dotSize = 2.5f, baseAlpha = 0.60f, speedMultiplier = 1.1f),
        OrbitParticle(phaseOffset = (Math.PI * 1.80).toFloat(),  orbitRadius = 138f, dotSize = 2.0f, baseAlpha = 0.40f, speedMultiplier = 0.7f),
        OrbitParticle(phaseOffset = (Math.PI * 0.50).toFloat(),  orbitRadius = 144f, dotSize = 2.8f, baseAlpha = 0.55f, speedMultiplier = 1.3f),
        OrbitParticle(phaseOffset = (Math.PI * 1.30).toFloat(),  orbitRadius = 130f, dotSize = 2.2f, baseAlpha = 0.50f, speedMultiplier = 0.95f),
    )
}

private fun buildShimmerDots(): List<ShimmerDot> {
    // 24 shimmer dots spread across the full circle at larger radius
    // radiusRatio > 1.0 means they sit outside the breathing ring
    val count = 24
    return List(count) { i ->
        val angle = (2 * Math.PI * i / count).toFloat()
        ShimmerDot(
            angle        = angle,
            radiusRatio  = 1.05f + (i % 4) * 0.04f,   // slight variation in distance
            size         = if (i % 3 == 0) 1.5f else 1.0f,
            phaseOffset  = (2 * Math.PI * i / count).toFloat(),
            maxAlpha     = if (i % 5 == 0) 0.7f else 0.4f
        )
    }
}