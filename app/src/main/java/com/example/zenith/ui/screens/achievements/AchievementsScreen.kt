package com.example.zenith.ui.screens.achievements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.domain.achievements.AchievementLevel
import com.example.zenith.domain.achievements.AchievementSummary
import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AchievementsViewModel

// ─────────────────────────────────────────────────────────────────────────────
// AchievementsScreen — a level card, "next up", then one expandable card per category.
// Opening a card shows its badges; tapping a badge shows what it needs. The wrapper reads the
// view model; AchievementsContent is stateless so it can be shown with fake data.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AchievementsScreen(
    onBack: () -> Unit,
    viewModel: AchievementsViewModel = hiltViewModel()
) {
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    AchievementsContent(achievements = achievements, onBack = onBack)
}

@Composable
fun AchievementsContent(
    achievements: List<Achievement>,
    onBack: () -> Unit
) {
    // null = "not chosen yet": the card of the next-up achievement starts open with it selected.
    // An empty openKey means every card is closed.
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }

    val unlocked = achievements.count { it.isUnlocked }
    val nextUp = AchievementSummary.nextUp(achievements)
    val open = openKey ?: nextUp?.category?.name.orEmpty()
    val picked = pickedId ?: nextUp?.id

    Box(
        modifier = Modifier.fillMaxSize().background(ZenithBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZenithSpacing.gutter)
                .padding(top = 4.dp, bottom = 120.dp),   // bottom clears the floating nav
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TitleBar(onBack)

            if (achievements.isNotEmpty()) {
                LevelCard(unlocked = unlocked, total = achievements.size)

                nextUp?.let { next ->
                    NextUpCard(next, onClick = {
                        openKey = next.category.name
                        pickedId = next.id
                    })
                }

                AchievementCategory.entries.forEach { category ->
                    val items = achievements.filter { it.category == category }
                    if (items.isEmpty()) return@forEach
                    CategoryCard(
                        category = category,
                        items = items,
                        expanded = open == category.name,
                        pickedId = picked,
                        onToggle = {
                            if (open == category.name) {
                                openKey = ""
                            } else {
                                openKey = category.name
                                pickedId = AchievementSummary.firstToShow(items)?.id
                            }
                        },
                        onPick = { pickedId = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleBar(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = ZenithSpacing.minTouchTarget)) {
        IconButton(onClick = onBack, modifier = Modifier.offset(x = (-8).dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.achievements_back),
                tint = ZenithPlatinum
            )
        }
        Spacer(Modifier.width((-4).dp))
        Text(
            text = stringResource(R.string.achievements_title),
            style = MaterialTheme.typography.headlineMedium,
            color = ZenithPlatinum
        )
    }
}

// ── Level card ───────────────────────────────────────────────────────────────

@Composable
private fun LevelCard(unlocked: Int, total: Int) {
    val level = AchievementLevel.of(unlocked)
    val summary = stringResource(R.string.achievements_summary_description, unlocked, total)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeLarge)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapeLarge)
            .padding(20.dp)
    ) {
        ProgressRing(
            progress = unlocked.toFloat() / total,
            size = 120.dp,
            stroke = 8.dp,
            color = ZenithPlatinum,
            modifier = Modifier.semantics { contentDescription = summary }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics {}) {
                Text(unlocked.toString(), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraLight), color = ZenithPlatinum)
                Text(stringResource(R.string.achievements_of, total), style = MaterialTheme.typography.bodySmall, color = ZenithSilver)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.achievements_level_label, level.level, AchievementLevel.COUNT),
                style = MaterialTheme.typography.labelMedium,
                color = ZenithMuted
            )
            Text(
                text = stringResource(levelNameRes(level.level)),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraLight),
                color = ZenithPlatinum
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.clearAndSetSemantics {}) {
                repeat(AchievementLevel.COUNT) { index ->
                    Box(
                        Modifier
                            .width(22.dp)
                            .height(5.dp)
                            .clip(ShapePill)
                            .background(if (index < level.level) ZenithPlatinum else Color(0x1FFFFFFF))
                    )
                }
            }
            val nextAt = level.nextAt
            Text(
                text = if (nextAt == null) stringResource(R.string.achievements_level_max)
                else {
                    val more = level.moreToNext(unlocked)
                    pluralStringResource(R.plurals.achievements_level_hint, more, more, stringResource(levelNameRes(level.level + 1)))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver
            )
        }
    }
}

// ── Next up ──────────────────────────────────────────────────────────────────

@Composable
private fun NextUpCard(achievement: Achievement, onClick: () -> Unit) {
    val title = stringResource(achievement.titleRes)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeLarge)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithAmber.copy(alpha = 0.45f), ShapeLarge)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.achievements_next_up), style = MaterialTheme.typography.labelMedium, color = ZenithAmber)
            Text(achievement.toGoText(), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = ZenithPlatinum, modifier = Modifier.weight(1f))
            Text(
                "${percent(achievement)}%",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraLight),
                color = ZenithPlatinum
            )
        }
        ProgressBar(achievement.progress, ZenithAmber, height = 6.dp)
    }
}

// ── Category card ────────────────────────────────────────────────────────────

@Composable
private fun CategoryCard(
    category: AchievementCategory,
    items: List<Achievement>,
    expanded: Boolean,
    pickedId: String?,
    onToggle: () -> Unit,
    onPick: (String) -> Unit
) {
    val done = items.count { it.isUnlocked }
    val state = stringResource(if (expanded) R.string.achievements_state_expanded else R.string.achievements_state_collapsed)
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeLarge)
            .background(ZenithSurface)
            .border(1.dp, if (expanded) Color(0x33FFFFFF) else ZenithBorderSubtle, ShapeLarge)
            .animateContentSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 80.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = state }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            ProgressRing(
                progress = done.toFloat() / items.size,
                size = 52.dp,
                stroke = 4.dp,
                color = if (category == AchievementCategory.STREAK) ZenithAmber else ZenithPlatinum
            ) {
                Icon(category.icon(), contentDescription = null, tint = ZenithPlatinum, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(stringResource(category.titleRes()), style = MaterialTheme.typography.titleMedium, color = ZenithPlatinum)
                Text(
                    stringResource(R.string.achievements_card_summary, done, items.size, stringResource(category.blurbRes())),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZenithSilver
                )
            }
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = ZenithMuted,
                modifier = Modifier.size(22.dp).rotate(chevron)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(ZenithBorderSubtle))
                items.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { item ->
                            Badge(item, selected = item.id == pickedId, onClick = { onPick(item.id) }, modifier = Modifier.weight(1f))
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                items.firstOrNull { it.id == pickedId }?.let { Detail(it) }
            }
        }
    }
}

// ── Badge: ring that fills with progress, icon, state chip, short label ──────

@Composable
private fun Badge(achievement: Achievement, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val done = achievement.isUnlocked
    val title = stringResource(achievement.titleRes)
    val description = if (done) stringResource(R.string.achievements_badge_unlocked, title)
    else stringResource(R.string.achievements_badge_locked, title, percent(achievement))
    val cell = ShapeMedium

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(cell)
            .background(if (selected) Color(0x0FFFFFFF) else Color.Transparent)
            .border(1.dp, if (selected) Color(0x59FFFFFF) else Color.Transparent, cell)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description; this.selected = selected }
            .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 8.dp)
    ) {
        Box(modifier = Modifier.size(60.dp)) {
            ProgressRing(
                progress = if (done) 1f else achievement.progress,
                size = 60.dp,
                stroke = 2.5.dp,
                color = if (done) ZenithEmerald else ZenithSilver,
                fill = if (done) ZenithEmeraldDim else ZenithSurfaceVar
            ) {
                Icon(
                    achievement.category.icon(),
                    contentDescription = null,
                    tint = if (done) ZenithEmerald else ZenithMuted,
                    modifier = Modifier.size(24.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (done) ZenithEmerald else ZenithSurfaceVar)
                    .border(2.dp, ZenithSurface, CircleShape)
            ) {
                Icon(
                    if (done) Icons.Rounded.Check else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (done) ZenithBlack else ZenithSilver,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Text(
            text = stringResource(achievement.shortRes),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = ZenithPlatinum,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

// ── Detail of the picked badge ───────────────────────────────────────────────

@Composable
private fun Detail(achievement: Achievement) {
    val done = achievement.isUnlocked
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeMedium)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(achievement.titleRes), style = MaterialTheme.typography.titleMedium, color = ZenithPlatinum, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(if (done) R.string.achievements_unlocked else R.string.achievements_locked).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = if (done) ZenithEmerald else ZenithSilver
            )
        }
        Text(stringResource(achievement.descriptionRes), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
        if (!done) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProgressBar(achievement.progress, ZenithPlatinum, height = 6.dp, modifier = Modifier.weight(1f))
                Text("${percent(achievement)}%", style = MaterialTheme.typography.bodyMedium, color = ZenithPlatinum)
            }
            Text(
                achievement.toGoText(),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ZenithAmber
            )
        }
    }
}

// ── Small pieces ─────────────────────────────────────────────────────────────

/** A circle that fills clockwise from the top; [content] sits in the middle. */
@Composable
private fun ProgressRing(
    progress: Float,
    size: Dp,
    stroke: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    fill: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val arc = Size(this.size.width - s, this.size.height - s)
            val topLeft = Offset(s / 2, s / 2)
            if (fill != Color.Transparent) drawCircle(fill, radius = (this.size.minDimension - s) / 2)
            drawArc(Color(0x12FFFFFF), 0f, 360f, false, topLeft, arc, style = Stroke(s))
            if (progress > 0f) {
                drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arc, style = Stroke(s, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color, height: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(height).clip(ShapePill).background(Color(0x12FFFFFF))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(color))
    }
}

private fun percent(a: Achievement) = (a.progress * 100).toInt()

@Composable
private fun Achievement.toGoText(): String {
    val n = remaining()
    return if (category.countsHours) stringResource(R.string.achievements_hours_to_go, n)
    else pluralStringResource(R.plurals.achievements_days_to_go, n, n)
}

private fun AchievementCategory.icon(): ImageVector = when (this) {
    AchievementCategory.HOURS   -> Icons.Rounded.Schedule
    AchievementCategory.STREAK  -> Icons.Rounded.LocalFireDepartment
    AchievementCategory.SUBJECT -> Icons.Rounded.MenuBook
    AchievementCategory.GOAL    -> Icons.Rounded.GpsFixed
}

private fun AchievementCategory.titleRes() = when (this) {
    AchievementCategory.HOURS   -> R.string.achievements_cat_hours
    AchievementCategory.STREAK  -> R.string.achievements_cat_streak
    AchievementCategory.SUBJECT -> R.string.achievements_cat_subject
    AchievementCategory.GOAL    -> R.string.achievements_cat_goal
}

private fun AchievementCategory.blurbRes() = when (this) {
    AchievementCategory.HOURS   -> R.string.achievements_blurb_hours
    AchievementCategory.STREAK  -> R.string.achievements_blurb_streak
    AchievementCategory.SUBJECT -> R.string.achievements_blurb_subject
    AchievementCategory.GOAL    -> R.string.achievements_blurb_goal
}

internal fun levelNameRes(level: Int) = when (level) {
    1 -> R.string.achievements_level_1
    2 -> R.string.achievements_level_2
    3 -> R.string.achievements_level_3
    4 -> R.string.achievements_level_4
    5 -> R.string.achievements_level_5
    else -> R.string.achievements_level_6
}
