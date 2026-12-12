package com.smsforwarder

import java.util.Locale

object SmsAddress {
    fun normalize(value: String): String {
        val trimmed = value.trim()
        if (trimmed.any { it.isLetter() }) {
            return trimmed.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        }

        val digits = trimmed.filter(Char::isDigit)
        return when {
            digits.startsWith("0098") && digits.length == 14 -> digits.removePrefix("0098")
            digits.startsWith("98") && digits.length == 12 -> digits.removePrefix("98")
            digits.startsWith("0") && digits.length == 11 -> digits.removePrefix("0")
            else -> digits
        }
    }
}
