package com.manihq.tripmate.domain.model

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

internal actual fun platformFormatCurrency(minor: Long, currencyCode: String, decimals: Int, localeTag: String?): String? =
    runCatching {
        val locale = localeTag?.let(Locale::forLanguageTag) ?: Locale.getDefault()
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = java.util.Currency.getInstance(currencyCode)
        format.minimumFractionDigits = decimals
        format.maximumFractionDigits = decimals
        format.format(BigDecimal.valueOf(minor, decimals))
    }.getOrNull()
