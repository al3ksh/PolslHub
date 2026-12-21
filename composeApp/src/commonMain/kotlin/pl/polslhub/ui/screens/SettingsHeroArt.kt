package pl.polslhub.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource
import pl.polslhub.ui.theme.LocalPolslColors
import polslhub.composeapp.generated.resources.Res
import polslhub.composeapp.generated.resources.empty_day_hello_dark_accent
import polslhub.composeapp.generated.resources.empty_day_hello_dark_ink
import polslhub.composeapp.generated.resources.empty_day_hello_light_accent
import polslhub.composeapp.generated.resources.empty_day_hello_light_ink

private val SettingsHeroAccentTint = Color(0xFF60A5FA)

@Composable
internal fun SettingsHeroArt(modifier: Modifier = Modifier) {
    val colors = LocalPolslColors.current
    val inkRes = if (colors.isLight) Res.drawable.empty_day_hello_light_ink else Res.drawable.empty_day_hello_dark_ink
    val accentRes = if (colors.isLight) Res.drawable.empty_day_hello_light_accent else Res.drawable.empty_day_hello_dark_accent
    val inkPainter = painterResource(inkRes)
    val accentPainter = painterResource(accentRes)
    val intrinsic = inkPainter.intrinsicSize
    val ratio = if (intrinsic.isSpecified && intrinsic.width > 0f && intrinsic.height > 0f) {
        intrinsic.width / intrinsic.height
    } else {
        1f
    }
    Box(
        modifier = modifier.aspectRatio(ratio),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = inkPainter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(colors.textPrimary),
            modifier = Modifier.fillMaxSize(),
        )
        Image(
            painter = accentPainter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(SettingsHeroAccentTint),
            modifier = Modifier.fillMaxSize(),
        )
    }
}
