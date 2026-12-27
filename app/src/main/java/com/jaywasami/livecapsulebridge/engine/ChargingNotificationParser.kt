package com.jaywasami.livecapsulebridge.engine

data class ChargingMatch(
    val title: String,
    val subtitle: String,
    val shortCriticalText: String,
    val progressPercent: Int?,
    val samsungSpeedColorHex: String,
)

/**
 * 辨識三星系統充電通知並自動對應三星原廠充電速度代表色：
 * - 超快速充電 2.0：亮藍色 (#0EA5E9)
 * - 超快速充電：水青藍 (#06B6D4)
 * - 閃電快充／快速充電：青綠色 (#14B8A6)
 * - 一般充電／無線充電：翠綠色 (#22C55E)
 */
object ChargingNotificationParser {

    const val COLOR_SUPER_FAST_2 = "#0EA5E9"
    const val COLOR_SUPER_FAST = "#06B6D4"
    const val COLOR_FAST = "#14B8A6"
    const val COLOR_NORMAL = "#22C55E"

    private val chargingKeywords = listOf(
        "正在充電",
        "快速充電",
        "閃電快充",
        "超快速充電",
        "無線充電",
        "電纜充電",
        "即充飽",
        "直到充飽",
        "super fast charging",
        "fast charging",
        "wireless charging",
        "cable charging",
        "charging (",
        "until full",
    )

    private val percentRegex = Regex("""(\d{1,3})\s*%""")
    private val hourMinZhRegex = Regex("""(\d{1,2})\s*小時\s*(\d{1,2})\s*分""")
    private val hourOnlyZhRegex = Regex("""(\d{1,2})\s*小時""")
    private val minZhRegex = Regex("""(\d{1,3})\s*(?:分鐘|分)""")
    private val hourMinEnRegex = Regex("""(\d{1,2})\s*h(?:r|ours?)?\s*(\d{1,2})\s*m""", RegexOption.IGNORE_CASE)
    private val minEnRegex = Regex("""(\d{1,3})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE)

    fun isChargingNotification(packageName: String, title: String, body: String): Boolean {
        val combined = "$title $body".lowercase()
        if (combined.isBlank()) return false
        val hasChargingWord = chargingKeywords.any { combined.contains(it) }
        if (!hasChargingWord) return false
        // 三星系統介面、Android 系統或模擬測試
        return packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName.startsWith("com.samsung.") ||
            packageName.startsWith("com.example.") ||
            combined.contains("充飽") ||
            combined.contains("until full") ||
            combined.contains("超快速充電") ||
            combined.contains("閃電快充")
    }

    fun parse(
        title: String,
        body: String,
        batteryPercent: Int? = null,
    ): ChargingMatch {
        val combined = listOf(title, body).filter { it.isNotBlank() }.joinToString(" ")
        val lower = combined.lowercase()

        val (speedLabel, speedColorHex) = when {
            lower.contains("2.0") || lower.contains("超快速充電 2") || lower.contains("super fast charging 2") ->
                "超快速充電 2.0" to COLOR_SUPER_FAST_2
            lower.contains("超快速充電") || lower.contains("super fast") ->
                "超快速充電" to COLOR_SUPER_FAST
            lower.contains("閃電快充") || lower.contains("快速充電") || lower.contains("fast charging") || lower.contains("fast wireless") ->
                "閃電快充" to COLOR_FAST
            else ->
                "正在充電" to COLOR_NORMAL
        }

        val resolvedPercent = percentRegex.find(combined)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
            ?: batteryPercent?.coerceIn(0, 100)

        val shortEta = extractShortEta(combined)
        val shortCriticalText = when {
            resolvedPercent != null && shortEta != null -> "$resolvedPercent%・$shortEta"
            shortEta != null -> "剩 $shortEta"
            resolvedPercent != null -> "$resolvedPercent%"
            else -> "充電中"
        }

        val subtitle = buildString {
            if (resolvedPercent != null) append("目前電量 $resolvedPercent%")
            if (shortEta != null) {
                if (isNotEmpty()) append("・")
                append("剩 ${shortEta}充飽")
            }
            if (isEmpty()) append(body.ifBlank { title.ifBlank { "充電進行中" } })
        }

        return ChargingMatch(
            title = speedLabel,
            subtitle = subtitle,
            shortCriticalText = shortCriticalText,
            progressPercent = resolvedPercent,
            samsungSpeedColorHex = speedColorHex,
        )
    }

    private fun extractShortEta(text: String): String? {
        hourMinZhRegex.find(text)?.let {
            return "${it.groupValues[1]}時${it.groupValues[2]}分"
        }
        hourMinEnRegex.find(text)?.let {
            return "${it.groupValues[1]}時${it.groupValues[2]}分"
        }
        hourOnlyZhRegex.find(text)?.let {
            return "${it.groupValues[1]}小時"
        }
        minZhRegex.find(text)?.let {
            return "${it.groupValues[1]}分"
        }
        minEnRegex.find(text)?.let {
            return "${it.groupValues[1]}分"
        }
        return null
    }
}
