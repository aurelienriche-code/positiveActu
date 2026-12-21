package fr.positiveactu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FlashScheduleTest {

    private val paris = TimeZone.getTimeZone("Europe/Paris")
    private val hourMs = 3_600_000L

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(paris).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private fun delay(nowMs: Long, minuteOfDay: Int = FlashSchedule.DEFAULT_MINUTE_OF_DAY): Long =
        FlashSchedule.nextTriggerAt(nowMs, minuteOfDay, paris) - nowMs

    @Test
    fun beforeEight_waitsUntilEightToday() {
        assertEquals(2 * hourMs, delay(at(2026, 11, 29, 6)))
    }

    @Test
    fun afterEight_waitsUntilEightTomorrow() {
        assertEquals(14 * hourMs + 30 * 60_000L, delay(at(2026, 11, 29, 17, 30)))
    }

    @Test
    fun exactlyEight_schedulesTomorrow() {
        assertEquals(24 * hourMs, delay(at(2026, 11, 29, 8)))
    }

    @Test
    fun acrossDaylightSavingChange_keepsLocalEightOClock() {
        // Nuit du 28 au 29 mars 2026 : passage à l'heure d'été. De 20 h à 8 h il y a 12 h
        // d'horloge, mais seulement 11 h réelles : le Flash reste à 8 h locales.
        assertEquals(11 * hourMs, delay(at(2026, 3, 28, 20)))
    }

    @Test
    fun customTime_usesHourAndMinute() {
        assertEquals(45 * 60_000L, delay(at(2026, 11, 29, 18), minuteOfDay = 18 * 60 + 45))
        assertEquals(24 * hourMs - 15 * 60_000L, delay(at(2026, 11, 29, 19), minuteOfDay = 18 * 60 + 45))
    }

    @Test
    fun format_omitsZeroMinutesAndPadsOthers() {
        assertEquals("8 h", FlashSchedule.format(8 * 60))
        assertEquals("18 h 05", FlashSchedule.format(18 * 60 + 5))
        assertEquals("0 h", FlashSchedule.format(0))
    }
}
