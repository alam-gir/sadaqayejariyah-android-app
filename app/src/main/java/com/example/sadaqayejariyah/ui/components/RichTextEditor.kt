package com.example.sadaqayejariyah.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.jeziellago.compose.markdowntext.MarkdownText

/**
 * A lightweight Markdown editor: a formatting toolbar that wraps the current selection
 * (or inserts at the cursor) with Markdown syntax, plus a live preview toggle.
 */
@Composable
fun MarkdownEditorField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    minLines: Int = 8,
) {
    var showPreview by remember { mutableStateOf(false) }

    fun wrapSelection(prefix: String, suffix: String = prefix) {
        val sel = value.selection
        val text = value.text
        val start = sel.min
        val end = sel.max
        val newText = text.substring(0, start) + prefix + text.substring(start, end) + suffix + text.substring(end)
        val newCursor = if (start == end) start + prefix.length else end + prefix.length + suffix.length
        onValueChange(TextFieldValue(newText, selection = TextRange(newCursor)))
    }

    fun insertLinePrefix(prefix: String) {
        val sel = value.selection
        val text = value.text
        val lineStart = text.lastIndexOf('\n', (sel.min - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        onValueChange(TextFieldValue(newText, selection = TextRange(sel.min + prefix.length)))
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row {
                IconButton(onClick = { wrapSelection("**") }) { Icon(Icons.Filled.FormatBold, contentDescription = "Bold") }
                IconButton(onClick = { wrapSelection("_") }) { Icon(Icons.Filled.FormatItalic, contentDescription = "Italic") }
                IconButton(onClick = { insertLinePrefix("- ") }) { Icon(Icons.Filled.FormatListBulleted, contentDescription = "List") }
                IconButton(onClick = { insertLinePrefix("> ") }) { Icon(Icons.Filled.FormatQuote, contentDescription = "Quote") }
                IconButton(onClick = { insertLinePrefix("## ") }) { Icon(Icons.Filled.Title, contentDescription = "Heading") }
            }
            TextButton(onClick = { showPreview = !showPreview }) { Text(if (showPreview) "Edit" else "Preview") }
        }
        Spacer(Modifier.height(6.dp))
        if (showPreview) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().heightIn(min = (minLines * 24).dp)
            ) {
                MarkdownText(markdown = value.text, modifier = Modifier.padding(12.dp))
            }
        } else {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = label?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
                minLines = minLines,
            )
        }
    }
}
