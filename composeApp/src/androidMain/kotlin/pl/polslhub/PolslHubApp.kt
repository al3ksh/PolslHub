package pl.polslhub

import android.app.Application
import pl.polslhub.app.AppContainer
import pl.polslhub.db.AndroidDatabaseDriverFactory
import pl.polslhub.platform.AndroidOAuthCallbackProvider
import pl.polslhub.platform.AndroidPlatformBridge
import pl.polslhub.platform.AndroidSecretStore
import pl.polslhub.widget.NextLessonsWidget
import pl.polslhub.widget.refreshNextLessonsWidget

class PolslHubApp : Application() {

    val container: AppContainer by lazy {
        val bridge = AndroidPlatformBridge(this)
        AppContainer(
            driverFactory = AndroidDatabaseDriverFactory(this),
            secretStore = AndroidSecretStore(this),
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = AndroidOAuthCallbackProvider(this),
            onAfterSync = { refreshNextLessonsWidget(this@PolslHubApp) },
            onThemeChanged = { NextLessonsWidget.requestUpdate(this@PolslHubApp) },
        )
    }

    override fun onCreate() {
        super.onCreate()
        pl.polslhub.platform.AppIconPlatform.init(this)
        AndroidPlatformBridge.ensureNotificationChannels(this)
        container.scheduleConfiguredBackgroundSync()
    }
}
