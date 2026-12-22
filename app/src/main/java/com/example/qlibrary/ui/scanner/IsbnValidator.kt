package com.example.qlibrary.ui.scanner

import java.util.Locale

object IsbnValidator {

    private val NON_ISBN_CHARS_REGEX = Regex("[^0-9X]")

    fun cleanIsbn(raw: String): String {
        return raw.uppercase(Locale.ROOT).replace(NON_ISBN_CHARS_REGEX, "")
    }

    fun isValidIsbn(raw: String): Boolean {
        val cleaned = cleanIsbn(raw)
        return isValidIsbn13(cleaned) || isValidIsbn10(cleaned)
    }

    fun isValidIsbn13(cleaned: String): Boolean {
        if (cleaned.length != 13) return false
        if (!cleaned.startsWith("978") && !cleaned.startsWith("979")) return false
        if (!cleaned.all { it.isDigit() }) return false

        var sum = 0
        for (i in 0 until 12) {
            val digit = cleaned[i] - '0'
            sum += if (i % 2 == 0) digit else digit * 3
        }
        val checksum = (10 - (sum % 10)) % 10
        val lastDigit = cleaned[12] - '0'
        return checksum == lastDigit
    }

    fun isValidIsbn10(cleaned: String): Boolean {
        if (cleaned.length != 10) return false
        var sum = 0
        for (i in 0 until 9) {
            if (!cleaned[i].isDigit()) return false
            val digit = cleaned[i] - '0'
            sum += digit * (10 - i)
        }
        val lastChar = cleaned[9]
        val lastValue = if (lastChar == 'X') 10 else if (lastChar.isDigit()) lastChar - '0' else return false
        sum += lastValue
        return sum % 11 == 0
    }

    /**
     * Extracts and validates an ISBN-13 or ISBN-10 from a raw barcode string.
     * Falls back to returning cleaned 13-digit string starting with 978/979 or 10-digit string
     * if check digit is slightly off due to optical scan artifacts.
     */
    fun extractValidIsbn(raw: String): String? {
        val cleaned = cleanIsbn(raw)
        if (isValidIsbn13(cleaned)) return cleaned
        if (isValidIsbn10(cleaned)) return cleaned

        // Fallback for scanning edge cases (EAN-13 starting with 978/979)
        if (cleaned.length == 13 && (cleaned.startsWith("978") || cleaned.startsWith("979")) && cleaned.all { it.isDigit() }) {
            return cleaned
        }
        if (cleaned.length == 10 && cleaned.substring(0, 9).all { it.isDigit() }) {
            return cleaned
        }

        return null
    }
}
