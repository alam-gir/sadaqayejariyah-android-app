package com.sadaqayejariyah.app.ui.blog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.sadaqayejariyah.app.R
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.core.localization.LocalLang
import com.sadaqayejariyah.app.ui.components.AppFooter
import com.sadaqayejariyah.app.ui.components.MosqueFallbackImage
import dev.jeziellago.compose.markdowntext.MarkdownText

@Composable
fun BlogDetailScreen(
    onBack: () -> Unit,
    onOpenBlog: (Long) -> Unit,
    viewModel: BlogDetailViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val state by viewModel.uiState.collectAsState()
    val post = state.post
    if (post == null) {
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        return
    }
    val title = if (lang == Lang.BN) post.titleBn else post.titleEn
    val content = if (lang == Lang.BN) post.contentBn.ifBlank { post.contentEn } else post.contentEn

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                if (post.coverImageUri != null) {
                    AsyncImage(
                        model = post.coverImageUri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.mosque_skyline),
                        error = painterResource(R.drawable.mosque_skyline),
                    )
                } else {
                    MosqueFallbackImage(modifier = Modifier.fillMaxSize())
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp).statusBarsPaddingCompat(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CircleIconButton(Icons.Filled.ArrowBack, strings.common.back, onBack)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircleIconButton(
                            if (state.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            if (state.isBookmarked) strings.blog.bookmarked else strings.blog.bookmark,
                        ) { viewModel.toggleBookmark() }
                        CircleIconButton(Icons.Filled.Share, strings.common.share) { }
                    }
                }
            }
            Column(modifier = Modifier.padding(20.dp)) {
                CategoryChip(post.category, strings)
                Spacer(Modifier.height(10.dp))
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(java.text.SimpleDateFormat("d MMM yyyy").format(java.util.Date(post.createdAt)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text("${post.readTimeMinutes} ${strings.common.minutesRead}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (post.author.isNotBlank()) {
                        Spacer(Modifier.width(12.dp))
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text("${strings.blog.by} ${post.author}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))
                MarkdownText(
                    markdown = content,
                    style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                )
                if (state.related.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    Text(strings.blog.youMayAlsoLike, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.related) { related ->
                            val relTitle = if (lang == Lang.BN) related.titleBn else related.titleEn
                            Column(
                                modifier = Modifier.width(140.dp).clickable { onOpenBlog(related.id) }
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(12.dp))) {
                                    if (related.coverImageUri != null) {
                                        AsyncImage(
                                            model = related.coverImageUri,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                            placeholder = painterResource(R.drawable.mosque_skyline),
                                            error = painterResource(R.drawable.mosque_skyline),
                                        )
                                    } else {
                                        MosqueFallbackImage(modifier = Modifier.fillMaxSize())
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(relTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                AppFooter()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = contentDescription, tint = Color.Black) }
}

@Composable
private fun Modifier.statusBarsPaddingCompat(): Modifier = this
