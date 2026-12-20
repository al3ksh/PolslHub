package pl.polslhub.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** Wide (desktop) cardless empty-day state: illustration on the left, title + caption + date on the right. */
@Composable
internal fun EmptyDayWideCard(
    art: EmptyDayArt,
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
        Image(
            imageVector = art.image,
            contentDescription = null,
            modifier = Modifier.width(210.dp).aspectRatio(1.6f),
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

/** Phone cardless empty-day state: centered illustration, title, caption and optional next-lesson hint. */
@Composable
internal fun EmptyDayPhoneState(
    art: EmptyDayArt,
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
        Image(
            imageVector = art.image,
            contentDescription = null,
            modifier = Modifier.width(220.dp).aspectRatio(1.6f),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            ),
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            text = art.caption,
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
