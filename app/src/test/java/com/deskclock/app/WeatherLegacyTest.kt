package com.deskclock.app

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherLegacyTest {
    @Test fun codes() {
        assertEquals(WeatherKind.CLEAR_DAY, weatherKind(0, true))
        assertEquals(WeatherKind.CLEAR_NIGHT, weatherKind(0, false))
        assertEquals(WeatherKind.THUNDERSTORM, weatherKind(95, true))
        assertEquals("DOM", weekdayAbbrevPt("2026-12-27"))
        assertEquals("SEG", weekdayAbbrevPt("2026-12-28"))
    }
}
