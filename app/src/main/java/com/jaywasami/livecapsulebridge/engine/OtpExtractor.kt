package com.jaywasami.livecapsulebridge.engine

/**
 * 100% 本機離線驗證碼辨識器，支援繁體中文與英文常見銀行、登入、交易驗證碼格式。
 */
object OtpExtractor {

    private val contextKeywords = listOf(
        "驗證碼",
        "動態密碼",
        "交易密碼",
        "一次性密碼",
        "簡訊密碼",
        "登入碼",
        "安全碼",
        "認證碼",
        "確認碼",
        "簡訊認證",
        "otp",
        "verification code",
        "verify code",
        "security code",
        "passcode",
        "auth code",
        "login code",
        "one-time",
        "one time password",
        "2fa",
        "pin code",
        "your code",
        "code is",
        "code:",
    )

    // 常見前綴＋4~8位數字，例如「驗證碼：482910」、「G-123456」、「code is 884210」
    private val directCodeRegex = Regex(
        """(?:驗證碼|動態密碼|交易密碼|一次性密碼|安全碼|認證碼|確認碼|登入碼|otp|verification\s+code|security\s+code|passcode|login\s+code|your\s+code|code\s+is|code)\s*(?:為|是|:|：|#|-|\s)*([A-Z]-)?(\d{3}-\d{3}|\d{4,8})\b""",
        RegexOption.IGNORE_CASE,
    )

    // 支援「123456 是您的驗證碼」等數字在前的情況
    private val leadingCodeRegex = Regex(
        """\b(\d{3}-\d{3}|\d{4,8})\s*(?:為|是|is)\s*(?:您|你|your)?.*?(?:驗證碼|動態密碼|交易密碼|安全碼|otp|code|passcode)""",
        RegexOption.IGNORE_CASE,
    )

    // 通用候選數字（需搭配 contextKeywords 且避開金額、日期、年份）
    private val fallbackDigitsRegex = Regex("""(?<![\d$￥€¥/\-.])(\d{3}-\d{3}|\d{4,8})(?![\d/\-.])""")

    private val currencyPrefixRegex = Regex("""(?:NT\$|TWD|USD|\$|新台幣|台幣|元)\s*$""", RegexOption.IGNORE_CASE)

    fun extract(title: String, body: String): String? {
        val combined = listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")
        if (combined.isBlank()) return null

        val lower = combined.lowercase()
        val hasKeyword = contextKeywords.any { lower.contains(it) }
        if (!hasKeyword) return null

        directCodeRegex.find(combined)?.let { match ->
            val raw = match.groupValues[2].replace("-", "")
            if (isPlausibleOtp(raw)) return raw
        }

        leadingCodeRegex.find(combined)?.let { match ->
            val raw = match.groupValues[1].replace("-", "")
            if (isPlausibleOtp(raw)) return raw
        }

        for (match in fallbackDigitsRegex.findAll(combined)) {
            val start = match.range.first
            val prefixWindow = combined.substring(maxOf(0, start - 10), start)
            if (currencyPrefixRegex.containsMatchIn(prefixWindow)) continue

            val raw = match.groupValues[1].replace("-", "")
            if (isPlausibleOtp(raw)) return raw
        }

        return null
    }

    private fun isPlausibleOtp(digits: String): Boolean {
        if (digits.length !in 4..8) return false
        // 避免把純西元年份（例如 2025、2026）誤判為 4 位數驗證碼
        if (digits.length == 4 && (digits.startsWith("19") || digits.startsWith("20"))) {
            return false
        }
        return true
    }
}
