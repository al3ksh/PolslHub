package pl.polslhub.ui.screens

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import pl.polslhub.ui.components.EmptyDayMaskArt
import pl.polslhub.ui.components.EmptyDayScene

private const val HERO_ART_RATIO = 604f / 520f

@Composable
internal fun SettingsHeroArt(modifier: Modifier = Modifier) {
    EmptyDayMaskArt(scene = EmptyDayScene.HELLO, modifier = modifier.aspectRatio(HERO_ART_RATIO))
}
