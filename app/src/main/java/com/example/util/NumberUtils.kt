package com.example.util

object NumberUtils {
    /**
     * Converts any Eastern Arabic (٠-٩), Persian, or standard digits into standard ASCII (0-9).
     * Strips away spaces, hyphens, and any non-numeric characters.
     */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            when (ch) {
                '٠', '۰' -> sb.append('0')
                '١', '۱' -> sb.append('1')
                '٢', '۲' -> sb.append('2')
                '٣', '۳' -> sb.append('3')
                '٤', '۴' -> sb.append('4')
                '٥', '۵' -> sb.append('5')
                '٦', '۶' -> sb.append('6')
                '٧', '۷' -> sb.append('7')
                '٨', '۸' -> sb.append('8')
                '٩', '۹' -> sb.append('9')
                in '0'..'9' -> sb.append(ch)
                else -> {}
            }
        }
        return sb.toString()
    }

    /**
     * Formats 6 digits into readable group like "123 456" for ease of reading.
     */
    fun formatGroupedCode(code: String): String {
        val clean = normalizeDigits(code)
        return if (clean.length == 6) {
            "${clean.substring(0, 3)} ${clean.substring(3, 6)}"
        } else {
            clean
        }
    }
}
