package com.example.zenith.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.zenith.R
import com.example.zenith.ui.components.pressScale
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics
import com.example.zenith.viewmodel.OnboardingViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────────────────────
// Onboarding — shown once per install, before sign-in (Part 5, canvas board "Main").
// A welcome page, then a four-page tour: the timer, progress, motivation, notifications.
// Finishing or skipping marks it seen; MainActivity then shows the Login screen.
// ─────────────────────────────────────────────────────────────────────────────

private const val TOUR_PAGES = 4

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    var touring by rememberSaveable { mutableStateOf(false) }
    val finish = {
        viewModel.finish()
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (touring) {
            Tour(
                onBackToWelcome = { touring = false },
                onSkip = finish,
                onNotificationAnswered = {
                    viewModel.onNotificationResult()
                    finish()
                }
            )
        } else {
            Welcome(onTour = { touring = true }, onHaveAccount = finish)
        }
    }
}

// ── Welcome ──────────────────────────────────────────────────────────────────

@Composable
private fun Welcome(onTour: () -> Unit, onHaveAccount: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AmberBackdrop()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.ic_zenith_logo_white),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.width(250.dp).riseIn(1)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.login_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ZenithSilver,
                    modifier = Modifier.riseIn(2)
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = ZenithSpacing.gutter).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.onboarding_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().riseIn(3)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).riseIn(4)
            ) {
                FeatureTile(Icons.Rounded.Timer, R.string.onboarding_tile_timer, Modifier.weight(1f))
                FeatureTile(Icons.Rounded.BarChart, R.string.onboarding_tile_stats, Modifier.weight(1f))
                FeatureTile(Icons.Rounded.TrackChanges, R.string.onboarding_tile_goals, Modifier.weight(1f))
                FeatureTile(Icons.Rounded.EmojiEvents, R.string.onboarding_tile_ranks, Modifier.weight(1f))
            }
            PrimaryPill(
                text = stringResource(R.string.onboarding_tour),
                onClick = onTour,
                modifier = Modifier.fillMaxWidth().riseIn(5)
            )
            QuietButton(
                text = stringResource(R.string.onboarding_have_account),
                onClick = onHaveAccount,
                modifier = Modifier.fillMaxWidth().riseIn(6)
            )
        }
    }
}

@Composable
private fun FeatureTile(icon: ImageVector, label: Int, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(ShapeMedium)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ZenithAmber, modifier = Modifier.size(20.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = ZenithPlatinum)
    }
}

// ── Tour ─────────────────────────────────────────────────────────────────────

@Composable
private fun Tour(
    onBackToWelcome: () -> Unit,
    onSkip: () -> Unit,
    onNotificationAnswered: () -> Unit
) {
    val pager = rememberPagerState { TOUR_PAGES }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val back = {
        if (pager.currentPage == 0) onBackToWelcome()
        else scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    BackHandler { back() }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onNotificationAnswered() }
    val allow = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onNotificationAnswered()
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Top bar: back, "N of 4", skip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZenithSpacing.gutter, vertical = 8.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = stringResource(R.string.onboarding_back),
                onClick = { back() }
            )
            Text(
                stringResource(R.string.onboarding_counter, pager.currentPage + 1, TOUR_PAGES),
                style = MaterialTheme.typography.labelLarge,
                color = ZenithMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            QuietButton(text = stringResource(R.string.onboarding_skip), onClick = onSkip)
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val active = pager.currentPage == page
            when (page) {
                0 -> TourPage(
                    label = R.string.onboarding_p1_label, title = R.string.onboarding_p1_title,
                    bullets = listOf(
                        R.string.onboarding_p1_b1_lead to R.string.onboarding_p1_b1,
                        R.string.onboarding_p1_b2_lead to R.string.onboarding_p1_b2,
                        R.string.onboarding_p1_b3_lead to R.string.onboarding_p1_b3
                    ),
                    active = active
                ) { TimerArt(active) }
                1 -> TourPage(
                    label = R.string.onboarding_p2_label, title = R.string.onboarding_p2_title,
                    bullets = listOf(
                        R.string.onboarding_p2_b1_lead to R.string.onboarding_p2_b1,
                        R.string.onboarding_p2_b2_lead to R.string.onboarding_p2_b2,
                        R.string.onboarding_p2_b3_lead to R.string.onboarding_p2_b3
                    ),
                    active = active
                ) { ProgressArt(active) }
                2 -> TourPage(
                    label = R.string.onboarding_p3_label, title = R.string.onboarding_p3_title,
                    bullets = listOf(
                        R.string.onboarding_p3_b1_lead to R.string.onboarding_p3_b1,
                        R.string.onboarding_p3_b2_lead to R.string.onboarding_p3_b2,
                        R.string.onboarding_p3_b3_lead to R.string.onboarding_p3_b3
                    ),
                    active = active,
                    footer = { PrivacyNote(Modifier.riseIn(6, active)) }
                ) { MotivationArt(active) }
                else -> TourPage(
                    label = R.string.onboarding_p4_label, title = R.string.onboarding_p4_title,
                    body = R.string.onboarding_p4_body,
                    active = active
                ) { NotificationArt(active) }
            }
        }

        // Bottom bar: dots, then Next (or Not now / Allow on the last page)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZenithSpacing.gutter, vertical = 24.dp)
        ) {
            PageDots(current = pager.currentPage, count = TOUR_PAGES, modifier = Modifier.weight(1f))
            if (pager.currentPage == TOUR_PAGES - 1) {
                QuietButton(text = stringResource(R.string.onboarding_not_now), onClick = onNotificationAnswered)
                Spacer(Modifier.width(8.dp))
                PrimaryPill(text = stringResource(R.string.onboarding_allow), onClick = allow)
            } else {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    label = stringResource(R.string.onboarding_next),
                    filled = true,
                    onClick = {
                        haptics(ZenithHaptic.Tick)
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    }
                )
            }
        }
    }
}

@Composable
private fun TourPage(
    label: Int,
    title: Int,
    active: Boolean,
    bullets: List<Pair<Int, Int>> = emptyList(),
    body: Int? = null,
    footer: @Composable () -> Unit = {},
    art: @Composable () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = ZenithSpacing.gutter)) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { art() }
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = ZenithAmber,
            modifier = Modifier.riseIn(1, active)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(title),
            style = MaterialTheme.typography.headlineMedium,
            color = ZenithPlatinum,
            modifier = Modifier.riseIn(2, active)
        )
        Spacer(Modifier.height(16.dp))
        body?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver,
                modifier = Modifier.riseIn(3, active)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            bullets.forEachIndexed { i, (lead, text) ->
                Bullet(lead, text, Modifier.riseIn(3 + i, active))
            }
        }
        Spacer(Modifier.height(14.dp))
        footer()
    }
}

@Composable
private fun Bullet(lead: Int, text: Int, modifier: Modifier) {
    val leadText = stringResource(lead)
    val rest = stringResource(text)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier) {
        Icon(
            Icons.Rounded.Check, contentDescription = null, tint = ZenithEmerald,
            modifier = Modifier.padding(top = 1.dp).size(20.dp)
        )
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = ZenithPlatinum, fontWeight = FontWeight.SemiBold)) { append(leadText) }
                append(" ")
                append(rest)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ZenithSilver
        )
    }
}

@Composable
private fun PrivacyNote(modifier: Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeSmall)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeSmall)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = ZenithSilver, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.onboarding_p3_privacy), style = MaterialTheme.typography.bodySmall, color = ZenithSilver)
    }
}

// ── Page art (decorative; drawn in code, no images) ─────────────────────────

@Composable
private fun TimerArt(active: Boolean) {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            sweep.snapTo(if (reduced) 0.73f else 0f)
            sweep.animateTo(0.73f, tween(1400, delayMillis = 200, easing = ZenithMotion.Emphasized))
        }
    }
    var seconds by remember { mutableIntStateOf(1458) }
    LaunchedEffect(Unit) {
        while (true) { delay(1000); seconds++ }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 2.5.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.07f), radius = size.minDimension / 2 - stroke, style = Stroke(2.dp.toPx()))
                drawArc(
                    ZenithAmber, -90f, 360f * sweep.value, false,
                    topLeft = Offset(stroke, stroke),
                    size = androidx.compose.ui.geometry.Size(size.width - 2 * stroke, size.height - 2 * stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "%02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60),
                    style = ZenithTimerTextStyle.copy(fontSize = ZenithTimerTextStyle.fontSize * 0.24f, lineHeight = ZenithTimerTextStyle.fontSize * 0.3f),
                    color = ZenithPlatinum
                )
                Text(
                    stringResource(R.string.onboarding_sample_subject),
                    style = MaterialTheme.typography.labelLarge,
                    color = ZenithBlack,
                    modifier = Modifier.clip(ShapePill).background(ZenithPlatinum).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val tilt = if (reduced) 0f else {
                val t = rememberInfiniteTransition(label = "tilt")
                t.animateFloat(
                    initialValue = 0f, targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        keyframes {
                            durationMillis = 2600
                            0f at 650; -90f at 1170; -90f at 2080; 0f at 2600
                        }
                    ),
                    label = "tiltAngle"
                ).value
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .rotate(tilt)
                    .size(width = 44.dp, height = 80.dp)
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            ) {
                Text(
                    "25:14",
                    style = ZenithTimerTextStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize, lineHeight = MaterialTheme.typography.bodySmall.lineHeight),
                    color = ZenithPlatinum,
                    maxLines = 1,
                    softWrap = false,
                    // measured as if the phone were already sideways, so the digits never wrap
                    modifier = Modifier.wrapContentSize(unbounded = true).rotate(90f)
                )
            }
            Text(stringResource(R.string.onboarding_focus_caption), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
    }
}

@Composable
private fun ProgressArt(active: Boolean) {
    val week = listOf(72, 48, 95, 64, 30, 110, 58)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            grow.snapTo(0f)
            grow.animateTo(1f, tween(ZenithMotion.DATA + 300, easing = LinearEasing))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ZenithSurface)
                .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.onboarding_p2_week), style = MaterialTheme.typography.labelMedium, color = ZenithMuted, modifier = Modifier.weight(1f))
                Text("7h 57m", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light), color = ZenithPlatinum)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(96.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val goalY = size.height * (1f - 60f / 115f)
                    drawLine(
                        ZenithAmber.copy(alpha = 0.55f), Offset(0f, goalY), Offset(size.width, goalY),
                        strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxSize()) {
                    week.forEachIndexed { i, minutes ->
                        // Each bar starts 50 ms after the previous one (stagger inside one 1 s timeline).
                        val start = i * 0.05f
                        val local = ((grow.value - start) / 0.7f).coerceIn(0f, 1f)
                        val eased = ZenithMotion.Emphasized.transform(local)
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(minutes / 115f * eased)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (minutes >= 60) ZenithPlatinum else ZenithPlatinum.copy(alpha = 0.35f))
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallCard(Modifier.weight(1f)) {
                Canvas(Modifier.size(28.dp)) {
                    val s = 3.5.dp.toPx()
                    drawCircle(ZenithBorderMid, radius = size.minDimension / 2 - s / 2, style = Stroke(s))
                    drawArc(ZenithAmber, -90f, 360f * 0.8f * grow.value.coerceAtMost(1f), false,
                        topLeft = Offset(s / 2, s / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - s, size.height - s),
                        style = Stroke(s, cap = StrokeCap.Round))
                }
                Text(stringResource(R.string.onboarding_p2_goal_sample), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
            }
            SmallCard(Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null, tint = ZenithSilver, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.onboarding_p2_note_sample), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
            }
        }
    }
}

@Composable
private fun SmallCard(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .clip(ShapeMedium)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(12.dp),
        content = content
    )
}

@Composable
private fun MotivationArt(active: Boolean) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            fill.snapTo(0f)
            fill.animateTo(1f, tween(1000, delayMillis = 300, easing = ZenithMotion.Emphasized))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .riseIn(0, active)
                .clip(RoundedCornerShape(20.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.achievements_level_label, 3, 6), style = MaterialTheme.typography.labelMedium, color = ZenithAmber)
                Text(stringResource(R.string.achievements_level_3), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light), color = ZenithPlatinum)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(ShapePill).background(ZenithBorderMid)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(0.7f * fill.value).clip(ShapePill).background(ZenithAmber))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = ZenithAmber, modifier = Modifier.size(22.dp))
                Text(stringResource(R.string.onboarding_p3_streak), style = MaterialTheme.typography.titleSmall, color = ZenithAmber)
            }
        }
        listOf(Triple("1", "Aarav", "6h 12m"), Triple("2", "Meera", "5h 40m"), Triple("3", null, "5h 02m"))
            .forEachIndexed { i, (rank, name, time) ->
                val you = name == null
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .slideInFromRight(i + 1, active)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (you) ZenithSurfaceVar else ZenithSurface)
                        .border(1.dp, if (you) ZenithAmber.copy(alpha = 0.45f) else ZenithBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp)
                ) {
                    Text(rank, style = MaterialTheme.typography.labelLarge, color = if (you) ZenithAmber else ZenithMuted)
                    Text(name ?: stringResource(R.string.onboarding_p3_you), style = MaterialTheme.typography.titleSmall, color = ZenithPlatinum, modifier = Modifier.weight(1f))
                    Text(time, style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
                }
            }
    }
}

@Composable
private fun NotificationArt(active: Boolean) {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val drop = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            drop.snapTo(if (reduced) 1f else 0f)
            delay(250)
            drop.animateTo(1f, ZenithMotion.springSoft())
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = drop.value.coerceIn(0f, 1f)
                translationY = (1f - drop.value) * -40.dp.toPx()
            }
            .clip(ShapeLarge)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderMid, ShapeLarge)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(ZenithPlatinum), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_notification), contentDescription = null, tint = ZenithBlack, modifier = Modifier.size(12.dp))
            }
            Text(stringResource(R.string.onboarding_p4_now), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                stringResource(R.string.notif_title_running, stringResource(R.string.onboarding_sample_subject)),
                style = MaterialTheme.typography.titleSmall, color = ZenithPlatinum, modifier = Modifier.weight(1f)
            )
            Text("00:24:18", style = ZenithTimerTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize, lineHeight = MaterialTheme.typography.titleSmall.lineHeight), color = ZenithPlatinum)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FakeAction(stringResource(R.string.notif_action_pause), ZenithSilver, ZenithBorderMid, Modifier.weight(1f))
            FakeAction(stringResource(R.string.notif_action_stop), ZenithRose, ZenithRose.copy(alpha = 0.55f), Modifier.weight(1f))
        }
    }
}

@Composable
private fun FakeAction(text: String, color: Color, border: Color, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.height(36.dp).border(1.dp, border, ShapePill)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

// ── Shared bits ──────────────────────────────────────────────────────────────

// Soft amber glow and two hairline rings, as on Login; it breathes unless animations are off.
@Composable
private fun AmberBackdrop() {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val breath = if (reduced) 1f else rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0.75f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100), RepeatMode.Reverse),
        label = "breathValue"
    ).value
    Canvas(Modifier.size(420.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f * (0.94f + 0.06f * breath)
        drawCircle(
            brush = Brush.radialGradient(
                0f to ZenithAmber.copy(alpha = 0.16f * breath),
                0.38f to ZenithAmber.copy(alpha = 0.05f),
                0.68f to Color.Transparent,
                center = c, radius = r
            ),
            radius = r, center = c
        )
        drawCircle(Color.White.copy(alpha = 0.06f), radius = 150.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.09f), radius = 110.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun PageDots(current: Int, count: Int, modifier: Modifier) {
    val description = stringResource(R.string.onboarding_page_a11y, current + 1, count)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.semantics { contentDescription = description }
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 24.dp else 6.dp, tween(ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized), label = "dot")
            Box(
                Modifier
                    .size(width = width, height = 6.dp)
                    .clip(ShapePill)
                    .background(if (i == current) ZenithPlatinum else Color.White.copy(alpha = 0.25f))
            )
        }
    }
}

@Composable
private fun PrimaryPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(source)
            .height(56.dp)
            .clip(ShapePill)
            .background(ZenithPlatinum)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = ZenithBlack)
    }
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(ShapePill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ZenithSilver)
    }
}

@Composable
private fun CircleIconButton(icon: ImageVector, label: String, onClick: () -> Unit, filled: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    val size: Dp = if (filled) 56.dp else 48.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pressScale(source)
            .size(size)
            .clip(CircleShape)
            .then(if (filled) Modifier.background(ZenithPlatinum) else Modifier.border(1.dp, ZenithBorderMid, CircleShape))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) ZenithBlack else ZenithSilver, modifier = Modifier.size(22.dp))
    }
}

// Content rises 16 dp and fades in, 80 ms after the item before it; replays when a page becomes current.
// With "Remove animations" on it only fades.
@Composable
private fun Modifier.riseIn(order: Int, active: Boolean = true): Modifier {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            progress.snapTo(0f)
            delay(order * 80L)
            progress.animateTo(1f, tween(ZenithMotion.ENTER, easing = ZenithMotion.Emphasized))
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = if (reduced) 0f else (1f - progress.value) * 16.dp.toPx()
    }
}

// Leaderboard rows on page 3 slide in from the right, 90 ms apart.
@Composable
private fun Modifier.slideInFromRight(order: Int, active: Boolean): Modifier {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            progress.snapTo(0f)
            delay(120L + order * 90L)
            progress.animateTo(1f, tween(ZenithMotion.ENTER - 40, easing = ZenithMotion.Emphasized))
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationX = if (reduced) 0f else (1f - progress.value) * 28.dp.toPx()
    }
}
