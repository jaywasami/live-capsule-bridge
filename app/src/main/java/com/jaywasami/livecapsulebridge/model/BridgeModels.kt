package com.jaywasami.livecapsulebridge.model

enum class FilterMode {
    /** 全部自動處理，可將不想顯示的 App 加入排除名單 */
    ALL_EXCEPT_EXCLUDED,

    /** 只處理使用者手動勾選的 App */
    ONLY_SELECTED,
}

enum class CapsuleKind {
    OTP,
    PROGRESS,
    DELIVERY,
    TAXI,
    PARCEL,
    TIMER,
    MEDIA,
    CALL,
    MESSAGE,
    CHARGING,
    CUSTOM_RULE,
}

data class AppOverrideConfig(
    val packageName: String,
    val includedInAllowList: Boolean = false,
    val excludedFromAllMode: Boolean = false,
    val customShortTitle: String = "",
    val showProgressBar: Boolean = true,
    val hideContentOnLockScreen: Boolean = false,
    val autoCancelOriginal: Boolean = false,
    val showGeneralMessagesAsBriefCapsule: Boolean = false,
    val customAccentColorHex: String = "",
    val excludedKeywords: String = "",
    val excludedChannelIds: Set<String> = emptySet(),
)

data class CustomTextRule(
    val id: String,
    val name: String,
    val keyword: String,
    val statusLabel: String,
    val progressPercent: Int,
    val enabled: Boolean = true,
)

data class BridgeSettings(
    val serviceEnabled: Boolean = true,
    val filterMode: FilterMode = FilterMode.ALL_EXCEPT_EXCLUDED,
    val otpEnabled: Boolean = true,
    val otpHideOnLockScreen: Boolean = true,
    val progressEnabled: Boolean = true,
    val textRulesEnabled: Boolean = true,
    val timerEnabled: Boolean = true,
    val mediaEnabled: Boolean = false,
    val callEnabled: Boolean = true,
    val chargingEnabled: Boolean = true,
    val chargingColorHex: String = "",
    val briefMessageDurationSeconds: Int = 12,
    val hapticFeedbackEnabled: Boolean = true,
    val vibrateOnCapsule: Boolean = false,
    val hideFromRecents: Boolean = false,
    val globalExcludedKeywords: String = "",
    val appOverrides: Map<String, AppOverrideConfig> = emptyMap(),
    val customRules: List<CustomTextRule> = emptyList(),
    val observedChannelsByPackage: Map<String, Set<String>> = emptyMap(),
) {
    fun isPackageAllowed(packageName: String): Boolean {
        val override = overrideFor(packageName)
        return when (filterMode) {
            FilterMode.ALL_EXCEPT_EXCLUDED -> !override.excludedFromAllMode
            FilterMode.ONLY_SELECTED -> override.includedInAllowList
        }
    }

    fun overrideFor(packageName: String): AppOverrideConfig {
        return appOverrides[packageName] ?: AppOverrideConfig(
            packageName = packageName,
            excludedFromAllMode = packageName in DEFAULT_EXCLUDED_PACKAGES,
        )
    }

    companion object {
        /** 預設排除的三星系統自動化工具（模式與日常行程、Routines+），避免執行動作清單時跳出膠囊 */
        val DEFAULT_EXCLUDED_PACKAGES = setOf(
            "com.samsung.android.app.routines",
            "com.samsung.android.routineplus",
        )
    }
}

data class IncomingNotificationSnapshot(
    val sourceKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val bigText: String = "",
    val channelId: String = "",
    val progress: Int = -1,
    val progressMax: Int = 0,
    val progressIndeterminate: Boolean = false,
    val isOngoing: Boolean = false,
    val isPromotedOngoing: Boolean = false,
    val isMediaStyle: Boolean = false,
    val isMediaPlaying: Boolean = false,
    val isCallStyle: Boolean = false,
    val usesChronometer: Boolean = false,
    val isChronometerCountDown: Boolean = false,
    val whenTimestampMs: Long = 0L,
    val category: String? = null,
    val batteryPercent: Int? = null,
)

data class CapsulePayload(
    val sourceKey: String,
    val packageName: String,
    val kind: CapsuleKind,
    val title: String,
    val subtitle: String,
    val shortCriticalText: String,
    val progress: Int? = null,
    val otpCode: String? = null,
    val hideOnLockScreen: Boolean = false,
    val autoExpireMs: Long? = null,
    val chronometerTargetMs: Long? = null,
    val isCountdown: Boolean = false,
    val isPlayingMedia: Boolean? = null,
    val shouldAutoCancelOriginal: Boolean = false,
    val customAccentColorHex: String = "",
    val vibrateOnShow: Boolean = false,
)
