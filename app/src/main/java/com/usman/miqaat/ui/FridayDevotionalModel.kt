package com.usman.miqaat.ui

import androidx.compose.ui.graphics.Color
import com.usman.miqaat.data.AppSettings
import com.usman.miqaat.data.AppTheme
import com.usman.miqaat.data.Prayer
import com.usman.miqaat.data.PrayerEngine
import com.usman.miqaat.data.PrayerState
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime

/**
 * Pure (no Compose layout) rules for the Friday devotional screens, kept apart so they can be unit-tested:
 * the approved palette, the live Jumu'ah status, and the static wording of every design.
 */

/** The five approved swatches per theme (handoff colour sheet) plus text tones for secondary copy and the accent. */
internal data class DevotionalPalette(
    val base: Color, val panel: Color, val gold: Color, val goldLight: Color, val text: Color,
    val muted: Color, val accent: Color,
)

internal val DevotionalMuteRed = Color(0xFFE64B49)
internal val DevotionalVolumeBlue = Color(0xFF55BDF4)

internal fun devotionalPalette(theme: AppTheme): DevotionalPalette = when (theme) {
    AppTheme.MIQAAT -> DevotionalPalette(Color(0xFF062D25), Color(0xFF07382E), Color(0xFFD9AF5D),
        Color(0xFFF1D492), Color(0xFFFFF4DC), Color(0xFFC7D8CA), Color(0xFFE4B95F))
    AppTheme.KISWAH -> DevotionalPalette(Color(0xFF11100F), Color(0xFF171512), Color(0xFFC99A42),
        Color(0xFFF2D394), Color(0xFFFFF5E2), Color(0xFFD5C8B4), Color(0xFFD7AA51))
    AppTheme.CELESTIAL_MERIDIAN -> DevotionalPalette(Color(0xFF081B37), Color(0xFF102442), Color(0xFFDBB46C),
        Color(0xFFF6DDA2), Color(0xFFF7F3EB), Color(0xFFC2D1E8), Color(0xFF62B9F4))
    AppTheme.PRAYER_GALLERY -> error("Prayer Gallery does not use the devotional rotation")
}

// ---------------------------------------------------------------------------------------------------------------------
// Live Jumu'ah state
// ---------------------------------------------------------------------------------------------------------------------

internal sealed interface FridayStatus {
    /** [congregation] is true when the target is the configured congregation (iqamah) time, false when only the first azaan is known. */
    data class JumuahIn(val remaining: Duration, val congregation: Boolean) : FridayStatus
    object JumuahDay : FridayStatus
    object MaghribSoon : FridayStatus
}

private fun fridayDay(settings: AppSettings, state: PrayerState): Pair<ZonedDateTime, com.usman.miqaat.data.DayTimes> {
    val now = state.now.withZoneSameInstant(settings.zone())
    val day = if (state.today.date == now.toLocalDate()) state.today else PrayerEngine.times(settings, now.toLocalDate(), now.zone)
    return now to day
}

/**
 * When Jumu'ah is configured: the congregation (iqamah) time if the user set one, else the configured first-azaan time.
 * Never assumes the calculated Dhuhr is the Jumu'ah time: with no configured Jumu'ah time there is no countdown.
 */
internal fun fridayJumuahTarget(settings: AppSettings, state: PrayerState): Pair<ZonedDateTime, Boolean>? {
    if (!settings.jumuahEnabled) return null
    val (now, day) = fridayDay(settings, state)
    if (now.dayOfWeek != DayOfWeek.FRIDAY) return null
    val congregation = PrayerEngine.iqamah(settings, day, Prayer.DHUHR)
    return if (congregation != null) congregation to true else day[Prayer.DHUHR] to false
}

/** Null when no status applies (not Friday, or Friday's day has ended at Maghrib). */
internal fun fridayStatus(settings: AppSettings, state: PrayerState): FridayStatus? {
    val (now, day) = fridayDay(settings, state)
    if (now.dayOfWeek != DayOfWeek.FRIDAY) return null
    val maghrib = day[Prayer.MAGHRIB]
    if (!now.isBefore(maghrib)) return null
    val target = fridayJumuahTarget(settings, state)
    if (target != null && now.isBefore(target.first)) return FridayStatus.JumuahIn(Duration.between(now, target.first), target.second)
    return if (Duration.between(now, maghrib) <= Duration.ofMinutes(60)) FridayStatus.MaghribSoon else FridayStatus.JumuahDay
}

internal enum class JumuahCtaState { PRAYER_SOON, PRAYER_TODAY, DAY, AFTER }

/** Which call-to-action design 4 may show: it never claims "soon" unless a configured time is within 90 minutes. */
internal fun fridayCtaState(settings: AppSettings, state: PrayerState): JumuahCtaState {
    val (now, _) = fridayDay(settings, state)
    val target = fridayJumuahTarget(settings, state) ?: return JumuahCtaState.DAY
    return when {
        !now.isBefore(target.first) -> JumuahCtaState.AFTER
        Duration.between(now, target.first) <= Duration.ofMinutes(90) -> JumuahCtaState.PRAYER_SOON
        else -> JumuahCtaState.PRAYER_TODAY
    }
}

/** "1:17" for one hour seventeen minutes. */
internal fun clockDuration(d: Duration): String {
    val minutes = d.toMinutes().coerceAtLeast(0)
    return "%d:%02d".format(minutes / 60, minutes % 60)
}

// ---------------------------------------------------------------------------------------------------------------------
// Static wording
// ---------------------------------------------------------------------------------------------------------------------

internal data class DevotionalCopy(
    val arabic: String,
    /** Design 3: the small line that sits beside the large calligraphic name. */
    val arabicSub: String,
    val heading: String,
    val message: String,
    /** CA design 2 shows a small gold label between the heading and the message. */
    val kicker: String,
    /** True when the live Jumu'ah call-to-action replaces the message block (design 4 on phones, CA tablets). */
    val cta: Boolean = false,
)

private const val SALAWAT_SHORT_AR = "صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ"

/**
 * Wording follows each approved board, which differ between phone and tablet sets. Where a generated board line made a
 * religious claim that this app cannot source (for example "a day dearest to him"), the safer wording is used and the
 * difference is listed in the discrepancy register. Urdu lines are new and flagged for native review.
 */
internal fun devotionalCopy(theme: AppTheme, design: Int, urdu: Boolean, tablet: Boolean = false): DevotionalCopy {
    val ma = theme == AppTheme.MIQAAT
    val ka = theme == AppTheme.KISWAH
    fun t(en: String, ur: String) = if (urdu) ur else en
    val salawatLong = "اللَّهُمَّ صَلِّ عَلَى\nمُحَمَّدٍ"
    return when (design) {
        1 -> DevotionalCopy("جُمُعَةٌ مُبَارَكَةٌ", "", t("Jumu’ah Mubarak", "جمعہ مبارک"),
            when {
                ka && tablet -> t("May Allah accept our worship, forgive our sins, and bless our Friday.",
                    "اللہ ہماری عبادت قبول فرمائے، ہمارے گناہ معاف فرمائے اور ہمارے جمعہ کو بابرکت بنائے۔")
                !ma && !ka && !tablet -> t("May Allah accept our worship and grant us a blessed Friday.",
                    "اللہ ہماری عبادت قبول فرمائے اور ہمیں مبارک جمعہ نصیب فرمائے۔")
                else -> ""
            }, "")
        2 -> DevotionalCopy("سُورَةُ الْكَهْفِ", "",
            when {
                ka && tablet -> t("Recite Surah Al-Kahf", "سورۃ الکہف کی تلاوت کریں")
                ka -> t("Recite Surah Al-Kahf today", "آج سورۃ الکہف کی تلاوت کریں")
                else -> t("Surah Al-Kahf", "سورۃ الکہف")
            },
            when {
                ma && tablet -> t("Recite Surah Al-Kahf on Friday for light between two Fridays.", "جمعہ کو سورۃ الکہف پڑھیں، دو جمعوں کے درمیان نور کے لیے۔")
                ma -> t("Recite Surah Al-Kahf today for its great virtue on Friday.", "جمعہ کے دن اس کی بڑی فضیلت کے لیے آج سورۃ الکہف کی تلاوت کریں۔")
                ka && tablet -> t("A Sunnah for Friday, bringing light for the week ahead.", "جمعہ کی سنت، آنے والے ہفتے کے لیے نور کا ذریعہ۔")
                ka -> ""
                tablet -> t("Recite Surah Al-Kahf on Friday", "جمعہ کو سورۃ الکہف کی تلاوت کریں")
                else -> t("Recite Surah Al-Kahf today for its great reward.", "اس کے بڑے اجر کے لیے آج سورۃ الکہف کی تلاوت کریں۔")
            },
            if (!ma && !ka && !tablet) t("A Friday Sunnah", "جمعہ کی سنت") else "")
        3 -> when {
            tablet && !(theme == AppTheme.CELESTIAL_MERIDIAN) -> DevotionalCopy(salawatLong, "",
                if (ka) t("Send salawat on the Prophet ﷺ", "نبی ﷺ پر درود بھیجیں") else "",
                if (ka) t("Increase your salawat today, especially on this blessed day.", "آج، خصوصاً اس مبارک دن، درود کثرت سے پڑھیں۔")
                else t("Send salawat on the Prophet Muhammad ﷺ often, especially on Friday.", "نبی محمد ﷺ پر کثرت سے درود بھیجیں، خصوصاً جمعہ کے دن۔"), "")
            else -> DevotionalCopy("محمد", SALAWAT_SHORT_AR,
                when {
                    ma -> t("Send salawat on Prophet Muhammad ﷺ today, especially on Friday.", "آج، خصوصاً جمعہ کے دن، نبی محمد ﷺ پر درود بھیجیں")
                    ka -> t("Send abundant salawat on the Prophet Muhammad ﷺ today", "آج نبی محمد ﷺ پر کثرت سے درود بھیجیں")
                    tablet -> t("Send salawat on the Prophet Muhammad ﷺ on Friday", "جمعہ کے دن نبی محمد ﷺ پر درود بھیجیں")
                    else -> t("Send salawat on the Prophet ﷺ", "نبی ﷺ پر درود بھیجیں")
                },
                if (!ma && !ka && !tablet) t("Increase your salawat on Friday.", "جمعہ کے دن درود کثرت سے پڑھیں۔") else "", "")
        }
        else -> when {
            tablet && ma -> DevotionalCopy("دُعَاءُ يَوْمِ الْجُمُعَةِ", "", t("Friday Dua", "جمعہ کی دعا"),
                t("O Allah, accept our worship, forgive our sins, and bless us in this life and the Hereafter.",
                    "اے اللہ، ہماری عبادت قبول فرما، ہمارے گناہ معاف فرما اور دنیا و آخرت میں ہمیں برکت عطا فرما۔"), "")
            tablet && ka -> DevotionalCopy("دُعَاءُ يَوْمِ الْجُمُعَةِ", "", t("Friday Du’a", "جمعہ کی دعا"),
                t("A blessed time to make du’a. May Allah accept from us and from you.", "دعا کا مبارک وقت۔ اللہ ہم سے اور آپ سے قبول فرمائے۔"), "")
            tablet -> DevotionalCopy("اللَّهُمَّ تَقَبَّلْ مِنَّا\nوَمِنْكُمْ صَالِحَ الْأَعْمَالِ", "",
                t("O Allah, accept from us and from you our righteous deeds.", "اے اللہ، ہم سے اور آپ سے نیک اعمال قبول فرما۔"), "", "", cta = true)
            ma -> DevotionalCopy("اللَّهُمَّ تَقَبَّلْ مِنَّا", "", t("O Allah, accept from us.", "اے اللہ، ہم سے قبول فرما"), "", "", cta = true)
            ka -> DevotionalCopy("اللَّهُمَّ تَقَبَّلْ مِنَّا\nوَمِنْكُمْ صَالِحَ الْأَعْمَالِ", "",
                t("O Allah, accept from us and from you the righteous deeds.", "اے اللہ، ہم سے اور آپ سے نیک اعمال قبول فرما"), "", "", cta = true)
            else -> DevotionalCopy("اللَّهُمَّ بَارِكْ لَنَا\nفِي يَوْمِ الْجُمُعَةِ", "",
                t("O Allah, bless us in this Friday.", "اے اللہ، ہمیں اس جمعہ میں برکت عطا فرما"), "", "", cta = true)
        }
    }
}

/** Design 4's call-to-action (title, body) for the current Jumu'ah state. */
internal fun devotionalCta(state: JumuahCtaState, urdu: Boolean): Pair<String, String> = when (state) {
    JumuahCtaState.PRAYER_SOON -> if (urdu) "جمعہ کی نماز قریب ہے" to "نماز کی تیاری کریں۔" else "Jumu’ah Prayer Soon" to "Prepare for the prayer."
    JumuahCtaState.PRAYER_TODAY -> if (urdu) "آج جمعہ کی نماز" to "نماز کی تیاری کریں۔" else "Jumu’ah Prayer Today" to "Prepare for the prayer."
    JumuahCtaState.DAY -> if (urdu) "یومِ جمعہ" to "نماز کی تیاری کریں۔" else "Jumu’ah Day" to "Prepare for the prayer."
    JumuahCtaState.AFTER -> if (urdu) "جمعہ مبارک" to "اللہ ہماری عبادت قبول فرمائے۔" else "Jumu’ah Mubarak" to "May Allah accept our worship."
}

internal fun fridayStatusLabel(status: FridayStatus, urdu: Boolean): Pair<String, String?> = when (status) {
    is FridayStatus.JumuahIn -> {
        val label = if (urdu) (if (status.congregation) "جمعہ میں" else "جمعہ کی اذان میں")
            else (if (status.congregation) "JUMU’AH IN" else "JUMU’AH AZAAN IN")
        label to clockDuration(status.remaining)
    }
    FridayStatus.JumuahDay -> (if (urdu) "یومِ جمعہ" else "JUMU’AH DAY") to null
    FridayStatus.MaghribSoon -> (if (urdu) "مغرب قریب ہے" else "MAGHRIB SOON") to null
}
