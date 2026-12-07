package com.bosguega.wallpaperer.wallpaper

import android.content.Context
import android.graphics.Color

internal object ThunderstormSettings {
    private const val PREFS = "thunderstorm_preferences"
    private const val KEY_PALETTE = "palette"
    private const val KEY_SPEED = "speed"
    private const val KEY_INTENSITY = "intensity"

    data class Palette(val label: String, val low: Int, val mid: Int, val high: Int)

    val PALETTES = listOf(
        Palette("Azul elétrico", Color.rgb(35, 105, 210), Color.rgb(75, 175, 255), Color.rgb(225, 245, 255)),
        Palette("Tempestade violeta", Color.rgb(85, 55, 190), Color.rgb(145, 115, 255), Color.rgb(245, 235, 255)),
        Palette("Descarga branca", Color.rgb(80, 135, 185), Color.rgb(170, 215, 255), Color.rgb(255, 255, 255))
    )

    fun paletteIndex(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_PALETTE, 0).coerceIn(PALETTES.indices)
    fun speedProgress(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_SPEED, 42).coerceIn(0, 100)
    fun intensityProgress(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(KEY_INTENSITY, 68).coerceIn(0, 100)
    fun savePalette(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_PALETTE, value.coerceIn(PALETTES.indices)).apply()
    fun saveSpeed(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_SPEED, value.coerceIn(0, 100)).apply()
    fun saveIntensity(context: Context, value: Int) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putInt(KEY_INTENSITY, value.coerceIn(0, 100)).apply()
    fun reset(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    fun speedMultiplier(context: Context) = 0.55f + speedProgress(context) / 100f * 1.25f
    fun intensityMultiplier(context: Context) = 0.45f + intensityProgress(context) / 100f * 1.15f
}
