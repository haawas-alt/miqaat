package com.usman.miqaat.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.usman.miqaat.MiqaatApp
import com.usman.miqaat.R
import com.usman.miqaat.azaan.AzaanScheduler
import com.usman.miqaat.data.AppSettings
import com.usman.miqaat.data.AppTheme
import com.usman.miqaat.data.L10n
import com.usman.miqaat.data.Prayer
import com.usman.miqaat.data.PrayerEngine
import com.usman.miqaat.data.PrayerState
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.util.Locale

private val DevotionalThuluth = FontFamily(Font(R.font.amiri_bold, FontWeight.Bold))

private val ArabicMarks = Regex("[\\u064B-\\u065F\\u0670]")

/**
 * Hand-drawn Thuluth-style lettering for the fixed devotional phrases (white-on-alpha, tinted with the theme gold).
 * Keyed by the phrase without vowel marks so the lookup does not depend on how the marks are ordered in the source text;
 * anything not listed falls back to the Amiri text, which is always correct by construction.
 */
private fun calligraphyRes(text: String): Int? = when (ArabicMarks.replace(text, "").replace(Regex("\\s+"), " ").trim()) {
        "جمعة مباركة" -> R.drawable.friday_cal_01_jumuah_mubarak
        "سورة الكهف" -> R.drawable.friday_cal_02_surah_alkahf
        "محمد" -> R.drawable.friday_cal_03a_muhammad
        "صلى الله عليه وسلم" -> R.drawable.friday_cal_03b_salawat_short
        "اللهم صل على محمد" -> R.drawable.friday_cal_04_allahumma_salli
        "اللهم تقبل منا" -> R.drawable.friday_cal_05_taqabbal_minna
        "اللهم تقبل منا ومنكم صالح الأعمال" -> R.drawable.friday_cal_06_taqabbal_minna_wa_minkum
        "اللهم بارك لنا في يوم الجمعة" -> R.drawable.friday_cal_07_barik_lana
        "دعاء يوم الجمعة" -> R.drawable.friday_cal_08_dua_yawm_aljumuah
    else -> null
}

@Composable
private fun CalligraphyArt(res: Int, text: String, tint: Color, modifier: Modifier) {
    // The lettering is white-on-alpha; a vertical highlight-to-shade gold wash is drawn over it (SrcIn keeps only the strokes),
    // like the gilded calligraphy on the boards.
    val light = lerp(tint, Color.White, .38f)
    val shade = lerp(tint, Color.Black, .22f)
    Image(painterResource(res), text, modifier.semantics { contentDescription = text }
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to light, .5f to tint, 1f to shade), blendMode = BlendMode.SrcIn)
        }, contentScale = ContentScale.Fit)
}

/** Artwork: clean, text-free layers; one portrait and one landscape master per design. */
private fun devotionalArt(theme: AppTheme, design: Int, wide: Boolean): Int {
    val d = design.coerceIn(1, 4)
    return when (theme) {
        AppTheme.MIQAAT -> if (wide) when (d) {
            1 -> R.drawable.friday_devotional_ma_1_l; 2 -> R.drawable.friday_devotional_ma_2_l
            3 -> R.drawable.friday_devotional_ma_3_l; else -> R.drawable.friday_devotional_ma_4_l
        } else when (d) {
            1 -> R.drawable.friday_devotional_ma_1_p; 2 -> R.drawable.friday_devotional_ma_2_p
            3 -> R.drawable.friday_devotional_ma_3_p; else -> R.drawable.friday_devotional_ma_4_p
        }
        AppTheme.KISWAH -> if (wide) when (d) {
            1 -> R.drawable.friday_devotional_ka_1_l; 2 -> R.drawable.friday_devotional_ka_2_l
            3 -> R.drawable.friday_devotional_ka_3_l; else -> R.drawable.friday_devotional_ka_4_l
        } else when (d) {
            1 -> R.drawable.friday_devotional_ka_1_p; 2 -> R.drawable.friday_devotional_ka_2_p
            3 -> R.drawable.friday_devotional_ka_3_p; else -> R.drawable.friday_devotional_ka_4_p
        }
        AppTheme.CELESTIAL_MERIDIAN -> if (wide) when (d) {
            1 -> R.drawable.friday_devotional_ca_1_l; 2 -> R.drawable.friday_devotional_ca_2_l
            3 -> R.drawable.friday_devotional_ca_3_l; else -> R.drawable.friday_devotional_ca_4_l
        } else when (d) {
            1 -> R.drawable.friday_devotional_ca_1_p; 2 -> R.drawable.friday_devotional_ca_2_p
            3 -> R.drawable.friday_devotional_ca_3_p; else -> R.drawable.friday_devotional_ca_4_p
        }
        AppTheme.PRAYER_GALLERY -> error("Prayer Gallery does not use the devotional rotation")
    }
}

/**
 * Which part of the master stays in view when the screen is narrower (portrait) or shorter (landscape) than the art.
 * Portrait: horizontal focus 0..1 of the subject; landscape: vertical focus 0..1.
 */
private fun artFocus(theme: AppTheme, design: Int, wide: Boolean): Float = if (wide) when (theme) {
    AppTheme.MIQAAT -> listOf(.62f, .66f, .58f, .60f)[design.coerceIn(1, 4) - 1]
    AppTheme.KISWAH -> listOf(.58f, .66f, .56f, .56f)[design.coerceIn(1, 4) - 1]
    else -> listOf(.58f, .60f, .56f, .60f)[design.coerceIn(1, 4) - 1]
} else when (theme) {
    AppTheme.MIQAAT -> listOf(.54f, .60f, .50f, .55f)[design.coerceIn(1, 4) - 1]
    AppTheme.KISWAH -> listOf(.50f, .55f, .55f, .55f)[design.coerceIn(1, 4) - 1]
    else -> listOf(.38f, .45f, .50f, .50f)[design.coerceIn(1, 4) - 1]
}

/** The existing Friday home remains mounted and retains its actions and prayer state. */
@Composable
internal fun FridayRotatingHome(state: PrayerState, settings: AppSettings, actions: HomeActions, allowed: Boolean) {
    val date = state.now.withZoneSameInstant(settings.zone()).toLocalDate()
    val cycle = remember(settings.theme, date) { FridayDevotionalCycle() }
    var design by remember(settings.theme, date) { mutableStateOf<Int?>(null) }
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    val active = allowed && resumed && fridayDevotionalEligible(settings, state.now)
    LaunchedEffect(active, settings.theme, date) {
        if (!active) {
            cycle.interrupt()
            design = null
            return@LaunchedEffect
        }
        var previous = SystemClock.elapsedRealtime()
        while (true) {
            delay(minOf(cycle.remainingMillis, 1_000L))
            val now = SystemClock.elapsedRealtime()
            design = cycle.advance(now - previous)
            previous = now
        }
    }
    BackHandler(enabled = design != null) {
        cycle.dismiss()
        design = null
    }
    Box(Modifier.fillMaxSize()) {
        if (fridayHomepageActive(settings, state.now)) {
            FridayApprovedHome(state, settings, actions)
        } else {
            val cfg = androidx.compose.ui.platform.LocalConfiguration.current
            if (cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE && cfg.screenHeightDp < 500)
                PhoneLandscapeHome(state, settings, actions)
            else ApprovedHome(state, settings, actions)
        }
        design?.let { current ->
            FridayDevotionalDisplay(state, settings, actions, current) {
                cycle.dismiss()
                design = null
            }
        }
    }
}


private data class Rg(val x: Float, val y: Float, val w: Float, val h: Float)

/** Reference geometry (logical px at the reference viewport; regions are fractions of the safe content rectangle). */
private data class Frame(
    val refW: Float, val refH: Float,
    val brand: Rg, val brandPx: Float, val audio: Rg,
    val clock: Rg, val clockPx: Float,
    val date: Rg, val datePx: Float,
    val status: Rg, val statusPx: Float,
    val arabic: Rg, val arabicPx: Float,
    val heading: Rg, val headingPx: Float,
    val message: Rg, val messagePx: Float,
    val prayer: Rg, val prayerPx: Float,
    val solar: Rg, val solarPx: Float,
)

private val FramePhonePortrait = Frame(390f, 844f,
    brand = Rg(.045f, .030f, .33f, .045f), brandPx = 20.7f, audio = Rg(.035f, .085f, .13f, .060f),
    clock = Rg(.42f, .036f, .54f, .090f), clockPx = 56.0f,
    date = Rg(.26f, .128f, .70f, .050f), datePx = 20.0f,
    status = Rg(.40f, .184f, .56f, .040f), statusPx = 16.8f,
    arabic = Rg(.08f, .290f, .84f, .180f), arabicPx = 72.8f,
    heading = Rg(.07f, .476f, .86f, 0.083f), headingPx = 30.8f,
    message = Rg(.09f, .560f, .82f, .115f), messagePx = 22.4f,
    prayer = Rg(.035f, .735f, .48f, .220f), prayerPx = 30.4f,
    solar = Rg(.52f, .760f, .44f, .150f), solarPx = 24.5f)

private val FramePhoneLandscape = Frame(844f, 390f,
    brand = Rg(.035f, .050f, .19f, .080f), brandPx = 20.7f, audio = Rg(.235f, .040f, .07f, .130f),
    clock = Rg(.55f, .030f, .41f, .160f), clockPx = 67.2f,
    date = Rg(.50f, .190f, .46f, .075f), datePx = 21.6f,
    status = Rg(.60f, .275f, .36f, .085f), statusPx = 18.2f,
    arabic = Rg(.50f, .365f, .46f, .205f), arabicPx = 72.8f,
    heading = Rg(.50f, .572f, .46f, 0.122f), headingPx = 30.8f,
    message = Rg(.50f, .690f, .46f, .170f), messagePx = 22.4f,
    prayer = Rg(.035f, .570f, .22f, .380f), prayerPx = 32.1f,
    solar = Rg(.27f, .660f, .19f, .270f), solarPx = 24.5f)

private val FrameTabletPortrait = Frame(800f, 1200f,
    brand = Rg(.04f, .035f, .30f, .055f), brandPx = 28.7f, audio = Rg(.04f, .100f, .12f, .060f),
    clock = Rg(.38f, .032f, .58f, .105f), clockPx = 95.2f,
    date = Rg(.30f, .138f, .66f, .050f), datePx = 35.0f,
    status = Rg(.46f, .195f, .50f, .045f), statusPx = 28.0f,
    arabic = Rg(.09f, .300f, .82f, .190f), arabicPx = 126.0f,
    heading = Rg(.08f, .500f, .84f, 0.085f), headingPx = 53.2f,
    message = Rg(.09f, .585f, .82f, .115f), messagePx = 36.4f,
    prayer = Rg(.04f, .735f, .46f, .220f), prayerPx = 54.0f,
    solar = Rg(.55f, .760f, .40f, .150f), solarPx = 38.5f)

private val FrameTabletLandscape = Frame(1280f, 800f,
    brand = Rg(.035f, .040f, .19f, .070f), brandPx = 34.5f, audio = Rg(.240f, .045f, .07f, .090f),
    clock = Rg(.55f, .030f, .41f, .150f), clockPx = 126.0f,
    date = Rg(.50f, .185f, .46f, .055f), datePx = 40.0f,
    status = Rg(.60f, .250f, .36f, .075f), statusPx = 32.2f,
    arabic = Rg(.49f, .330f, .47f, .240f), arabicPx = 137.2f,
    heading = Rg(.49f, .575f, .47f, 0.11f), headingPx = 56.0f,
    message = Rg(.49f, .680f, .47f, .170f), messagePx = 39.2f,
    prayer = Rg(.035f, .570f, .23f, .380f), prayerPx = 60.8f,
    solar = Rg(.28f, .650f, .19f, .260f), solarPx = 40.2f)

/** The single live-text composition: only artwork, wording, palette and a few geometry tweaks change across the 12 designs. */
@Composable
internal fun FridayDevotionalDisplay(
    state: PrayerState, settings: AppSettings, actions: HomeActions, design: Int, onDismiss: () -> Unit,
) {
    val theme = settings.theme
    val pal = devotionalPalette(theme)
    val urdu = L10n.isUrdu(settings)
    val status = fridayStatus(settings, state)
    val cta = devotionalCta(fridayCtaState(settings, state), urdu)
    // Physical positions are identical in English and Urdu; text inside each region keeps its own direction.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(pal.base).testTag("friday-devotional-${theme.name}-$design")) {
            val wide = maxWidth > maxHeight
            val tablet = minOf(maxWidth, maxHeight) >= 600.dp
            val frame = when {
                tablet && wide -> FrameTabletLandscape
                tablet -> FrameTabletPortrait
                wide -> FramePhoneLandscape
                else -> FramePhonePortrait
            }
            val focus = artFocus(theme, design, wide)
            Image(painterResource(devotionalArt(theme, design, wide)), null,
                Modifier.matchParentSize().testTag("friday-devotional-art"),
                alignment = if (wide) BiasAlignment(0f, 2f * focus - 1f) else BiasAlignment(2f * focus - 1f, 0f),
                contentScale = ContentScale.Crop)
            // A dark reading field like the approved boards; always 0.25-0.80 behind live text so contrast stays above 4.5:1.
            Box(Modifier.matchParentSize().background(
                if (wide) Brush.horizontalGradient(
                    0f to pal.base.copy(alpha = .10f), .36f to pal.base.copy(alpha = .30f),
                    .56f to pal.base.copy(alpha = .62f), 1f to pal.base.copy(alpha = .82f))
                else Brush.verticalGradient(
                    0f to pal.base.copy(alpha = .78f), .24f to pal.base.copy(alpha = .58f),
                    .46f to pal.base.copy(alpha = .50f), .70f to pal.base.copy(alpha = .40f),
                    1f to pal.base.copy(alpha = .88f))))
            if (wide) Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to pal.base.copy(alpha = .42f), .22f to Color.Transparent,
                .62f to Color.Transparent, 1f to pal.base.copy(alpha = .74f))))
            Box(Modifier.fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .safeDrawingPadding()) {
                DevotionalLayer(state, settings, design, theme, pal, urdu, status, cta, frame, wide, tablet)
            }
        }
    }
}

@Composable
private fun DevotionalLayer(
    state: PrayerState, settings: AppSettings, design: Int, theme: AppTheme, pal: DevotionalPalette, urdu: Boolean,
    status: FridayStatus?, cta: Pair<String, String>, frame0: Frame, wide: Boolean, tablet: Boolean,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val ma0 = theme == AppTheme.MIQAAT
    val frame = when {
        // Kiswah and Celestial tablet-landscape boards centre the hero column; Miqaat keeps its right-hand column.
        wide && tablet && !ma0 -> frame0.copy(clock = frame0.clock.copy(x = .36f, w = .56f), date = frame0.date.copy(x = .36f, w = .56f),
            status = frame0.status.copy(x = .36f, w = .56f), arabic = frame0.arabic.copy(x = .36f, w = .56f),
            heading = frame0.heading.copy(x = .36f, w = .56f), message = frame0.message.copy(x = .44f, w = .40f),
            solar = frame0.solar.copy(x = .275f, w = .145f))
        design == 3 && theme == AppTheme.KISWAH && !wide -> frame0.copy(arabic = frame0.arabic.copy(y = frame0.arabic.y - .03f, h = frame0.arabic.h * 1.32f),
            heading = frame0.heading.copy(y = frame0.heading.y + .06f))
        else -> frame0
    }
    val k = minOf(maxWidth.value / frame.refW, maxHeight.value / frame.refH)
    fun rg(r: Rg): Modifier = Modifier.offset(maxWidth * r.x, maxHeight * r.y).size(maxWidth * r.w, maxHeight * r.h)
    val ma = theme == AppTheme.MIQAAT
    val ka = theme == AppTheme.KISWAH
    val d3 = design == 3
    val d4 = design == 4
    // MA design 1 carries a short blessing panel on the landscape and tablet boards only.
    val copy0 = devotionalCopy(theme, design, urdu, tablet)
    // MA design 1 carries a short blessing panel on the phone-landscape board only.
    val copy = if (ma && design == 1 && wide && !tablet && copy0.message.isEmpty())
        copy0.copy(message = if (urdu) "آپ اور آپ کے پیاروں کو جمعہ مبارک۔" else "Blessed Friday to you and your loved ones.") else copy0
    val muhammad = copy.arabicSub.isNotEmpty()

    // --- Header ---------------------------------------------------------------------------------------------------
    if (ma) DevotionalBrand(rg(frame.brand).testTag("friday-devotional-brand"), pal, frame.brandPx * k,
        maxHeight * frame.brand.h)
    DevotionalAudioButton(state, settings, pal, ma,
        Modifier.offset(maxWidth * frame.audio.x, maxHeight * frame.audio.y), maxOf(40.dp, 40.dp * k))

    if (!ma) {
        val start = maxWidth * frame.audio.x + 56.dp
        val end = if (wide) maxWidth * frame.clock.x - 8.dp else maxWidth * .40f
        if (end - start >= 72.dp) DevotionalVolume(settings, pal, Modifier.offset(start, maxHeight * frame.audio.y).size(end - start, 48.dp))
    }
    FitText(rg(frame.clock).testTag("friday-devotional-clock"), frame.clockPx * k, pal.text, Cormorant,
        weight = FontWeight.Medium, lineFactor = 1.05f, tracking = -.02f) { s ->
        buildAnnotatedString {
            append(PrayerEngine.clock(state.now, settings.use24h))
            if (!settings.use24h) withStyle(SpanStyle(fontSize = (s * .40f).sp)) { append(" " + PrayerEngine.suffix(state.now, false)) }
        }
    }

    val hijri = if (settings.showHijri) PrayerEngine.hijri(state.now.toLocalDate(), settings.hijriOffsetDays).let { L10n.hijri(settings, it) } else null
    val gregorian = if (urdu) L10n.fridayDate(state.now.toLocalDate())
        else state.now.format(java.time.format.DateTimeFormatter.ofPattern(if (ma) "EEE, d MMM yyyy" else if (theme == AppTheme.CELESTIAL_MERIDIAN) "EEE, MMM d" else "EEEE, d MMM", Locale.ENGLISH))
    val dateText = devotionalDate(ma, theme == AppTheme.CELESTIAL_MERIDIAN, wide || tablet, urdu, state.now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH), gregorian, hijri)
    FitText(rg(frame.date).testTag("friday-devotional-date"), frame.datePx * k, pal.text,
        if (urdu) Amiri else if (ma) Cormorant else Nunito, maxLines = if (wide || tablet || theme == AppTheme.CELESTIAL_MERIDIAN) 1 else 2,
        weight = if (ma) FontWeight.SemiBold else FontWeight.Bold, lineFactor = 1.3f, tracking = if (ma || urdu) 0f else .06f) { _ ->
        AnnotatedString(dateText)
    }

    if (status != null) {
        val (label, value) = fridayStatusLabel(status, urdu)
        DevotionalStatusPill(rg(frame.status).testTag("friday-devotional-jummah-countdown"), pal, theme, label, value,
            frame.statusPx * k, urdu)
    }

    // --- Hero: Arabic, heading, message / call to action ---------------------------------------------------------
    val arabicR = frame.arabic
    Box(rg(arabicR).testTag("friday-devotional-hero")) { }
    if (muhammad) DevotionalMuhammad(rg(arabicR).testTag("friday-devotional-arabic"), pal, ka, frame.arabicPx * k, copy)
    else if (calligraphyRes(copy.arabic) != null) CalligraphyArt(calligraphyRes(copy.arabic)!!, copy.arabic, pal.gold, rg(arabicR).testTag("friday-devotional-arabic"))
    else FitText(rg(arabicR).testTag("friday-devotional-arabic"), frame.arabicPx * k * (if (copy.arabic.contains('\n')) .78f else 1f), pal.gold, DevotionalThuluth, weight = FontWeight.Bold,
        maxLines = if (copy.arabic.contains('\n')) 2 else 1, lineFactor = 1.35f) { _ -> AnnotatedString(copy.arabic) }

    val caps = !urdu && when (theme) { AppTheme.MIQAAT -> design <= 2 || (tablet && design == 4); AppTheme.KISWAH -> true; else -> if (tablet) design <= 2 else design <= 3 }
    val hasMsg = copy.message.isNotEmpty() || copy.kicker.isNotEmpty()
    val headH = frame.heading.h * (if (d3) (if (hasMsg) 1.5f else 2.4f) else 1f)
    val headR = frame.heading.copy(h = headH)
    val msgY = frame.heading.y + headH + (frame.message.y - frame.heading.y - frame.heading.h).coerceAtLeast(0f)
    val headText = if (caps) copy.heading.uppercase(Locale.ENGLISH) else copy.heading
    if (!wide) {
        // Feathered reading band behind the heading and message on portrait screens, so text stays above 4.5:1 over bright art.
        val top = headR.y - .012f
        val bottom = (if (hasMsg || copy.cta) msgY + frame.message.h else headR.y + headR.h) + .012f
        Box(Modifier.offset(0.dp, maxHeight * top).size(maxWidth, maxHeight * (bottom - top)).background(Brush.verticalGradient(
            0f to Color.Transparent, .16f to pal.base.copy(alpha = .62f), .84f to pal.base.copy(alpha = .62f), 1f to Color.Transparent)))
    }
    FitText(rg(headR).testTag("friday-devotional-heading"), frame.headingPx * k, pal.text,
        if (urdu) Nastaliq else if (caps) Cinzel else Cormorant, maxLines = if (d3 || d4) 3 else 2,
        weight = FontWeight.SemiBold, lineFactor = if (urdu) 1.65f else 1.2f,
        tracking = if (caps) .035f else 0f) { _ -> AnnotatedString(headText) }
    if (ka) OrnamentDivider(Modifier.offset(maxWidth * (headR.x + headR.w * .30f), maxHeight * (headR.y + headR.h))
        .size(maxWidth * headR.w * .40f, maxHeight * .018f), pal.gold)

    val msgR = frame.message.copy(y = msgY)
    if (copy.cta) {
        DevotionalCta(rg(msgR.copy(h = msgR.h * .86f)).testTag("friday-devotional-message"), pal, theme, cta, frame.messagePx * k)
    } else if (hasMsg) {
        val panel = ma && !tablet && (design == 2 || (design == 1 && wide))
        DevotionalMessage(rg(msgR).testTag("friday-devotional-message"), pal, copy, panel, urdu, frame.messagePx * k)
    }

    // --- Prayer disk and companion block --------------------------------------------------------------------------
    val diskSize: Dp = minOf(maxWidth * frame.prayer.w, maxHeight * frame.prayer.h)
    DevotionalPrayerDisk(state, settings, pal, frame.prayerPx * k,
        Modifier.offset(maxWidth * frame.prayer.x, maxHeight * (frame.prayer.y + frame.prayer.h) - diskSize)
            .size(diskSize).testTag("friday-devotional-prayer-disk"), tablet, upper = !ma)
    if (ma) DevotionalMARows(state, settings, pal, frame.solarPx * k, rg(frame.solar).testTag("friday-devotional-prayer-rows"))
    else DevotionalSolar(state, settings, pal, frame.solarPx * k, rg(frame.solar).testTag("friday-devotional-solar"))
}

private fun devotionalDate(ma: Boolean, ca: Boolean, wide: Boolean, urdu: Boolean, weekday: String, gregorian: String, hijri: String?): String {
    if (urdu) return listOfNotNull(gregorian, hijri).joinToString(if (wide) "  ·  " else "\n")
    if (ma) {
        // "Friday, 19 Jumādā al-Ūlā 1448" over "Fri, 30 Oct 2026"
        val first = if (hijri != null) "$weekday, $hijri" else gregorian
        val second = if (hijri != null) gregorian else null
        return listOfNotNull(first, second).joinToString(if (wide) "  |  " else "\n")
    }
    // KA: "FRIDAY, 30 OCT" over "19 JUMĀDĀ AL-ŪLĀ 1448"; CA: "FRI, OCT 30  |  19 JUMĀDĀ AL-ŪLĀ 1448" on one line
    val first = gregorian.uppercase(Locale.ENGLISH)
    return listOfNotNull(first, hijri?.uppercase(Locale.ENGLISH)).joinToString(if (wide || ca) "  |  " else "\n")
}


// ---------------------------------------------------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------------------------------------------------

private fun prayerLabel(settings: AppSettings, p: Prayer): String =
    if (p == Prayer.DHUHR && settings.jumuahEnabled) L10n.word(settings, "Jumuʿah") else L10n.prayer(settings, p)

private fun timeAnnotated(t: ZonedDateTime, use24h: Boolean, size: Float, suffixScale: Float): AnnotatedString = buildAnnotatedString {
    append(PrayerEngine.clock(t, use24h))
    if (!use24h) withStyle(SpanStyle(fontSize = (size * suffixScale).sp)) { append(" " + PrayerEngine.suffix(t, false)) }
}

/**
 * Text that always fits its region: starts at the design size and shrinks (never below [minScale]) until it fits the
 * width and the maximum number of lines, so nothing is clipped in Urdu, with a 24-hour clock or at 115% text.
 * With [hug] the text sits on a pill that wraps it.
 */
@Composable
private fun FitText(
    modifier: Modifier, size: Float, color: Color, family: FontFamily, maxLines: Int = 1,
    weight: FontWeight = FontWeight.Normal, lineFactor: Float = 1.2f, align: TextAlign = TextAlign.Center,
    tracking: Float = 0f, shadow: Boolean = true, minScale: Float = .5f, hug: Color? = null,
    build: (Float) -> AnnotatedString,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val wPx = constraints.maxWidth
        val hPx = constraints.maxHeight
        fun style(v: Float) = TextStyle(
            fontFamily = family, fontWeight = weight, fontSize = v.sp, lineHeight = (v * lineFactor).sp, color = color,
            textAlign = align, letterSpacing = (tracking * v).sp,
            shadow = if (shadow && hug == null) Shadow(Color.Black.copy(alpha = .45f), Offset(0f, 2f), 6f) else null,
            platformStyle = PlatformTextStyle(includeFontPadding = false))
        var s = size
        val floor = size * minScale
        while (true) {
            val pad = if (hug != null) with(density) { (s * .8f).dp.roundToPx() } else 0
            val avail = (wPx - 2 * pad).coerceAtLeast(1)
            val r = measurer.measure(build(s), style(s), maxLines = maxLines, constraints = Constraints(maxWidth = avail))
            val fits = !r.didOverflowWidth && !r.didOverflowHeight && r.size.height <= hPx
            if (fits || s <= floor) break
            s *= .94f
        }
        if (hug != null) {
            Text(build(s), Modifier.wrapContentWidth().clip(CircleShape).background(hug)
                .padding(horizontal = (s * .8f).dp, vertical = (s * .16f).dp),
                style = style(s), maxLines = maxLines, overflow = TextOverflow.Clip)
        } else {
            Text(build(s), Modifier.fillMaxWidth(), style = style(s), maxLines = maxLines, overflow = TextOverflow.Clip)
        }
    }
}

@Composable
private fun DevotionalBrand(modifier: Modifier, pal: DevotionalPalette, px: Float, height: Dp) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // The app's own mark (the pointed portal), tinted gold: the monochrome launcher drawable has 108dp padding around it.
        Canvas(Modifier.size(height * .78f, height * .90f)) {
            val w = size.width; val h = size.height; val st = 2.dp.toPx()
            val portal = Path().apply {
                moveTo(w * .06f, h); lineTo(w * .06f, h * .52f); lineTo(w * .50f, h * .06f); lineTo(w * .94f, h * .52f); lineTo(w * .94f, h)
            }
            drawPath(portal, pal.gold, style = Stroke(st, join = androidx.compose.ui.graphics.StrokeJoin.Round, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            val arch = Path().apply {
                moveTo(w * .34f, h); lineTo(w * .34f, h * .66f)
                quadraticBezierTo(w * .34f, h * .50f, w * .50f, h * .42f)
                quadraticBezierTo(w * .66f, h * .50f, w * .66f, h * .66f); lineTo(w * .66f, h)
            }
            drawPath(arch, pal.gold, style = Stroke(st * .85f, join = androidx.compose.ui.graphics.StrokeJoin.Round, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        Spacer(Modifier.width(6.dp))
        Text("Miqaat", fontFamily = Cormorant, fontWeight = FontWeight.SemiBold, fontSize = (px * 1.1f).sp,
            color = pal.text, maxLines = 1)
    }
}

/** A real control: toggles the azaan sound for the next prayer through the same setting and alarm schedule as Settings. */
@Composable
private fun DevotionalAudioButton(
    state: PrayerState, settings: AppSettings, pal: DevotionalPalette, gold: Boolean, modifier: Modifier, circle: Dp,
) {
    val ctx = LocalContext.current
    val prayer = state.next.takeIf { it.isPrayer }
    val on = prayer != null && settings.azaanEnabled[prayer] == true
    val name = prayer?.let { L10n.prayer(settings, it) } ?: ""
    val description = if (L10n.isUrdu(settings)) (if (on) "$name کی اذان کی آواز چالو ہے۔ بند کرنے کے لیے دبائیں۔" else "$name کی اذان کی آواز بند ہے۔ چالو کرنے کے لیے دبائیں۔")
        else if (on) "Azaan sound is on for $name. Tap to mute." else "Azaan sound is muted for $name. Tap to turn it on."
    val touch = maxOf(48.dp, circle)
    Box(modifier.size(touch).clickable(role = Role.Button) {
        val app = ctx.applicationContext as? MiqaatApp
        if (app != null && prayer != null) {
            app.settings.update { it.copy(azaanEnabled = it.azaanEnabled + (prayer to !on)) }
            AzaanScheduler.reschedule(ctx)
        }
    }.semantics { contentDescription = description }.testTag("friday-devotional-audio-settings"),
        contentAlignment = Alignment.Center) {
        val fill = if (!on) DevotionalMuteRed else pal.gold
        Box(Modifier.size(circle).clip(CircleShape).background(fill)
            .border(1.5.dp, if (on) pal.gold else DevotionalMuteRed, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (on) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff, null,
                tint = if (!on) Color.White else pal.base, modifier = Modifier.size(circle * .58f))
        }
    }
}

/** Real volume control for the azaan (0-100), the same setting the Settings screen edits. */
@Composable
private fun DevotionalVolume(settings: AppSettings, pal: DevotionalPalette, modifier: Modifier) {
    val ctx = LocalContext.current
    var widthPx by remember { mutableStateOf(1f) }
    val value = settings.azaanVolume.coerceIn(0, 100)
    fun set(x: Float) {
        val v = (x / widthPx * 100f).toInt().coerceIn(0, 100)
        (ctx.applicationContext as? MiqaatApp)?.settings?.update { it.copy(azaanVolume = v) }
    }
    Box(modifier.onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
        .pointerInput(Unit) { detectTapGestures { set(it.x) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> set(change.position.x) } }
        .semantics {
            contentDescription = if (L10n.isUrdu(settings)) "اذان کی آواز" else "Azaan volume"
            progressBarRangeInfo = ProgressBarRangeInfo(value / 100f, 0f..1f)
            setProgress { target -> set(target * widthPx); true }
        }.testTag("friday-devotional-volume")) {
        Canvas(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            val cy = size.height / 2f
            val x = size.width * value / 100f
            drawLine(DevotionalVolumeBlue.copy(alpha = .35f), Offset(0f, cy), Offset(size.width, cy), 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(DevotionalVolumeBlue, Offset(0f, cy), Offset(x, cy), 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawCircle(Color.White, 7.dp.toPx(), Offset(x, cy))
            drawCircle(DevotionalVolumeBlue, 7.dp.toPx(), Offset(x, cy), style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun DevotionalStatusPill(
    modifier: Modifier, pal: DevotionalPalette, theme: AppTheme, label: String, value: String?, px: Float, urdu: Boolean,
) {
    val ca = theme == AppTheme.CELESTIAL_MERIDIAN
    val fill = if (ca) pal.text else if (theme == AppTheme.KISWAH) pal.goldLight else pal.gold
    Box(modifier, contentAlignment = Alignment.Center) {
        Row(Modifier.clip(CircleShape).background(fill)
            .padding(start = (px * .85f).dp, end = if (value != null) (px * .25f).dp else (px * .85f).dp, top = (px * .22f).dp, bottom = (px * .22f).dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontFamily = if (urdu) Nastaliq else Nunito, fontWeight = FontWeight.SemiBold, fontSize = px.sp,
                lineHeight = (px * (if (urdu) 1.6f else 1.2f)).sp, letterSpacing = if (urdu) 0.sp else (px * .05f).sp,
                color = pal.base, maxLines = 1, softWrap = false)
            if (value != null) {
                Spacer(Modifier.width((px * .5f).dp))
                Text(value, Modifier.clip(CircleShape).background(if (ca) pal.panel else pal.base.copy(alpha = .18f))
                    .padding(horizontal = (px * .6f).dp, vertical = (px * .05f).dp),
                    fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = px.sp, lineHeight = (px * 1.2f).sp,
                    color = if (ca) pal.text else pal.base, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Design 3: the Prophet's name in thuluth with the small salawat line, on a double ring for Kiswah. */
@Composable
private fun DevotionalMuhammad(modifier: Modifier, pal: DevotionalPalette, medallion: Boolean, px: Float, copy: DevotionalCopy) {
    @Composable fun Hero(m: Modifier, text: String, color: Color, size: Float, line: Float, lines: Int) {
        val res = calligraphyRes(text)
        if (res != null) CalligraphyArt(res, text, color, m)
        else FitText(m, size, color, DevotionalThuluth, weight = FontWeight.Bold, maxLines = lines, lineFactor = line) { _ -> AnnotatedString(text) }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = minOf(maxWidth, maxHeight)
        if (medallion) Canvas(Modifier.size(d)) {
            val r = size.minDimension / 2f
            drawCircle(pal.gold, r - 2.dp.toPx(), style = Stroke(width = 2.5.dp.toPx()))
            drawCircle(pal.gold.copy(alpha = .60f), r * .90f, style = Stroke(width = 1.dp.toPx()))
        }
        if (medallion) {
            Column(Modifier.size(d * .76f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Hero(Modifier.fillMaxWidth().weight(.30f), copy.arabicSub, pal.goldLight, px * .55f, 1.5f, 1)
                Hero(Modifier.fillMaxWidth().weight(.70f), copy.arabic, pal.gold, px * 1.3f, 1.3f, 1)
            }
        } else {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Hero(Modifier.fillMaxHeight().weight(.36f), copy.arabicSub, pal.goldLight, px * .6f, 1.6f, 2)
                Hero(Modifier.fillMaxHeight().weight(.64f), copy.arabic, pal.gold, px * 2.5f, 1.3f, 1)
            }
        }
    }
}

@Composable
private fun OrnamentDivider(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val d = minOf(size.height * .5f, 8.dp.toPx())
        val gap = d * 1.7f
        val sw = 1.dp.toPx()
        drawLine(color.copy(alpha = .75f), Offset(0f, cy), Offset(cx - gap, cy), sw)
        drawLine(color.copy(alpha = .75f), Offset(cx + gap, cy), Offset(size.width, cy), sw)
        val p = Path().apply { moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d); lineTo(cx - d, cy); close() }
        drawPath(p, color)
    }
}

@Composable
private fun DevotionalMessage(modifier: Modifier, pal: DevotionalPalette, copy: DevotionalCopy, panel: Boolean, urdu: Boolean, px: Float) {
    val shape = RoundedCornerShape(10.dp)
    val frame = if (!panel) modifier else modifier
        .drawBehind {
            // Ornament: a small diamond straddling the middle of each short edge.
            val d = 5.dp.toPx()
            for (x in listOf(0f, size.width)) {
                val p = Path().apply { moveTo(x, size.height / 2 - d); lineTo(x + d, size.height / 2); lineTo(x, size.height / 2 + d); lineTo(x - d, size.height / 2); close() }
                drawPath(p, pal.gold)
            }
        }
        .clip(shape).background(pal.panel.copy(alpha = .78f)).border(1.5.dp, pal.gold, shape)
        .padding(horizontal = 12.dp, vertical = 4.dp)
    Column(frame, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (copy.kicker.isNotEmpty()) FitText(Modifier.fillMaxWidth().weight(.34f), px * .85f, pal.gold,
            if (urdu) Nastaliq else Nunito, weight = FontWeight.SemiBold, tracking = if (urdu) 0f else .03f) { _ -> AnnotatedString(copy.kicker) }
        if (copy.message.isNotEmpty()) FitText(Modifier.fillMaxWidth().weight(1f), px, pal.text,
            if (urdu) Nastaliq else Cormorant, maxLines = 3, weight = FontWeight.SemiBold,
            lineFactor = if (urdu) 1.65f else 1.25f) { _ -> AnnotatedString(copy.message) }
    }
}

/** Design 4's call to action: a bordered panel (MA) or pill (KA, CA) with the mosque mark. */
@Composable
private fun DevotionalCta(modifier: Modifier, pal: DevotionalPalette, theme: AppTheme, cta: Pair<String, String>, px: Float) {
    val ma = theme == AppTheme.MIQAAT
    val urdu = cta.first.any { it in '؀'..'ۿ' }
    val shape = if (ma) RoundedCornerShape(12.dp) else CircleShape
    val title = if (!ma && !urdu) cta.first.uppercase(Locale.ENGLISH) else cta.first
    Box(modifier, contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxSize().clip(shape).background((if (ma) pal.panel else Color.Black).copy(alpha = if (ma) .80f else .55f))
            .border(1.5.dp, pal.gold, shape).padding(horizontal = (px * .9f).dp, vertical = (px * .25f).dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.Mosque, null, Modifier.size((px * 1.7f).dp), tint = pal.gold)
            Spacer(Modifier.width((px * .6f).dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                FitText(Modifier.fillMaxWidth().weight(if (ma) .56f else 1f), px * 1.15f, pal.goldLight,
                    if (urdu) Nastaliq else if (ma) Cormorant else Nunito, weight = FontWeight.SemiBold,
                    lineFactor = if (urdu) 1.6f else 1.2f, tracking = if (ma || urdu) 0f else .04f) { _ -> AnnotatedString(title) }
                if (ma) FitText(Modifier.fillMaxWidth().weight(.44f), px * .92f, pal.text,
                    if (urdu) Nastaliq else Cormorant, lineFactor = if (urdu) 1.6f else 1.2f) { _ -> AnnotatedString(cta.second) }
            }
        }
    }
}

@Composable
private fun DevotionalPrayerDisk(
    state: PrayerState, settings: AppSettings, pal: DevotionalPalette, px: Float, modifier: Modifier, tablet: Boolean, upper: Boolean = false,
) {
    val urdu = L10n.isUrdu(settings)
    val current = state.current ?: state.next
    val currentTime = if (state.current == null) state.nextTime else state.today[current]
    val next = state.next
    val showNext = next != current || state.current != null
    val family = if (urdu) Nastaliq else Nunito
    BoxWithConstraints(modifier.clip(CircleShape).background(pal.base.copy(alpha = .84f))
        .border(if (tablet) 4.dp else 3.dp, pal.gold, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().padding(if (tablet) 7.dp else 5.dp).border(1.dp, pal.gold.copy(alpha = .40f), CircleShape))
        Column(Modifier.fillMaxSize().padding(horizontal = maxWidth * .13f, vertical = maxHeight * .13f),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            FitText(Modifier.fillMaxWidth().weight(.22f), px * .8f, pal.text, family, weight = FontWeight.Bold, lineFactor = if (urdu) 1.6f else 1.2f) { _ ->
                AnnotatedString(prayerLabel(settings, current).let { if (upper && !urdu) it.uppercase(Locale.ENGLISH) else it }) }
            FitText(Modifier.fillMaxWidth().weight(.30f), px * 1.3f, pal.base, Nunito, weight = FontWeight.Bold,
                hug = pal.gold, lineFactor = 1.1f) { s -> timeAnnotated(currentTime, settings.use24h, s, .55f) }
            if (showNext) {
                FitText(Modifier.fillMaxWidth().weight(.22f), px * .8f, pal.text, family, weight = FontWeight.Bold, lineFactor = if (urdu) 1.6f else 1.2f) { _ ->
                    AnnotatedString(prayerLabel(settings, next).let { if (upper && !urdu) it.uppercase(Locale.ENGLISH) else it }) }
                FitText(Modifier.fillMaxWidth().weight(.26f).testTag("friday-devotional-next-time"), px * 1.15f, pal.text,
                    Nunito, weight = FontWeight.Bold, lineFactor = 1.1f) { s -> timeAnnotated(state.nextTime, settings.use24h, s, .55f) }
            }
        }
    }
}

/** KA and CA: the paired sunrise and sunset block beside the prayer disk. */
@Composable
private fun DevotionalSolar(state: PrayerState, settings: AppSettings, pal: DevotionalPalette, px: Float, modifier: Modifier) {
    val urdu = L10n.isUrdu(settings)
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(Color.Black.copy(alpha = .34f)).border(1.dp, pal.gold.copy(alpha = .55f), shape)
        .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
        val items = listOf(Prayer.SUNRISE to L10n.prayer(settings, Prayer.SUNRISE),
            Prayer.MAGHRIB to (if (urdu) "غروبِ آفتاب" else "Sunset"))
        for ((prayer, label) in items) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                FitText(Modifier.fillMaxWidth().weight(.42f), px * .72f, pal.goldLight, if (urdu) Nastaliq else Nunito, weight = FontWeight.Bold,
                    lineFactor = if (urdu) 1.6f else 1.2f, tracking = if (urdu) 0f else .06f) { _ ->
                    AnnotatedString(if (urdu) label else label.uppercase(Locale.ENGLISH)) }
                FitText(Modifier.fillMaxWidth().weight(.58f), px * 1.1f, pal.text, Nunito, weight = FontWeight.Bold) { s ->
                    timeAnnotated(state.today[prayer], settings.use24h, s, .6f) }
            }
        }
    }
}

/** MA: three compact prayer rows (Fajr, Dhuhr or Jumu'ah, Asr), without a boxed card. */
@Composable
private fun DevotionalMARows(state: PrayerState, settings: AppSettings, pal: DevotionalPalette, px: Float, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = .24f)).padding(horizontal = 8.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        for (prayer in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR)) {
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(when (prayer) { Prayer.FAJR -> Icons.Outlined.WbTwilight; Prayer.DHUHR -> Icons.Outlined.WbSunny; else -> Icons.Outlined.WbCloudy },
                    null, Modifier.size((px * 1.35f).dp), tint = pal.gold)
                Spacer(Modifier.width((px * .45f).dp))
                FitText(Modifier.weight(.50f).fillMaxHeight(), px, pal.text, Nunito, align = TextAlign.Start,
                    lineFactor = if (L10n.isUrdu(settings)) 1.6f else 1.2f) { _ -> AnnotatedString(prayerLabel(settings, prayer)) }
                FitText(Modifier.weight(.50f).fillMaxHeight(), px * 1.05f, pal.text, Nunito, weight = FontWeight.Bold,
                    align = TextAlign.End) { s -> timeAnnotated(state.today[prayer], settings.use24h, s, .7f) }
            }
        }
    }
}
