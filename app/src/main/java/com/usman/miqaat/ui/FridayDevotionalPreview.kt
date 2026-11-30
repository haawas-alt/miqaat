package com.usman.miqaat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.usman.miqaat.data.AppSettings
import com.usman.miqaat.data.AppTheme
import com.usman.miqaat.data.PrayerEngine
import java.time.ZonedDateTime

/** Themes that have an approved Friday devotional display (Prayer Gallery keeps its own Friday home). */
internal fun fridayDevotionalPreviewAvailable(theme: AppTheme): Boolean =
    theme == AppTheme.MIQAAT || theme == AppTheme.KISWAH || theme == AppTheme.CELESTIAL_MERIDIAN

/**
 * Settings > Try it now: shows one approved Friday devotional design in the current theme on any day, using the lead-up to the
 * configured Jumu'ah time. It changes no setting and no alarm (the audio and volume controls are inert in a preview);
 * tap anywhere or press Back to leave.
 */
@Composable
internal fun FridayDevotionalPreview(saved: AppSettings, design: Int, onClose: () -> Unit) {
    if (!fridayDevotionalPreviewAvailable(saved.theme)) return
    val s = remember(saved) { jummahPreviewSettings(saved) }
    val now = remember(s) { jummahPreviewTime(s, ZonedDateTime.now(s.zone())) }
    val state = remember(s, now) { PrayerEngine.state(s, now) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        CompositionLocalProvider(LocalFridayDevotionalLive provides false) {
            FridayDevotionalDisplay(state, s,
                HomeActions({}, onClose, onClose, {}, {}, {}, {}, false, onClose, {}), design.coerceIn(1, 4), onClose)
        }
    }
}
