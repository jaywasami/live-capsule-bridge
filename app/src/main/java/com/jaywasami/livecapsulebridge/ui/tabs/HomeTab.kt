package com.jaywasami.livecapsulebridge.ui.tabs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jaywasami.livecapsulebridge.BuildConfig
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.CapsulePayload
import com.jaywasami.livecapsulebridge.service.PermissionStatus
import com.jaywasami.livecapsulebridge.ui.theme.rememberHapticAction

private val chargingColorOptions: List<Pair<String, String>> = listOf(
    "" to "三星原色",
    "#22C55E" to "翠綠",
    "#14B8A6" to "青綠",
    "#0EA5E9" to "亮藍",
    "#2563EB" to "科技藍",
    "#EC4899" to "桃粉",
    "#F59E0B" to "琥珀橘",
    "#8B5CF6" to "質感紫",
)

@Composable
fun HomeTab(
    settings: BridgeSettings,
    permissionStatus: PermissionStatus,
    listenerConnected: Boolean,
    activeCapsules: List<CapsulePayload>,
    onToggleService: (Boolean) -> Unit,
    onToggleOtp: (Boolean) -> Unit,
    onToggleOtpHideLock: (Boolean) -> Unit,
    onToggleProgress: (Boolean) -> Unit,
    onToggleTextRules: (Boolean) -> Unit,
    onToggleTimer: (Boolean) -> Unit,
    onToggleMedia: (Boolean) -> Unit,
    onToggleCall: (Boolean) -> Unit,
    onToggleCharging: (Boolean) -> Unit,
    onChangeChargingColor: (String) -> Unit,
    onChangeBriefMessageDuration: (Int) -> Unit,
    onChangeGlobalExcludedKeywords: (String) -> Unit,
    onToggleVibrateOnCapsule: (Boolean) -> Unit,
    onToggleHideFromRecents: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestPostNotification: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenPromotedSettings: () -> Unit,
) {
    val haptic = rememberHapticAction(settings.hapticFeedbackEnabled)
    val previewCapsule = activeCapsules.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 頂端標題與即時膠囊預覽
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "動態膠囊橋",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = "把日常通知變成三星頂端一目了然的即時膠囊",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LiveCapsulePreviewHero(
                    serviceEnabled = settings.serviceEnabled,
                    allReady = permissionStatus.allReady,
                    activeCapsule = previewCapsule,
                )
            }
        }

        // 總開關卡片
        item {
            val statusColor by animateColorAsState(
                targetValue = when {
                    !settings.serviceEnabled -> MaterialTheme.colorScheme.surfaceVariant
                    permissionStatus.allReady -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color(0xFFFEF3C7)
                },
                label = "statusColor",
            )
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = statusColor),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !settings.serviceEnabled -> "服務已暫停"
                                permissionStatus.allReady && listenerConnected -> "即時轉換運作中"
                                permissionStatus.allReady -> "權限已就緒，等待通知"
                                else -> "還差一步：請開啟下方權限"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (!permissionStatus.allReady && settings.serviceEnabled) {
                                Color(0xFF92400E)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (activeCapsules.isEmpty()) {
                                "目前沒有進行中的動態膠囊"
                            } else {
                                "目前正在顯示 ${activeCapsules.size} 個頂端動態膠囊"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.serviceEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleService(it)
                        },
                    )
                }
            }
        }

        // 三星必要權限檢查看板
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "必要系統開關（共 3 項）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    PermissionRow(
                        title = "1. 允許發送通知",
                        subtitle = "用來把轉換後的即時狀態顯示在頂端",
                        granted = permissionStatus.canPostNotifications,
                        onAction = {
                            haptic()
                            onRequestPostNotification()
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    PermissionRow(
                        title = "2. 允許讀取通知",
                        subtitle = "僅在手機本機辨識進度條與驗證碼",
                        granted = permissionStatus.hasNotificationListenerAccess,
                        onAction = {
                            haptic()
                            onOpenListenerSettings()
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    PermissionRow(
                        title = "3. 允許即時更新膠囊（Now Bar）",
                        subtitle = "讓膠囊固定顯示在三星狀態列與鎖定畫面",
                        granted = permissionStatus.canPostPromotedLiveUpdates,
                        onAction = {
                            haptic()
                            onOpenPromotedSettings()
                        },
                    )
                }
            }
        }

        // 四大核心功能開關
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "核心轉換功能",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FeatureToggleRow(
                        icon = Icons.Rounded.Key,
                        title = "驗證碼自動辨識＋一鍵複製",
                        subtitle = "收到銀行或登入簡訊時顯示在頂端，點一下立即複製並自動消失",
                        checked = settings.otpEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleOtp(it)
                        },
                    )
                    if (settings.otpEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "鎖定畫面隱藏驗證碼數字",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "螢幕鎖定時只顯示「已收到驗證碼」，解鎖後才露數字",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.otpHideOnLockScreen,
                                onCheckedChange = {
                                    haptic()
                                    onToggleOtpHideLock(it)
                                },
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.LinearScale,
                        title = "通用進度條通知自動美化",
                        subtitle = "自動把檔案下載、上傳、備份等進度條轉成頂端百分比膠囊",
                        checked = settings.progressEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleProgress(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.LocalShipping,
                        title = "純文字通知轉進度條",
                        subtitle = "內建繁中／英文外送、叫車、包裹、倒數辨識，並套用你的自訂規則",
                        checked = settings.textRulesEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleTextRules(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.Timer,
                        title = "計時器與倒數膠囊",
                        subtitle = "讓進行中的倒數計時器或碼錶常駐在頂端方便查看",
                        checked = settings.timerEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleTimer(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.MusicNote,
                        title = "媒體播放膠囊備援",
                        subtitle = "三星內建已支援音樂膠囊，預設關閉避免重複；若部分音樂或 Podcast 沒顯示再開",
                        checked = settings.mediaEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleMedia(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.Phone,
                        title = "語音／視訊通話中膠囊",
                        subtitle = "支援 LINE、Messenger、Discord 等通話中持續顯示並計時，掛斷自動消失",
                        checked = settings.callEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleCall(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "充電進度膠囊（專屬閃電圖示）",
                        subtitle = "關閉後完全交由三星原廠顯示；開啟則在左上角顯示剩餘充飽時間與實際電量",
                        checked = settings.chargingEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleCharging(it)
                        },
                    )
                    if (settings.chargingEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "充電膠囊顏色",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "選「三星原色」會依充電速度自動變色（一般綠／閃電快充青綠／超快充水青藍／2.0 亮藍），也可自訂固定顏色。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                chargingColorOptions.forEach { (hex, label) ->
                                    val isSelected = settings.chargingColorHex.equals(hex, ignoreCase = true)
                                    val swatchColor = if (hex.isBlank()) {
                                        Color(0xFF0EA5E9)
                                    } else {
                                        Color(android.graphics.Color.parseColor(hex))
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.clickable {
                                            haptic()
                                            onChangeChargingColor(hex)
                                        },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (hex.isBlank()) {
                                                        Brush.linearGradient(
                                                            listOf(
                                                                Color(0xFF22C55E),
                                                                Color(0xFF14B8A6),
                                                                Color(0xFF0EA5E9),
                                                            ),
                                                        )
                                                    } else {
                                                        Brush.linearGradient(listOf(swatchColor, swatchColor))
                                                    },
                                                )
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
                                                    tint = Color.White,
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
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "一般訊息短暫膠囊停留時間",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "到「App 管理」點選 LINE 等常用 App 開啟「一般訊息也短暫顯示為膠囊」即可生效，時間到自動收起。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(5, 12, 20).forEach { seconds ->
                                FilterChip(
                                    selected = settings.briefMessageDurationSeconds == seconds,
                                    onClick = {
                                        haptic()
                                        onChangeBriefMessageDuration(seconds)
                                    },
                                    label = { Text("${seconds} 秒") },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 全域關鍵字黑名單（過濾廣告與雜訊）
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterAltOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "全域關鍵字排除（過濾廣告與雜訊）",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "只要通知裡包含這些字，一律不變成頂端動態膠囊（多個請用逗號分隔）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = settings.globalExcludedKeywords,
                        onValueChange = onChangeGlobalExcludedKeywords,
                        placeholder = { Text("例如：廣告, 促銷, 折價券, 抽獎") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            }
        }

        // 手感、進階體驗與 100% 純離線隱私卡片
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FeatureToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "轉成膠囊時輕微震動提醒",
                        subtitle = "有新膠囊出現時輕震一下（預設關閉，進度更新不重複震動）",
                        checked = settings.vibrateOnCapsule,
                        onCheckedChange = {
                            haptic()
                            onToggleVibrateOnCapsule(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "在「最近使用的應用程式」中隱藏",
                        subtitle = "滑動多工畫面清理背景時隱藏本 App，避免誤滑關閉",
                        checked = settings.hideFromRecents,
                        onCheckedChange = {
                            haptic()
                            onToggleHideFromRecents(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    FeatureToggleRow(
                        icon = Icons.Rounded.Vibration,
                        title = "App 內操作震動回饋",
                        subtitle = "切換開關或點擊卡片時提供輕微細緻震動",
                        checked = settings.hapticFeedbackEnabled,
                        onCheckedChange = {
                            haptic()
                            onToggleHaptic(it)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "備份與還原設定（100% 純離線）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "可把 App 清單、自訂規則與過濾條件存成檔案留在手機裡，換機或重裝隨時一鍵還原。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic()
                                    onExportBackup()
                                },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("匯出設定檔")
                            }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic()
                                    onImportBackup()
                                },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("匯入設定檔")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "100% 純離線隱私保證",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "本 App 完全沒有網路權限，不會連網、不留存任何通知紀錄，也不會上傳雲端備份。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "目前版本：v${BuildConfig.VERSION_NAME}（三星純離線版）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCapsulePreviewHero(
    serviceEnabled: Boolean,
    allReady: Boolean,
    activeCapsule: CapsulePayload?,
) {
    val progressTarget = (activeCapsule?.progress ?: 72) / 100f
    val animatedProgress by animateFloatAsState(targetValue = progressTarget, label = "heroProgress")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF0369A1)),
                ),
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (activeCapsule != null) "頂端膠囊即時狀態" else "頂端動態膠囊預覽",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.78f),
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = activeCapsule?.shortCriticalText ?: if (serviceEnabled && allReady) "外送中 72%" else "待命預覽",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = activeCapsule?.title ?: "外送員配送中",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = activeCapsule?.subtitle ?: "預計約 6 分鐘送達・無需解鎖即可在頂端隨時掌握",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.84f),
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = Color(0xFF38BDF8),
                trackColor = Color.White.copy(alpha = 0.22f),
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.tertiary else Color(0xFFF59E0B),
                modifier = Modifier.size(24.dp),
            )
            Column {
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
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Text(
                text = "已就緒",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            FilledTonalButton(onClick = onAction) {
                Text("前往開啟")
            }
        }
    }
}

@Composable
private fun FeatureToggleRow(
    icon: ImageVector,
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
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
