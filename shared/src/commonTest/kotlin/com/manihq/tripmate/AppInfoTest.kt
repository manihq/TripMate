package com.manihq.tripmate

import com.manihq.tripmate.core.AppInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class AppInfoTest {
    @Test
    fun appNameIsTripMate() {
        assertEquals("TripMate", AppInfo.NAME)
    }
}
