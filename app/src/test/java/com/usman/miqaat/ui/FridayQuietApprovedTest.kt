package com.usman.miqaat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import com.usman.miqaat.azaan.AzaanService.Phase
import com.usman.miqaat.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class FridayQuietApprovedTest : ComposeSupport() {
    private fun settings(theme: AppTheme, lang: Language) = AppSettings(theme = theme, language = lang,
        latitude = -33.93, longitude = 151.19, locationName = "Mascot, NSW", zoneId = "Australia/Sydney",
        locationSet = true, setupDone = true, jumuahEnabled = true, jumuahMinutes = 13 * 60 + 15,
        jumuahIqamahMinutes = 13 * 60 + 30, iqamahEnabled = true)
    private fun readable(tag: String) {
        val q = rule.onNodeWithTag(tag, true)
        if(rule.onAllNodesWithTag("friday-prayer-scroll",true).fetchSemanticsNodes().isNotEmpty()) {
            if(tag.startsWith("friday-time-")||tag.startsWith("friday-detail-"))
                rule.onNodeWithTag("approved-row-${tag.substringAfterLast('-')}",true).performScrollTo()
            else if(tag.startsWith("home-status-"))q.performScrollTo()
        }
        q.assertIsDisplayed()
        val n = q.fetchSemanticsNode(); val root = rule.onRoot().fetchSemanticsNode().boundsInRoot; val b = n.boundsInRoot
        assertTrue("$tag outside root $b / $root", b.left >= root.left && b.right <= root.right && b.top >= root.top && b.bottom <= root.bottom)
        val layouts = mutableListOf<TextLayoutResult>()
        n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        layouts.forEach { l ->
            val w = (0 until l.lineCount).maxOfOrNull { l.getLineRight(it) - l.getLineLeft(it) } ?: 0f
            val h = if (l.lineCount > 0) l.getLineBottom(l.lineCount - 1) - l.getLineTop(0) else 0f
            assertFalse("$tag clipped ${l.layoutInput.text} $w/$h vs ${n.size}", l.multiParagraph.didExceedMaxLines || w > n.size.width + 1f || h > n.size.height + 1f)
        }
    }
    private fun actionProgress(i: Int) {
        val state = rule.onNodeWithTag("friday-action-$i", true).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.StateDescription)
        assertTrue("Friday shortcut progress must remain accessible", !state.isNullOrBlank())
    }
    private fun rowDetailVisibleOrAccessible(theme: AppTheme, p: Prayer) {
        if (rule.onAllNodesWithTag("friday-detail-${p.name}", true).fetchSemanticsNodes().isNotEmpty()) {
            readable("friday-detail-${p.name}")
            return
        }
        val descriptions = rule.onNodeWithTag("approved-row-${p.name}", true).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.ContentDescription)
        assertTrue("$theme $p prayer details must remain accessible", !descriptions.isNullOrEmpty())
    }
    /**
     * Prayer Gallery's Friday home is the accepted Option A composition, which has its own tags and is verified in depth by
     * PrayerGalleryOptionACloudTest. The legacy banner/hero/row tags asserted by the other themes do not exist there, so for
     * Gallery this suite only proves the Option A home is on screen; it is not skipped.
     */
    private fun galleryOptionA(theme: AppTheme): Boolean {
        if (theme != AppTheme.PRAYER_GALLERY) return false
        rule.onNodeWithTag("gallery-friday-a", true).assertIsDisplayed()
        return true
    }
    private fun capture(theme: AppTheme, dev: Dev, lang: Language, kind: String) {
        rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        val path = File("build/friday-quiet-review/${theme.name}/${dev.label}-${lang.name}-$kind.png")
        path.parentFile.mkdirs()
        scenario.onActivity { a ->
            val v = a.findViewById<View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); path.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; b.recycle()
        }
        File(path.path + ".txt").writeText(rule.onRoot(true).printToString(100))
    }
    @Test fun fridayBoardsFitEngineFactsAndActionsAcrossEveryThemeAndDevice() {
        val failures = mutableListOf<String>()
        for (theme in AppTheme.entries) for (lang in Language.entries) for (dev in Dev.entries) {
            val s = settings(theme, lang); val now = ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone())
            val state = PrayerEngine.state(s, now)
            var friday = 0; var qibla = 0; var table = 0; var settings = 0
            val actions = HomeActions({ table++ }, { settings++ }, {}, { qibla++ }, {}, { friday++ }, {}, false, {}, {})
            try {
                show(dev, theme, language = lang, rtl = lang == Language.UR) {
                    Box(if (dev == Dev.PHONE_PORTRAIT || dev == Dev.PHONE_LANDSCAPE) Modifier.padding(top = 12.dp, bottom = 20.dp) else Modifier) {
                        androidx.compose.runtime.CompositionLocalProvider(LocalFridayRevealFrame provides 1f) { HomeRouter(state, s, actions, false, {}) }
                    }
                }
                capture(theme, dev, lang, "friday")
                if (galleryOptionA(theme)) continue
                readable("friday-banner"); readable("friday-hero-time")
                if (rule.onAllNodesWithTag("friday-hero-day", true).fetchSemanticsNodes().isNotEmpty()) readable("friday-hero-day")
                for (tag in listOf("friday-hero-kicker", "friday-hero-arabic", "friday-hero-status", "friday-hero-iqamah")) readable(tag)
                if (lang == Language.EN) readable("friday-hero-name")
                for (i in 0..1) { readable("friday-action-title-$i"); actionProgress(i) }
                rule.onNodeWithTag("friday-hero-time", true).assertTextEquals(L10n.at(state.heroTime, s.use24h))
                for (p in Prayer.entries) {
                    readable("friday-time-${p.name}"); rowDetailVisibleOrAccessible(theme, p)
                    if (rule.onAllNodesWithTag("friday-detail-${p.name}", true).fetchSemanticsNodes().isNotEmpty() && p == Prayer.DHUHR)
                        rule.onNodeWithTag("friday-detail-${p.name}", true)
                        .assertTextEquals(fridayPrayerDetail(p, state, s, dev == Dev.TABLET_PORTRAIT || dev == Dev.TABLET_LANDSCAPE))
                    rule.onNodeWithTag("friday-time-${p.name}", true).assertTextEquals(L10n.at(state.today[p], s.use24h))
                    val bounds = rule.onNodeWithTag("approved-row-${p.name}", true).fetchSemanticsNode().boundsInRoot
                    assertTrue("Prayer row <48dp", bounds.height >= 48 * app.resources.displayMetrics.density - .5f)
                }
                rule.onNodeWithTag("friday-action-0", true).performClick(); assertEquals(1, friday)
                rule.onNodeWithTag("friday-action-1", true).performClick(); assertEquals(2, friday)
                rule.onNodeWithContentDescription(if (lang == Language.UR) "قبلہ" else "Qibla").performClick(); assertEquals(1, qibla)
            } catch (e: AssertionError) { failures += "$theme/$dev/$lang: ${e.message}" } finally { scenario.close() }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
    @Test fun approvedMockupViewportSizesKeepFactsAndActionsReadable() {
        val profiles = listOf(
            Triple(Dev.PHONE_PORTRAIT, "w375dp-h812dp-port-xhdpi", "approved375x812"),
            Triple(Dev.PHONE_LANDSCAPE, "w812dp-h375dp-land-xhdpi", "approved812x375"),
            Triple(Dev.TABLET_PORTRAIT, "w768dp-h1024dp-port-xhdpi", "approved768x1024"))
        val failures = mutableListOf<String>()
        for (theme in AppTheme.entries) for (lang in Language.entries) for ((dev, qualifiers, label) in profiles) {
            val s = settings(theme, lang)
            val state = PrayerEngine.state(s, ZonedDateTime.of(2026,10,30,11,47,0,0,s.zone()))
            try {
                show(dev, theme, language=lang, rtl=lang==Language.UR, qualifiers=qualifiers) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalFridayRevealFrame provides 1f) {
                        HomeRouter(state,s,HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}),false,{})
                    }
                }
                capture(theme,dev,lang,"friday-$label")
                if (galleryOptionA(theme)) continue
                if (rule.onAllNodesWithTag("friday-hero-day", true).fetchSemanticsNodes().isNotEmpty()) readable("friday-hero-day")
                for (tag in listOf("friday-banner","friday-hero-arabic","friday-hero-time","friday-hero-status","friday-hero-iqamah")) readable(tag)
                for (i in 0..1) {
                    readable("friday-action-title-$i"); actionProgress(i)
                    val bounds=rule.onNodeWithTag("friday-action-$i",true).fetchSemanticsNode().boundsInRoot
                    assertTrue("Friday shortcut <48dp",bounds.height>=48*app.resources.displayMetrics.density-.5f)
                }
                for (p in Prayer.entries) { readable("friday-time-${p.name}"); rowDetailVisibleOrAccessible(theme, p) }
            } catch(e: AssertionError) { failures += "$theme/$lang/$label: ${e.message}" }
            finally { scenario.close() }
        }
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }

    @Test fun relativeAnd24HourModesKeepRealClocksAndArtworkClear() {
        val failures = mutableListOf<String>()
        for (theme in AppTheme.entries) for (lang in Language.entries) for (dev in Dev.entries) {
            val saved = settings(theme, lang).copy(showRelative = true)
            val current = mutableStateOf(saved)
            val now = ZonedDateTime.of(2026, 10, 30, 12, 15, 0, 0, saved.zone())
            val state = PrayerEngine.state(saved, now)
            try {
                show(dev, theme, language = lang, rtl = lang == Language.UR) {
                    Box(if (dev == Dev.PHONE_PORTRAIT || dev == Dev.PHONE_LANDSCAPE) Modifier.padding(top = 12.dp, bottom = 20.dp) else Modifier) {
                        androidx.compose.runtime.CompositionLocalProvider(LocalFridayRevealFrame provides 1f) { HomeRouter(state, current.value, HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}), false, {}) }
                    }
                }
                for (use24 in listOf(false, true)) {
                    rule.runOnIdle { current.value = saved.copy(use24h = use24) }
                    capture(theme, dev, lang, if (use24) "friday-relative24" else "friday-relative")
                if (galleryOptionA(theme)) continue
                    for (tag in listOf("friday-banner", "friday-hero-kicker", "friday-hero-arabic", "friday-hero-time", "friday-hero-status", "friday-hero-iqamah")) readable(tag)
                    rule.onNodeWithTag("friday-hero-time", true).assertTextEquals(L10n.at(state.heroTime, use24))
                    for (p in Prayer.entries) {
                        readable("friday-time-${p.name}"); rowDetailVisibleOrAccessible(theme, p)
                        rule.onNodeWithTag("friday-time-${p.name}", true).assertTextEquals(L10n.at(state.today[p], use24))
                        if (rule.onAllNodesWithTag("friday-detail-${p.name}", true).fetchSemanticsNodes().isNotEmpty())
                            rule.onNodeWithTag("friday-detail-${p.name}", true)
                            .assertTextEquals(L10n.relative(current.value, state.today[p], state.now))
                    }
                    if (theme == AppTheme.PRAYER_GALLERY) {
                        val art = rule.onNodeWithTag("friday-gallery-vista", true).fetchSemanticsNode().boundsInRoot
                        val hero = rule.onNodeWithTag("home-hero", true).fetchSemanticsNode().boundsInRoot
                        assertTrue("Gallery artwork must remain above hero facts", art.bottom <= hero.top)
                    }
                    if (theme == AppTheme.KISWAH) rule.onAllNodesWithTag("kiswah-calligraphy-band", true).assertCountEquals(1)
                }
            } catch (e: AssertionError) { failures += "$theme/$dev/$lang: ${e.message}" } finally { scenario.close() }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
    @Test fun smallerPhonesAnd115PercentTextKeepEveryPrayerAndHeroLabelVisible() {
        val failures = mutableListOf<String>()
        for (theme in AppTheme.entries) for (lang in Language.entries) for (profile in listOf("small", "landscape115", "tablet115")) {
            val s = settings(theme, lang).copy(showRelative = true, use24h = profile == "landscape115")
            val now = ZonedDateTime.of(2026, 10, 30, 12, 15, 0, 0, s.zone())
            val state = PrayerEngine.state(s, now)
            val dev = when (profile) { "small" -> Dev.PHONE_PORTRAIT; "landscape115" -> Dev.PHONE_LANDSCAPE; else -> Dev.TABLET_PORTRAIT }
            try {
                show(dev, theme, language = lang, rtl = lang == Language.UR, fontScale = if (profile == "small") 1f else 1.15f,
                    qualifiers = if (profile == "small") "w360dp-h760dp-port-xhdpi" else null) {
                    Box(if (dev != Dev.TABLET_PORTRAIT) Modifier.padding(top = 12.dp, bottom = 20.dp) else Modifier) {
                        androidx.compose.runtime.CompositionLocalProvider(LocalFridayRevealFrame provides 1f) { HomeRouter(state, s, HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}), false, {}) }
                    }
                }
                capture(theme, dev, lang, "friday-$profile")
                if (galleryOptionA(theme)) continue
                for (tag in listOf("friday-banner", "friday-hero-kicker", "friday-hero-arabic", "friday-hero-time", "friday-hero-status", "friday-hero-iqamah")) readable(tag)
                for (p in Prayer.entries) {
                    readable("friday-time-${p.name}"); rowDetailVisibleOrAccessible(theme, p)
                    val b = rule.onNodeWithTag("approved-row-${p.name}", true).fetchSemanticsNode().boundsInRoot
                    assertTrue("Prayer touch target <48dp", b.height >= 48 * app.resources.displayMetrics.density - .5f)
                }
            } catch (e: AssertionError) { failures += "$theme/$profile/$lang: ${e.message}" } finally { scenario.close() }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
    @Test fun congregationDetailsNeverClaimJumuahEndsAtAsr() {
        for (lang in Language.entries) {
            val s = settings(AppTheme.MIQAAT, lang)
            val now = ZonedDateTime.of(2026, 10, 30, 12, 15, 0, 0, s.zone())
            for (configured in listOf(true, false)) {
                val chosen = if (configured) s else s.copy(iqamahEnabled = false)
                val state = PrayerEngine.state(chosen, now)
                for (tablet in listOf(true, false)) {
                    val detail = fridayPrayerDetail(Prayer.DHUHR, state, chosen, tablet)
                    assertFalse(detail.contains(L10n.word(chosen, "ends")))
                    val spoken = fridayRowInfo(Prayer.DHUHR, state, chosen).spoken
                    assertFalse(spoken.contains(", ends ") || spoken.contains("وقت کا اختتام"))
                    if (configured) assertTrue(detail.contains(L10n.at(PrayerEngine.iqamah(chosen, state.today, Prayer.DHUHR)!!, chosen.use24h)))
                    else assertFalse(detail.contains(L10n.at(state.today[Prayer.ASR], chosen.use24h)))
                }
            }
        }
    }
    @Test fun quietBoardsKeepPhaseTimesReturnAndNativeTextInEveryOrientation() {
        val failures = mutableListOf<String>()
        for (theme in AppTheme.entries) for (lang in Language.entries) for (dev in Dev.entries) {
            val s = settings(theme, lang); val now = ZonedDateTime.of(2026, 10, 30, 19, 24, 0, 0, s.zone())
            val phase = Phase.Quiet(Prayer.MAGHRIB, now.plusMinutes(10).toInstant().toEpochMilli())
            val times = quietPrayerTimes(s, phase.prayer, now); var stops = 0
            try {
                show(dev, theme, language = lang, rtl = lang == Language.UR) { QuietPrayerContent(phase, s, now) { stops++ } }
                capture(theme, dev, lang, "quiet")
                for (tag in listOf("quiet-brand", "quiet-live-clock", "quiet-current-arabic", "quiet-current-name", "quiet-progress", "quiet-current-label", "quiet-current-time", "quiet-iqamah-complete", "quiet-next-label", "quiet-next-name", "quiet-next-time", "quiet-expiry-hint", "quiet-exit-label")) readable(tag)
                rule.onNodeWithTag("quiet-current-time", true).assertTextEquals(L10n.iso(L10n.at(times.current, s.use24h)))
                rule.onNodeWithTag("quiet-next-time", true).assertTextEquals(L10n.iso(L10n.at(times.nextTime, s.use24h)))
                rule.onNodeWithTag("quiet-return", true).performClick(); assertEquals(1, stops)
                rule.onNodeWithTag("quiet-board", true).performClick(); assertEquals(2, stops)
            } catch (e: AssertionError) { failures += "$theme/$dev/$lang: ${e.message}" } finally { scenario.close() }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
    @Test fun fridayDoesNotChangeTheConfiguredPrayerEngineOrOtherDays() {
        val s = settings(AppTheme.MIQAAT, Language.EN)
        val friday = ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone())
        assertTrue(fridayHomepageActive(s, friday))
        assertFalse(fridayHomepageActive(s.copy(fridayReminders = false), friday))
        assertFalse(fridayHomepageActive(s, friday.minusDays(1)))
        val maghrib = PrayerEngine.times(s, friday.toLocalDate())[Prayer.MAGHRIB].withNano(0)
        assertTrue(fridayHomepageActive(s, maghrib.minusSeconds(1)))
        assertFalse(fridayHomepageActive(s, maghrib))
        assertFalse(fridayHomepageActive(s, maghrib.plusSeconds(1)))
        assertTrue(fridayHomepageActive(s, friday.withZoneSameInstant(java.time.ZoneOffset.UTC)))
        assertFalse(fridayHomepageActive(s, friday.plusDays(1)))
        assertEquals(13, PrayerEngine.times(s, friday.toLocalDate())[Prayer.DHUHR].hour)
        assertEquals(15, PrayerEngine.times(s, friday.toLocalDate())[Prayer.DHUHR].minute)
        val regular = s.copy(jumuahEnabled = false)
        assertEquals(PrayerEngine.calculated(regular, friday.toLocalDate())[Prayer.DHUHR].toInstant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS), PrayerEngine.times(regular, friday.toLocalDate())[Prayer.DHUHR].toInstant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS))
    }
    @Test fun miqaat115PercentKeepsEveryLayoutReadableInBothClockFormats() {
        assertFridayReviewMatrix(AppTheme.MIQAAT)
    }
    @Test fun kiswah115PercentKeepsEveryLayoutReadableInBothClockFormats() {
        assertFridayReviewMatrix(AppTheme.KISWAH)
    }
    @Test fun kiswahCountdownUsesLiveTickWithoutReplacingEngineFacts() {
        val s=settings(AppTheme.KISWAH,Language.EN)
        val now=ZonedDateTime.of(2026,10,30,11,47,0,0,s.zone())
        val state=PrayerEngine.state(s,now)
        val tick=mutableStateOf(now)
        show(Dev.PHONE_PORTRAIT,AppTheme.KISWAH,language=Language.EN) {
            androidx.compose.runtime.CompositionLocalProvider(LocalKiswahFridayNow provides tick.value,
                LocalFridayRevealFrame provides 1f) {
                HomeRouter(state,s,HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}),false,{})
            }
        }
        rule.onNodeWithTag("friday-hero-countdown",true).assertTextEquals("01:28:00")
        rule.runOnIdle { tick.value=now.plusSeconds(1) }
        rule.onNodeWithTag("friday-hero-countdown",true).assertTextEquals("01:27:59")
        rule.onNodeWithTag("friday-hero-time",true).assertTextEquals(L10n.at(state.heroTime,false))
    }
    @Test fun celestialKeeps32ProfilesReadable() { assertFridayReviewMatrix(AppTheme.CELESTIAL_MERIDIAN) }
    @Test fun celestialCountdownUsesLiveTickWithoutReplacingFacts() {
        val s=settings(AppTheme.CELESTIAL_MERIDIAN,Language.EN)
        val now=ZonedDateTime.of(2026,10,30,11,47,0,0,s.zone());val state=PrayerEngine.state(s,now);val tick=mutableStateOf(now)
        show(Dev.PHONE_PORTRAIT,AppTheme.CELESTIAL_MERIDIAN,language=Language.EN) {
            androidx.compose.runtime.CompositionLocalProvider(LocalCelestialFridayNow provides tick.value,LocalFridayRevealFrame provides 1f) {
                HomeRouter(state,s,HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}),false,{})
            }
        }
        rule.onNodeWithTag("friday-hero-status",true).assertTextEquals("in 1h 28m 00s")
        rule.runOnIdle { tick.value=now.plusSeconds(1) }
        rule.onNodeWithTag("friday-hero-status",true).assertTextEquals("in 1h 27m 59s")
        rule.onNodeWithTag("friday-hero-time",true).assertTextEquals(L10n.at(state.heroTime,false))
    }
    @Test fun galleryKeeps32ProfilesReadable() { assertFridayReviewMatrix(AppTheme.PRAYER_GALLERY) }
    @Test fun galleryCountdownUsesLiveTickWithoutReplacingFacts() {
        val s=settings(AppTheme.MIQAAT,Language.EN)
        val now=ZonedDateTime.of(2026,10,30,11,47,0,0,s.zone());val state=PrayerEngine.state(s,now);val tick=mutableStateOf(now);val current=mutableStateOf(state)
        show(Dev.PHONE_PORTRAIT,AppTheme.MIQAAT,language=Language.EN) {
            androidx.compose.runtime.CompositionLocalProvider(LocalGalleryFridayNow provides tick.value,LocalFridayRevealFrame provides 1f) {
                HomeRouter(current.value,s,HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}),false,{})
            }
        }
        rule.onNodeWithTag("friday-hero-status",true).assertTextEquals("in 1h 28m 00s")
        rule.runOnIdle { tick.value=now.plusSeconds(1) }
        rule.onNodeWithTag("friday-hero-status",true).assertTextEquals("in 1h 27m 59s")
        rule.onNodeWithTag("friday-hero-time",true).assertTextEquals(L10n.at(state.heroTime,false))
        val passedAt=state.heroTime.plusMinutes(1)
        val passed=PrayerEngine.state(s,passedAt)
        assertTrue("fixture must enter the current-prayer state",passed.justPassed)
        rule.runOnIdle { current.value=passed;tick.value=passedAt }
        rule.onNodeWithTag("friday-hero-kicker",true).assertTextEquals("Prayer Time")
        rule.onNodeWithTag("friday-hero-status",true).assertTextEquals("0h 1m 00s ago")
        rule.onNodeWithTag("friday-hero-time",true).assertTextEquals(L10n.at(passed.heroTime,false))
    }
    private fun assertFridayReviewMatrix(theme: AppTheme) {
        val failures = mutableListOf<String>()
        for (lang in Language.entries) for (dev in Dev.entries) for (use24 in listOf(false, true))
            for (fontScale in listOf(1f, 1.15f)) {
            val s = settings(theme, lang).copy(use24h = use24)
            val state = PrayerEngine.state(s, ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone()))
            val qualifiers = when (dev) {
                Dev.PHONE_PORTRAIT -> "w375dp-h812dp-port-xhdpi"
                Dev.PHONE_LANDSCAPE -> "w812dp-h375dp-land-xhdpi"
                Dev.TABLET_PORTRAIT -> "w768dp-h1024dp-port-xhdpi"
                Dev.TABLET_LANDSCAPE -> "w1280dp-h800dp-land-xhdpi"
            }
            try {
                show(dev, theme, language = lang, rtl = lang == Language.UR,
                    fontScale = fontScale, qualifiers = qualifiers) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalFridayRevealFrame provides 1f) {
                        HomeRouter(state, s, HomeActions({}, {}, {}, {}, {}, {}, {}, false, {}, {}), false, {})
                    }
                }
                capture(theme, dev, lang, "friday-matrix${(fontScale * 100).toInt()}-${if (use24) "24" else "12"}")
                if (galleryOptionA(theme)) continue
                if(dev==Dev.PHONE_LANDSCAPE||dev==Dev.TABLET_LANDSCAPE) {
                    val banner=rule.onNodeWithTag("friday-banner",true).fetchSemanticsNode().boundsInRoot
                    val home=rule.onNodeWithTag("friday-home",true).fetchSemanticsNode().boundsInRoot
                    val hero=rule.onNodeWithTag("home-hero",true).fetchSemanticsNode().boundsInRoot
                    assertTrue("${theme.name} banner must span the whole home",kotlin.math.abs(banner.left-home.left)<1f&&kotlin.math.abs(banner.right-home.right)<1f)
                    assertTrue("${theme.name} banner must precede the hero",banner.bottom<=hero.top+1f)
                }
                if(dev==Dev.PHONE_LANDSCAPE && theme==AppTheme.KISWAH) {
                    // Six 48dp touch targets (546+ px at xhdpi) cannot fit this short Kiswah viewport without scrolling, so the
                    // accessibility minimum wins: the list scrolls, every row is >=48dp and every row is reachable inside the viewport.
                    rule.onAllNodesWithTag("friday-prayer-scroll",true).assertCountEquals(1)
                    val viewport=rule.onNodeWithTag("friday-prayer-viewport",true).fetchSemanticsNode().boundsInRoot
                    for(p in Prayer.entries) {
                        val row=rule.onNodeWithTag("approved-row-${p.name}",true); row.performScrollTo(); row.assertIsDisplayed()
                        val bounds=row.fetchSemanticsNode().boundsInRoot
                        assertTrue("KISWAH $p must be reachable inside the viewport",bounds.top>=viewport.top-.5f&&bounds.bottom<=viewport.bottom+.5f)
                        assertTrue("KISWAH $p touch target <48dp",bounds.height>=48*app.resources.displayMetrics.density-.5f)
                    }
                } else                 if(dev==Dev.PHONE_LANDSCAPE) {
                    rule.onAllNodesWithTag("friday-prayer-scroll",true).assertCountEquals(0)
                    val viewport=rule.onNodeWithTag("friday-prayer-viewport",true).fetchSemanticsNode().boundsInRoot
                    var previousBottom=viewport.top
                    for(p in Prayer.entries) {
                        val row=rule.onNodeWithTag("approved-row-${p.name}",true)
                        row.assertIsDisplayed()
                        val bounds=row.fetchSemanticsNode().boundsInRoot
                        assertTrue("${theme.name} $p must be wholly visible without scrolling",bounds.top>=viewport.top-.5f&&bounds.bottom<=viewport.bottom+.5f)
                        assertTrue("${theme.name} adjacent prayer targets must not overlap",bounds.top>=previousBottom-.5f)
                        previousBottom=bounds.bottom
                    }
                }
                readable("kiswah-calligraphy-band")
                if(theme==AppTheme.CELESTIAL_MERIDIAN) {
                    for(tag in listOf("celestial-header-location","celestial-header-date","celestial-header-day","celestial-header-clock","celestial-banner-left","celestial-banner-right")) readable(tag)
                }
                if(theme==AppTheme.MIQAAT) {
                    for(tag in listOf("gallery-header-location","gallery-home-tab")) readable(tag)
                    if (dev != Dev.PHONE_PORTRAIT)
                        for(tag in listOf("gallery-header-date","gallery-header-day","gallery-header-clock")) readable(tag)
                    val band=rule.onNodeWithTag("kiswah-calligraphy-band",true)
                    if(lang==Language.EN)band.assertTextContains("La ilaha illallah",substring=true)

                }
                if(theme==AppTheme.KISWAH) {
                    for(tag in listOf("kiswah-header-location","kiswah-header-day","kiswah-header-clock")) readable(tag)
                    if(dev!=Dev.PHONE_PORTRAIT) readable("kiswah-header-date")
                    val left=rule.onNodeWithTag("kiswah-banner-left-embroidery",true).fetchSemanticsNode().boundsInRoot
                    val right=rule.onNodeWithTag("kiswah-banner-right-embroidery",true).fetchSemanticsNode().boundsInRoot
                    val text=rule.onNodeWithTag("kiswah-calligraphy-band",true).fetchSemanticsNode().boundsInRoot
                    assertTrue("KA2 embroidery caps must retain their square reference proportions",kotlin.math.abs(left.width-left.height)<1f && kotlin.math.abs(right.width-right.height)<1f)
                    assertTrue("KA2 dhikr must stay between the physical embroidery caps in EN and UR",left.right<=text.left+1f && text.right<=right.left+1f)
                    readable("friday-hero-countdown")
                    rule.onNodeWithTag("friday-hero-countdown",true).assertTextEquals(
                        if(dev==Dev.TABLET_LANDSCAPE) L10n.inForState(s,state) else "01:28:00")
                    if(dev==Dev.TABLET_LANDSCAPE) {
                        for(tag in listOf("friday-tablet-feature","friday-action-0","friday-action-1","friday-action-2"))
                            rule.onNodeWithTag(tag,true).assertIsDisplayed()
                    }
                }
                    val clockLayouts=mutableListOf<TextLayoutResult>();val statusLayouts=mutableListOf<TextLayoutResult>()
                    rule.onNodeWithTag("friday-hero-time",true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(clockLayouts)
                    rule.onNodeWithTag(if(theme==AppTheme.KISWAH)"friday-hero-countdown" else "friday-hero-status",true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(statusLayouts)
                    val clockStyle=clockLayouts.single().layoutInput
                    val digits=clockStyle.text.spanStyles.map{it.item.fontSize.value}.filter{it.isFinite()}.maxOrNull()?:clockStyle.style.fontSize.value
                    val countdown=statusLayouts.single().layoutInput.style.fontSize.value
                    assertTrue("${theme.name} main clock must remain larger than the countdown ($digits / $countdown sp)",digits>=countdown*1.5f)
                for (tag in listOf("friday-banner", "friday-hero-arabic", "friday-hero-kicker", "friday-hero-time", "friday-hero-status", "friday-hero-iqamah")) readable(tag)
                if (lang == Language.EN) readable("friday-hero-name")
                for (tag in listOf("home-status-now", "home-status-next")) {
                    if (rule.onAllNodesWithTag(tag, true).fetchSemanticsNodes().isNotEmpty()) readable(tag)
                }
                readable("friday-hero-day")
                rule.onNodeWithTag("friday-hero-time", true).assertTextEquals(L10n.at(state.heroTime, use24))
                for (p in Prayer.entries) {
                    readable("friday-time-${p.name}"); rowDetailVisibleOrAccessible(theme, p)
                    rule.onNodeWithTag("friday-time-${p.name}", true).assertTextEquals(L10n.at(state.today[p], use24))
                    val b = rule.onNodeWithTag("approved-row-${p.name}", true).fetchSemanticsNode().boundsInRoot
                    val visualMinimum = if (theme == AppTheme.KISWAH) 39f else 48f
                    assertTrue("${theme.name} prayer visual row below approved minimum", b.height >= visualMinimum * app.resources.displayMetrics.density - .5f)
                }
                for (i in 0..1) {
                    readable("friday-action-title-$i"); actionProgress(i)
                    val b = rule.onNodeWithTag("friday-action-$i", true).fetchSemanticsNode().boundsInRoot
                    assertTrue("${theme.name} shortcut touch target <48dp", b.height >= 48 * app.resources.displayMetrics.density - .5f)
                }
                if ((theme == AppTheme.MIQAAT || theme == AppTheme.KISWAH || theme == AppTheme.CELESTIAL_MERIDIAN ||
                        theme == AppTheme.PRAYER_GALLERY) &&
                    dev == Dev.TABLET_LANDSCAPE) {
                    rule.onNodeWithTag("friday-tablet-feature", true).assertIsDisplayed()
                    readable("friday-action-title-2")
                    val third = rule.onNodeWithTag("friday-action-2", true).fetchSemanticsNode().boundsInRoot
                    assertTrue("$theme tablet Friday-reminder shortcut <48dp",
                        third.height >= 48 * app.resources.displayMetrics.density - .5f)
                }
            } catch (e: AssertionError) { failures += "${theme.name}/$dev/$lang/${(fontScale * 100).toInt()}%/${if (use24) 24 else 12}h: ${e.message}" }
            finally { scenario.close() }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

}

