package com.manihq.tripmate.domain

import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.MoneyFormatter
import kotlin.test.Test
import kotlin.test.assertEquals

/** Runs against NSNumberFormatter (full CLDR), which the JVM unit tests can't exercise. */
class LocalizedMoneyIosTest {
    @Test
    fun indianRupeesUseLakhGrouping() {
        assertEquals("₹12,34,567.00", MoneyFormatter.formatLocalized(Money(123_456_700, Currency.INR), "en-IN"))
    }
}
