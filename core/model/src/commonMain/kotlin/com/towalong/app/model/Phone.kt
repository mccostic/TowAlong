package com.towalong.app.model

/**
 * What someone typed as an E.164 number, or null if it cannot be one. A number without "+" is taken to
 * be Canadian or American.
 */
fun toE164(input: String): String? {
    val typed = input.trim()
    if (typed.any { !it.isDigit() && it !in "+ -.()" }) return null
    val digits = typed.filter(Char::isDigit)
    return when {
        typed.startsWith("+") -> "+$digits".takeIf { digits.length in 8..15 }
        digits.length == 10 -> "+1$digits"
        digits.length == 11 && digits.startsWith("1") -> "+$digits"
        else -> null
    }
}
