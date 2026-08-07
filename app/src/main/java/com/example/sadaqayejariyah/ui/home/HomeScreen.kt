package com.example.sadaqayejariyah.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.sadaqayejariyah.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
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
import com.example.sadaqayejariyah.ui.components.UserAvatar
import com.example.sadaqayejariyah.ui.prayer.PrayerUiState
import com.example.sadaqayejariyah.ui.prayer.PrayerViewModel
import com.example.sadaqayejariyah.ui.prayer.formatDuration
import com.example.sadaqayejariyah.ui.prayer.prayerLabel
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
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                DateColumn(Icons.Filled.CalendarMonth, formatGregorian(today, lang), strings.home.gregorian, Modifier.weight(1f))
                VerticalDivider()
                DateColumn(Icons.Filled.CalendarMonth, formatBangla(today, lang), strings.home.bangla, Modifier.weight(1f), tint = BrandGold)
                VerticalDivider()
                DateColumn(Icons.Filled.NightsStay, formatHijri(today, lang), strings.home.hijri, Modifier.weight(1f))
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
    Box(modifier = Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)))
}

@Composable
private fun DateColumn(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            .padding(20.dp)
    ) {
        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(strings.home.currentPrayer, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
                    Text(prayerLabel(state.currentPrayer, strings.prayer), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(times?.let { formatTime(it.fajr) } ?: "--:--", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(state.cityName, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                    }
                }
                Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                    CountdownRing(fraction = remainingFraction(state))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(strings.home.nextPrayer, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        Text(prayerLabel(state.nextPrayer, strings.prayer), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(formatDuration(state.remainingMillis), style = MaterialTheme.typography.labelMedium, color = BrandGold)
                        Text(strings.home.remaining, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (times != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TimelineDot(strings.prayer.fajr, formatTime(times.fajr), Icons.Filled.NightsStay)
                    TimelineDot(strings.prayer.dhuhr, formatTime(times.dhuhr), Icons.Filled.WbSunny)
                    TimelineDot(strings.prayer.isha, formatTime(times.isha), Icons.Filled.WbSunny)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WbTwilight, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(strings.home.sunrise, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(times?.let { formatTime(it.sunrise) } ?: "--:--", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WbTwilight, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(strings.home.sunset, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(times?.let { formatTime(it.maghrib) } ?: "--:--", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun remainingFraction(state: PrayerUiState): Float {
    val total = 6 * 60 * 60 * 1000f
    return (1f - (state.remainingMillis.toFloat() / total)).coerceIn(0f, 1f)
}

@Composable
private fun CountdownRing(fraction: Float) {
    Canvas(modifier = Modifier.size(88.dp)) {
        val stroke = 8.dp.toPx()
        drawArc(
            color = Color.White.copy(alpha = 0.25f),
            startAngle = -90f, sweepAngle = 360f, useCenter = false,
            style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
        drawArc(
            color = BrandGold,
            startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false,
            style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}

@Composable
private fun TimelineDot(label: String, time: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = BrandGold, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Text(time, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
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
            Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(BrandGreen, BrandGreenLight))), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.mosque_skyline),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(0.85f).padding(20.dp),
                    contentScale = ContentScale.Fit,
                    alpha = 0.85f,
                )
            }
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
                MosqueFallbackImage(modifier = Modifier.fillMaxSize(), padding = 8.dp)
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
