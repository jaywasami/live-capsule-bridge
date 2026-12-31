package com.jaywasami.livecapsulebridge.engine

import com.jaywasami.livecapsulebridge.model.CapsuleKind
import com.jaywasami.livecapsulebridge.model.CustomTextRule

data class TextProgressMatch(
    val kind: CapsuleKind,
    val statusLabel: String,
    val shortCriticalText: String,
    val progressPercent: Int,
)

/**
 * 將純文字通知轉換為階段文字與進度百分比。
 * 優先序：1) 使用者自訂規則 → 2) 內建外送／叫車／包裹／文字倒數規則（繁中＋英文）。
 */
object TextProgressParser {

    private data class BuiltInRule(
        val kind: CapsuleKind,
        val keywords: List<String>,
        val statusLabel: String,
        val shortLabel: String,
        val progressPercent: Int,
    )

    private val builtInRules: List<BuiltInRule> = listOf(
        // 包裹已到店（比通用「已送達」更具體，優先比對）
        BuiltInRule(
            kind = CapsuleKind.PARCEL,
            keywords = listOf("已到店", "已送達門市", "可前往取貨", "包裹已簽收", "已取件", "ready for pickup", "parcel delivered", "package delivered"),
            statusLabel = "包裹已到店",
            shortLabel = "已到店",
            progressPercent = 100,
        ),

        // 外送（由後段到前段比對，避免「即將送達」被較早階段搶走；不使用過於寬泛的單詞「已送達」以免誤判簡訊）
        BuiltInRule(
            kind = CapsuleKind.DELIVERY,
            keywords = listOf("餐點已送達", "外送已送達", "外送完成", "美食已送達", "order delivered", "food delivered"),
            statusLabel = "餐點已送達",
            shortLabel = "已送達",
            progressPercent = 100,
        ),
        BuiltInRule(
            kind = CapsuleKind.DELIVERY,
            keywords = listOf("即將抵達", "即將送達", "外送員在附近", "arriving soon", "almost there", "nearby"),
            statusLabel = "外送即將抵達",
            shortLabel = "即將抵達",
            progressPercent = 92,
        ),
        BuiltInRule(
            kind = CapsuleKind.DELIVERY,
            keywords = listOf("外送中", "正在外送", "配送餐點", "外送員已取餐", "外送員前往中", "on the way", "out for delivery", "delivering your order", "picked up your order"),
            statusLabel = "外送員配送中",
            shortLabel = "外送中",
            progressPercent = 72,
        ),
        BuiltInRule(
            kind = CapsuleKind.DELIVERY,
            keywords = listOf("備餐中", "準備餐點", "製作中", "店家準備中", "preparing your order", "being prepared"),
            statusLabel = "店家備餐中",
            shortLabel = "備餐中",
            progressPercent = 38,
        ),
        BuiltInRule(
            kind = CapsuleKind.DELIVERY,
            keywords = listOf("已接單", "訂單已確認", "訂單成立", "order confirmed", "order received"),
            statusLabel = "店家已接單",
            shortLabel = "已接單",
            progressPercent = 18,
        ),

        // 叫車
        BuiltInRule(
            kind = CapsuleKind.TAXI,
            keywords = listOf("司機已抵達", "車輛已抵達", "駕駛已到達", "driver has arrived", "your ride is here", "arrived at pickup"),
            statusLabel = "司機已抵達",
            shortLabel = "已抵達",
            progressPercent = 100,
        ),
        BuiltInRule(
            kind = CapsuleKind.TAXI,
            keywords = listOf("司機即將抵達", "即將接送", "司機快到了", "driver is arriving", "ride arriving"),
            statusLabel = "司機即將抵達",
            shortLabel = "快到了",
            progressPercent = 88,
        ),
        BuiltInRule(
            kind = CapsuleKind.TAXI,
            keywords = listOf("司機前往中", "駕駛前往中", "正前往接您", "司機正在路上", "driver is on the way", "heading to you", "en route"),
            statusLabel = "司機前往中",
            shortLabel = "前往中",
            progressPercent = 60,
        ),
        BuiltInRule(
            kind = CapsuleKind.TAXI,
            keywords = listOf("司機已接單", "已配對司機", "已為您安排車輛", "driver accepted", "ride confirmed"),
            statusLabel = "司機已接單",
            shortLabel = "已接單",
            progressPercent = 32,
        ),
        BuiltInRule(
            kind = CapsuleKind.TAXI,
            keywords = listOf("尋找司機", "媒合司機", "配對車輛中", "finding your ride", "searching for a driver"),
            statusLabel = "尋找司機中",
            shortLabel = "叫車中",
            progressPercent = 15,
        ),

        // 包裹與物流
        BuiltInRule(
            kind = CapsuleKind.PARCEL,
            keywords = listOf("已到店", "已送達門市", "可前往取貨", "包裹已簽收", "已取件", "ready for pickup", "parcel delivered", "package delivered"),
            statusLabel = "包裹已到店",
            shortLabel = "已到店",
            progressPercent = 100,
        ),
        BuiltInRule(
            kind = CapsuleKind.PARCEL,
            keywords = listOf("配送中", "派送中", "司機配送中", "宅配配送", "out for delivery", "delivering parcel"),
            statusLabel = "包裹配送中",
            shortLabel = "配送中",
            progressPercent = 80,
        ),
        BuiltInRule(
            kind = CapsuleKind.PARCEL,
            keywords = listOf("運送中", "轉運中", "前往門市", "in transit", "package in transit"),
            statusLabel = "包裹運送中",
            shortLabel = "運送中",
            progressPercent = 50,
        ),
        BuiltInRule(
            kind = CapsuleKind.PARCEL,
            keywords = listOf("已出貨", "賣家已寄件", "商品已寄出", "parcel shipped", "order shipped", "has shipped"),
            statusLabel = "包裹已出貨",
            shortLabel = "已出貨",
            progressPercent = 24,
        ),
    )

    private val etaMinutesRegex = Regex(
        """(?:剩餘|還有|約|大約|預計|in|remaining|eta)?\s*(\d{1,2})\s*(?:分鐘|分|(?:mins?|minutes?)\b)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(
        title: String,
        body: String,
        customRules: List<CustomTextRule>,
    ): TextProgressMatch? {
        val combined = listOf(title, body).filter { it.isNotBlank() }.joinToString(" ")
        if (combined.isBlank()) return null
        val lower = combined.lowercase()

        // 1. 優先比對使用者自訂規則
        for (rule in customRules) {
            if (!rule.enabled) continue
            val tokens = rule.keyword
                .split(",", "，", ";", "；")
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
            if (tokens.any { lower.contains(it) }) {
                val label = rule.statusLabel.ifBlank { rule.name }.ifBlank { rule.keyword }
                return TextProgressMatch(
                    kind = CapsuleKind.CUSTOM_RULE,
                    statusLabel = label,
                    shortCriticalText = shorten(label, "${rule.progressPercent}%"),
                    progressPercent = rule.progressPercent.coerceIn(0, 100),
                )
            }
        }

        // 2. 比對內建繁中／英文規則
        val etaMinutes = extractEtaMinutes(combined)
        for (rule in builtInRules) {
            if (rule.keywords.any { lower.contains(it) }) {
                val shortText = if (etaMinutes != null && rule.progressPercent < 100) {
                    "剩 ${etaMinutes} 分"
                } else {
                    rule.shortLabel
                }
                val label = if (etaMinutes != null && rule.progressPercent < 100) {
                    "${rule.statusLabel}（約 ${etaMinutes} 分）"
                } else {
                    rule.statusLabel
                }
                return TextProgressMatch(
                    kind = rule.kind,
                    statusLabel = label,
                    shortCriticalText = shortText,
                    progressPercent = rule.progressPercent,
                )
            }
        }

        // 3. 純文字倒數提醒（例如「剩餘 8 分鐘」、「5 mins remaining」）
        if (etaMinutes != null && containsCountdownHint(lower)) {
            val clamped = etaMinutes.coerceIn(0, 60)
            val percent = ((60 - clamped) * 100 / 60).coerceIn(10, 95)
            return TextProgressMatch(
                kind = CapsuleKind.TIMER,
                statusLabel = "倒數剩餘 $etaMinutes 分鐘",
                shortCriticalText = "剩 $etaMinutes 分",
                progressPercent = percent,
            )
        }

        return null
    }

    private fun extractEtaMinutes(text: String): Int? {
        val match = etaMinutesRegex.find(text) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 1..90 }
    }

    private fun containsCountdownHint(lower: String): Boolean {
        val hints = listOf("剩餘", "還有", "倒數", "抵達", "到達", "remaining", "left", "away", "eta", "countdown")
        return hints.any { lower.contains(it) }
    }

    private fun shorten(label: String, fallback: String): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return fallback
        return if (trimmed.length <= 6) trimmed else trimmed.take(6)
    }
}
