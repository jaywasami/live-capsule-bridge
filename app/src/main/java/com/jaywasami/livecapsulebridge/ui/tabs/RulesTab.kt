package com.jaywasami.livecapsulebridge.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.CustomTextRule
import com.jaywasami.livecapsulebridge.ui.theme.rememberHapticAction
import kotlin.math.roundToInt

@Composable
fun RulesTab(
    settings: BridgeSettings,
    onSaveRule: (CustomTextRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onToggleRule: (String, Boolean) -> Unit,
) {
    val haptic = rememberHapticAction(settings.hapticFeedbackEnabled)
    var editingRule by remember { mutableStateOf<CustomTextRule?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "自訂規則",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        onClick = {
                            haptic()
                            showCreateDialog = true
                        },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("新增規則")
                    }
                }
                Text(
                    text = "把只有文字的通知自動變成進度條！只要填寫關鍵字與進度比例，完全不用懂技術。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 內建規則簡介卡
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "已內建繁中與英文常見規則",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "• 外送：已接單 → 備餐中 → 外送中 → 即將抵達 → 已送達\n" +
                            "• 叫車：尋找司機 → 司機已接單 → 前往中 → 已抵達\n" +
                            "• 包裹：已出貨 → 運送中 → 配送中 → 已到店\n" +
                            "• 文字倒數：自動辨識「剩餘 X 分鐘」與英文倒數提示",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (settings.customRules.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "尚未新增自訂規則",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "例如：關鍵字填「咖啡好了」、顯示文字填「取餐中」、進度設 80%，收到通知時頂端就會出現進度膠囊。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(
                            onClick = {
                                haptic()
                                showCreateDialog = true
                            },
                        ) {
                            Text("建立第一條規則")
                        }
                    }
                }
            }
        } else {
            items(settings.customRules, key = { it.id }) { rule ->
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "關鍵字：${rule.keyword}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { checked ->
                                    haptic()
                                    onToggleRule(rule.id, checked)
                                },
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "膠囊顯示：${rule.statusLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${rule.progressPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { rule.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            IconButton(
                                onClick = {
                                    haptic()
                                    editingRule = rule
                                },
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "編輯規則")
                            }
                            IconButton(
                                onClick = {
                                    haptic()
                                    onDeleteRule(rule.id)
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "刪除規則",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        RuleEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onSave = { rule ->
                haptic()
                onSaveRule(rule)
                showCreateDialog = false
            },
        )
    }

    val ruleToEdit = editingRule
    if (ruleToEdit != null) {
        RuleEditorDialog(
            initial = ruleToEdit,
            onDismiss = { editingRule = null },
            onSave = { rule ->
                haptic()
                onSaveRule(rule)
                editingRule = null
            },
        )
    }
}

@Composable
private fun RuleEditorDialog(
    initial: CustomTextRule?,
    onDismiss: () -> Unit,
    onSave: (CustomTextRule) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var keyword by remember { mutableStateOf(initial?.keyword.orEmpty()) }
    var statusLabel by remember { mutableStateOf(initial?.statusLabel.orEmpty()) }
    var progress by remember { mutableFloatStateOf((initial?.progressPercent ?: 75).toFloat()) }

    val canSave = keyword.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增自訂規則" else "編輯自訂規則") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("規則名稱") },
                    placeholder = { Text("例如：超商取貨提醒") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("觸發關鍵字（必填）") },
                    placeholder = { Text("例如：咖啡好了, 已送達門市") },
                    supportingText = { Text("可填多個關鍵字，用逗號分隔") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = statusLabel,
                    onValueChange = { statusLabel = it },
                    label = { Text("膠囊顯示文字") },
                    placeholder = { Text("例如：取餐中") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("對應進度百分比", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${progress.roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = progress,
                        onValueChange = { progress = it },
                        valueRange = 0f..100f,
                        steps = 19,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val cleanKeyword = keyword.trim()
                    onSave(
                        CustomTextRule(
                            id = initial?.id.orEmpty(),
                            name = name.trim().ifBlank { cleanKeyword },
                            keyword = cleanKeyword,
                            statusLabel = statusLabel.trim().ifBlank { name.trim().ifBlank { cleanKeyword } },
                            progressPercent = progress.roundToInt().coerceIn(0, 100),
                            enabled = initial?.enabled ?: true,
                        ),
                    )
                },
            ) {
                Text("儲存規則")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
