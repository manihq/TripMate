package com.manihq.tripmate.domain.model

import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.currentLocale

internal actual fun platformFormatCurrency(minor: Long, currencyCode: String, decimals: Int, localeTag: String?): String? {
    if (minor == Long.MIN_VALUE) return null
    val formatter = NSNumberFormatter()
    formatter.numberStyle = NSNumberFormatterCurrencyStyle
    formatter.locale = localeTag?.let { NSLocale(localeIdentifier = it.replace('-', '_')) } ?: NSLocale.currentLocale
    formatter.currencyCode = currencyCode
    formatter.minimumFractionDigits = decimals.toULong()
    formatter.maximumFractionDigits = decimals.toULong()
    // An exact decimal (mantissa × 10^-decimals), so no binary floating point is involved.
    val absolute = if (minor < 0) -minor else minor
    val number = NSDecimalNumber(mantissa = absolute.toULong(), exponent = (-decimals).toShort(), isNegative = minor < 0)
    return formatter.stringFromNumber(number)
}
