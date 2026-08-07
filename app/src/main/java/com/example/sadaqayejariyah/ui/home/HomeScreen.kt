package com.example.sadaqayejariyah.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.batoulapps.adhan.Prayer
import com.example.sadaqayejariyah.core.localization.AppStrings
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.core.localization.LocalLang
import com.example.sadaqayejariyah.core.util.formatBangla
import com.example.sadaqayejariyah.core.util.formatGregorian
import com.example.sadaqayejariyah.core.util.formatHijri
import com.example.sadaqayejariyah.data.local.entity.BlogPostEntity
import com.example.sadaqayejariyah.data.local.entity.CompetitionEntity
import com.example.sadaqayejariyah.theme.BrandAmber
import com.example.sadaqayejariyah.theme.BrandGold
import com.example.sadaqayejariyah.theme.BrandGreen
import com.example.sadaqayejariyah.theme.BrandGreenDark
import com.example.sadaqayejariyah.theme.BrandGreenLight
import com.example.sadaqayejariyah.theme.StatusRunningBg
import com.example.sadaqayejariyah.theme.StatusRunningText
import com.example.sadaqayejariyah.ui.components.MosqueFallbackImage
import com.example.sadaqayejariyah.ui.components.QuickActionCard
import com.example.sadaqayejariyah.ui.components.SectionHeader
import com.example.sadaqayejariyah.ui.components.StatusPill
import com.example.sadaqayejariyah.ui.components.TasbihGlyph
import com.example.sadaqayejariyah.ui.components.AutoSizeText
import com.example.sadaqayejariyah.ui.components.UserAvatar
import com.example.sadaqayejariyah.ui.prayer.PrayerUiState
import com.example.sadaqayejariyah.ui.prayer.PrayerViewModel
import com.example.sadaqayejariyah.ui.prayer.formatDuration
import com.example.sadaqayejariyah.ui.prayer.formatDurationShort
import com.example.sadaqayejariyah.ui.prayer.prayerLabel
import com.example.sadaqayejariyah.ui.prayer.timeForPrayer
import java.time.LocalDate
import java.util.Date

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onNotificationsClick: () -> Unit = {},
    onTasbihClick: () -> Unit = {},
    onQiblaClick: () -> Unit = {},
    onPrayerTimesClick: () -> Unit = {},
    onBlogsClick: () -> Unit = {},
    onBlogClick: (Long) -> Unit = {},
    onCompetitionsClick: () -> Unit = {},
    onCompetitionClick: (Long) -> Unit = {},
    onDonateClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    homeViewModel: HomeViewModel = hiltViewModel(),
    prayerViewModel: PrayerViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val uiState by homeViewModel.uiState.collectAsState()
    val prayerState by prayerViewModel.uiState.collectAsState()
    val today = remember { LocalDate.now() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(avatarUri = uiState.user?.avatarUri, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.home.greeting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    uiState.user?.name ?: "Guest",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable(onClick = onNotificationsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(strings.home.greetingSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(16.dp))

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DateColumn(Icons.Filled.CalendarMonth, formatGregorian(today, lang), Modifier.weight(1f))
                VerticalDivider()
                DateColumn(Icons.Filled.CalendarMonth, formatBangla(today, lang), Modifier.weight(1f), tint = BrandGold)
                VerticalDivider()
                DateColumn(Icons.Filled.NightsStay, formatHijri(today, lang), Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(16.dp))

        PrayerHeroCard(prayerState, strings, onClick = onPrayerTimesClick)

        Spacer(Modifier.height(24.dp))

        if (uiState.ongoingCompetitions.isNotEmpty()) {
            SectionHeader(strings.home.ongoingCompetitions, actionLabel = strings.common.viewAll, onActionClick = onCompetitionsClick)
            Spacer(Modifier.height(12.dp))
            val pagerState = rememberPagerState(pageCount = { uiState.ongoingCompetitions.size })
            HorizontalPager(state = pagerState) { page ->
                CompetitionBanner(uiState.ongoingCompetitions[page], strings, lang, onClick = { onCompetitionClick(uiState.ongoingCompetitions[page].id) })
            }
            if (uiState.ongoingCompetitions.size > 1) {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
                    repeat(uiState.ongoingCompetitions.size) { i ->
                        Box(
                            modifier = Modifier
                                .padding(3.dp)
                                .size(if (pagerState.currentPage == i) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (pagerState.currentPage == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClick = onDonateClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.VolunteerActivism, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (lang == Lang.BN) uiState.donationSettings.bannerTitleBn else uiState.donationSettings.bannerTitleEn,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    if (lang == Lang.BN) uiState.donationSettings.bannerDescBn else uiState.donationSettings.bannerDescEn,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f), maxLines = 2
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        SectionHeader(strings.home.quickActions)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.heightIn(max = 110.dp),
            userScrollEnabled = false,
        ) {
            item {
                QuickActionCard(label = strings.home.actionTasbih, onClick = onTasbihClick) {
                    TasbihGlyph(tint = MaterialTheme.colorScheme.primary, filled = false, modifier = Modifier.size(28.dp))
                }
            }
            item { QuickActionCard(Icons.Filled.Explore, strings.home.actionQibla, onClick = onQiblaClick) }
            item { QuickActionCard(Icons.Filled.AccessTime, strings.home.actionPrayerTimes, onClick = onPrayerTimesClick) }
            item { QuickActionCard(Icons.Filled.MenuBook, strings.home.actionBlogs, onClick = onBlogsClick) }
        }

        Spacer(Modifier.height(24.dp))

        if (uiState.recentBlogs.isNotEmpty()) {
            SectionHeader(strings.home.recentBlogs, actionLabel = strings.common.viewAll, onActionClick = onBlogsClick)
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(uiState.recentBlogs) { blog -> RecentBlogCard(blog, lang, onClick = { onBlogClick(blog.id) }) }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun VerticalDivider() {
    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)))
}

@Composable
private fun DateColumn(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        AutoSizeText(
            text = value,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            minFontSize = 10.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun PrayerHeroCard(state: PrayerUiState, strings: AppStrings, onClick: () -> Unit) {
    val times = state.times
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(BrandGreen, BrandGreenDark)))
            .clickable(onClick = onClick)
    ) {
        SubtleSkylineBackground(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // ---- Top row: current prayer (65%) | next-prayer countdown card (35%) ----
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(0.65f)) {
                    Text(
                        strings.home.currentPrayer,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(4.dp))
                    AutoSizeText(
                        text = prayerLabel(state.currentPrayer, strings.prayer),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        minFontSize = 22.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        times?.let { formatTime(timeForPrayer(it, state.currentPrayer)) } ?: "--:--",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(state.cityName, fontSize = 15.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                }
                Spacer(Modifier.width(12.dp))
                NextPrayerCard(state, strings, modifier = Modifier.weight(0.35f))
            }

            // ---- Middle: today's five prayers, equal spacing ----
            if (times != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val rows = listOf(
                        Triple(Prayer.FAJR, strings.prayer.fajr, Icons.Filled.NightsStay),
                        Triple(Prayer.DHUHR, strings.prayer.dhuhr, Icons.Filled.WbSunny),
                        Triple(Prayer.ASR, strings.prayer.asr, Icons.Filled.LightMode),
                        Triple(Prayer.MAGHRIB, strings.prayer.maghrib, Icons.Filled.WbTwilight),
                        Triple(Prayer.ISHA, strings.prayer.isha, Icons.Filled.DarkMode),
                    )
                    rows.forEach { (prayer, label, icon) ->
                        val prayerTime = timeForPrayer(times, prayer)
                        val status = when {
                            prayer == state.currentPrayer -> PrayerRowStatus.CURRENT
                            prayerTime != null && prayerTime.before(state.now) -> PrayerRowStatus.COMPLETED
                            else -> PrayerRowStatus.UPCOMING
                        }
                        PrayerListItem(icon = icon, label = label, time = formatTime(prayerTime), status = status)
                    }
                }
            }

            // ---- Bottom: sunrise / sunset ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WbTwilight, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(strings.home.sunrise, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(times?.let { formatTime(it.sunrise) } ?: "--:--", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Box(modifier = Modifier.width(1.dp).height(32.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WbTwilight, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(strings.home.sunset, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(times?.let { formatTime(it.maghrib) } ?: "--:--", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

/** Fraction of the way from the current prayer to the next — used for the compact progress bar. */
private fun progressFraction(state: PrayerUiState): Float {
    val times = state.times ?: return 0f
    val currentStart = timeForPrayer(times, state.currentPrayer)?.time ?: return 0f
    val nextTime = state.nextPrayerTime?.time ?: return 0f
    val total = (nextTime - currentStart).toFloat()
    if (total <= 0f) return 0f
    val elapsed = (state.now.time - currentStart).toFloat()
    return (elapsed / total).coerceIn(0f, 1f)
}

/** Compact "Next Prayer" card — replaces a big decorative ring with the two numbers users
 * actually check dozens of times a day: which prayer is next, and how long until then. */
@Composable
private fun NextPrayerCard(state: PrayerUiState, strings: AppStrings, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            strings.home.nextPrayer,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        AutoSizeText(
            text = prayerLabel(state.nextPrayer, strings.prayer),
            modifier = Modifier.fillMaxWidth(),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            minFontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        AutoSizeText(
            text = formatDurationShort(state.remainingMillis),
            modifier = Modifier.fillMaxWidth(),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = BrandGold,
            maxLines = 1,
            minFontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progressFraction(state) },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = BrandGold,
            trackColor = Color.White.copy(alpha = 0.22f),
        )
    }
}

private enum class PrayerRowStatus { COMPLETED, CURRENT, UPCOMING }

@Composable
private fun PrayerListItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    time: String,
    status: PrayerRowStatus,
) {
    val contentAlpha = when (status) {
        PrayerRowStatus.COMPLETED -> 0.55f
        PrayerRowStatus.CURRENT -> 1f
        PrayerRowStatus.UPCOMING -> 0.9f
    }
    val iconScale = if (status == PrayerRowStatus.CURRENT) {
        val infiniteTransition = rememberInfiniteTransition(label = "prayerPulse")
        val scale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "prayerPulseScale",
        )
        scale
    } else 1f

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(contentAlpha)) {
        if (status == PrayerRowStatus.CURRENT) {
            Box(contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(BrandGold.copy(alpha = 0.35f)))
                Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(BrandGold))
            }
            Spacer(Modifier.height(3.dp))
        } else {
            Spacer(Modifier.height(12.dp))
        }
        Icon(
            icon,
            contentDescription = null,
            tint = if (status == PrayerRowStatus.CURRENT) BrandGold else Color.White,
            modifier = Modifier.size(18.dp).scale(iconScale),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (status == PrayerRowStatus.CURRENT) FontWeight.Bold else FontWeight.Normal,
            color = Color.White,
        )
        Text(
            time,
            fontSize = 16.sp,
            fontWeight = if (status == PrayerRowStatus.CURRENT) FontWeight.Bold else FontWeight.Medium,
            color = if (status == PrayerRowStatus.CURRENT) BrandGold else Color.White,
        )
    }
}

/**
 * A very quiet skyline "wallpaper" — small domes of varying height, a couple of thin minarets,
 * soft hill undulation, a few stars and a slim crescent. Fixed layout (no randomness) so it never
 * jitters as the card recomposes every second; opacity is low enough to never fight the text on top.
 */
@Composable
private fun SubtleSkylineBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.09f)
        val baseline = h * 0.86f

        // soft hill undulation along the bottom edge
        val hillPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h)
            lineTo(0f, baseline + h * 0.03f)
            cubicTo(w * 0.15f, baseline - h * 0.02f, w * 0.30f, baseline + h * 0.04f, w * 0.5f, baseline)
            cubicTo(w * 0.68f, baseline - h * 0.03f, w * 0.82f, baseline + h * 0.03f, w, baseline - h * 0.01f)
            lineTo(w, h)
            close()
        }
        drawPath(hillPath, color = lineColor)

        // small domes of varying height/width spread across the full width
        val domeSpecs = listOf(
            0.06f to 0.5f, 0.15f to 0.8f, 0.24f to 0.6f, 0.33f to 1.0f, 0.41f to 0.65f,
            0.50f to 0.85f, 0.58f to 0.55f, 0.67f to 0.95f, 0.76f to 0.6f, 0.85f to 0.75f, 0.94f to 0.5f,
        )
        domeSpecs.forEach { (xFrac, heightFrac) ->
            val domeW = w * 0.075f
            val domeH = h * 0.16f * heightFrac
            val cx = w * xFrac
            drawArc(
                color = lineColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - domeW / 2, baseline - domeH),
                size = androidx.compose.ui.geometry.Size(domeW, domeH),
            )
        }

        // a few thin minarets
        val minaretXs = listOf(0.20f, 0.45f, 0.71f)
        minaretXs.forEach { xFrac ->
            val minaretH = h * 0.30f
            val cx = w * xFrac
            drawRect(lineColor, topLeft = Offset(cx - w * 0.004f, baseline - minaretH), size = androidx.compose.ui.geometry.Size(w * 0.008f, minaretH))
            drawCircle(lineColor, radius = w * 0.008f, center = Offset(cx, baseline - minaretH))
        }

        // tiny stars scattered in the upper band
        val starPositions = listOf(
            0.10f to 0.15f, 0.22f to 0.28f, 0.38f to 0.12f, 0.55f to 0.22f,
            0.63f to 0.10f, 0.80f to 0.18f, 0.90f to 0.30f,
        )
        starPositions.forEach { (xFrac, yFrac) ->
            drawCircle(lineColor, radius = w * 0.003f, center = Offset(w * xFrac, h * yFrac))
        }

        // slim crescent, tucked in the upper-right away from the card's text.
        // Built via path subtraction (not a blend-mode "punch") so it renders correctly
        // regardless of what's behind it.
        val crescentCenter = Offset(w * 0.92f, h * 0.14f)
        val crescentR = w * 0.028f
        val outerMoon = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(center = crescentCenter, radius = crescentR))
        }
        val innerCut = androidx.compose.ui.graphics.Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    center = Offset(crescentCenter.x + crescentR * 0.45f, crescentCenter.y - crescentR * 0.15f),
                    radius = crescentR * 0.85f,
                )
            )
        }
        val crescentPath = androidx.compose.ui.graphics.Path().apply {
            op(outerMoon, innerCut, androidx.compose.ui.graphics.PathOperation.Difference)
        }
        drawPath(crescentPath, color = lineColor)
    }
}

@Composable
private fun CompetitionBanner(competition: CompetitionEntity, strings: AppStrings, lang: Lang, onClick: () -> Unit) {
    val title = if (lang == Lang.BN) competition.titleBn else competition.titleEn
    val desc = if (lang == Lang.BN) competition.shortDescBn else competition.shortDescEn
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        if (competition.imageUri != null) {
            AsyncImage(model = competition.imageUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(BrandGreen, BrandGreenLight))))
        }
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.15f)))))
        Column(modifier = Modifier.padding(16.dp)) {
            StatusPill(strings.home.running, StatusRunningBg, StatusRunningText)
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun RecentBlogCard(blog: BlogPostEntity, lang: Lang, onClick: () -> Unit) {
    val title = if (lang == Lang.BN) blog.titleBn else blog.titleEn
    Column(modifier = Modifier.width(150.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            if (blog.coverImageUri != null) {
                AsyncImage(model = blog.coverImageUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                MosqueFallbackImage(modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, color = MaterialTheme.colorScheme.onBackground)
    }
}

private fun formatTime(date: Date?): String {
    if (date == null) return "--:--"
    val sdf = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.ENGLISH)
    return sdf.format(date)
}
