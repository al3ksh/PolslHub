package pl.polslhub.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches the launcher icon through `<activity-alias>` entries declared in the manifest
 * (one per [AppIconVariant]); exactly one alias is enabled at a time.
 */
actual object AppIconPlatform {
    private const val ALIAS_PACKAGE = "pl.polslhub.icon"

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    actual val isSupported: Boolean get() = appContext != null

    private fun aliasName(v: AppIconVariant) = "Icon" + v.id.replaceFirstChar { it.uppercase() }

    private fun component(ctx: Context, v: AppIconVariant) =
        ComponentName(ctx.packageName, "$ALIAS_PACKAGE.${aliasName(v)}")

    actual fun current(): AppIconVariant {
        val ctx = appContext ?: return AppIconVariant.DEFAULT
        val pm = ctx.packageManager
        return AppIconVariant.entries.firstOrNull { v ->
            when (runCatching { pm.getComponentEnabledSetting(component(ctx, v)) }.getOrNull()) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> v == AppIconVariant.DEFAULT
                else -> false
            }
        } ?: AppIconVariant.DEFAULT
    }

    actual fun apply(variant: AppIconVariant): Boolean {
        val ctx = appContext ?: return false
        val pm = ctx.packageManager
        return runCatching {
            // Enable the new alias first so there is never a moment without a launcher entry.
            pm.setComponentEnabledSetting(
                component(ctx, variant),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            AppIconVariant.entries.filter { it != variant }.forEach { other ->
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
