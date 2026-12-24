package com.jaywasami.livecapsulebridge.data

import android.content.Context
import android.content.SharedPreferences
import com.jaywasami.livecapsulebridge.model.AppOverrideConfig
import com.jaywasami.livecapsulebridge.model.BridgeSettings
import com.jaywasami.livecapsulebridge.model.CustomTextRule
import com.jaywasami.livecapsulebridge.model.FilterMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class BridgePreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<BridgeSettings> = _settings.asStateFlow()

    val current: BridgeSettings
        get() = _settings.value

    fun update(transform: (BridgeSettings) -> BridgeSettings) {
        val next = transform(_settings.value)
        saveSettings(next)
        _settings.value = next
    }

    fun updateAppOverride(
        packageName: String,
        transform: (AppOverrideConfig) -> AppOverrideConfig,
    ) {
        update { current ->
            val existing = current.overrideFor(packageName)
            val updated = transform(existing)
            current.copy(appOverrides = current.appOverrides + (packageName to updated))
        }
    }

    fun addOrUpdateRule(rule: CustomTextRule) {
        update { current ->
            val normalizedId = rule.id.ifBlank { UUID.randomUUID().toString() }
            val normalized = rule.copy(
                id = normalizedId,
                progressPercent = rule.progressPercent.coerceIn(0, 100),
            )
            val existingIndex = current.customRules.indexOfFirst { it.id == normalizedId }
            val updatedList = if (existingIndex >= 0) {
                current.customRules.toMutableList().apply { set(existingIndex, normalized) }
            } else {
                listOf(normalized) + current.customRules
            }
            current.copy(customRules = updatedList)
        }
    }

    fun deleteRule(ruleId: String) {
        update { current ->
            current.copy(customRules = current.customRules.filterNot { it.id == ruleId })
        }
    }

    fun toggleRuleEnabled(ruleId: String, enabled: Boolean) {
        update { current ->
            current.copy(
                customRules = current.customRules.map { rule ->
                    if (rule.id == ruleId) rule.copy(enabled = enabled) else rule
                },
            )
        }
    }

    private fun loadSettings(): BridgeSettings {
        val modeName = prefs.getString(KEY_FILTER_MODE, FilterMode.ALL_EXCEPT_EXCLUDED.name)
        val filterMode = runCatching { FilterMode.valueOf(modeName ?: "") }
            .getOrDefault(FilterMode.ALL_EXCEPT_EXCLUDED)

        return BridgeSettings(
            serviceEnabled = prefs.getBoolean(KEY_SERVICE_ENABLED, true),
            filterMode = filterMode,
            otpEnabled = prefs.getBoolean(KEY_OTP_ENABLED, true),
            otpHideOnLockScreen = prefs.getBoolean(KEY_OTP_HIDE_LOCK, true),
            progressEnabled = prefs.getBoolean(KEY_PROGRESS_ENABLED, true),
            textRulesEnabled = prefs.getBoolean(KEY_TEXT_RULES_ENABLED, true),
            mediaTimerEnabled = prefs.getBoolean(KEY_MEDIA_TIMER_ENABLED, true),
            callEnabled = prefs.getBoolean(KEY_CALL_ENABLED, true),
            briefMessageDurationSeconds = prefs.getInt(KEY_BRIEF_MESSAGE_SECONDS, 12).coerceIn(5, 30),
            hapticFeedbackEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, true),
            appOverrides = decodeAppOverrides(prefs.getString(KEY_APP_OVERRIDES, null)),
            customRules = decodeCustomRules(prefs.getString(KEY_CUSTOM_RULES, null)),
        )
    }

    private fun saveSettings(settings: BridgeSettings) {
        prefs.edit()
            .putBoolean(KEY_SERVICE_ENABLED, settings.serviceEnabled)
            .putString(KEY_FILTER_MODE, settings.filterMode.name)
            .putBoolean(KEY_OTP_ENABLED, settings.otpEnabled)
            .putBoolean(KEY_OTP_HIDE_LOCK, settings.otpHideOnLockScreen)
            .putBoolean(KEY_PROGRESS_ENABLED, settings.progressEnabled)
            .putBoolean(KEY_TEXT_RULES_ENABLED, settings.textRulesEnabled)
            .putBoolean(KEY_MEDIA_TIMER_ENABLED, settings.mediaTimerEnabled)
            .putBoolean(KEY_CALL_ENABLED, settings.callEnabled)
            .putInt(KEY_BRIEF_MESSAGE_SECONDS, settings.briefMessageDurationSeconds.coerceIn(5, 30))
            .putBoolean(KEY_HAPTIC_ENABLED, settings.hapticFeedbackEnabled)
            .putString(KEY_APP_OVERRIDES, encodeAppOverrides(settings.appOverrides))
            .putString(KEY_CUSTOM_RULES, encodeCustomRules(settings.customRules))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "live_capsule_bridge_prefs"
        private const val KEY_SERVICE_ENABLED = "service_enabled"
        private const val KEY_FILTER_MODE = "filter_mode"
        private const val KEY_OTP_ENABLED = "otp_enabled"
        private const val KEY_OTP_HIDE_LOCK = "otp_hide_lock"
        private const val KEY_PROGRESS_ENABLED = "progress_enabled"
        private const val KEY_TEXT_RULES_ENABLED = "text_rules_enabled"
        private const val KEY_MEDIA_TIMER_ENABLED = "media_timer_enabled"
        private const val KEY_CALL_ENABLED = "call_enabled"
        private const val KEY_BRIEF_MESSAGE_SECONDS = "brief_message_seconds"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_APP_OVERRIDES = "app_overrides_json"
        private const val KEY_CUSTOM_RULES = "custom_rules_json"

        internal fun encodeAppOverrides(map: Map<String, AppOverrideConfig>): String {
            val array = JSONArray()
            map.values.forEach { cfg ->
                array.put(
                    JSONObject().apply {
                        put("packageName", cfg.packageName)
                        put("includedInAllowList", cfg.includedInAllowList)
                        put("excludedFromAllMode", cfg.excludedFromAllMode)
                        put("customShortTitle", cfg.customShortTitle)
                        put("showProgressBar", cfg.showProgressBar)
                        put("hideContentOnLockScreen", cfg.hideContentOnLockScreen)
                        put("autoCancelOriginal", cfg.autoCancelOriginal)
                        put("showGeneralMessagesAsBriefCapsule", cfg.showGeneralMessagesAsBriefCapsule)
                    },
                )
            }
            return array.toString()
        }

        internal fun decodeAppOverrides(raw: String?): Map<String, AppOverrideConfig> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val array = JSONArray(raw)
                buildMap {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val pkg = obj.optString("packageName")
                        if (pkg.isNotBlank()) {
                            put(
                                pkg,
                                AppOverrideConfig(
                                    packageName = pkg,
                                    includedInAllowList = obj.optBoolean("includedInAllowList", false),
                                    excludedFromAllMode = obj.optBoolean("excludedFromAllMode", false),
                                    customShortTitle = obj.optString("customShortTitle", ""),
                                    showProgressBar = obj.optBoolean("showProgressBar", true),
                                    hideContentOnLockScreen = obj.optBoolean("hideContentOnLockScreen", false),
                                    autoCancelOriginal = obj.optBoolean("autoCancelOriginal", false),
                                    showGeneralMessagesAsBriefCapsule = obj.optBoolean("showGeneralMessagesAsBriefCapsule", false),
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyMap())
        }

        internal fun encodeCustomRules(rules: List<CustomTextRule>): String {
            val array = JSONArray()
            rules.forEach { rule ->
                array.put(
                    JSONObject().apply {
                        put("id", rule.id)
                        put("name", rule.name)
                        put("keyword", rule.keyword)
                        put("statusLabel", rule.statusLabel)
                        put("progressPercent", rule.progressPercent)
                        put("enabled", rule.enabled)
                    },
                )
            }
            return array.toString()
        }

        internal fun decodeCustomRules(raw: String?): List<CustomTextRule> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id")
                        val keyword = obj.optString("keyword")
                        if (id.isNotBlank() && keyword.isNotBlank()) {
                            add(
                                CustomTextRule(
                                    id = id,
                                    name = obj.optString("name", keyword),
                                    keyword = keyword,
                                    statusLabel = obj.optString("statusLabel", keyword),
                                    progressPercent = obj.optInt("progressPercent", 50).coerceIn(0, 100),
                                    enabled = obj.optBoolean("enabled", true),
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
