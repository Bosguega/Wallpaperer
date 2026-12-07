package com.bosguega.wallpaperer.wallpaper

import android.content.Context
import android.graphics.Color

internal object NeonFluidSettings {
    private const val PREFS = "neon_fluid_preferences"
    private const val KEY_PALETTE = "palette"
    private const val KEY_SPEED = "speed"
    private const val KEY_INTENSITY = "intensity"

    data class Palette(
        val label: String,
        val primary: Int,
        val secondary: Int,
        val accent: Int
    )

    val PALETTES = listOf(
        Palette("Oceano", Color.rgb(91, 75, 255), Color.rgb(18, 184, 232), Color.rgb(255, 48, 190)),
        Palette("Aurora", Color.rgb(12, 112, 100), Color.rgb(36, 214, 160), Color.rgb(145, 255, 190)),
        Palette("Pôr do sol", Color.rgb(170, 55, 100), Color.rgb(255, 138, 61), Color.rgb(255, 63, 145)),
        Palette("Violeta", Color.rgb(100, 45, 160), Color.rgb(168, 85, 247), Color.rgb(236, 72, 153))
    )

    fun paletteIndex(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_PALETTE, 0).coerceIn(PALETTES.indices)

    fun speedProgress(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_SPEED, 38).coerceIn(0, 100)

    fun intensityProgress(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_INTENSITY, 50).coerceIn(0, 100)

    fun savePalette(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_PALETTE, value.coerceIn(PALETTES.indices)).apply()
    }

    fun saveSpeed(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_SPEED, value.coerceIn(0, 100)).apply()
    }

    fun saveIntensity(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_INTENSITY, value.coerceIn(0, 100)).apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun speedMultiplier(context: Context): Float =
        0.4f + speedProgress(context) / 100f * 1.6f

    fun intensityMultiplier(context: Context): Float =
        0.55f + intensityProgress(context) / 100f * 0.9f
}
