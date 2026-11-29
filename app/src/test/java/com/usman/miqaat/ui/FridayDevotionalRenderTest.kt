package com.usman.miqaat.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.test.*
import com.usman.miqaat.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZonedDateTime

/**
 * Renders every approved Friday devotional view (3 themes x 4 designs x phone/tablet x portrait/landscape = 48) from real
 * app state at a fixed Friday, plus Urdu RTL, 24-hour and 115% text variants, the weekday home and Gallery's Friday home.
 * PNGs go to build/friday-devotional-review/ for the side-by-side comparison against the approved boards.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class FridayDevotionalRenderTest : ComposeSupport() {
    private val sizes = listOf(
        Dev.PHONE_PORTRAIT to "w390dp-h844dp-port-xhdpi",
        Dev.PHONE_LANDSCAPE to "w844dp-h390dp-land-xhdpi",
        Dev.TABLET_PORTRAIT to "w800dp-h1200dp-port-xhdpi",
        Dev.TABLET_LANDSCAPE to "w1280dp-h800dp-land-xhdpi")
    private val themes = listOf(AppTheme.MIQAAT, AppTheme.KISWAH, AppTheme.CELESTIAL_MERIDIAN)

    private fun settings(theme: AppTheme, lang: Language = Language.EN) = AppSettings(theme = theme, language = lang,
        latitude = -33.93, longitude = 151.19, locationName = "Mascot, NSW", zoneId = "Australia/Sydney",
        locationSet = true, setupDone = true, jumuahEnabled = true, jumuahMinutes = 13 * 60 + 15,
        jumuahIqamahMinutes = 13 * 60 + 30, iqamahEnabled = true)

    private fun save(name: String) {
        rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        val f = File("build/friday-devotional-review/$name.png")
        f.parentFile.mkdirs()
        scenario.onActivity { a ->
            val v = a.findViewById<View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; b.recycle()
        }
        File(f.path + ".txt").writeText(rule.onRoot(true).printToString(100))
    }

    private fun renderDesign(theme: AppTheme, design: Int, dev: Dev, q: String, name: String, lang: Language = Language.EN,
                             use24: Boolean = false, fontScale: Float = 1f, now: ZonedDateTime? = null): String? {
        val s = settings(theme, lang).copy(use24h = use24)
        val at = now ?: ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone())
        val state = PrayerEngine.state(s, at)
        return try {
            show(dev, theme, fontScale = fontScale, rtl = lang == Language.UR, language = lang, qualifiers = q) {
                FridayDevotionalDisplay(state, s, HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}), design, {})
            }
            save(name)
            rule.onNodeWithTag("friday-devotional-audio-settings", true).assertIsDisplayed()
            val b = rule.onNodeWithTag("friday-devotional-audio-settings", true).fetchSemanticsNode().boundsInRoot
            assertTrue("audio control <48dp", b.height >= 48 * app.resources.displayMetrics.density - .5f && b.width >= 48 * app.resources.displayMetrics.density - .5f)
            null
        } catch (e: Throwable) { "$name: ${e.message?.take(300)}" } finally { runCatching { scenario.close() } }
    }

    @Test fun all48ApprovedViews() {
        val failures = mutableListOf<String>()
        for (theme in themes) for (design in 1..4) for ((dev, q) in sizes)
            renderDesign(theme, design, dev, q, "${theme.name}-d$design-${dev.label}")?.let { failures += it }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun urduRtl24HourAndLargeTextVariants() {
        val failures = mutableListOf<String>()
        for (theme in themes) for ((dev, q) in sizes) {
            renderDesign(theme, 2, dev, q, "var-${theme.name}-d2-${dev.label}-ur", lang = Language.UR)?.let { failures += it }
            renderDesign(theme, 4, dev, q, "var-${theme.name}-d4-${dev.label}-24h", use24 = true)?.let { failures += it }
            renderDesign(theme, 3, dev, q, "var-${theme.name}-d3-${dev.label}-115", fontScale = 1.15f)?.let { failures += it }
            renderDesign(theme, 1, dev, q, "var-${theme.name}-d1-${dev.label}-urdu24", lang = Language.UR, use24 = true)?.let { failures += it }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun statusStatesAcrossTheDay() {
        val failures = mutableListOf<String>()
        val (dev, q) = sizes[0]
        val times = listOf("morning" to ZonedDateTime.of(2026, 10, 30, 8, 5, 0, 0, settings(AppTheme.MIQAAT).zone()),
            "afterJumuah" to ZonedDateTime.of(2026, 10, 30, 14, 10, 0, 0, settings(AppTheme.MIQAAT).zone()),
            "maghribSoon" to ZonedDateTime.of(2026, 10, 30, 18, 20, 0, 0, settings(AppTheme.MIQAAT).zone()))
        for (theme in themes) for ((label, at) in times)
            renderDesign(theme, 4, dev, q, "state-${theme.name}-$label", now = at)?.let { failures += it }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun weekdayAndGalleryFridayHomesForRegression() {
        for (theme in AppTheme.entries) for ((dev, q) in sizes) {
            val s = settings(theme)
            for ((label, at) in listOf("thu" to ZonedDateTime.of(2026, 10, 29, 11, 47, 0, 0, s.zone()),
                "fri" to ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone()))) {
                if (label == "fri" && theme != AppTheme.PRAYER_GALLERY) continue
                val state = PrayerEngine.state(s, at)
                show(dev, theme, qualifiers = q) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalFridayRevealFrame provides 1f) {
                        HomeRouter(state, s, HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}), false, {})
                    }
                }
                save("home-${theme.name}-$label-${dev.label}")
                scenario.close()
            }
        }
    }
}
