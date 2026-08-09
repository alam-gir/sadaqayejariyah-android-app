package com.sadaqayejariyah.app.ui.admin.blog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.ui.components.MarkdownEditorField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlogEditorScreen(
    onBack: () -> Unit,
    viewModel: BlogEditorViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    var titleEn by remember { mutableStateOf("") }
    var titleBn by remember { mutableStateOf("") }
    var excerptEn by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("faith") }
    var readTime by remember { mutableStateOf("4") }
    var contentEn by remember { mutableStateOf(TextFieldValue("")) }
    var contentBn by remember { mutableStateOf(TextFieldValue("")) }
    var isPublished by remember { mutableStateOf(true) }
    var showBnTab by remember { mutableStateOf(false) }
    // Preserves serverId (and other server-owned fields like likeCount/createdBy) from the
    // loaded post so an edit's save() carries the id BlogRepository.update() needs — mirrors
    // CompetitionEditorScreen's loadedEntity pattern.
    var loadedEntity by remember { mutableStateOf<BlogPostEntity?>(null) }
    val errorMessage by viewModel.errorMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.loadExisting { post ->
            loadedEntity = post
            titleEn = post.titleEn; titleBn = post.titleBn; excerptEn = post.excerptEn
            author = post.author; category = post.category; readTime = post.readTimeMinutes.toString()
            contentEn = TextFieldValue(post.contentEn); contentBn = TextFieldValue(post.contentBn)
            isPublished = post.isPublished
        }
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearError() }
    }

    val categories = listOf("quran_hadith" to strings.blog.categoryQuranHadith, "faith" to strings.blog.categoryFaith, "lifestyle" to strings.blog.categoryLifestyle, "stories" to strings.blog.categoryStories)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.blogId != null) strings.admin.editBlogPost else strings.admin.newBlogPost, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text(strings.admin.blogTitleEn) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text(strings.admin.blogTitleBn) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = excerptEn, onValueChange = { excerptEn = it }, label = { Text(strings.admin.shortDescription) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row {
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text(strings.admin.blogAuthor) }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                OutlinedTextField(value = readTime, onValueChange = { readTime = it.filter { c -> c.isDigit() } }, label = { Text(strings.admin.blogReadTime) }, modifier = Modifier.width(120.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(strings.admin.blogCategory, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { (key, label) -> FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label) }) }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showBnTab, onClick = { showBnTab = false }, label = { Text(strings.admin.blogContentEn) })
                FilterChip(selected = showBnTab, onClick = { showBnTab = true }, label = { Text(strings.admin.blogContentBn) })
            }
            Spacer(Modifier.height(8.dp))
            if (showBnTab) {
                MarkdownEditorField(value = contentBn, onValueChange = { contentBn = it }, minLines = 10)
            } else {
                MarkdownEditorField(value = contentEn, onValueChange = { contentEn = it }, minLines = 10)
            }
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.common.active)
                Switch(checked = isPublished, onCheckedChange = { isPublished = it })
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    viewModel.save(
                        (loadedEntity ?: BlogPostEntity(titleEn = titleEn, titleBn = titleBn.ifBlank { titleEn })).copy(
                            titleEn = titleEn, titleBn = titleBn.ifBlank { titleEn }, excerptEn = excerptEn, excerptBn = excerptEn,
                            contentEn = contentEn.text, contentBn = contentBn.text.ifBlank { contentEn.text },
                            category = category, author = author, readTimeMinutes = readTime.toIntOrNull() ?: 4,
                            isPublished = isPublished,
                        ),
                        onDone = onBack,
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = titleEn.isNotBlank() && contentEn.text.isNotBlank(),
            ) { Text(if (isPublished) strings.admin.publish else strings.admin.saveDraft) }
            Spacer(Modifier.height(40.dp))
        }
    }
}
