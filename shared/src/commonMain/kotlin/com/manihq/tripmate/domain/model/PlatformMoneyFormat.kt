package com.manihq.tripmate.domain.model

/**
 * Formats [minor] units of [currencyCode] with the platform's currency formatter, in the locale named by the
 * BCP 47 [localeTag] (e.g. "en-IN", "de-DE") or the device locale when null. Shows exactly [decimals]
 * fraction digits. Returns null if the platform can't format it, so callers can fall back.
 *
 * Android: java.text.NumberFormat. iOS: NSNumberFormatter. Both use CLDR data, so the apps agree.
 */
internal expect fun platformFormatCurrency(minor: Long, currencyCode: String, decimals: Int, localeTag: String?): String?
