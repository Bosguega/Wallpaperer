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
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.bosguega.wallpaperer.wallpaper.NeonFluidSettings
import com.bosguega.wallpaperer.wallpaper.NeonFluidWallpaperService

class NeonFluidSettingsActivity : Activity() {
    private val pageColor = Color.rgb(8, 10, 24)
    private val mutedColor = Color.rgb(164, 172, 198)
    private lateinit var paletteButtons: List<Button>
    private lateinit var speedValue: TextView
    private lateinit var intensityValue: TextView
    private lateinit var speedSeek: SeekBar
    private lateinit var intensitySeek: SeekBar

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
            text = "PERSONALIZAR"
            textSize = 12f
            letterSpacing = .2f
            setTextColor(Color.rgb(105, 211, 255))
            setTypeface(typeface, Typeface.BOLD)
        })
        content.addView(TextView(this).apply {
            text = "Neon Fluid"
            textSize = 28f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        }, margin(top = 8))
        content.addView(TextView(this).apply {
            text = "Ajuste as cores e o movimento do seu papel de parede."
            textSize = 14f
            setTextColor(mutedColor)
        }, margin(top = 6, bottom = 26))

        content.addView(sectionTitle("Paleta de cores"))
        content.addView(TextView(this).apply {
            text = "Escolha uma combinação"
            textSize = 13f
            setTextColor(mutedColor)
        }, margin(top = 5, bottom = 12))

        val paletteRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        paletteButtons = NeonFluidSettings.PALETTES.mapIndexed { index, palette ->
            Button(this).apply {
                text = palette.label
                isAllCaps = false
                textSize = 14f
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(Color.WHITE)
                setPadding(dp(16), 0, dp(16), 0)
                background = rounded(palette.accent, 14)
                setOnClickListener {
                    NeonFluidSettings.savePalette(this@NeonFluidSettingsActivity, index)
                    updatePaletteSelection(index)
                }
            }.also { button ->
                paletteRow.addView(button, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
                ).apply { bottomMargin = dp(8) })
            }
        }
        content.addView(paletteRow)
        updatePaletteSelection(NeonFluidSettings.paletteIndex(this))

        content.addView(sectionTitle("Velocidade"), margin(top = 20))
        speedValue = valueLabel()
        content.addView(speedValue, margin(top = 4))
        speedSeek = SeekBar(this).apply {
            max = 100
            progress = NeonFluidSettings.speedProgress(this@NeonFluidSettingsActivity)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    speedValue.text = speedDescription(progress)
                    if (fromUser) NeonFluidSettings.saveSpeed(this@NeonFluidSettingsActivity, progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        content.addView(speedSeek, margin(top = 2))

        content.addView(sectionTitle("Intensidade"), margin(top = 18))
        intensityValue = valueLabel()
        content.addView(intensityValue, margin(top = 4))
        intensitySeek = SeekBar(this).apply {
            max = 100
            progress = NeonFluidSettings.intensityProgress(this@NeonFluidSettingsActivity)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    intensityValue.text = intensityDescription(progress)
                    if (fromUser) NeonFluidSettings.saveIntensity(this@NeonFluidSettingsActivity, progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        content.addView(intensitySeek, margin(top = 2))
        speedValue.text = speedDescription(speedSeek.progress)
        intensityValue.text = intensityDescription(intensitySeek.progress)

        content.addView(Button(this).apply {
            text = "Pré-visualizar e aplicar"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(91, 78, 232), 14)
            setOnClickListener { openWallpaperPreview() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
            topMargin = dp(28)
        })
        content.addView(Button(this).apply {
            text = "Restaurar padrão"
            isAllCaps = false
            textSize = 14f
            setTextColor(mutedColor)
            background = rounded(Color.rgb(29, 34, 58), 14)
            setOnClickListener {
                NeonFluidSettings.reset(this@NeonFluidSettingsActivity)
                buildScreen()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(10)
        })

        setContentView(android.widget.ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        })
    }

    private fun updatePaletteSelection(selected: Int) {
        paletteButtons.forEachIndexed { index, button ->
            button.alpha = if (index == selected) 1f else .55f
            button.text = (if (index == selected) "✓  " else "     ") +
                NeonFluidSettings.PALETTES[index].label
        }
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 17f
        setTextColor(Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
    }

    private fun valueLabel() = TextView(this).apply {
        textSize = 13f
        setTextColor(mutedColor)
    }

    private fun speedDescription(progress: Int): String = when {
        progress < 25 -> "Lenta"
        progress < 65 -> " equilibrada".trim()
        else -> "Rápida"
    }

    private fun intensityDescription(progress: Int): String = when {
        progress < 30 -> "Suave"
        progress < 70 -> "Equilibrada"
        else -> "Intensa"
    }

    private fun openWallpaperPreview() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@NeonFluidSettingsActivity, NeonFluidWallpaperService::class.java)
            )
        }
        startActivity(intent)
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun margin(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
