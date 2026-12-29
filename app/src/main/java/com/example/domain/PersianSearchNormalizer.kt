package com.example.domain

/**
 * Normalizes Persian, Arabic, and English text for accurate bilingual offline search
 * and spelling verification.
 */
object PersianSearchNormalizer {
    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val MULTIPLE_SPACES_REGEX = Regex("\\s+")
    private val ZWNJ_REGEX = Regex("[\\u200C\\u200B\\u200D\\uFEFF]+")

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                'ي', 'ى', 'ئ', 'ې', 'ۍ' -> 'ی'
                'ك', 'ک' -> 'ک'
                'ة', 'ۀ' -> 'ه'
                'ؤ' -> 'و'
                'أ', 'إ', 'ٱ' -> 'ا'
                '۰', '٠' -> '0'
                '۱', '١' -> '1'
                '۲', '٢' -> '2'
                '۳', '٣' -> '3'
                '۴', '٤' -> '4'
                '۵', '٥' -> '5'
                '۶', '٦' -> '6'
                '۷', '٧' -> '7'
                '۸', '٨' -> '8'
                '۹', '٩' -> '9'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
            .replace(DIACRITICS_REGEX, "")
            .replace(ZWNJ_REGEX, " ")
            .replace(MULTIPLE_SPACES_REGEX, " ")
            .trim()
            .lowercase()
    }

    /**
     * Normalizes English spelling input by trimming, collapsing internal whitespace, and lowercasing.
     */
    fun normalizeEnglishSpelling(input: String): String {
        return input
            .trim()
            .replace(MULTIPLE_SPACES_REGEX, " ")
            .lowercase()
    }

    fun matches(query: String, vararg fields: String): Boolean {
        val normQuery = normalize(query)
        if (normQuery.isEmpty()) return true
        return fields.any { field -> normalize(field).contains(normQuery) }
    }
}
