package pl.polslhub.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches the launcher icon through `<activity-alias>` entries declared in the manifest.
 * Retired aliases remain declared (pointing at a kept icon) and are migrated on startup so
 * existing users never lose their launcher entry.
 */
actual object AppIconPlatform {
    private const val ALIAS_PACKAGE = "pl.polslhub.icon"

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    actual val isSupported: Boolean get() = appContext != null

    private fun component(ctx: Context, aliasName: String) =
        ComponentName(ctx.packageName, "$ALIAS_PACKAGE.$aliasName")

    /** Moves a user from any explicitly enabled retired alias to its matching live alias. */
    fun migrateRetiredAliasIfNeeded() {
        val ctx = appContext ?: return
        val pm = ctx.packageManager
        val retiredAlias = AppIconVariant.retiredAliasTargets.keys.firstOrNull { name ->
            runCatching { pm.getComponentEnabledSetting(component(ctx, name)) }.getOrNull() ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: return
        apply(AppIconVariant.migrateEnabledAlias(retiredAlias))
    }

    actual fun current(): AppIconVariant {
        val ctx = appContext ?: return AppIconVariant.DEFAULT
        val pm = ctx.packageManager
        val explicitlyEnabled = AppIconVariant.allAliasNames.firstOrNull { name ->
            runCatching { pm.getComponentEnabledSetting(component(ctx, name)) }.getOrNull() ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        return if (explicitlyEnabled != null) {
            AppIconVariant.migrateEnabledAlias(explicitlyEnabled)
        } else {
            AppIconVariant.DEFAULT
        }
    }

    actual fun apply(variant: AppIconVariant): Boolean {
        val ctx = appContext ?: return false
        val pm = ctx.packageManager
        val targetAlias = AppIconVariant.aliasNameFor(variant)
        return runCatching {
            // Enable the new alias first so there is never a moment without a launcher entry.
            pm.setComponentEnabledSetting(
                component(ctx, targetAlias),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            AppIconVariant.allAliasNames.filter { it != targetAlias }.forEach { other ->
                pm.setComponentEnabledSetting(
                    component(ctx, other),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            true
        }.getOrDefault(false)
    }
}
