package com.motog85.odialer

import java.util.Locale

internal fun matchesDialQuery(name: String, phone: String, query: String): Boolean {
    if (query.isBlank()) return true
    val digits = query.filter { it.isDigit() }
    if (digits.isNotEmpty() && phone.filter { it.isDigit() }.contains(digits)) return true
    if (digits.isEmpty() || digits.length != query.length) return false
    val t9 = name.uppercase(Locale.ROOT).mapNotNull { ch ->
        when (ch) {
            in 'A'..'C' -> '2'; in 'D'..'F' -> '3'; in 'G'..'I' -> '4'
            in 'J'..'L' -> '5'; in 'M'..'O' -> '6'; in 'P'..'S' -> '7'
            in 'T'..'V' -> '8'; in 'W'..'Z' -> '9'; else -> null
        }
    }.joinToString("")
    return t9.contains(digits)
}
