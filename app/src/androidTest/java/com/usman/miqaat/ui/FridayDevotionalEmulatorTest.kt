package com.usman.miqaat.ui

import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import com.usman.miqaat.data.AppTheme
import com.usman.miqaat.data.Language
import com.usman.miqaat.data.PrayerEngine
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime

/** Native captures at the emulator's actual viewport for all twelve devotional variants. */
@RunWith(AndroidJUnit4::class)
class FridayDevotionalEmulatorTest : ShotSupport() {
    @Test fun standardHomesAndUnchangedGalleryFriday() {
        for (theme in listOf(AppTheme.MIQAAT, AppTheme.KISWAH,
            AppTheme.CELESTIAL_MERIDIAN, AppTheme.PRAYER_GALLERY)) {
            shot("standard-weekday-home", theme) { settings, weekday ->
                HomeRouter(weekday, settings, actions, showLarge = false) {}
            }
        }
        shot("gallery-friday-home", AppTheme.PRAYER_GALLERY) { settings, _ ->
            val friday = ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, settings.zone())
            HomeRouter(PrayerEngine.state(settings, friday), settings, actions, showLarge = false) {}
        }
        val captures = out.listFiles().orEmpty().filter {
            (it.name.startsWith("standard-weekday-home") || it.name.startsWith("gallery-friday-home")) && it.extension == "png"
        }
        check(captures.size == 5) { "Expected four weekday homes and unchanged Friday gallery, found ${captures.size}" }
        for (file in captures) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MiqaatDevotional")
            }
            val uri = checkNotNull(app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            checkNotNull(app.contentResolver.openOutputStream(uri)).use { file.inputStream().use { source -> source.copyTo(it) } }
        }
    }

    @Test fun allThreeThemesFourDesigns() {
        for (theme in listOf(AppTheme.MIQAAT, AppTheme.KISWAH, AppTheme.CELESTIAL_MERIDIAN)) for (design in 1..4) {
            shot("friday-devotional-${theme.name.lowercase()}-$design", theme, verify = {
                val date = rule.onNodeWithTag("friday-devotional-date", useUnmergedTree = true)
                    .fetchSemanticsNode().boundsInRoot
                val arabic = rule.onNodeWithTag("friday-devotional-arabic", useUnmergedTree = true)
                    .fetchSemanticsNode().boundsInRoot
                check(date.bottom <= arabic.top) {
                    "${theme.name} $design date overlaps Arabic title on $device: ${date.bottom} > ${arabic.top}"
                }
                if (device.contains("landscape")) {
                    val countdown = rule.onNodeWithTag("friday-devotional-jummah-countdown", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    check(countdown.bottom <= arabic.top) {
                        "${theme.name} $design countdown overlaps Arabic title on $device: $countdown vs $arabic"
                    }
                }
                // The message sits below the Arabic and heading (as on the boards). Where a board carries a message
                // (not MA design 1 on tablets), it must be visible, on screen, below the heading and clear of the prayer blocks.
                if (theme == AppTheme.MIQAAT && device.contains("landscape") && design != 3) {
                    val screen = rule.onNodeWithTag("friday-devotional-MIQAAT-$design", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    val messageNodes = rule.onAllNodesWithTag("friday-devotional-message", useUnmergedTree = true).fetchSemanticsNodes()
                    if (messageNodes.isNotEmpty()) {
                        val message = messageNodes.first().boundsInRoot
                        val heading = rule.onNodeWithTag("friday-devotional-heading", useUnmergedTree = true)
                            .fetchSemanticsNode().boundsInRoot
                        check(message.height >= 40f && message.top >= heading.bottom - 1f && message.bottom <= screen.bottom + 1f) {
                            "${theme.name} $design message clipped on $device: message=$message heading=$heading screen=$screen"
                        }
                        val prayers = rule.onNodeWithTag("friday-devotional-prayer-rows", useUnmergedTree = true)
                            .fetchSemanticsNode().boundsInRoot
                        check(!message.overlaps(prayers)) {
                            "${theme.name} $design message overlaps prayer row on $device: $message vs $prayers"
                        }
                    } else check(!(device.startsWith("phone") && design == 1)) { "MA1 phone landscape lost its blessing message" }
                }
            }) { base, _ ->
                val s = base.copy(jumuahEnabled = true, jumuahMinutes = 13 * 60 + 15)
                val now = ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone())
                FridayDevotionalDisplay(PrayerEngine.state(s, now), s, actions, design) {}
            }
        }
        val captures = out.listFiles().orEmpty().filter { it.name.startsWith("friday-devotional-") && it.extension == "png" }
        check(captures.size == 12) { "Expected twelve devotional captures, found ${captures.size}" }
        for (file in captures) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MiqaatDevotional")
            }
            val uri = checkNotNull(app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            checkNotNull(app.contentResolver.openOutputStream(uri)).use { file.inputStream().use { source -> source.copyTo(it) } }
        }
    }

    @Test fun maUrduRtlLargeTextAndTwentyFourHourClock() {
        for (design in 1..4) {
            shot("friday-accessibility-ma-$design", AppTheme.MIQAAT, scale = 1.15f, rtl = true,
                verify = {
                    val screen = rule.onNodeWithTag("friday-devotional-MIQAAT-$design", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    for (tag in listOf("brand", "clock", "date", "jummah-countdown", "arabic", "hero", "prayer-disk")) {
                        val bounds = rule.onNodeWithTag("friday-devotional-$tag", useUnmergedTree = true)
                            .fetchSemanticsNode().boundsInRoot
                        check(bounds.left >= screen.left - 1f && bounds.right <= screen.right + 1f) {
                            "MA$design Urdu $tag outside screen on $device: $bounds vs $screen"
                        }
                    }
                    val arabic = rule.onNodeWithTag("friday-devotional-arabic", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    val date = rule.onNodeWithTag("friday-devotional-date", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    check(date.bottom <= arabic.top) {
                        "MA$design Urdu date/title overlap on $device: $date vs $arabic"
                    }
                    val countdown = rule.onNodeWithTag("friday-devotional-jummah-countdown", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    check(countdown.bottom <= arabic.top) {
                        "MA$design Urdu countdown/title overlap on $device: $countdown vs $arabic"
                    }
                    val disk = rule.onNodeWithTag("friday-devotional-prayer-disk", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    val nextTime = rule.onNodeWithTag("friday-devotional-next-time", useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    check(nextTime.bottom < disk.bottom - disk.height * .025f) {
                        "MA$design Urdu next time touches prayer disk edge on $device: $nextTime vs $disk"
                    }
                    if (device.contains("landscape")) {
                        if (design != 3) {
                            val messageNodes = rule.onAllNodesWithTag("friday-devotional-message", useUnmergedTree = true).fetchSemanticsNodes()
                            if (messageNodes.isNotEmpty()) {
                                val message = messageNodes.first().boundsInRoot
                                check(message.height >= 30f && message.bottom <= screen.bottom + 1f && message.right <= screen.right + 1f) {
                                    "MA$design Urdu message clipped on $device: $message vs $screen"
                                }
                            }
                        }
                    }
                }) { base, _ ->
                val s = base.copy(language = Language.UR, use24h = true,
                    jumuahEnabled = true, jumuahMinutes = 13 * 60 + 15)
                val now = ZonedDateTime.of(2026, 10, 30, 11, 47, 0, 0, s.zone())
                FridayDevotionalDisplay(PrayerEngine.state(s, now), s, actions, design) {}
            }
        }
        val captures = out.listFiles().orEmpty().filter { it.name.startsWith("friday-accessibility-ma-") && it.extension == "png" }
        check(captures.size == 4) { "Expected four Urdu large-text captures, found ${captures.size}" }
        for (file in captures) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MiqaatDevotional")
            }
            val uri = checkNotNull(app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            checkNotNull(app.contentResolver.openOutputStream(uri)).use { file.inputStream().use { source -> source.copyTo(it) } }
        }
    }
}
