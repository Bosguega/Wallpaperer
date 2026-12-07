package com.bosguega.wallpaperer

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.bosguega.wallpaperer.wallpaper.DeepOceanSettings
import com.bosguega.wallpaperer.wallpaper.DeepOceanWallpaperService

class DeepOceanSettingsActivity : Activity() {
    private val pageColor = Color.rgb(3, 12, 28)
    private val mutedColor = Color.rgb(150, 185, 205)
    private lateinit var paletteButtons: List<Button>
    private lateinit var speedValue: TextView
    private lateinit var intensityValue: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = pageColor
        window.navigationBarColor = pageColor
        buildScreen()
    }

    private fun buildScreen() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(28))
            setBackgroundColor(pageColor)
        }
        content.addView(TextView(this).apply {
            text = "PERSONALIZAR"; textSize = 12f; letterSpacing = .2f
            setTextColor(Color.rgb(90, 215, 245)); setTypeface(typeface, Typeface.BOLD)
        })
        content.addView(TextView(this).apply {
            text = "Deep Ocean"; textSize = 28f; setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        }, margin(top = 8))
        content.addView(TextView(this).apply {
            text = "Ajuste as luzes e o movimento do oceano."
            textSize = 14f; setTextColor(mutedColor)
        }, margin(top = 6, bottom = 24))
        content.addView(sectionTitle("Paleta de cores"))
        content.addView(TextView(this).apply {
            text = "Escolha a atmosfera do fundo do mar"; textSize = 13f; setTextColor(mutedColor)
        }, margin(top = 5, bottom = 12))

        val paletteRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        paletteButtons = DeepOceanSettings.PALETTES.mapIndexed { index, palette ->
            Button(this).apply {
                text = palette.label; isAllCaps = false; textSize = 14f
                gravity = Gravity.CENTER_VERTICAL; setTextColor(Color.WHITE)
                setPadding(dp(16), 0, dp(16), 0); background = rounded(palette.mid, 14)
                setOnClickListener {
                    DeepOceanSettings.savePalette(this@DeepOceanSettingsActivity, index)
                    updatePaletteSelection(index)
                }
            }.also { paletteRow.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { bottomMargin = dp(8) }) }
        }
        content.addView(paletteRow)
        updatePaletteSelection(DeepOceanSettings.paletteIndex(this))

        content.addView(sectionTitle("Velocidade"), margin(top = 18))
        speedValue = valueLabel()
        content.addView(speedValue, margin(top = 4))
        val speedSeek = SeekBar(this).apply {
            max = 100; progress = DeepOceanSettings.speedProgress(this@DeepOceanSettingsActivity)
            setOnSeekBarChangeListener(listener { value ->
                speedValue.text = speedDescription(value)
                DeepOceanSettings.saveSpeed(this@DeepOceanSettingsActivity, value)
            })
        }
        content.addView(speedSeek, margin(top = 2))

        content.addView(sectionTitle("Intensidade"), margin(top = 18))
        intensityValue = valueLabel()
        content.addView(intensityValue, margin(top = 4))
        val intensitySeek = SeekBar(this).apply {
            max = 100; progress = DeepOceanSettings.intensityProgress(this@DeepOceanSettingsActivity)
            setOnSeekBarChangeListener(listener { value ->
                intensityValue.text = intensityDescription(value)
                DeepOceanSettings.saveIntensity(this@DeepOceanSettingsActivity, value)
            })
        }
        content.addView(intensitySeek, margin(top = 2))
        speedValue.text = speedDescription(speedSeek.progress)
        intensityValue.text = intensityDescription(intensitySeek.progress)

        content.addView(Button(this).apply {
            text = "Pré-visualizar e aplicar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.WHITE); background = rounded(Color.rgb(15, 125, 165), 14)
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@DeepOceanSettingsActivity, DeepOceanWallpaperService::class.java))
                }
                startActivity(intent)
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(28) })
        content.addView(Button(this).apply {
            text = "Restaurar padrão"; isAllCaps = false; textSize = 14f
            setTextColor(mutedColor); background = rounded(Color.rgb(18, 42, 61), 14)
            setOnClickListener {
                DeepOceanSettings.reset(this@DeepOceanSettingsActivity)
                buildScreen()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { topMargin = dp(10) })

        setContentView(android.widget.ScrollView(this).apply { isFillViewport = true; addView(content) })
    }

    private fun listener(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChange(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
    }
    private fun updatePaletteSelection(selected: Int) {
        paletteButtons.forEachIndexed { index, button ->
            button.alpha = if (index == selected) 1f else .55f
            button.text = (if (index == selected) "✓  " else "     ") + DeepOceanSettings.PALETTES[index].label
        }
    }
    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value; textSize = 17f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
    }
    private fun valueLabel() = TextView(this).apply { textSize = 13f; setTextColor(mutedColor) }
    private fun speedDescription(value: Int) = when {
        value < 25 -> "Muito lenta"
        value < 65 -> "Suave"
        else -> "Rápida"
    }
    private fun intensityDescription(value: Int) = when {
        value < 30 -> "Discreta"
        value < 70 -> "Equilibrada"
        else -> "Brilhante"
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun margin(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top); bottomMargin = dp(bottom)
        }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
