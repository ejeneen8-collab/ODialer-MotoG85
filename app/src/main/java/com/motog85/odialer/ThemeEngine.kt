package com.motog85.odialer

import android.content.Context

data class ODialerPalette(
    val name: String,
    val primary: Long,
    val background: Long,
    val text: Long
)

object ODialerThemes {
    val palettes = listOf(
        ODialerPalette("Ocean Blue", 0xFF1677E8, 0xFFF5F8FF, 0xFF14243A),
        ODialerPalette("Emerald", 0xFF009B72, 0xFFF2FBF7, 0xFF12352B),
        ODialerPalette("Royal Purple", 0xFF7651D5, 0xFFF7F4FF, 0xFF2B2048),
        ODialerPalette("Sunset", 0xFFE46B38, 0xFFFFF7F1, 0xFF40251B),
        ODialerPalette("Rose", 0xFFD84F7B, 0xFFFFF5F8, 0xFF3E202B),
        ODialerPalette("Dark", 0xFF36C98F, 0xFF121820, 0xFFF1F5F9),
        ODialerPalette("AMOLED Black", 0xFF36C98F, 0xFF000000, 0xFFFFFFFF)
    )

    private const val PREFS = "odialer_customization"
    private const val KEY_THEME = "theme"
    private const val KEY_WALLPAPER = "wallpaper_uri"

    fun getSelectedTheme(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME, "Emerald") ?: "Emerald"

    fun saveTheme(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME, name).apply()
    }

    fun getWallpaper(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_WALLPAPER, null)

    fun clearWallpaper(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_WALLPAPER).apply()
    }

    fun saveWallpaper(context: Context, uri: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_WALLPAPER, uri).apply()
    }
}
