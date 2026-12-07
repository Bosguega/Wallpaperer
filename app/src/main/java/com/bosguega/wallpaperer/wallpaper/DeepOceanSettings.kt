package com.bosguega.wallpaperer.wallpaper

import android.content.Context
import android.graphics.Color

internal object DeepOceanSettings {
    private const val PREFS = "deep_ocean_preferences"
    private const val KEY_PALETTE = "palette"
    private const val KEY_SPEED = "speed"
    private const val KEY_INTENSITY = "intensity"

    data class Palette(val label: String, val low: Int, val mid: Int, val high: Int)

    val PALETTES = listOf(
        Palette("Abismo azul", Color.rgb(3, 35, 72), Color.rgb(18, 145, 205), Color.rgb(130, 235, 255)),
        Palette("Bioluminescência", Color.rgb(0, 65, 75), Color.rgb(0, 190, 180), Color.rgb(130, 255, 220)),
        Palette("Maré violeta", Color.rgb(35, 25, 85), Color.rgb(95, 90, 210), Color.rgb(190, 165, 255))
    )

    fun paletteIndex(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_PALETTE, 0).coerceIn(PALETTES.indices)
    fun speedProgress(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_SPEED, 28).coerceIn(0, 100)
    fun intensityProgress(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_INTENSITY, 55).coerceIn(0, 100)
    fun savePalette(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_PALETTE, value.coerceIn(PALETTES.indices)).apply()
    fun saveSpeed(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_SPEED, value.coerceIn(0, 100)).apply()
    fun saveIntensity(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_INTENSITY, value.coerceIn(0, 100)).apply()
    fun reset(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    fun speedMultiplier(context: Context) = 0.2f + speedProgress(context) / 100f * 1.15f
    fun intensityMultiplier(context: Context) = 0.5f + intensityProgress(context) / 100f * 1.0f
}
