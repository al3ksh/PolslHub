package pl.polslhub

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pl.polslhub.app.ThemePreset
import pl.polslhub.demo.DemoModeSession
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.platform.AndroidOAuthCallbackBus
import pl.polslhub.platform.NotificationNavTarget
import pl.polslhub.platform.NotificationTargetMapper
import pl.polslhub.ui.theme.presetBackgroundColor
import pl.polslhub.widget.NextLessonsWidget

class MainActivity : ComponentActivity() {

    private data class PendingNotificationLaunch(
        val id: Long,
        val target: NotificationNavTarget,
    )

    private var nextNotificationLaunchId = 0L
    private var pendingNotificationLaunch by mutableStateOf<PendingNotificationLaunch?>(null)
    private var systemIsDarkState by mutableStateOf(false)

    private fun isNightMode(config: Configuration): Boolean =
        (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val isDark = isNightMode(newConfig)
        if (systemIsDarkState != isDark) {
            systemIsDarkState = isDark
            val app = application as PolslHubApp
            val preset = app.container.getThemePreference().mode.resolvePreset(isDark)
            applyWindowBackground(preset)
            applySplashTheme(preset.isLight)
            applySystemBarStyle(isLightTheme = preset.isLight)
            if (!DemoModeSession.isDemoActive) NextLessonsWidget.requestUpdate(this)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as PolslHubApp
        val initialSystemIsDark = isNightMode(resources.configuration)
        systemIsDarkState = initialSystemIsDark
        val initialPref = app.container.getThemePreference()
        val initialPreset = initialPref.mode.resolvePreset(initialSystemIsDark)
        val initialLight = initialPreset.isLight
        applyWindowBackground(initialPreset)
        applySplashTheme(initialLight)
        applySystemBarStyle(isLightTheme = initialLight)
        configureSmoothSplashExit()

        requestNotificationsIfNeeded()
        handleOAuthIntent(intent)
        if (savedInstanceState == null) {
            handleNotificationIntent(intent)
        }

        setContent {
            var isDemoMode by remember { mutableStateOf(false) }
            val container = remember(isDemoMode) {
                val demoActive = BuildConfig.DEBUG && isDemoMode
                DemoModeSession.isDemoActive = demoActive
                if (demoActive) {
                    app.createDemoContainer()
                } else {
                    app.container
                }
            }
            val viewModel = remember(container) {
                container.createViewModel().also { it.setSystemDark(systemIsDarkState) }
            }
            LaunchedEffect(viewModel, systemIsDarkState) {
                viewModel.setSystemDark(systemIsDarkState)
            }
            DisposableEffect(container, viewModel) {
                onDispose {
                    viewModel.close()
                    if (container.isDemoMode) {
                        DemoModeSession.isDemoActive = false
                        container.close()
                    }
                }
            }
            val currentNotificationLaunch = pendingNotificationLaunch
            LaunchedEffect(viewModel, currentNotificationLaunch) {
                val launch = currentNotificationLaunch ?: return@LaunchedEffect
                pendingNotificationLaunch = null
                viewModel.openNotificationTarget(
                    destination = launch.target.destination,
                    itemId = launch.target.itemId,
                    channel = launch.target.channel,
                    markSeen = launch.target.markSeen,
                )
            }
            val themePreset by remember(viewModel) {
                viewModel.uiState.map { it.themePreset }.distinctUntilChanged()
            }.collectAsState(initial = initialPreset)
            val isLightTheme = themePreset.isLight
            val themeBackground = presetBackgroundColor(themePreset)

            LaunchedEffect(themePreset) {
                applyWindowBackground(themePreset)
                applySplashTheme(themePreset.isLight)
            }

            LaunchedEffect(isLightTheme) {
                applySystemBarStyle(isLightTheme = isLightTheme)
            }

            var revealed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { revealed = true }
            val contentAlpha by animateFloatAsState(
                targetValue = if (revealed) 1f else 0f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                label = "androidLaunchAlpha",
            )
            val contentScale by animateFloatAsState(
                targetValue = if (revealed) 1f else 0.985f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "androidLaunchScale",
            )

            Box(modifier = Modifier.fillMaxSize().background(themeBackground)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = contentAlpha
                            scaleX = contentScale
                            scaleY = contentScale
                        },
                ) {
                    key(container) {
                        App(
                            container = container,
                            viewModelOverride = viewModel,
                            onEnterDemoMode = if (BuildConfig.DEBUG && DemoModeSupport.isAvailable) {
                                { isDemoMode = true }
                            } else {
                                null
                            },
                            onExitDemoMode = if (BuildConfig.DEBUG && DemoModeSupport.isAvailable) {
                                { isDemoMode = false }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }

    private fun applyWindowBackground(preset: ThemePreset) {
        window.setBackgroundDrawable(ColorDrawable(presetBackgroundColor(preset).toArgb()))
    }

    private fun applySplashTheme(isLight: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching {
                splashScreen.setSplashScreenTheme(
                    if (isLight) R.style.Theme_PolslHub_Splash_Light else R.style.Theme_PolslHub_Splash_Dark,
                )
            }
        }
    }

    private fun applySystemBarStyle(isLightTheme: Boolean) {
        val barStyle = if (isLightTheme) {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        } else {
            SystemBarStyle.dark(Color.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle,
        )
    }

    private fun configureSmoothSplashExit() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                splashScreen.setOnExitAnimationListener { splashView ->
                    val fadeOut = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f)
                    val iconView = splashView.iconView
                    val set = AnimatorSet().apply {
                        duration = 280L
                        interpolator = DecelerateInterpolator(1.6f)
                        if (iconView != null) {
                            val scaleX = ObjectAnimator.ofFloat(iconView, View.SCALE_X, 1f, 1.12f)
                            val scaleY = ObjectAnimator.ofFloat(iconView, View.SCALE_Y, 1f, 1.12f)
                            playTogether(fadeOut, scaleX, scaleY)
                        } else {
                            play(fadeOut)
                        }
                        addListener(
                            object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    runCatching { splashView.remove() }
                                }
                            },
                        )
                    }
                    set.start()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        AndroidOAuthCallbackBus.handleRedirectUri(intent?.data)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        val target = NotificationTargetMapper.fromExtras(
            destinationName = intent.getStringExtra(NotificationTargetMapper.EXTRA_DESTINATION),
            channelName = intent.getStringExtra(NotificationTargetMapper.EXTRA_CHANNEL),
            itemId = intent.getStringExtra(NotificationTargetMapper.EXTRA_ITEM_ID),
            markSeen = intent.getBooleanExtra(NotificationTargetMapper.EXTRA_MARK_SEEN, true),
        ) ?: return
        intent.removeExtra(NotificationTargetMapper.EXTRA_DESTINATION)
        intent.removeExtra(NotificationTargetMapper.EXTRA_CHANNEL)
        intent.removeExtra(NotificationTargetMapper.EXTRA_ITEM_ID)
        intent.removeExtra(NotificationTargetMapper.EXTRA_MARK_SEEN)
        pendingNotificationLaunch = PendingNotificationLaunch(++nextNotificationLaunchId, target)
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
