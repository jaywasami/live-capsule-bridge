package com.jaywasami.livecapsulebridge.ui.tabs

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jaywasami.livecapsulebridge.model.AppOverrideConfig
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.FilterMode
import com.jaywasami.livecapsulebridge.ui.theme.rememberHapticAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppItem(
    val packageName: String,
    val label: String,
)

private val capsuleColorPresets: List<Pair<String, String>> = listOf(
    "" to "自動",
    "#22C55E" to "翠綠",
    "#2563EB" to "科技藍",
    "#06B6D4" to "湖水青",
    "#EC4899" to "桃粉",
    "#F59E0B" to "琥珀橘",
    "#8B5CF6" to "質感紫",
    "#EF4444" to "珊瑚紅",
    "#14B8A6" to "藍綠",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsTab(
    settings: BridgeSettings,
    onChangeFilterMode: (FilterMode) -> Unit,
    onUpdateAppOverride: (String, (AppOverrideConfig) -> AppOverrideConfig) -> Unit,
) {
    val context = LocalContext.current
    val haptic = rememberHapticAction(settings.hapticFeedbackEnabled)

    var searchQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppItem>?>(null) }
    var editingApp by remember { mutableStateOf<InstalledAppItem?>(null) }

    LaunchedEffect(settings.observedChannelsByPackage.keys) {
        installedApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val selfPackage = context.packageName
            val notablePackages = settings.observedChannelsByPackage.keys +
                settings.appOverrides.keys +
                BridgeSettings.DEFAULT_EXCLUDED_PACKAGES
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
                .asSequence()
                .filter { info ->
                    info.packageName != selfPackage &&
                        (info.packageName in notablePackages ||
                            pm.getLaunchIntentForPackage(info.packageName) != null ||
                            (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0)
                }
                .map { info ->
                    InstalledAppItem(
                        packageName = info.packageName,
                        label = pm.getApplicationLabel(info).toString().ifBlank { info.packageName },
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
                .toList()
        }
    }

    val filteredApps = remember(installedApps, searchQuery) {
        val list = installedApps ?: return@remember emptyList()
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) list else list.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "App 管理",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "自由決定哪些 App 要顯示在頂端動態膠囊，點選任一 App 即可自訂顏色、關鍵字排除與通知分類。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 雙模式切換卡片
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "篩選模式",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilterChip(
                            selected = settings.filterMode == FilterMode.ALL_EXCEPT_EXCLUDED,
                            onClick = {
                                haptic()
                                onChangeFilterMode(FilterMode.ALL_EXCEPT_EXCLUDED)
                            },
                            label = { Text("全部自動處理") },
                        )
                        FilterChip(
                            selected = settings.filterMode == FilterMode.ONLY_SELECTED,
                            onClick = {
                                haptic()
                                onChangeFilterMode(FilterMode.ONLY_SELECTED)
                            },
                            label = { Text("只處理勾選的 App") },
                        )
                    }
                    Text(
                        text = if (settings.filterMode == FilterMode.ALL_EXCEPT_EXCLUDED) {
                            "目前模式：自動處理所有 App，關掉下方開關就能把不想出現的加入排除名單。"
                        } else {
                            "目前模式：只處理你在下方主動開啟的 App，其他通知一律不轉換。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 搜尋列
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜尋手機裡的 App 名稱...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
            )
        }

        if (installedApps == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                Text(
                    text = "找不到符合的 App，試試看其他關鍵字。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val isAllowed = settings.isPackageAllowed(app.packageName)
                val override = settings.overrideFor(app.packageName)
                val customBadges = buildList {
                    if (override.showGeneralMessagesAsBriefCapsule) add("一般訊息短暫膠囊")
                    if (override.customAccentColorHex.isNotBlank()) add("自訂顏色")
                    if (override.customShortTitle.isNotBlank()) add("自訂標題：${override.customShortTitle}")
                    if (override.excludedKeywords.isNotBlank()) add("已設關鍵字排除")
                    if (override.excludedChannelIds.isNotEmpty()) add("已過濾 ${override.excludedChannelIds.size} 個分類")
                    if (!override.showProgressBar) add("不顯示進度條")
                    if (override.hideContentOnLockScreen) add("鎖定時隱藏內容")
                    if (override.autoCancelOriginal) add("自動清原通知")
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic()
                            editingApp = app
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (customBadges.isEmpty()) {
                                    "點此設定顏色、一般訊息、過濾與隱私"
                                } else {
                                    customBadges.joinToString("・")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (customBadges.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "個別設定",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isAllowed,
                            onCheckedChange = { checked ->
                                haptic()
                                onUpdateAppOverride(app.packageName) { cfg ->
                                    if (settings.filterMode == FilterMode.ALL_EXCEPT_EXCLUDED) {
                                        cfg.copy(excludedFromAllMode = !checked)
                                    } else {
                                        cfg.copy(includedInAllowList = checked)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    // 單一 App 個別設定底部面板（可捲動）
    val selectedApp = editingApp
    if (selectedApp != null) {
        val override = settings.overrideFor(selectedApp.packageName)
        val isAllowed = settings.isPackageAllowed(selectedApp.packageName)
        val observedChannels = settings.observedChannelsByPackage[selectedApp.packageName]
            .orEmpty()
            .sorted()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { editingApp = null },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "${selectedApp.label} 個別設定",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                SheetToggleRow(
                    title = "允許轉換成頂端動態膠囊",
                    subtitle = if (settings.filterMode == FilterMode.ALL_EXCEPT_EXCLUDED) {
                        "關閉後將加入排除名單"
                    } else {
                        "開啟後將加入處理清單"
                    },
                    checked = isAllowed,
                    onCheckedChange = { checked ->
                        haptic()
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            if (settings.filterMode == FilterMode.ALL_EXCEPT_EXCLUDED) {
                                cfg.copy(excludedFromAllMode = !checked)
                            } else {
                                cfg.copy(includedInAllowList = checked)
                            }
                        }
                    },
                )

                HorizontalDivider()

                // 自訂膠囊代表顏色
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "自訂膠囊代表顏色",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        capsuleColorPresets.forEach { (hex, label) ->
                            val isSelected = override.customAccentColorHex.equals(hex, ignoreCase = true)
                            val swatchColor = if (hex.isBlank()) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                Color(android.graphics.Color.parseColor(hex))
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable {
                                    haptic()
                                    onUpdateAppOverride(selectedApp.packageName) { cfg ->
                                        cfg.copy(customAccentColorHex = hex)
                                    }
                                },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = if (hex.isBlank()) MaterialTheme.colorScheme.onSurface else Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = override.customShortTitle,
                    onValueChange = { text ->
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            cfg.copy(customShortTitle = text.take(16))
                        }
                    },
                    label = { Text("自訂膠囊短標題（選填）") },
                    placeholder = { Text("留空則使用原本的通知標題") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )

                SheetToggleRow(
                    title = "一般訊息也短暫顯示為膠囊",
                    subtitle = "收到聊天或一般推播時在頂端顯示幾秒後自動收起（適合 LINE 等常用 App）",
                    checked = override.showGeneralMessagesAsBriefCapsule,
                    onCheckedChange = { checked ->
                        haptic()
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            cfg.copy(showGeneralMessagesAsBriefCapsule = checked)
                        }
                    },
                )

                SheetToggleRow(
                    title = "顯示進度條",
                    subtitle = "關閉後只保留精簡文字狀態，不畫進度條",
                    checked = override.showProgressBar,
                    onCheckedChange = { checked ->
                        haptic()
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            cfg.copy(showProgressBar = checked)
                        }
                    },
                )

                SheetToggleRow(
                    title = "鎖定畫面隱藏詳細內容",
                    subtitle = "螢幕鎖定時自動遮住內容，保護個人隱私",
                    checked = override.hideContentOnLockScreen,
                    onCheckedChange = { checked ->
                        haptic()
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            cfg.copy(hideContentOnLockScreen = checked)
                        }
                    },
                )

                SheetToggleRow(
                    title = "轉成膠囊後自動清除原通知",
                    subtitle = "預設關閉（保留原通知不漏訊）；開啟後通知列會更乾淨",
                    checked = override.autoCancelOriginal,
                    onCheckedChange = { checked ->
                        haptic()
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            cfg.copy(autoCancelOriginal = checked)
                        }
                    },
                )

                HorizontalDivider()

                // 單一 App 關鍵字排除
                OutlinedTextField(
                    value = override.excludedKeywords,
                    onValueChange = { text ->
                        onUpdateAppOverride(selectedApp.packageName) { cfg ->
                            cfg.copy(excludedKeywords = text)
                        }
                    },
                    label = { Text("排除此 App 的特定關鍵字（選填）") },
                    placeholder = { Text("例如：促銷, 廣告, 官方帳號") },
                    supportingText = { Text("只要通知含這些字就不顯示膠囊，多個請用逗號分隔") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )

                // 通知分類細部過濾
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "通知分類細部過濾",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    if (observedChannels.isEmpty()) {
                        Text(
                            text = "當這個 App 收到通知後，這裡會自動列出它的通知分類，方便你單獨關掉不想看的推播類型。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        observedChannels.forEach { channelId ->
                            val channelAllowed = channelId !in override.excludedChannelIds
                            SheetToggleRow(
                                title = channelId,
                                subtitle = if (channelAllowed) "允許此分類轉成膠囊" else "已排除此分類",
                                checked = channelAllowed,
                                onCheckedChange = { allowed ->
                                    haptic()
                                    onUpdateAppOverride(selectedApp.packageName) { cfg ->
                                        val nextSet = if (allowed) {
                                            cfg.excludedChannelIds - channelId
                                        } else {
                                            cfg.excludedChannelIds + channelId
                                        }
                                        cfg.copy(excludedChannelIds = nextSet)
                                    }
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun SheetToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
