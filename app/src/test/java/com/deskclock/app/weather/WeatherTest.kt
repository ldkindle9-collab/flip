package com.deskclock.app.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test fun clearDayAndNight() {
        assertEquals(WeatherKind.CLEAR_DAY, weatherKind(0, true))
        assertEquals(WeatherKind.CLEAR_NIGHT, weatherKind(0, false))
        assertEquals("Céu limpo", weatherDescription(0, true))
        assertEquals("Noite limpa", weatherDescription(0, false))
    }

    @Test fun rainLevelsAndStorm() {
        assertEquals(WeatherKind.RAIN_LIGHT, weatherKind(61, true))
        assertEquals(WeatherKind.RAIN_MODERATE, weatherKind(63, true))
        assertEquals(WeatherKind.RAIN_HEAVY, weatherKind(65, true))
        assertEquals(WeatherKind.THUNDERSTORM, weatherKind(95, true))
        assertEquals(WeatherKind.SNOW, weatherKind(73, true))
        assertEquals(WeatherKind.FOG, weatherKind(45, true))
    }

    @Test fun weekdayAbbreviationPt() {
        // 2026-12-27 é domingo; 2026-12-28 é segunda-feira.
        assertEquals("DOM", weekdayAbbrevPt("2026-12-27"))
        assertEquals("SEG", weekdayAbbrevPt("2026-12-28"))
    }
}
