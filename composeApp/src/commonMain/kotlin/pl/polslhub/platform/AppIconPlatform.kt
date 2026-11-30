package pl.polslhub.platform

/**
 * Selectable launcher / window icon. Colours are shared by the Settings previews, the Android
 * adaptive icon resources (keep `res/drawable/ic_launcher_*_<id>.xml` in sync) and the desktop
 * window/tray renderer.
 */
enum class AppIconVariant(
    val id: String,
    val label: String,
    val background: Long,
    val gear: Long,
    val pivot: Long,
) {
    DEFAULT("default", "Domyślna", 0xFF114484, 0xFFFFFFFF, 0xFFF59E0B),
    DARK("dark", "Ciemna", 0xFF0B0F1A, 0xFFE2E8F0, 0xFF60A5FA),
    MINIMAL("minimal", "Minimalna", 0xFFF1F5F9, 0xFF114484, 0xFFF59E0B),
    EMERALD("emerald", "Szmaragd", 0xFF0C2923, 0xFFECFDF5, 0xFF34D399),
    AMETHYST("amethyst", "Ametyst", 0xFF1D1138, 0xFFF5F3FF, 0xFFA78BFA),
    PEACH("peach", "Brzoskwinia", 0xFFEA580C, 0xFFFFFBF7, 0xFFFDE047),
    ;

    companion object {
        fun fromId(id: String?): AppIconVariant = entries.firstOrNull { it.id == id } ?: DEFAULT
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
