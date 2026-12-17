package com.manihq.tripmate.domain.model

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * An amount of money in minor units (cents, paise, yen...). Integer arithmetic keeps totals and splits exact;
 * floating point is used only when converting between currencies.
 */
data class Money(val minor: Long, val currency: Currency) : Comparable<Money> {

    val isZero: Boolean get() = minor == 0L
    val isNegative: Boolean get() = minor < 0L

    /** Amount in major units, e.g. 12.34 for 1234 cents. For display and charts, not for arithmetic. */
    val major: Double get() = minor.toDouble() / currency.minorUnitsPerMajor

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return Money(minor + other.minor, currency)
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return Money(minor - other.minor, currency)
    }

    override fun compareTo(other: Money): Int {
        requireSameCurrency(other)
        return minor.compareTo(other.minor)
    }

    private fun requireSameCurrency(other: Money) =
        require(currency == other.currency) { "Currency mismatch: ${currency.code} vs ${other.currency.code}" }

    companion object {
        fun zero(currency: Currency): Money = Money(0, currency)

        /** Builds money from a major-unit amount, rounding half away from zero to the currency's precision. */
        fun ofMajor(amount: Double, currency: Currency): Money =
            Money((amount * currency.minorUnitsPerMajor).roundToLong(), currency)
    }
}

/** The currencies TripMate supports, with their display symbol and number of decimal places. */
enum class Currency(val code: String, val symbol: String, val decimals: Int, val displayName: String) {
    USD("USD", "$", 2, "US Dollar"),
    EUR("EUR", "€", 2, "Euro"),
    GBP("GBP", "£", 2, "British Pound"),
    INR("INR", "₹", 2, "Indian Rupee"),
    JPY("JPY", "¥", 0, "Japanese Yen"),
    AUD("AUD", "A$", 2, "Australian Dollar"),
    CAD("CAD", "C$", 2, "Canadian Dollar"),
    CHF("CHF", "CHF ", 2, "Swiss Franc"),
    SGD("SGD", "S$", 2, "Singapore Dollar"),
    AED("AED", "AED ", 2, "UAE Dirham"),
    THB("THB", "฿", 2, "Thai Baht"),
    IDR("IDR", "Rp ", 0, "Indonesian Rupiah"),
    ;

    val minorUnitsPerMajor: Long
        get() {
            var result = 1L
            repeat(decimals) { result *= 10 }
            return result
        }

    companion object {
        fun fromCode(code: String): Currency? = entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

/**
 * Money for display. [formatLocalized] is what the apps show: the device's conventions via the platform
 * formatter. [format] is a fixed, locale-independent form ("₹12,345.50", "-¥1,200") used as the fallback
 * and where identical output everywhere matters (tests, exports).
 */
object MoneyFormatter {
    /**
     * Formats with the conventions of [localeTag] (BCP 47, e.g. "en-IN") or of the device when null:
     * Indian lakh grouping (₹12,34,567.00), decimal comma and trailing symbol in Germany (1.234,50 €),
     * and so on. Always shows the currency's full number of decimals. Falls back to [format].
     */
    fun formatLocalized(money: Money, localeTag: String? = null): String =
        platformFormatCurrency(money.minor, money.currency.code, money.currency.decimals, localeTag) ?: format(money)

    fun format(money: Money, withSymbol: Boolean = true): String {
        val currency = money.currency
        val absolute = abs(money.minor)
        val whole = absolute / currency.minorUnitsPerMajor
        val fraction = absolute % currency.minorUnitsPerMajor
        val grouped = whole.toString().reversed().chunked(3).joinToString(",").reversed()
        val decimals = if (currency.decimals > 0) "." + fraction.toString().padStart(currency.decimals, '0') else ""
        val sign = if (money.minor < 0) "-" else ""
        val symbol = if (withSymbol) currency.symbol else ""
        return "$sign$symbol$grouped$decimals"
    }

    /** Compact form for cards and charts: "$1.2K", "₹3.4M". Falls back to [format] under 10,000. */
    fun formatCompact(money: Money): String {
        val major = abs(money.major)
        val sign = if (money.minor < 0) "-" else ""
        return when {
            major >= 1_000_000 -> "$sign${money.currency.symbol}${oneDecimal(major / 1_000_000)}M"
            major >= 10_000 -> "$sign${money.currency.symbol}${oneDecimal(major / 1_000)}K"
            else -> format(money)
        }
    }

    private fun oneDecimal(value: Double): String {
        val tenths = (value * 10).roundToLong()
        return if (tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    }
}
