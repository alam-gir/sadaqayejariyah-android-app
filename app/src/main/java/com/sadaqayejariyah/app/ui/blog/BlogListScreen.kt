package com.sadaqayejariyah.app.ui.blog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.ui.components.AppFooter
import com.sadaqayejariyah.app.ui.components.EmptyState
import com.sadaqayejariyah.app.ui.components.MosqueFallbackImage
import com.sadaqayejariyah.app.ui.components.MosqueSkylineBackground

@Composable
fun BlogListScreen(
    onOpenBlog: (Long) -> Unit,
    viewModel: BlogListViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val state by viewModel.uiState.collectAsState()

    val categories = listOf(
        "all" to strings.blog.categoryAll,
        "quran_hadith" to strings.blog.categoryQuranHadith,
        "faith" to strings.blog.categoryFaith,
        "lifestyle" to strings.blog.categoryLifestyle,
        "stories" to strings.blog.categoryStories,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        MosqueSkylineBackground(modifier = Modifier.fillMaxWidth().height(150.dp))
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(strings.blog.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(strings.blog.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Search, contentDescription = strings.common.search)
                }
            }
            Spacer(Modifier.height(16.dp))
            LazyColumn(horizontalAlignment = Alignment.Start) {
                item {
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories) { (key, label) ->
                            FilterChip(selected = state.category == key, onClick = { viewModel.setCategory(key) }, label = { Text(label) })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (state.isLoading && state.posts.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                } else if (state.posts.isEmpty()) {
                    item { EmptyState(icon = Icons.Filled.CalendarMonth, message = strings.blog.noBlogsYet) }
                } else {
                    items(state.posts, key = { it.id }) { post ->
                        BlogCard(post, lang, strings, onClick = { onOpenBlog(post.id) })
                        Spacer(Modifier.height(14.dp))
                    }
                }
                item {
                    AppFooter(modifier = Modifier.padding(horizontal = 20.dp))
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun BlogCard(post: BlogPostEntity, lang: Lang, strings: com.sadaqayejariyah.app.core.localization.AppStrings, onClick: () -> Unit) {
    val title = if (lang == Lang.BN) post.titleBn else post.titleEn
    val excerpt = if (lang == Lang.BN) post.excerptBn else post.excerptEn
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp))
            ) {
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
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                CategoryChip(post.category, strings)
                Spacer(Modifier.height(4.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text("${post.readTimeMinutes} ${strings.common.minutesRead}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (excerpt.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(excerpt, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CategoryChip(category: String, strings: com.sadaqayejariyah.app.core.localization.AppStrings) {
    val label = when (category) {
        "quran_hadith" -> strings.blog.categoryQuranHadith
        "faith" -> strings.blog.categoryFaith
        "lifestyle" -> strings.blog.categoryLifestyle
        "stories" -> strings.blog.categoryStories
        else -> strings.blog.categoryAll
    }
    com.sadaqayejariyah.app.ui.components.StatusPill(label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
}
