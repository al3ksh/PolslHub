package pl.polslhub.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.theme.LocalPolslColors

/**
 * Picks one of the empty-day illustrations at random. Stable across recompositions for the same [key]
 * (the displayed date), re-rolled whenever the screen is entered again.
 */
@Composable
internal fun rememberEmptyDayArt(key: Any?): EmptyDayArt {
    val forced = LocalEmptyDayArtIndex.current
    return remember(key, forced) {
        if (forced != null) EmptyDayIllustrations[forced] else EmptyDayIllustrations.random()
    }
}

/** Test hook: forces a specific illustration index instead of a random pick. */
internal val LocalEmptyDayArtIndex = androidx.compose.runtime.compositionLocalOf<Int?> { null }

/** Wide (desktop) empty-day card: illustration on the left, title + caption + date on the right. */
@Composable
internal fun EmptyDayWideCard(
    art: EmptyDayArt,
    title: String,
    dateLine: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                imageVector = art.image,
                contentDescription = null,
                modifier = Modifier.width(190.dp).aspectRatio(1.6f),
            )
            Spacer(modifier = Modifier.width(30.dp))
            Column(modifier = Modifier.width(300.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = art.caption,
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
}
