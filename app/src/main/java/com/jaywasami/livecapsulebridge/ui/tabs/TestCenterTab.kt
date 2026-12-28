package com.jaywasami.livecapsulebridge.ui.tabs

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jaywasami.livecapsulebridge.engine.NotificationClassifier
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.CapsuleKind
import com.jaywasami.livecapsulebridge.model.CapsulePayload
import com.jaywasami.livecapsulebridge.model.IncomingNotificationSnapshot
import com.jaywasami.livecapsulebridge.service.LiveCapsuleNotifier
import com.jaywasami.livecapsulebridge.ui.theme.rememberHapticAction

@Composable
fun TestCenterTab(
    settings: BridgeSettings,
) {
    val context = LocalContext.current
    val haptic = rememberHapticAction(settings.hapticFeedbackEnabled)

    var downloadStep by remember { mutableIntStateOf(0) }
    var deliveryStep by remember { mutableIntStateOf(0) }
    var chargingStep by remember { mutableIntStateOf(0) }
    var customTestText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "一鍵模擬測試中心",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "不用真的叫外送或等銀行傳簡訊，點一下就能直接在三星頂端動態膠囊與鎖定畫面看效果。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. 驗證碼測試
        item {
            SimulationCard(
                icon = Icons.Rounded.Key,
                title = "模擬銀行簡訊驗證碼",
                description = "會發送一則含 6 位數驗證碼的膠囊。發送後可按電源鍵鎖定螢幕測試隱私遮罩，解鎖後點「一鍵複製」。",
                buttonLabel = "發送模擬驗證碼",
                onClick = {
                    haptic()
                    val code = (100000..999999).random().toString()
                    LiveCapsuleNotifier.showOrUpdate(
                        context = context,
                        payload = CapsulePayload(
                            sourceKey = "sim:otp",
                            packageName = context.packageName,
                            kind = CapsuleKind.OTP,
                            title = "模擬銀行驗證碼",
                            subtitle = "點一下即可複製驗證碼 $code",
                            shortCriticalText = code,
                            otpCode = code,
                            hideOnLockScreen = settings.otpHideOnLockScreen,
                            autoExpireMs = NotificationClassifier.OTP_AUTO_EXPIRE_MS,
                        ),
                    )
                    Toast.makeText(context, "已送出模擬驗證碼 $code，請看頂端膠囊", Toast.LENGTH_SHORT).show()
                },
            )
        }

        // 1.5 模擬充電膠囊（自動切換三星快充原色或你的自訂色）
        item {
            val chargingSamples = listOf(
                Triple("正在充電", "69%・還有 48 分鐘即充飽", "一般充電（翠綠）"),
                Triple("閃電快充", "69%・還有 35 分鐘即充飽", "閃電快充（青綠）"),
                Triple("超快速充電 2.0", "69%・還有 22 分鐘即充飽", "超快充 2.0（亮藍）"),
            )
            val (sampleTitle, sampleBody, sampleLabel) = chargingSamples[chargingStep % chargingSamples.size]
            SimulationCard(
                icon = Icons.Rounded.Timer,
                title = "模擬充電進度膠囊（三星快充配色）",
                description = "連續點擊會依序切換：一般充電（綠）→ 閃電快充（青綠）→ 超快充 2.0（亮藍）；若你在總覽頁有指定顏色則會套用自訂色。",
                buttonLabel = "模擬：$sampleLabel",
                onClick = {
                    haptic()
                    val snapshot = IncomingNotificationSnapshot(
                        sourceKey = "sim:charging",
                        packageName = "com.android.systemui",
                        appLabel = "系統介面",
                        title = sampleTitle,
                        text = sampleBody,
                        isOngoing = true,
                        batteryPercent = 69,
                    )
                    NotificationClassifier.classify(
                        snapshot = snapshot,
                        settings = settings.copy(serviceEnabled = true, chargingEnabled = true),
                    )?.let { LiveCapsuleNotifier.showOrUpdate(context, it) }
                    chargingStep = (chargingStep + 1) % chargingSamples.size
                },
            )
        }

        // 2. 通用進度條步進測試
        item {
            val steps = listOf(20, 60, 100)
            val nextPercent = steps[downloadStep % steps.size]
            SimulationCard(
                icon = Icons.Rounded.Download,
                title = "模擬通用檔案下載進度",
                description = "連續點擊會依序模擬 20% → 60% → 100% 的進度條動態變化。",
                buttonLabel = "推進至 $nextPercent%",
                onClick = {
                    haptic()
                    LiveCapsuleNotifier.showOrUpdate(
                        context = context,
                        payload = CapsulePayload(
                            sourceKey = "sim:download",
                            packageName = context.packageName,
                            kind = CapsuleKind.PROGRESS,
                            title = "旅遊相簿備份.zip",
                            subtitle = if (nextPercent >= 100) "下載完成！（3 秒後自動消失）" else "正在下載中 ($nextPercent%)",
                            shortCriticalText = "$nextPercent%",
                            progress = nextPercent,
                            autoExpireMs = if (nextPercent >= 100) NotificationClassifier.COMPLETED_PROGRESS_AUTO_EXPIRE_MS else null,
                        ),
                    )
                    downloadStep = (downloadStep + 1) % steps.size
                },
            )
        }

        // 3. 純文字轉進度條：外送流程步進
        item {
            val stages = listOf(
                "店家已接單，正在確認餐點" to "已接單",
                "店家備餐中，預計 15 分鐘完成" to "備餐中",
                "外送員已取餐，外送中約 6 分鐘抵達" to "外送中",
                "外送員即將抵達門口，約 1 分鐘" to "即將抵達",
            )
            val (sampleText, stageName) = stages[deliveryStep % stages.size]
            SimulationCard(
                icon = Icons.Rounded.Restaurant,
                title = "模擬外送純文字流程",
                description = "用純文字通過內建辨識引擎，依序切換：已接單 → 備餐中 → 外送中 → 即將抵達。",
                buttonLabel = "模擬：$stageName",
                onClick = {
                    haptic()
                    val snapshot = IncomingNotificationSnapshot(
                        sourceKey = "sim:delivery",
                        packageName = "com.example.delivery",
                        appLabel = "模擬外送",
                        title = "午餐訂單",
                        text = sampleText,
                    )
                    val payload = NotificationClassifier.classify(
                        snapshot = snapshot,
                        settings = settings.copy(serviceEnabled = true, textRulesEnabled = true),
                    )
                    if (payload != null) {
                        LiveCapsuleNotifier.showOrUpdate(context, payload)
                    }
                    deliveryStep = (deliveryStep + 1) % stages.size
                },
            )
        }

        // 4. 叫車與包裹
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "模擬叫車與包裹物流",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic()
                                val snapshot = IncomingNotificationSnapshot(
                                    sourceKey = "sim:taxi",
                                    packageName = "com.example.taxi",
                                    appLabel = "模擬叫車",
                                    title = "預約車輛 ABC-1234",
                                    text = "司機前往中，約 4 分鐘抵達上車點",
                                )
                                NotificationClassifier.classify(
                                    snapshot = snapshot,
                                    settings = settings.copy(serviceEnabled = true, textRulesEnabled = true),
                                )?.let { LiveCapsuleNotifier.showOrUpdate(context, it) }
                            },
                        ) {
                            Icon(Icons.Rounded.LocalTaxi, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("叫車前往中")
                        }
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic()
                                val snapshot = IncomingNotificationSnapshot(
                                    sourceKey = "sim:parcel",
                                    packageName = "com.example.parcel",
                                    appLabel = "超商取貨",
                                    title = "包裹到店通知",
                                    text = "您的包裹已送達門市，可前往取貨",
                                )
                                NotificationClassifier.classify(
                                    snapshot = snapshot,
                                    settings = settings.copy(serviceEnabled = true, textRulesEnabled = true),
                                )?.let { LiveCapsuleNotifier.showOrUpdate(context, it) }
                            },
                        ) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("包裹已到店")
                        }
                    }
                }
            }
        }

        // 5. 計時器與媒體播放
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "模擬計時器與媒體播放",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic()
                                LiveCapsuleNotifier.showOrUpdate(
                                    context = context,
                                    payload = CapsulePayload(
                                        sourceKey = "sim:timer",
                                        packageName = context.packageName,
                                        kind = CapsuleKind.TIMER,
                                        title = "泡麵倒數計時",
                                        subtitle = "剩餘 3 分鐘",
                                        shortCriticalText = "倒數 3 分",
                                        chronometerTargetMs = System.currentTimeMillis() + 180_000L,
                                        isCountdown = true,
                                    ),
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("3 分鐘倒數")
                        }
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic()
                                LiveCapsuleNotifier.showOrUpdate(
                                    context = context,
                                    payload = CapsulePayload(
                                        sourceKey = "sim:media",
                                        packageName = context.packageName,
                                        kind = CapsuleKind.MEDIA,
                                        title = "Lo-Fi 專注歌單",
                                        subtitle = "正在播放模擬音軌",
                                        shortCriticalText = "播放中",
                                        isPlayingMedia = true,
                                    ),
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("音樂播放")
                        }
                    }
                }
            }
        }

        // 5.5 模擬 LINE 新訊息（短暫膠囊）與語音通話中
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "模擬 LINE 新訊息與語音通話",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "新訊息膠囊會在 ${settings.briefMessageDurationSeconds} 秒後自動收起；語音通話則會持續計時直到關閉。",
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
                                val sourceKey = "sim:line_msg"
                                LiveCapsuleNotifier.showOrUpdate(
                                    context = context,
                                    payload = CapsulePayload(
                                        sourceKey = sourceKey,
                                        packageName = "jp.naver.line.android",
                                        kind = CapsuleKind.MESSAGE,
                                        title = "王小明（LINE）",
                                        subtitle = "晚上七點老地方見，別忘了！",
                                        shortCriticalText = "LINE",
                                        autoExpireMs = settings.briefMessageDurationSeconds * 1000L,
                                        vibrateOnShow = settings.vibrateOnCapsule,
                                    ),
                                    replyAction = LiveCapsuleNotifier.buildSimulatedReplyAction(context, sourceKey),
                                )
                                Toast.makeText(
                                    context,
                                    "已送出模擬 LINE 訊息（展開可直接點「快速回覆」，${settings.briefMessageDurationSeconds} 秒自動收起）",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        ) {
                            Text("LINE 新訊息")
                        }
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic()
                                LiveCapsuleNotifier.showOrUpdate(
                                    context = context,
                                    payload = CapsulePayload(
                                        sourceKey = "sim:line_call",
                                        packageName = "jp.naver.line.android",
                                        kind = CapsuleKind.CALL,
                                        title = "王小明",
                                        subtitle = "LINE 語音通話中",
                                        shortCriticalText = "通話中",
                                        chronometerTargetMs = System.currentTimeMillis(),
                                        isCountdown = false,
                                    ),
                                )
                            },
                        ) {
                            Text("LINE 通話中")
                        }
                    }
                }
            }
        }

        // 6. 自訂規則即時測試盒
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "測試你的自訂規則或任何通知文字",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "輸入一句模擬通知（例如剛建立的「咖啡好了」），立即測試是否能成功轉成頂端動態膠囊。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = customTestText,
                        onValueChange = { customTestText = it },
                        placeholder = { Text("例如：您的咖啡好了，請至櫃檯取餐") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    Button(
                        enabled = customTestText.isNotBlank(),
                        onClick = {
                            haptic()
                            val snapshot = IncomingNotificationSnapshot(
                                sourceKey = "sim:custom_text",
                                packageName = "com.example.custom",
                                appLabel = "自訂測試",
                                title = "自訂規則測試",
                                text = customTestText.trim(),
                            )
                            val payload = NotificationClassifier.classify(
                                snapshot = snapshot,
                                settings = settings.copy(serviceEnabled = true),
                            )
                            if (payload != null) {
                                LiveCapsuleNotifier.showOrUpdate(context, payload)
                                Toast.makeText(context, "辨識成功！已顯示於頂端動態膠囊", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "目前沒有符合的規則，請先到「自訂規則」新增關鍵字", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("送出文字測試")
                    }
                }
            }
        }

        // 清除全部模擬膠囊
        item {
            OutlinedButton(
                onClick = {
                    haptic()
                    LiveCapsuleNotifier.dismissAll(context)
                    Toast.makeText(context, "已清除全部模擬動態膠囊", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Rounded.ClearAll, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("清除全部進行中的膠囊")
            }
        }
    }
}

@Composable
private fun SimulationCard(
    icon: ImageVector,
    title: String,
    description: String,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(buttonLabel)
            }
        }
    }
}
