package pl.polslhub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/**
 * Current time in epoch ms, updated at each wall-clock minute boundary.
 *
 * Reading the clock directly in composition yields a new value on every recomposition, which
 * invalidates every `remember` keyed on it and every child receiving it; this keeps it stable.
 */
@Composable
fun rememberMinuteTickerMs(): State<Long> {
    val state = remember { mutableLongStateOf(DateTimeFormatters.nowMs()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = DateTimeFormatters.nowMs()
            delay(60_000L - (now % 60_000L) + 50L)
            state.longValue = DateTimeFormatters.nowMs()
        }
    }
    return state
}
