package com.usman.miqaat.ui

import com.usman.miqaat.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.ZonedDateTime

/** Pure rules: the Jumu'ah countdown targets the configured time (never Dhuhr), and only on the app-local civil Friday. */
class FridayDevotionalModelTest {
    private fun s(tz: String = "Australia/Sydney", iqamah: Boolean = true, jumuah: Boolean = true) = AppSettings(
        theme = AppTheme.MIQAAT, latitude = -33.93, longitude = 151.19, locationName = "Mascot, NSW", zoneId = tz,
        locationSet = true, setupDone = true, jumuahEnabled = jumuah, jumuahMinutes = 13 * 60 + 15,
        jumuahIqamahMinutes = 13 * 60 + 30, iqamahEnabled = iqamah)
    private fun at(set: AppSettings, d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 10, d, h, m, 0, 0, set.zone())

    @Test fun countdownTargetsCongregationTimeNotDhuhr() {
        val set = s(); val now = at(set, 30, 11, 47)
        val st = PrayerEngine.state(set, now)
        val (target, congregation) = fridayJumuahTarget(set, st)!!
        assertTrue(congregation)
        assertEquals(13, target.hour); assertEquals(30, target.minute)
        assertNotEquals(st.today[Prayer.DHUHR].toInstant(), target.toInstant())
        val status = fridayStatus(set, st) as FridayStatus.JumuahIn
        assertEquals(Duration.ofMinutes(103), status.remaining)
        assertEquals("1:43", clockDuration(status.remaining))
    }

    @Test fun withoutIqamahTheLabelIsAzaanNotJumuahPrayer() {
        val set = s(iqamah = false); val st = PrayerEngine.state(set, at(set, 30, 11, 47))
        val (_, congregation) = fridayJumuahTarget(set, st)!!
        assertFalse(congregation)
        val (label, _) = fridayStatusLabel(fridayStatus(set, st)!!, false)
        assertTrue(label.contains("AZAAN"))
    }

    @Test fun noConfiguredJumuahMeansNoCountdown() {
        val set = s(jumuah = false); val st = PrayerEngine.state(set, at(set, 30, 11, 47))
        assertNull(fridayJumuahTarget(set, st))
        assertTrue(fridayStatus(set, st) is FridayStatus.JumuahDay)
        assertEquals(JumuahCtaState.DAY, fridayCtaState(set, st))
    }

    @Test fun statusAcrossFridayAndOtherDays() {
        val set = s()
        assertNull(fridayStatus(set, PrayerEngine.state(set, at(set, 29, 11, 47))))   // Thursday
        assertNull(fridayStatus(set, PrayerEngine.state(set, at(set, 31, 11, 47))))   // Saturday
        assertTrue(fridayStatus(set, PrayerEngine.state(set, at(set, 30, 14, 10))) is FridayStatus.JumuahDay)
        assertTrue(fridayStatus(set, PrayerEngine.state(set, at(set, 30, 18, 30))) is FridayStatus.MaghribSoon)
        assertNull(fridayStatus(set, PrayerEngine.state(set, at(set, 30, 20, 30))))   // after Maghrib
    }

    @Test fun ctaNeverSaysSoonOutsideNinetyMinutes() {
        val set = s()
        assertEquals(JumuahCtaState.PRAYER_TODAY, fridayCtaState(set, PrayerEngine.state(set, at(set, 30, 8, 0))))
        assertEquals(JumuahCtaState.PRAYER_SOON, fridayCtaState(set, PrayerEngine.state(set, at(set, 30, 12, 15))))
        assertEquals(JumuahCtaState.AFTER, fridayCtaState(set, PrayerEngine.state(set, at(set, 30, 14, 0))))
    }

    @Test fun civilFridayFollowsTheAppTimezoneNotTheDevice() {
        val set = s("Pacific/Auckland")
        // 23:30 Thursday in UTC is already Friday in Auckland (UTC+13): the app-local day wins.
        val utc = ZonedDateTime.of(2026, 10, 29, 12, 0, 0, 0, java.time.ZoneOffset.UTC)
        val st = PrayerEngine.state(set, utc)
        assertNotNull(fridayStatus(set, st))
    }

    @Test fun wordingIsLiveAndThemed() {
        for (theme in listOf(AppTheme.MIQAAT, AppTheme.KISWAH, AppTheme.CELESTIAL_MERIDIAN)) for (d in 1..4) for (ur in listOf(false, true)) {
            val c = devotionalCopy(theme, d, ur, tablet = d % 2 == 0)
            assertTrue("$theme $d arabic", c.arabic.isNotBlank()); assertTrue("$theme $d heading", c.heading.isNotBlank())
        }
        assertTrue(devotionalCopy(AppTheme.KISWAH, 4, false).arabic.contains("\n"))
        assertTrue(devotionalPalette(AppTheme.KISWAH).base != devotionalPalette(AppTheme.MIQAAT).base)
    }
}
