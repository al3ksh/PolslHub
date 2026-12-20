package pl.polslhub

import android.app.Application
import kotlinx.coroutines.runBlocking
import pl.polslhub.app.AppContainer
import pl.polslhub.db.AndroidDatabaseDriverFactory
import pl.polslhub.demo.DemoDataSeeder
import pl.polslhub.demo.DemoModeSession
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.demo.DemoPlatformBridge
import pl.polslhub.demo.InMemorySecretStore
import pl.polslhub.demo.createDemoHttpClient
import pl.polslhub.platform.AndroidOAuthCallbackProvider
import pl.polslhub.platform.AndroidPlatformBridge
import pl.polslhub.platform.AndroidSecretStore
import pl.polslhub.widget.NextLessonsWidget
import pl.polslhub.widget.refreshNextLessonsWidget

class PolslHubApp : Application() {

    private val platformBridge: AndroidPlatformBridge by lazy { AndroidPlatformBridge(this) }

    val container: AppContainer by lazy {
        val bridge = platformBridge
        AppContainer(
            driverFactory = AndroidDatabaseDriverFactory(this),
            secretStore = AndroidSecretStore(this),
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = AndroidOAuthCallbackProvider(this),
            onAfterSync = {
                if (!DemoModeSession.isDemoActive) refreshNextLessonsWidget(this@PolslHubApp)
            },
            onThemeChanged = {
                if (!DemoModeSession.isDemoActive) NextLessonsWidget.requestUpdate(this@PolslHubApp)
            },
        )
    }

    /** Debug-only factory for an isolated demo [AppContainer] (never touches real DB or secrets). */
    fun createDemoContainer(): AppContainer {
        check(DemoModeSupport.isAvailable) { "Demo mode is disabled in release builds" }
        val demoBridge = DemoPlatformBridge(platformBridge)
        val demoSecrets = InMemorySecretStore()
        runBlocking { DemoDataSeeder.seedCredentials(demoSecrets) }
        return AppContainer(
            driverFactory = AndroidDatabaseDriverFactory(this, dbName = "polslhub-demo.db"),
            secretStore = demoSecrets,
            platformBridge = demoBridge,
            fileSaver = demoBridge,
            oauthCallbackProvider = AndroidOAuthCallbackProvider(this),
            customHttpClient = createDemoHttpClient(),
            isDemoMode = true,
        ).also { demoContainer ->
            DemoDataSeeder.seedDatabase(demoContainer.database)
            demoContainer.notificationHistory.reload()
        }
    }

    override fun onCreate() {
        super.onCreate()
        pl.polslhub.platform.AppIconPlatform.init(this)
        AndroidPlatformBridge.ensureNotificationChannels(this)
        container.scheduleConfiguredBackgroundSync()
    }
}
