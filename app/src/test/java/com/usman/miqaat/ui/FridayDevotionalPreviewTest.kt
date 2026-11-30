package com.usman.miqaat.ui

import com.usman.miqaat.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZonedDateTime

/** Settings > Try it now: the Friday devotional preview works on any day, for the three devotional themes only. */
class FridayDevotionalPreviewTest {
    private fun s(theme: AppTheme, jumuah: Boolean = false) = AppSettings(
        theme = theme, latitude = -33.93, longitude = 151.19, locationName = "Mascot, NSW", zoneId = "Australia/Sydney",
        locationSet = true, setupDone = true, jumuahEnabled = jumuah, jumuahMinutes = 13 * 60 + 15,
        jumuahIqamahMinutes = 13 * 60 + 30, iqamahEnabled = true, fridayReminders = false)

    @Test fun onlyTheThreeDevotionalThemesCanPreview() {
        assertTrue(fridayDevotionalPreviewAvailable(AppTheme.MIQAAT))
        assertTrue(fridayDevotionalPreviewAvailable(AppTheme.KISWAH))
        assertTrue(fridayDevotionalPreviewAvailable(AppTheme.CELESTIAL_MERIDIAN))
        assertFalse(fridayDevotionalPreviewAvailable(AppTheme.PRAYER_GALLERY))
    }

    @Test fun previewIsAFridayWithALiveCountdownEvenOnAWednesdayWithRemindersOff() {
        for (theme in listOf(AppTheme.MIQAAT, AppTheme.KISWAH, AppTheme.CELESTIAL_MERIDIAN)) {
            val saved = s(theme)
            val wednesday = ZonedDateTime.of(2026, 10, 28, 9, 0, 0, 0, saved.zone())
            assertEquals(DayOfWeek.WEDNESDAY, wednesday.dayOfWeek)
            val p = jummahPreviewSettings(saved)
            val state = PrayerEngine.state(p, jummahPreviewTime(p, wednesday))
            assertEquals(DayOfWeek.FRIDAY, state.now.withZoneSameInstant(p.zone()).dayOfWeek)
            assertTrue("$theme preview must be eligible for the devotional display", fridayDevotionalEligible(p, state.now))
            assertTrue("$theme preview shows the Jumu'ah countdown", fridayStatus(p, state) is FridayStatus.JumuahIn)
        }
    }

    @Test fun previewDoesNotChangeTheSavedSettings() {
        val saved = s(AppTheme.KISWAH)
        jummahPreviewSettings(saved)
        assertFalse(saved.jumuahEnabled); assertFalse(saved.fridayReminders)
    }
}
