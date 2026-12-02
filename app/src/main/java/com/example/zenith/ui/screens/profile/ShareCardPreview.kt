package com.example.zenith.ui.screens.profile

import android.content.ContentValues
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.R
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// ShareCardPreview — Zenith Signature Shareable Progress Card
// Features:
//   • Timeframe Selector: Today (Daily Wrap-Up) | Week (Weekly Summary) | Month (Monthly Milestone)
//   • Accurate Subject Matching — Subjects displayed strictly match timeframe focus time
//   • Strict 30-Minute Threshold Rule — Shows 30m+ focus subjects
//   • Large Zenith Outline Logo & High-Res Clean Anime Background Wallpaper
// ─────────────────────────────────────────────────────────────────────────────

enum class ShareTimeframe(val label: String, val badgeTitle: String) {
    TODAY("Today", "DAILY WRAP-UP"),
    WEEK("This Week", "WEEKLY SUMMARY"),
    MONTH("This Month", "MONTHLY MILESTONE")
}

@Composable
fun ShareCardPreview(
    totalSeconds: Int,
    todaySeconds: Int,
    weekSeconds: Int,
    monthSeconds: Int,
    currentStreak: Int,
    todayBreakdown: List<CategoryTotal> = emptyList(),
    weekBreakdown: List<CategoryTotal> = emptyList(),
    monthBreakdown: List<CategoryTotal> = emptyList(),
    userName: String = "Zenith Student"
) {
    val context       = LocalContext.current
    val scope         = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    var selectedTimeframe by remember { mutableStateOf(ShareTimeframe.TODAY) }

    // Select focus seconds & category breakdown depending on active timeframe
    val activeSeconds = when (selectedTimeframe) {
        ShareTimeframe.TODAY -> todaySeconds
        ShareTimeframe.WEEK  -> weekSeconds
        ShareTimeframe.MONTH -> monthSeconds
    }

    val activeBreakdown = when (selectedTimeframe) {
        ShareTimeframe.TODAY -> todayBreakdown
        ShareTimeframe.WEEK  -> weekBreakdown
        ShareTimeframe.MONTH -> monthBreakdown
    }

    // Apply strict 30-minute threshold rule (>= 1800 seconds) for all subjects
    val filteredCategories = remember(activeBreakdown) {
        activeBreakdown.filter { it.total >= 1800 }.take(3)
    }

    val hours   = activeSeconds / 3600
    val minutes = (activeSeconds % 3600) / 60
    val dateStr = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("dd MMM yyyy")).uppercase()

    Column(modifier = Modifier.fillMaxWidth()) {

        // ── Timeframe Selector Bar (Today | Week | Month) ─────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
                .clip(RoundedCornerShape(50.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(50.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ShareTimeframe.entries.forEach { timeframe ->
                val isSelected = timeframe == selectedTimeframe

                val bgColor by animateColorAsState(
                    targetValue   = if (isSelected) ZenithPlatinum else Color.Transparent,
                    animationSpec = tween(200),
                    label         = "tfBg"
                )
                val textColor by animateColorAsState(
                    targetValue   = if (isSelected) ZenithBlack else ZenithMuted,
                    animationSpec = tween(200),
                    label         = "tfText"
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50.dp))
                        .background(bgColor)
                        .clickable { selectedTimeframe = timeframe }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text       = timeframe.label,
                        fontSize   = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        color      = textColor
                    )
                }
            }
        }

        // ── 4:5 Signature Share Card Preview Container ─────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 5f)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, ZenithBorderMid, RoundedCornerShape(20.dp))
                .drawWithContent {
                    graphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(graphicsLayer)
                }
        ) {
            ShareCard(
                timeframe         = selectedTimeframe,
                dateStr           = dateStr,
                hours             = hours,
                minutes           = minutes,
                totalHours        = totalSeconds / 3600,
                currentStreak     = currentStreak,
                categories        = filteredCategories,
                userName          = userName
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Export & Share Button ─────────────────────────────────────────
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50.dp))
                .background(ZenithPlatinum)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null
                ) {
                    scope.launch {
                        val bitmap = graphicsLayer
                            .toImageBitmap()
                            .asAndroidBitmap()

                        val uri = saveBitmapToGallery(context, bitmap)
                        uri?.let { shareImage(context, it) }
                    }
                }
                .padding(vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector        = Icons.Rounded.Share,
                    contentDescription = null,
                    tint               = ZenithBlack,
                    modifier           = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text          = "Share Progress Card",
                    fontSize      = 15.sp,
                    fontWeight    = FontWeight.Medium,
                    color         = ZenithBlack,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ShareCard — 4:5 Social Media Card Layout with High-Res Fixed Anime Wallpaper
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ShareCard(
    timeframe: ShareTimeframe,
    dateStr: String,
    hours: Int,
    minutes: Int,
    totalHours: Int,
    currentStreak: Int,
    categories: List<CategoryTotal>,
    userName: String
) {
    Box(modifier = Modifier.fillMaxSize()) {

        // 1. Background drawn in code (no third-party artwork): black, a soft amber glow and
        //    hairline rings, the same language as the Login screen and the timer aura.
        Canvas(modifier = Modifier.fillMaxSize().background(ZenithBlack)) {
            val c = Offset(size.width * 0.78f, size.height * 0.28f)
            val r = size.maxDimension * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    0f to ZenithAmber.copy(alpha = 0.20f),
                    0.4f to ZenithAmber.copy(alpha = 0.06f),
                    1f to Color.Transparent,
                    center = c, radius = r
                ),
                radius = r, center = c
            )
            listOf(0.22f to 0.10f, 0.34f to 0.07f, 0.48f to 0.045f).forEach { (ratio, alpha) ->
                drawCircle(Color.White.copy(alpha = alpha), radius = size.maxDimension * ratio, center = c, style = Stroke(1.dp.toPx()))
            }
        }

        // 3. Card Content Layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            // ── Top Header — Timeframe Badge & Prominent Zenith Logo ───────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top
            ) {
                Column {
                    Text(
                        text          = timeframe.badgeTitle,
                        fontSize      = 12.sp,
                        fontWeight    = FontWeight.Bold,
                        color         = ZenithAmber,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text     = dateStr,
                        fontSize = 12.sp,
                        color    = ZenithSilver,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // Large & Prominent White Zenith Outline Logo
                Image(
                    painter            = painterResource(id = R.drawable.ic_zenith_logo_white),
                    contentDescription = "Zenith Logo",
                    modifier           = Modifier
                        .width(115.dp)
                        .height(24.dp),
                    contentScale       = ContentScale.Fit
                )
            }

            // ── Big Focus Time Display ────────────────────────────────────
            Column(modifier = Modifier.padding(vertical = 2.dp)) {
                Text(
                    text          = "${hours}h ${minutes}m",
                    fontSize      = 44.sp,
                    fontWeight    = FontWeight.ExtraLight,
                    color         = ZenithPlatinum,
                    letterSpacing = 1.sp
                )
                Text(
                    text          = "FOCUS TIME • ${timeframe.label.uppercase()}",
                    fontSize      = 12.sp,
                    fontWeight    = FontWeight.Medium,
                    color         = ZenithMuted,
                    letterSpacing = 1.sp,
                    maxLines      = 1
                )
            }

            // ── Streak & All-Time Badges ──────────────────────────────────
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ZenithSurfaceVar.copy(alpha = 0.85f))
                        .border(1.dp, ZenithAmber.copy(alpha = 0.6f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector        = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint               = ZenithAmber,
                            modifier           = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text       = "$currentStreak Day Streak",
                            fontSize   = 12.sp,
                            maxLines   = 1,
                            fontWeight = FontWeight.Medium,
                            color      = ZenithAmber
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ZenithSurfaceVar.copy(alpha = 0.85f))
                        .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text       = "${totalHours}h All-Time",
                        fontSize   = 12.sp,
                        maxLines   = 1,
                        fontWeight = FontWeight.Medium,
                        color      = ZenithSilver
                    )
                }
            }

            // ── Subject Category Breakdown (Strict 30m+ Filtered) ─────────
            // ── Subject Category Breakdown (Strict 30m+ Filtered) ─────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF141418).copy(alpha = 0.8f))
                    .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text          = "KEY SUBJECTS STUDIED",
                    fontSize      = 12.sp,
                    fontWeight    = FontWeight.Medium,
                    color         = ZenithMuted,
                    letterSpacing = 1.sp
                )

                if (categories.isNotEmpty()) {
                    val maxCatSec = categories.firstOrNull()?.total ?: 1

                    categories.take(3).forEach { cat ->
                        val h = cat.total / 3600
                        val m = (cat.total % 3600) / 60
                        val durStr = if (h > 0) "${h}h ${m}m" else "${m}m"
                        val fraction = (cat.total.toFloat() / maxCatSec).coerceIn(0.05f, 1f)

                        Column {
                            Row(
                                modifier              = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text       = cat.category,
                                    fontSize   = 12.sp,
                                    fontWeight = FontWeight.Normal,
                                    color      = ZenithPlatinum,
                                    maxLines   = 1,
                                    overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier   = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text     = durStr,
                                    fontSize = 12.sp,
                                    color    = ZenithSilver,
                                    maxLines = 1,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(ZenithBorderSubtle)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(ZenithPlatinum)
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text       = "Study a subject for 30 min or more to display",
                        fontSize   = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color      = ZenithMuted
                    )
                }
            }

            // ── Footer Signature Line ─────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text(
                    text     = userName,
                    fontSize = 12.sp,
                    color    = ZenithSilver,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                )
                Text(
                    text          = "TRACKED WITH ZENITH",
                    fontSize      = 12.sp,
                    fontWeight    = FontWeight.Light,
                    color         = ZenithMuted,
                    letterSpacing = 1.sp,
                    maxLines      = 1
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// UTILITY FUNCTIONS
// ─────────────────────────────────────────────────────────────────────────────

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Uri? {
    val filename = "zenith_card_${System.currentTimeMillis()}.png"

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/Zenith"
            )
        }
        val uri = context.contentResolver
            .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)

        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
        }
        uri
    } else {
        null
    }
}

private fun shareImage(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My focus wrap-up tracked with Zenith #Zenith #StudyGram #BuildInPublic")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Progress Card"))
}