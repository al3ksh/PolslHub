package pl.polslhub.platform

/**
 * Selectable launcher / window icon. Colours are shared by the Settings previews, the Android
 * adaptive icon resources (keep `res/drawable/ic_launcher_*_<id>.xml` in sync) and the desktop
 * window/tray renderer.
 *
 * When [pivot] is null the variant is strictly monochrome (no wedge, no centre dot).
 */
enum class AppIconVariant(
    val id: String,
    val label: String,
    val background: Long,
    val gear: Long,
    val pivot: Long?,
) {
    DEFAULT("default", "Czarna", 0xFF0B0C10, 0xFFFFFFFF, pivot = null),
    WHITE("white", "Biała", 0xFFFFFFFF, 0xFF0B0C10, pivot = null),
    CLASSIC("classic", "Klasyczna", 0xFF114484, 0xFFFFFFFF, pivot = 0xFFF59E0B),
    DARK("dark", "Ciemna", 0xFF0B0F1A, 0xFFE2E8F0, pivot = 0xFF60A5FA),
    ;

    val isMonochrome: Boolean get() = pivot == null

    companion object {
        /** Maps Android live [AppIconVariant] values to their manifest `<activity-alias>` simple names. */
        val liveAliasNames: Map<AppIconVariant, String> = mapOf(
            DEFAULT to "IconDefault",
            WHITE to "IconWhite",
            CLASSIC to "IconClassic",
            DARK to "IconDark",
        )

        /**
         * Retired manifest aliases kept so existing launcher shortcuts never disappear.
         * Each maps to the live icon variant the user is migrated to on app start.
         */
        val retiredAliasTargets: Map<String, AppIconVariant> = mapOf(
            "IconMinimal" to WHITE,
            "IconEmerald" to DEFAULT,
            "IconAmethyst" to DEFAULT,
            "IconPeach" to DEFAULT,
        )

        val allAliasNames: List<String> =
            liveAliasNames.values.toList() + retiredAliasTargets.keys.toList()

        fun aliasNameFor(variant: AppIconVariant): String =
            liveAliasNames.getValue(variant)

        /** Maps any stored icon id (including retired, missing, or unknown ids) to a live variant. */
        fun fromId(id: String?): AppIconVariant = when (id?.trim()?.lowercase()) {
            "white", "minimal" -> WHITE
            "classic" -> CLASSIC
            "dark" -> DARK
            "default", "black", "emerald", "amethyst", "peach", null, "" -> DEFAULT
            else -> DEFAULT
        }

        /** Maps any enabled Android activity-alias simple name (live, retired, or unknown) to a live variant. */
        fun migrateEnabledAlias(aliasName: String?): AppIconVariant {
            val clean = aliasName?.trim()
            if (clean.isNullOrEmpty()) return DEFAULT
            retiredAliasTargets[clean]?.let { return it }
            return liveAliasNames.entries.firstOrNull { it.value == clean }?.key ?: DEFAULT
        }

        fun isRetiredAlias(aliasName: String?): Boolean =
            aliasName != null && aliasName in retiredAliasTargets
    }
}

/** Platform side of the "Ikona aplikacji" setting. Android: activity-alias switch; desktop: window + tray icon. */
expect object AppIconPlatform {
    /** False when the platform cannot switch the icon (then the Settings row is hidden). */
    val isSupported: Boolean

    /** Variant currently in effect. */
    fun current(): AppIconVariant

    /** Applies and persists [variant]. Returns false on failure. */
    fun apply(variant: AppIconVariant): Boolean
}
