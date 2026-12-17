package com.manihq.tripmate.domain.model

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/**
 * Uses ICU (android.icu, API 24+), which applies CLDR patterns fully, including Indian lakh grouping
 * (₹12,34,567.00). java.text.DecimalFormat supports only one grouping size, so it is only the fallback, e.g. in
 * JVM unit tests where android.icu is a stub.
 */
internal actual fun platformFormatCurrency(minor: Long, currencyCode: String, decimals: Int, localeTag: String?): String? {
    val locale = localeTag?.let(Locale::forLanguageTag) ?: Locale.getDefault()
    val amount = BigDecimal.valueOf(minor, decimals)
    val icu = runCatching {
        val format = android.icu.text.NumberFormat.getCurrencyInstance(locale)
        format.currency = android.icu.util.Currency.getInstance(currencyCode)
        format.minimumFractionDigits = decimals
        format.maximumFractionDigits = decimals
        format.format(amount)
    }.getOrNull()
    if (!icu.isNullOrBlank()) return icu
    return runCatching {
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = java.util.Currency.getInstance(currencyCode)
        format.minimumFractionDigits = decimals
        format.maximumFractionDigits = decimals
        format.format(amount)
    }.getOrNull()
}
