package pl.polslhub.platform

import androidx.compose.runtime.Composable

/**
 * Intercepts the system back gesture / button while [enabled]. Android delegates to
 * `androidx.activity.compose.BackHandler`; desktop has no system back so it is a no-op.
 * When several handlers are enabled the most recently composed one wins.
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
