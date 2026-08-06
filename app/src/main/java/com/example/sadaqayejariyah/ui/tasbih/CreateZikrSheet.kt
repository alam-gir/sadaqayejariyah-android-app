package com.example.sadaqayejariyah.ui.tasbih

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.data.local.entity.ZikrItem

private val ZikrColorKeys = listOf("green", "gold", "amber", "teal")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateZikrSheet(
    onDismiss: () -> Unit,
    editing: ZikrItem? = null,
    viewModel: CreateZikrViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleEn by remember { mutableStateOf(editing?.titleEn ?: "") }
    var titleBn by remember { mutableStateOf(editing?.titleBn ?: "") }
    var arabic by remember { mutableStateOf(editing?.arabicText ?: "") }
    var translation by remember { mutableStateOf(editing?.translationEn ?: "") }
    var target by remember { mutableStateOf((editing?.dailyTarget ?: 100).toString()) }
    var colorKey by remember { mutableStateOf(editing?.colorKey ?: "green") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.tasbih.createCustomTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text(strings.tasbih.zikrName + " (EN)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text(strings.tasbih.zikrName + " (BN)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = arabic, onValueChange = { arabic = it }, label = { Text(strings.tasbih.zikrArabic) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = translation, onValueChange = { translation = it }, label = { Text(strings.tasbih.zikrTranslation) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = target, onValueChange = { target = it.filter { c -> c.isDigit() } },
                label = { Text(strings.tasbih.dailyTargetLabel) }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            )
            Spacer(Modifier.height(14.dp))
            Text(strings.tasbih.chooseColor, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZikrColorKeys.forEach { key ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colorFor(key))
                            .clickable { colorKey = key },
                        contentAlignment = Alignment.Center
                    ) {
                        if (colorKey == key) Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val item = ZikrItem(
                        id = editing?.id ?: 0,
                        titleEn = titleEn.ifBlank { "Custom Zikr" },
                        titleBn = titleBn.ifBlank { titleEn.ifBlank { "কাস্টম জিকির" } },
                        arabicText = arabic.ifBlank { null },
                        translationEn = translation.ifBlank { null },
                        translationBn = translation.ifBlank { null },
                        isCustom = true,
                        dailyTarget = target.toIntOrNull() ?: 100,
                        lifetimeTarget = (target.toIntOrNull() ?: 100) * 1000,
                        colorKey = colorKey,
                        createdAt = editing?.createdAt ?: System.currentTimeMillis(),
                    )
                    if (editing != null) viewModel.update(item) else viewModel.create(item)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = titleEn.isNotBlank(),
            ) {
                Text(if (editing != null) strings.common.save else strings.common.create)
            }
        }
    }
}
