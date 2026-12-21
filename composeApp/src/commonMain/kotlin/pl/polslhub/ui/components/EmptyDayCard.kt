package pl.polslhub.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import pl.polslhub.ui.theme.LocalPolslColors
import polslhub.composeapp.generated.resources.Res
import polslhub.composeapp.generated.resources.empty_day_alarm_dark_accent
import polslhub.composeapp.generated.resources.empty_day_alarm_dark_ink
import polslhub.composeapp.generated.resources.empty_day_alarm_light_accent
import polslhub.composeapp.generated.resources.empty_day_alarm_light_ink
import polslhub.composeapp.generated.resources.empty_day_books_dark_accent
import polslhub.composeapp.generated.resources.empty_day_books_dark_ink
import polslhub.composeapp.generated.resources.empty_day_books_light_accent
import polslhub.composeapp.generated.resources.empty_day_books_light_ink
import polslhub.composeapp.generated.resources.empty_day_easter_dark_accent
import polslhub.composeapp.generated.resources.empty_day_easter_dark_ink
import polslhub.composeapp.generated.resources.empty_day_easter_light_accent
import polslhub.composeapp.generated.resources.empty_day_easter_light_ink
import polslhub.composeapp.generated.resources.empty_day_energy_dark_accent
import polslhub.composeapp.generated.resources.empty_day_energy_dark_ink
import polslhub.composeapp.generated.resources.empty_day_energy_light_accent
import polslhub.composeapp.generated.resources.empty_day_energy_light_ink
import polslhub.composeapp.generated.resources.empty_day_gamepad_dark_accent
import polslhub.composeapp.generated.resources.empty_day_gamepad_dark_ink
import polslhub.composeapp.generated.resources.empty_day_gamepad_light_accent
import polslhub.composeapp.generated.resources.empty_day_gamepad_light_ink
import polslhub.composeapp.generated.resources.empty_day_halloween_dark_accent
import polslhub.composeapp.generated.resources.empty_day_halloween_dark_ink
import polslhub.composeapp.generated.resources.empty_day_halloween_light_accent
import polslhub.composeapp.generated.resources.empty_day_halloween_light_ink
import polslhub.composeapp.generated.resources.empty_day_hammock_dark_accent
import polslhub.composeapp.generated.resources.empty_day_hammock_dark_ink
import polslhub.composeapp.generated.resources.empty_day_hammock_light_accent
import polslhub.composeapp.generated.resources.empty_day_hammock_light_ink
import polslhub.composeapp.generated.resources.empty_day_hello_dark_accent
import polslhub.composeapp.generated.resources.empty_day_hello_dark_ink
import polslhub.composeapp.generated.resources.empty_day_hello_light_accent
import polslhub.composeapp.generated.resources.empty_day_hello_light_ink
import polslhub.composeapp.generated.resources.empty_day_juwenalia_dark_accent
import polslhub.composeapp.generated.resources.empty_day_juwenalia_dark_ink
import polslhub.composeapp.generated.resources.empty_day_juwenalia_light_accent
import polslhub.composeapp.generated.resources.empty_day_juwenalia_light_ink
import polslhub.composeapp.generated.resources.empty_day_newyear_dark_accent
import polslhub.composeapp.generated.resources.empty_day_newyear_dark_ink
import polslhub.composeapp.generated.resources.empty_day_newyear_light_accent
import polslhub.composeapp.generated.resources.empty_day_newyear_light_ink
import polslhub.composeapp.generated.resources.empty_day_sofa_dark_accent
import polslhub.composeapp.generated.resources.empty_day_sofa_dark_ink
import polslhub.composeapp.generated.resources.empty_day_sofa_light_accent
import polslhub.composeapp.generated.resources.empty_day_sofa_light_ink
import polslhub.composeapp.generated.resources.empty_day_xmas_dark_accent
import polslhub.composeapp.generated.resources.empty_day_xmas_dark_ink
import polslhub.composeapp.generated.resources.empty_day_xmas_light_accent
import polslhub.composeapp.generated.resources.empty_day_xmas_light_ink
import kotlin.random.Random

/** Alpha-mask scenes for empty schedule days and the onboarding greeting. */
internal enum class EmptyDayScene(
    val caption: String,
    val darkInk: DrawableResource,
    val darkAccent: DrawableResource,
    val lightInk: DrawableResource,
    val lightAccent: DrawableResource,
) {
    GAMEPAD(
        caption = "Zero zajęć. Jeszcze jedna runda.",
        darkInk = Res.drawable.empty_day_gamepad_dark_ink,
        darkAccent = Res.drawable.empty_day_gamepad_dark_accent,
        lightInk = Res.drawable.empty_day_gamepad_light_ink,
        lightAccent = Res.drawable.empty_day_gamepad_light_accent,
    ),
    SOFA(
        caption = "Zero zajęć. Pełen serial.",
        darkInk = Res.drawable.empty_day_sofa_dark_ink,
        darkAccent = Res.drawable.empty_day_sofa_dark_accent,
        lightInk = Res.drawable.empty_day_sofa_light_ink,
        lightAccent = Res.drawable.empty_day_sofa_light_accent,
    ),
    HAMMOCK(
        caption = "Wolne. Hamak już rozwieszony.",
        darkInk = Res.drawable.empty_day_hammock_dark_ink,
        darkAccent = Res.drawable.empty_day_hammock_dark_accent,
        lightInk = Res.drawable.empty_day_hammock_light_ink,
        lightAccent = Res.drawable.empty_day_hammock_light_accent,
    ),
    ENERGY(
        caption = "Wolne. Skrzynka sama się nie wypije.",
        darkInk = Res.drawable.empty_day_energy_dark_ink,
        darkAccent = Res.drawable.empty_day_energy_dark_accent,
        lightInk = Res.drawable.empty_day_energy_light_ink,
        lightAccent = Res.drawable.empty_day_energy_light_accent,
    ),
    ALARM(
        caption = "Budzik ma wolne.",
        darkInk = Res.drawable.empty_day_alarm_dark_ink,
        darkAccent = Res.drawable.empty_day_alarm_dark_accent,
        lightInk = Res.drawable.empty_day_alarm_light_ink,
        lightAccent = Res.drawable.empty_day_alarm_light_accent,
    ),
    BOOKS(
        caption = "Czas nadrobić… albo nie.",
        darkInk = Res.drawable.empty_day_books_dark_ink,
        darkAccent = Res.drawable.empty_day_books_dark_accent,
        lightInk = Res.drawable.empty_day_books_light_ink,
        lightAccent = Res.drawable.empty_day_books_light_accent,
    ),
    JUWENALIA(
        caption = "Zajęcia tylko w klubie.",
        darkInk = Res.drawable.empty_day_juwenalia_dark_ink,
        darkAccent = Res.drawable.empty_day_juwenalia_dark_accent,
        lightInk = Res.drawable.empty_day_juwenalia_light_ink,
        lightAccent = Res.drawable.empty_day_juwenalia_light_accent,
    ),
    XMAS(
        caption = "Wolne. Prezenty same się nie otworzą.",
        darkInk = Res.drawable.empty_day_xmas_dark_ink,
        darkAccent = Res.drawable.empty_day_xmas_dark_accent,
        lightInk = Res.drawable.empty_day_xmas_light_ink,
        lightAccent = Res.drawable.empty_day_xmas_light_accent,
    ),
    NEWYEAR(
        caption = "Nowy rok, zero zajęć.",
        darkInk = Res.drawable.empty_day_newyear_dark_ink,
        darkAccent = Res.drawable.empty_day_newyear_dark_accent,
        lightInk = Res.drawable.empty_day_newyear_light_ink,
        lightAccent = Res.drawable.empty_day_newyear_light_accent,
    ),
    EASTER(
        caption = "Wolne. Jajka same się nie pomalują.",
        darkInk = Res.drawable.empty_day_easter_dark_ink,
        darkAccent = Res.drawable.empty_day_easter_dark_accent,
        lightInk = Res.drawable.empty_day_easter_light_ink,
        lightAccent = Res.drawable.empty_day_easter_light_accent,
    ),
    HALLOWEEN(
        caption = "Zero zajęć. Strach się bać sesji.",
        darkInk = Res.drawable.empty_day_halloween_dark_ink,
        darkAccent = Res.drawable.empty_day_halloween_dark_accent,
        lightInk = Res.drawable.empty_day_halloween_light_ink,
        lightAccent = Res.drawable.empty_day_halloween_light_accent,
    ),
    HELLO(
        caption = "",
        darkInk = Res.drawable.empty_day_hello_dark_ink,
        darkAccent = Res.drawable.empty_day_hello_dark_accent,
        lightInk = Res.drawable.empty_day_hello_light_ink,
        lightAccent = Res.drawable.empty_day_hello_light_accent,
    ),
}

internal val EverydayEmptyDayScenes: List<EmptyDayScene> = listOf(
    EmptyDayScene.GAMEPAD,
    EmptyDayScene.SOFA,
    EmptyDayScene.HAMMOCK,
    EmptyDayScene.ENERGY,
    EmptyDayScene.ALARM,
    EmptyDayScene.BOOKS,
)

/**
 * Single hook for the accent mask tint until the accent model branch merges.
 * After merge: dark-mode hex of the chosen accent in both modes, or F1F5F9 (dark) / FFFFFF (light) for Mono.
 */
internal fun emptyDayAccentTint(isLight: Boolean): Color = Color(0xFF60A5FA)

/** Western (Gregorian) Easter Sunday via Meeus/Jones/Butcher computus. */
internal fun easterSunday(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val d = b / 4
    val e = b % 4
    val f = (b + 8) / 25
    val g = (b - f + 1) / 3
    val h = (19 * a + b - d - g + 15) % 30
    val i = c / 4
    val k = c % 4
    val l = (32 + 2 * e + 2 * i - h - k) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val month = (h + l - 7 * m + 114) / 31
    val day = ((h + l - 7 * m + 114) % 31) + 1
    return LocalDate(year, month, day)
}

/** Returns the seasonal scene for [date], or null if [date] uses the everyday pool (including 1 Nov). */
internal fun seasonalEmptyDayScene(date: LocalDate): EmptyDayScene? {
    val month = date.month
    val day = date.dayOfMonth
    if (month == Month.DECEMBER && day in 18..29) return EmptyDayScene.XMAS
    if ((month == Month.DECEMBER && day >= 30) || (month == Month.JANUARY && day <= 2)) return EmptyDayScene.NEWYEAR
    if (month == Month.OCTOBER && day in 30..31) return EmptyDayScene.HALLOWEEN
    val easter = easterSunday(date.year)
    if (date >= easter.minus(3, DateTimeUnit.DAY) && date <= easter.plus(1, DateTimeUnit.DAY)) {
        return EmptyDayScene.EASTER
    }
    return null
}

/** Returns the everyday scene pool for [date], adding Juwenalia during May. */
internal fun everydayEmptyDayPool(date: LocalDate): List<EmptyDayScene> =
    if (date.month == Month.MAY) EverydayEmptyDayScenes + EmptyDayScene.JUWENALIA else EverydayEmptyDayScenes

/** Selects the empty-day scene for the displayed [date]. */
internal fun selectEmptyDayScene(date: LocalDate, random: Random = Random.Default): EmptyDayScene =
    seasonalEmptyDayScene(date) ?: everydayEmptyDayPool(date).random(random)

/**
 * Picks the scene for the displayed [date]: seasonal dates are deterministic, everyday dates are
 * random and stay stable across recompositions for the same [date].
 */
@Composable
internal fun rememberEmptyDayScene(date: LocalDate): EmptyDayScene {
    val forced = LocalEmptyDayScene.current
    return remember(date, forced) {
        forced ?: selectEmptyDayScene(date)
    }
}

/** Test hook: forces a specific scene instead of date/random selection. */
internal val LocalEmptyDayScene = compositionLocalOf<EmptyDayScene?> { null }

/** Renders a scene's ink mask and tinted accent mask stacked with identical bounds. */
@Composable
internal fun EmptyDayMaskArt(
    scene: EmptyDayScene,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val inkRes = if (colors.isLight) scene.lightInk else scene.darkInk
    val accentRes = if (colors.isLight) scene.lightAccent else scene.darkAccent
    val accentTint = emptyDayAccentTint(isLight = colors.isLight)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(inkRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(colors.textPrimary),
            modifier = Modifier.fillMaxSize(),
        )
        Image(
            painter = painterResource(accentRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(accentTint),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Wide (desktop) cardless empty-day state: illustration on the left, title + caption + date on the right. */
@Composable
internal fun EmptyDayWideCard(
    scene: EmptyDayScene,
    title: String,
    dateLine: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmptyDayMaskArt(
            scene = scene,
            modifier = Modifier.size(width = 270.dp, height = 215.dp),
        )
        Spacer(modifier = Modifier.width(28.dp))
        Column(modifier = Modifier.widthIn(max = 300.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = scene.caption,
                style = MaterialTheme.typography.bodyLarge.copy(color = colors.textSecondary),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = dateLine,
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textTertiary),
            )
        }
    }
}

/** Phone cardless empty-day state: centered illustration, title, caption and optional next-lesson hint. */
@Composable
internal fun EmptyDayPhoneState(
    scene: EmptyDayScene,
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyDayMaskArt(
            scene = scene,
            modifier = Modifier.size(width = 260.dp, height = 215.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            ),
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = scene.caption,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
