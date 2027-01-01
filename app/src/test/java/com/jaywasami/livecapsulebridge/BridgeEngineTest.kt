package com.jaywasami.livecapsulebridge

import com.jaywasami.livecapsulebridge.engine.NotificationClassifier
import com.jaywasami.livecapsulebridge.engine.OtpExtractor
import com.jaywasami.livecapsulebridge.engine.TextProgressParser
import com.jaywasami.livecapsulebridge.model.AppOverrideConfig
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.CapsuleKind
import com.jaywasami.livecapsulebridge.model.CustomTextRule
import com.jaywasami.livecapsulebridge.model.FilterMode
import com.jaywasami.livecapsulebridge.model.IncomingNotificationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeEngineTest {

    @Test
    fun otpExtractor_handlesTraditionalChineseAndEnglish() {
        assertEquals("482910", OtpExtractor.extract("銀行通知", "您的交易驗證碼為 482910，請於3分鐘內輸入"))
        assertEquals("884210", OtpExtractor.extract("Google", "G-884210 is your Google verification code."))
        assertEquals("123456", OtpExtractor.extract("登入通知", "Your security code is 123-456"))
        assertEquals("5912", OtpExtractor.extract("簡訊", "動態密碼：5912（切勿外洩）"))
    }

    @Test
    fun otpExtractor_ignoresNonOtpAndAmountsAndYears() {
        assertNull(OtpExtractor.extract("刷卡通知", "您於 2026 年消費 NT$1200 元"))
        assertNull(OtpExtractor.extract("系統通知", "2026 年度帳單已寄出"))
        assertEquals("739201", OtpExtractor.extract("刷卡驗證", "您消費 NT$1500，本次驗證碼為 739201"))
    }

    @Test
    fun textProgressParser_matchesBuiltInDeliveryTaxiParcelAndCountdown() {
        val delivery = TextProgressParser.parse("外送更新", "外送員已取餐，外送中約 6 分鐘抵達", emptyList())
        assertNotNull(delivery)
        assertEquals(CapsuleKind.DELIVERY, delivery!!.kind)
        assertEquals(72, delivery.progressPercent)
        assertEquals("剩 6 分", delivery.shortCriticalText)

        val taxi = TextProgressParser.parse("叫車", "司機已抵達上車地點", emptyList())
        assertNotNull(taxi)
        assertEquals(CapsuleKind.TAXI, taxi!!.kind)
        assertEquals(100, taxi.progressPercent)

        val parcel = TextProgressParser.parse("物流", "您的包裹已送達門市", emptyList())
        assertNotNull(parcel)
        assertEquals(CapsuleKind.PARCEL, parcel!!.kind)
        assertEquals(100, parcel.progressPercent)

        val countdown = TextProgressParser.parse("提醒", "剩餘 10 分鐘到達", emptyList())
        assertNotNull(countdown)
        assertEquals(CapsuleKind.TIMER, countdown!!.kind)
        assertEquals("剩 10 分", countdown.shortCriticalText)
    }

    @Test
    fun customRules_takePriorityAndRespectEnabledFlag() {
        val rule = CustomTextRule(
            id = "r1",
            name = "咖啡提醒",
            keyword = "咖啡好了, 取餐通知",
            statusLabel = "取餐中",
            progressPercent = 80,
            enabled = true,
        )
        val matched = TextProgressParser.parse("星巴克", "您的咖啡好了請至櫃檯", listOf(rule))
        assertNotNull(matched)
        assertEquals(CapsuleKind.CUSTOM_RULE, matched!!.kind)
        assertEquals("取餐中", matched.statusLabel)
        assertEquals(80, matched.progressPercent)

        val disabled = TextProgressParser.parse("星巴克", "您的咖啡好了請至櫃檯", listOf(rule.copy(enabled = false)))
        assertNull(disabled)
    }

    @Test
    fun classifier_respectsDualFilterModesAndPerAppOverrides() {
        val snapshot = IncomingNotificationSnapshot(
            sourceKey = "k1",
            packageName = "com.example.shop",
            appLabel = "購物 App",
            title = "訂單通知",
            text = "檔案下載中",
            progress = 45,
            progressMax = 100,
        )

        // 模式 A：全部自動處理，預設允許
        val defaultSettings = BridgeSettings(filterMode = FilterMode.ALL_EXCEPT_EXCLUDED)
        val payloadA = NotificationClassifier.classify(snapshot, defaultSettings)
        assertNotNull(payloadA)
        assertEquals(45, payloadA!!.progress)
        assertFalse(payloadA.shouldAutoCancelOriginal)

        // 模式 A 加入排除名單 -> 不轉換
        val excludedSettings = defaultSettings.copy(
            appOverrides = mapOf(
                "com.example.shop" to AppOverrideConfig(
                    packageName = "com.example.shop",
                    excludedFromAllMode = true,
                ),
            ),
        )
        assertNull(NotificationClassifier.classify(snapshot, excludedSettings))

        // 模式 B：只處理手動勾選，未勾選 -> 不轉換
        val allowListEmpty = BridgeSettings(filterMode = FilterMode.ONLY_SELECTED)
        assertNull(NotificationClassifier.classify(snapshot, allowListEmpty))

        // 模式 B 手動勾選並套用個別設定（自訂標題、隱藏進度條、鎖定隱藏、自動清原通知）
        val allowListCustomized = allowListEmpty.copy(
            appOverrides = mapOf(
                "com.example.shop" to AppOverrideConfig(
                    packageName = "com.example.shop",
                    includedInAllowList = true,
                    customShortTitle = "我的專屬標題",
                    showProgressBar = false,
                    hideContentOnLockScreen = true,
                    autoCancelOriginal = true,
                ),
            ),
        )
        val payloadB = NotificationClassifier.classify(snapshot, allowListCustomized)
        assertNotNull(payloadB)
        assertEquals("我的專屬標題", payloadB!!.title)
        assertNull(payloadB.progress)
        assertTrue(payloadB.hideOnLockScreen)
        assertTrue(payloadB.shouldAutoCancelOriginal)
    }

    @Test
    fun classifier_otpRespectsLockScreenPrivacySetting() {
        val snapshot = IncomingNotificationSnapshot(
            sourceKey = "sms1",
            packageName = "com.samsung.android.messaging",
            appLabel = "訊息",
            title = "銀行簡訊",
            text = "您的登入驗證碼為 918273",
        )
        val defaultPayload = NotificationClassifier.classify(snapshot, BridgeSettings())
        assertNotNull(defaultPayload)
        assertEquals(CapsuleKind.OTP, defaultPayload!!.kind)
        assertEquals("918273", defaultPayload.otpCode)
        assertTrue(defaultPayload.hideOnLockScreen)

        val publicPayload = NotificationClassifier.classify(
            snapshot,
            BridgeSettings(otpHideOnLockScreen = false),
        )
        assertNotNull(publicPayload)
        assertFalse(publicPayload!!.hideOnLockScreen)
    }

    @Test
    fun classifier_handlesOngoingCallsAndOptInBriefMessages() {
        val callSnapshot = IncomingNotificationSnapshot(
            sourceKey = "line_call_1",
            packageName = "jp.naver.line.android",
            appLabel = "LINE",
            title = "王小明",
            text = "語音通話中",
            isOngoing = true,
            isCallStyle = true,
            whenTimestampMs = 1_700_000_000_000L,
        )
        val callPayload = NotificationClassifier.classify(callSnapshot, BridgeSettings())
        assertNotNull(callPayload)
        assertEquals(CapsuleKind.CALL, callPayload!!.kind)
        assertEquals("通話中", callPayload.shortCriticalText)

        val chatSnapshot = IncomingNotificationSnapshot(
            sourceKey = "line_chat_1",
            packageName = "jp.naver.line.android",
            appLabel = "LINE",
            title = "王小明",
            text = "晚上要吃什麼？",
            isOngoing = false,
        )
        // 預設關閉一般訊息膠囊 -> 不轉換
        assertNull(NotificationClassifier.classify(chatSnapshot, BridgeSettings()))

        // 使用者在 App 管理幫 LINE 開啟「一般訊息短暫膠囊」-> 轉換並套用自動收起秒數
        val enabledSettings = BridgeSettings(
            briefMessageDurationSeconds = 12,
            appOverrides = mapOf(
                "jp.naver.line.android" to AppOverrideConfig(
                    packageName = "jp.naver.line.android",
                    showGeneralMessagesAsBriefCapsule = true,
                    hideContentOnLockScreen = true,
                ),
            ),
        )
        val chatPayload = NotificationClassifier.classify(chatSnapshot, enabledSettings)
        assertNotNull(chatPayload)
        assertEquals(CapsuleKind.MESSAGE, chatPayload!!.kind)
        assertEquals("LINE", chatPayload.shortCriticalText)
        assertEquals(12_000L, chatPayload.autoExpireMs)
        assertTrue(chatPayload.hideOnLockScreen)
    }

    @Test
    fun classifier_respectsKeywordBlocklistChannelFilterAndCustomAccentColor() {
        val promoMessage = IncomingNotificationSnapshot(
            sourceKey = "line_promo_1",
            packageName = "jp.naver.line.android",
            appLabel = "LINE",
            title = "官方帳號",
            text = "限時促銷折價券大方送！",
            channelId = "line_official_promo",
            isOngoing = false,
        )

        val baseSettings = BridgeSettings(
            vibrateOnCapsule = true,
            appOverrides = mapOf(
                "jp.naver.line.android" to AppOverrideConfig(
                    packageName = "jp.naver.line.android",
                    showGeneralMessagesAsBriefCapsule = true,
                    customAccentColorHex = "#22C55E",
                ),
            ),
        )

        // 無過濾時會轉換，且套用自訂顏色與震動設定
        val allowed = NotificationClassifier.classify(promoMessage, baseSettings)
        assertNotNull(allowed)
        assertEquals("#22C55E", allowed!!.customAccentColorHex)
        assertTrue(allowed.vibrateOnShow)

        // 全域關鍵字排除命中「促銷」 -> 過濾掉
        val globalBlocked = baseSettings.copy(globalExcludedKeywords = "廣告, 促銷")
        assertNull(NotificationClassifier.classify(promoMessage, globalBlocked))

        // 單一 App 關鍵字排除命中「官方帳號」 -> 過濾掉
        val appKeywordBlocked = baseSettings.copy(
            appOverrides = mapOf(
                "jp.naver.line.android" to baseSettings.overrideFor("jp.naver.line.android")
                    .copy(excludedKeywords = "官方帳號"),
            ),
        )
        assertNull(NotificationClassifier.classify(promoMessage, appKeywordBlocked))

        // 通知分類過濾命中 line_official_promo -> 過濾掉
        val channelBlocked = baseSettings.copy(
            appOverrides = mapOf(
                "jp.naver.line.android" to baseSettings.overrideFor("jp.naver.line.android")
                    .copy(excludedChannelIds = setOf("line_official_promo")),
            ),
        )
        assertNull(NotificationClassifier.classify(promoMessage, channelBlocked))
    }

    @Test
    fun classifier_splitsTimerAndMediaTogglesIndependently() {
        val timerSnapshot = IncomingNotificationSnapshot(
            sourceKey = "timer_1",
            packageName = "com.sec.android.app.clockpackage",
            appLabel = "時鐘",
            title = "計時器",
            text = "倒數中",
            usesChronometer = true,
            isChronometerCountDown = true,
            whenTimestampMs = 1_800_000_000_000L,
        )
        val mediaSnapshot = IncomingNotificationSnapshot(
            sourceKey = "media_1",
            packageName = "com.spotify.music",
            appLabel = "Spotify",
            title = "Song Name",
            text = "Artist",
            isMediaStyle = true,
            isMediaPlaying = true,
        )

        // 預設：計時器開啟、媒體備援關閉（避免跟三星內建音樂重複）
        val defaults = BridgeSettings()
        assertNotNull(NotificationClassifier.classify(timerSnapshot, defaults))
        assertNull(NotificationClassifier.classify(mediaSnapshot, defaults))

        // 手動開啟媒體備援後，媒體也會轉換
        val withMedia = defaults.copy(mediaEnabled = true)
        assertEquals(CapsuleKind.MEDIA, NotificationClassifier.classify(mediaSnapshot, withMedia)?.kind)
    }

    @Test
    fun classifier_skipsAlreadyPromotedLiveNotificationsToAvoidDuplicates() {
        val alreadyPromoted = IncomingNotificationSnapshot(
            sourceKey = "promoted_1",
            packageName = "com.jaywasami.mylivestatus",
            appLabel = "即時狀態提醒",
            title = "正在複製檔案...",
            text = "83/84",
            progress = 83,
            progressMax = 84,
            isOngoing = true,
            isPromotedOngoing = true,
        )
        assertNull(NotificationClassifier.classify(alreadyPromoted, BridgeSettings()))
    }

    @Test
    fun classifier_handlesSamsungChargingSpeedsCustomColorAndDisableToggle() {
        val superFast2 = IncomingNotificationSnapshot(
            sourceKey = "chg_1",
            packageName = "com.android.systemui",
            appLabel = "系統介面",
            title = "超快速充電 2.0",
            text = "69%・還有 22 分鐘即充飽",
            isOngoing = true,
            batteryPercent = 69,
        )
        val p1 = NotificationClassifier.classify(superFast2, BridgeSettings())
        assertNotNull(p1)
        assertEquals(CapsuleKind.CHARGING, p1!!.kind)
        assertEquals("#0EA5E9", p1.customAccentColorHex)
        assertEquals(69, p1.progress)
        assertEquals("69%・22分", p1.shortCriticalText)

        val fast = superFast2.copy(title = "閃電快充", text = "還有 36 分鐘即充飽")
        val p2 = NotificationClassifier.classify(fast, BridgeSettings())
        assertEquals("#14B8A6", p2!!.customAccentColorHex)

        val normal = superFast2.copy(title = "正在充電", text = "還有 50 分鐘即充飽")
        val p3 = NotificationClassifier.classify(normal, BridgeSettings())
        assertEquals("#22C55E", p3!!.customAccentColorHex)

        // 自訂顏色覆蓋三星自動快充色
        val customColor = NotificationClassifier.classify(
            superFast2,
            BridgeSettings(chargingColorHex = "#8B5CF6"),
        )
        assertEquals("#8B5CF6", customColor!!.customAccentColorHex)

        // 關閉充電膠囊時完全略過，不會誤判成粉紅計時器
        assertNull(NotificationClassifier.classify(normal, BridgeSettings(chargingEnabled = false)))
    }

    @Test
    fun classifier_ignoresStaticUpcomingAlarmReminders() {
        val upcomingAlarm = IncomingNotificationSnapshot(
            sourceKey = "alarm_upcoming_1",
            packageName = "com.sec.android.app.clockpackage",
            appLabel = "時鐘",
            title = "關閉即將響鈴的鬧鐘嗎？",
            text = "上班\n上午 8:59",
            usesChronometer = false,
            whenTimestampMs = 1_800_000_000_000L,
            category = "alarm",
        )
        assertNull(NotificationClassifier.classify(upcomingAlarm, BridgeSettings()))
    }

    @Test
    fun classifier_autoExpiresCompletedProgressAfter3Seconds() {
        val downloading = IncomingNotificationSnapshot(
            sourceKey = "chrome_dl_1",
            packageName = "com.android.chrome",
            appLabel = "Chrome",
            title = "日報表.pdf",
            text = "已下載：5 KB，總大小：10 KB",
            progress = 50,
            progressMax = 100,
        )
        val inProgress = NotificationClassifier.classify(downloading, BridgeSettings())
        assertNotNull(inProgress)
        assertNull(inProgress!!.autoExpireMs)

        val finished = downloading.copy(progress = 100, text = "已下載：10 KB，總大小：10 KB")
        val completed = NotificationClassifier.classify(finished, BridgeSettings())
        assertNotNull(completed)
        assertEquals(NotificationClassifier.COMPLETED_PROGRESS_AUTO_EXPIRE_MS, completed!!.autoExpireMs)
    }

    @Test
    fun classifier_bankSmsOtpIsNeverMisclassifiedAsDelivery() {
        val bankSms = IncomingNotificationSnapshot(
            sourceKey = "sms_bank_1",
            packageName = "com.google.android.apps.messaging",
            appLabel = "訊息",
            title = "0961238300",
            text = "【國泰世華】您的認證密碼為【583921】，簡訊已送達請於3分鐘內輸入。",
        )
        val otpPayload = NotificationClassifier.classify(bankSms, BridgeSettings())
        assertNotNull(otpPayload)
        assertEquals(CapsuleKind.OTP, otpPayload!!.kind)
        assertEquals("583921", otpPayload.otpCode)

        // 不含驗證碼但含「已送達」的一般簡訊，絕不能誤判成「餐點已送達」
        val plainSms = IncomingNotificationSnapshot(
            sourceKey = "sms_plain_1",
            packageName = "com.google.android.apps.messaging",
            appLabel = "訊息",
            title = "0961238300",
            text = "提醒您，您的銀行通知已送達電子信箱。",
        )
        assertNull(NotificationClassifier.classify(plainSms, BridgeSettings()))
    }

    @Test
    fun classifier_excludesSamsungModesAndRoutinesByDefault() {
        val routineExecuting = IncomingNotificationSnapshot(
            sourceKey = "routine_1",
            packageName = "com.samsung.android.app.routines",
            appLabel = "模式與日常行程",
            title = "便利商店 正在執行中",
            text = "顯示動作清單: 開啟應用程式或執行應用程式動作 及其他 3 個動作 正在執行...",
            progress = 1,
            progressMax = 4,
            isOngoing = true,
        )
        assertNull(NotificationClassifier.classify(routineExecuting, BridgeSettings()))

        // 即使從其他三星系統子套件發出「顯示動作清單」，預設也自動排除
        val helperRoutine = routineExecuting.copy(packageName = "com.samsung.android.bixby.service")
        assertNull(NotificationClassifier.classify(helperRoutine, BridgeSettings()))
    }
}
