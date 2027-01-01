package com.jaywasami.livecapsulebridge.engine

import android.app.Notification
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.CapsuleKind
import com.jaywasami.livecapsulebridge.model.CapsulePayload
import com.jaywasami.livecapsulebridge.model.IncomingNotificationSnapshot

/**
 * 通知總分類器：依使用者設定、篩選模式、關鍵字黑名單與通知分類過濾，決定是否轉換成三星頂端動態膠囊。
 */
object NotificationClassifier {

    const val OTP_AUTO_EXPIRE_MS = 180_000L
    const val COMPLETED_PROGRESS_AUTO_EXPIRE_MS = 3_000L

    fun classify(
        snapshot: IncomingNotificationSnapshot,
        settings: BridgeSettings,
    ): CapsulePayload? {
        if (!settings.serviceEnabled) return null
        // 避免重複轉換（套娃）：若原通知本身就已經是即時動態膠囊，直接略過
        if (snapshot.isPromotedOngoing) return null
        if (!settings.isPackageAllowed(snapshot.packageName)) return null

        val override = settings.overrideFor(snapshot.packageName)

        // 0. 通知分類細部過濾
        if (snapshot.channelId.isNotBlank() && snapshot.channelId in override.excludedChannelIds) {
            return null
        }

        val combinedBody = listOf(snapshot.text, snapshot.bigText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
        val fullSearchText = "${snapshot.title}\n$combinedBody".lowercase()

        // 0.5 全域與個別 App 關鍵字黑名單（排除廣告、促銷與雜訊）
        if (matchesExcludedKeywords(fullSearchText, settings.globalExcludedKeywords) ||
            matchesExcludedKeywords(fullSearchText, override.excludedKeywords)
        ) {
            return null
        }

        // 0.6 排除三星「模式與日常行程」執行動作清單的系統過渡通知（除非使用者在 App 管理中手動開啟）
        if (settings.appOverrides[snapshot.packageName] == null &&
            isSamsungRoutineExecutionNotification(snapshot.packageName, fullSearchText)
        ) {
            return null
        }

        val resolvedTitle = override.customShortTitle.ifBlank {
            snapshot.title.ifBlank { snapshot.appLabel }
        }
        val accentHex = override.customAccentColorHex
        val shouldVibrate = settings.vibrateOnCapsule

        // 1. 優先偵測驗證碼（OTP）
        if (settings.otpEnabled) {
            val otp = OtpExtractor.extract(snapshot.title, combinedBody)
            if (otp != null) {
                return CapsulePayload(
                    sourceKey = "otp:${snapshot.sourceKey}",
                    packageName = snapshot.packageName,
                    kind = CapsuleKind.OTP,
                    title = override.customShortTitle.ifBlank { "${snapshot.appLabel} 驗證碼" },
                    subtitle = "點一下即可複製驗證碼 $otp",
                    shortCriticalText = otp,
                    progress = null,
                    otpCode = otp,
                    hideOnLockScreen = settings.otpHideOnLockScreen || override.hideContentOnLockScreen,
                    autoExpireMs = OTP_AUTO_EXPIRE_MS,
                    shouldAutoCancelOriginal = override.autoCancelOriginal,
                    customAccentColorHex = accentHex,
                    vibrateOnShow = shouldVibrate,
                )
            }
        }

        // 1.5 三星充電進度膠囊（優先於純文字倒數，避免被誤判成粉紅計時器）
        if (ChargingNotificationParser.isChargingNotification(snapshot.packageName, snapshot.title, combinedBody)) {
            if (!settings.chargingEnabled) return null
            val match = ChargingNotificationParser.parse(
                title = snapshot.title,
                body = combinedBody,
                batteryPercent = snapshot.batteryPercent,
            )
            val resolvedColor = settings.chargingColorHex.ifBlank {
                accentHex.ifBlank { match.samsungSpeedColorHex }
            }
            return CapsulePayload(
                sourceKey = snapshot.sourceKey,
                packageName = snapshot.packageName,
                kind = CapsuleKind.CHARGING,
                title = override.customShortTitle.ifBlank { match.title },
                subtitle = match.subtitle,
                shortCriticalText = match.shortCriticalText,
                progress = if (override.showProgressBar) match.progressPercent else null,
                hideOnLockScreen = override.hideContentOnLockScreen,
                shouldAutoCancelOriginal = override.autoCancelOriginal,
                customAccentColorHex = resolvedColor,
                vibrateOnShow = shouldVibrate,
            )
        }

        // 2. 使用者自訂文字規則（最優先於一般進度條與內建規則）
        if (settings.textRulesEnabled && settings.customRules.any { it.enabled }) {
            val customMatch = TextProgressParser.parse(
                title = snapshot.title,
                body = combinedBody,
                customRules = settings.customRules,
            )
            if (customMatch != null && customMatch.kind == CapsuleKind.CUSTOM_RULE) {
                return CapsulePayload(
                    sourceKey = snapshot.sourceKey,
                    packageName = snapshot.packageName,
                    kind = CapsuleKind.CUSTOM_RULE,
                    title = resolvedTitle,
                    subtitle = customMatch.statusLabel,
                    shortCriticalText = customMatch.shortCriticalText,
                    progress = if (override.showProgressBar) customMatch.progressPercent else null,
                    hideOnLockScreen = override.hideContentOnLockScreen,
                    shouldAutoCancelOriginal = override.autoCancelOriginal,
                    customAccentColorHex = accentHex,
                    vibrateOnShow = shouldVibrate,
                )
            }
        }

        // 3. 系統原生進度條通知（達 100% 後停留 3 秒自動消失，不殘留）
        if (settings.progressEnabled && snapshot.progressMax > 0 && !snapshot.progressIndeterminate) {
            val percent = ((snapshot.progress.coerceIn(0, snapshot.progressMax).toFloat() / snapshot.progressMax) * 100f)
                .toInt()
                .coerceIn(0, 100)
            return CapsulePayload(
                sourceKey = snapshot.sourceKey,
                packageName = snapshot.packageName,
                kind = CapsuleKind.PROGRESS,
                title = resolvedTitle,
                subtitle = snapshot.text.ifBlank { if (percent >= 100) "已完成" else "進度 $percent%" },
                shortCriticalText = "$percent%",
                progress = if (override.showProgressBar) percent else null,
                hideOnLockScreen = override.hideContentOnLockScreen,
                autoExpireMs = if (percent >= 100) COMPLETED_PROGRESS_AUTO_EXPIRE_MS else null,
                shouldAutoCancelOriginal = override.autoCancelOriginal,
                customAccentColorHex = accentHex,
                vibrateOnShow = shouldVibrate,
            )
        }

        // 4. 內建純文字轉進度條（外送、叫車、包裹、文字倒數）
        if (settings.textRulesEnabled) {
            val builtInMatch = TextProgressParser.parse(
                title = snapshot.title,
                body = combinedBody,
                customRules = emptyList(),
            )
            if (builtInMatch != null) {
                return CapsulePayload(
                    sourceKey = snapshot.sourceKey,
                    packageName = snapshot.packageName,
                    kind = builtInMatch.kind,
                    title = resolvedTitle,
                    subtitle = builtInMatch.statusLabel,
                    shortCriticalText = builtInMatch.shortCriticalText,
                    progress = if (override.showProgressBar) builtInMatch.progressPercent else null,
                    hideOnLockScreen = override.hideContentOnLockScreen,
                    shouldAutoCancelOriginal = override.autoCancelOriginal,
                    customAccentColorHex = accentHex,
                    vibrateOnShow = shouldVibrate,
                )
            }
        }

        // 5. 語音／視訊通話中（LINE、Messenger、Discord、Teams 等）
        if (settings.callEnabled && snapshot.isOngoing && (snapshot.isCallStyle || snapshot.category == Notification.CATEGORY_CALL)) {
            return CapsulePayload(
                sourceKey = snapshot.sourceKey,
                packageName = snapshot.packageName,
                kind = CapsuleKind.CALL,
                title = resolvedTitle,
                subtitle = snapshot.text.ifBlank { "${snapshot.appLabel} 通話中" },
                shortCriticalText = "通話中",
                progress = null,
                hideOnLockScreen = override.hideContentOnLockScreen,
                chronometerTargetMs = snapshot.whenTimestampMs.takeIf { it > 0L },
                isCountdown = false,
                shouldAutoCancelOriginal = override.autoCancelOriginal,
                customAccentColorHex = accentHex,
                vibrateOnShow = shouldVibrate,
            )
        }

        // 6. 計時器與倒數通知（僅限真正正在倒數或跑碼錶的通知，排除「即將響鈴的鬧鐘」這類靜態提醒）
        if (settings.timerEnabled && snapshot.usesChronometer) {
            if (snapshot.whenTimestampMs > 0L) {
                return CapsulePayload(
                    sourceKey = snapshot.sourceKey,
                    packageName = snapshot.packageName,
                    kind = CapsuleKind.TIMER,
                    title = resolvedTitle,
                    subtitle = snapshot.text.ifBlank { if (snapshot.isChronometerCountDown) "計時倒數中" else "計時進行中" },
                    shortCriticalText = if (snapshot.isChronometerCountDown) "倒數中" else "計時中",
                    progress = null,
                    hideOnLockScreen = override.hideContentOnLockScreen,
                    chronometerTargetMs = snapshot.whenTimestampMs,
                    isCountdown = snapshot.isChronometerCountDown,
                    shouldAutoCancelOriginal = override.autoCancelOriginal,
                    customAccentColorHex = accentHex,
                    vibrateOnShow = shouldVibrate,
                )
            }
        }

        // 7. 媒體播放通知（三星內建已支援，預設關閉作為備援）
        if (settings.mediaEnabled && (snapshot.isMediaStyle || snapshot.category == Notification.CATEGORY_TRANSPORT)) {
            val stateLabel = if (snapshot.isMediaPlaying) "播放中" else "已暫停"
            return CapsulePayload(
                sourceKey = snapshot.sourceKey,
                packageName = snapshot.packageName,
                kind = CapsuleKind.MEDIA,
                title = resolvedTitle,
                subtitle = snapshot.text.ifBlank { stateLabel },
                shortCriticalText = stateLabel,
                progress = null,
                hideOnLockScreen = override.hideContentOnLockScreen,
                isPlayingMedia = snapshot.isMediaPlaying,
                shouldAutoCancelOriginal = override.autoCancelOriginal,
                customAccentColorHex = accentHex,
                vibrateOnShow = shouldVibrate,
            )
        }

        // 8. 指定 App 的「一般訊息短暫膠囊」（預設關閉，僅對使用者在 App 管理中開啟的 App 生效）
        if (override.showGeneralMessagesAsBriefCapsule && !snapshot.isOngoing) {
            val messageText = combinedBody.ifBlank { snapshot.title }
            if (messageText.isNotBlank()) {
                val pillLabel = override.customShortTitle.ifBlank { snapshot.appLabel }.take(6)
                return CapsulePayload(
                    sourceKey = snapshot.sourceKey,
                    packageName = snapshot.packageName,
                    kind = CapsuleKind.MESSAGE,
                    title = resolvedTitle,
                    subtitle = combinedBody.ifBlank { "收到新訊息" },
                    shortCriticalText = pillLabel.ifBlank { "新訊息" },
                    progress = null,
                    hideOnLockScreen = override.hideContentOnLockScreen,
                    autoExpireMs = settings.briefMessageDurationSeconds.coerceIn(5, 30) * 1000L,
                    shouldAutoCancelOriginal = override.autoCancelOriginal,
                    customAccentColorHex = accentHex,
                    vibrateOnShow = shouldVibrate,
                )
            }
        }

        return null
    }

    internal fun matchesExcludedKeywords(lowerText: String, rawKeywords: String): Boolean {
        if (rawKeywords.isBlank() || lowerText.isBlank()) return false
        val tokens = rawKeywords
            .split(",", "，", ";", "；", "\n")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
        return tokens.any { lowerText.contains(it) }
    }

    private fun isSamsungRoutineExecutionNotification(packageName: String, lowerText: String): Boolean {
        if (!packageName.startsWith("com.samsung.")) return false
        return lowerText.contains("顯示動作清單") ||
            lowerText.contains("執行應用程式動作") ||
            lowerText.contains("display action list")
    }
}
