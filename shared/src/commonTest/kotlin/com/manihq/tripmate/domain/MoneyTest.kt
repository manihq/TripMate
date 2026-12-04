package com.manihq.tripmate.domain

import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.MoneyFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MoneyTest {

    @Test
    fun ofMajorRoundsToCurrencyPrecision() {
        assertEquals(1235L, Money.ofMajor(12.346, Currency.USD).minor)
        assertEquals(1200L, Money.ofMajor(1199.5, Currency.JPY).minor)
    }

    @Test
    fun arithmeticRequiresSameCurrency() {
        assertEquals(Money(300, Currency.EUR), Money(100, Currency.EUR) + Money(200, Currency.EUR))
        assertFailsWith<IllegalArgumentException> { Money(100, Currency.EUR) + Money(100, Currency.USD) }
    }

    @Test
    fun formatsWithGroupingAndDecimals() {
        assertEquals("$1,234,567.05", MoneyFormatter.format(Money(123_456_705, Currency.USD)))
        assertEquals("¥450,000", MoneyFormatter.format(Money(450_000, Currency.JPY)))
        assertEquals("-₹99.50", MoneyFormatter.format(Money(-9_950, Currency.INR)))
        assertEquals("0.00", MoneyFormatter.format(Money(0, Currency.EUR), withSymbol = false))
    }

    @Test
    fun compactFormatUsesThousandsAndMillions() {
        assertEquals("$9,999.00", MoneyFormatter.formatCompact(Money(999_900, Currency.USD)))
        assertEquals("$12.5K", MoneyFormatter.formatCompact(Money(1_250_000, Currency.USD)))
        assertEquals("¥3M", MoneyFormatter.formatCompact(Money(3_000_000, Currency.JPY)))
    }
}
