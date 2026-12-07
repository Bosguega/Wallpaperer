package com.bosguega.wallpaperer.wallpaper

import android.content.Context
import android.graphics.Color

internal object AuroraSettings {
    private const val PREFS = "aurora_preferences"
    private const val KEY_PALETTE = "palette"
    private const val KEY_SPEED = "speed"
    private const val KEY_INTENSITY = "intensity"

    data class Palette(val label: String, val low: Int, val mid: Int, val high: Int)

    val PALETTES = listOf(
        Palette("Aurora clássica", Color.rgb(12, 65, 70), Color.rgb(28, 205, 145), Color.rgb(150, 255, 205)),
        Palette("Ártica", Color.rgb(15, 55, 105), Color.rgb(55, 165, 235), Color.rgb(170, 225, 255)),
        Palette("Cósmica", Color.rgb(55, 30, 105), Color.rgb(145, 75, 210), Color.rgb(245, 150, 225))
    )

    fun paletteIndex(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_PALETTE, 0).coerceIn(PALETTES.indices)
    fun speedProgress(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_SPEED, 35).coerceIn(0, 100)
    fun intensityProgress(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_INTENSITY, 55).coerceIn(0, 100)

    fun savePalette(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_PALETTE, value.coerceIn(PALETTES.indices)).apply()
    fun saveSpeed(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_SPEED, value.coerceIn(0, 100)).apply()
    fun saveIntensity(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_INTENSITY, value.coerceIn(0, 100)).apply()
    fun reset(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    fun speedMultiplier(context: Context) = 0.25f + speedProgress(context) / 100f * 1.25f
    fun intensityMultiplier(context: Context) = 0.55f + intensityProgress(context) / 100f * 0.9f
}
