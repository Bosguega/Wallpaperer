package com.bosguega.wallpaperer

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.bosguega.wallpaperer.wallpaper.NeonFluidWallpaperService

class MainActivity : Activity() {
    private val pageColor = Color.rgb(8, 10, 24)
    private val mutedColor = Color.rgb(164, 172, 198)
    private var galleryContent: View? = null
    private var neonPreviewView: NeonPreviewView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = pageColor
        window.navigationBarColor = pageColor

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(28))
            setBackgroundColor(pageColor)
        }

        content.addView(TextView(this).apply {
            text = "WALLPAPERER"
            textSize = 12f
            letterSpacing = 0.22f
            setTextColor(Color.rgb(105, 211, 255))
            setTypeface(typeface, Typeface.BOLD)
        })

        content.addView(TextView(this).apply {
            text = "Dê vida à sua tela."
            textSize = 29f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        }, margin(top = 8))

        content.addView(TextView(this).apply {
            text = "Papéis de parede animados, criados para transformar seu celular."
            textSize = 15f
            setTextColor(mutedColor)
            setLineSpacing(dp(3).toFloat(), 1f)
        }, margin(top = 8, bottom = 25))

        val section = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        section.addView(TextView(this).apply {
            text = "Sua coleção"
            textSize = 19f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })
        section.addView(TextView(this).apply {
            text = "1 disponível"
            textSize = 12f
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(29, 34, 58), 50)
            setPadding(dp(11), dp(6), dp(11), dp(6))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(12)
        })
        content.addView(section)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.rgb(19, 23, 43), 22)
            clipToOutline = true
        }
        val preview = NeonPreviewView(this)
        neonPreviewView = preview
        card.addView(preview, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(190)
        ))
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        details.addView(TextView(this).apply {
            text = "Neon Fluid"
            textSize = 21f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })
        details.addView(TextView(this).apply {
            text = "Cores em movimento. Um visual abstrato que nunca se repete."
            textSize = 14f
            setTextColor(mutedColor)
            setLineSpacing(dp(2).toFloat(), 1f)
        }, margin(top = 6))
        val customizeButton = Button(this).apply {
            text = "Personalizar"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.rgb(105, 211, 255))
            background = rounded(Color.rgb(29, 34, 58), 14)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener {
                startActivity(Intent(this@MainActivity, NeonFluidSettingsActivity::class.java))
            }
        }
        details.addView(customizeButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
        ).apply { topMargin = dp(17) })

        val applyButton = Button(this).apply {
            text = "Pré-visualizar e aplicar"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(91, 78, 232), 14)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener { openWallpaperPreview() }
        }
        details.addView(applyButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(10) })
        card.addView(details)
        content.addView(card, margin(top = 14))

        content.addView(TextView(this).apply {
            text = "Mais wallpapers estão a caminho ✨"
            textSize = 13f
            setTextColor(Color.rgb(125, 133, 161))
            gravity = Gravity.CENTER
        }, margin(top = 24))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
        galleryContent = scroll
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        // Repaint the gallery after returning from Android's external wallpaper preview.
        galleryContent?.invalidate()
        neonPreviewView?.apply {
            alpha = 1f
            invalidate()
        }
    }

    private fun openWallpaperPreview() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@MainActivity, NeonFluidWallpaperService::class.java)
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

    private class NeonPreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawColor(Color.rgb(8, 12, 34))
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(0f, 0f, w, h,
                intArrayOf(Color.rgb(0, 105, 210), Color.rgb(67, 25, 150), Color.rgb(190, 25, 135)),
                null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            val colors = intArrayOf(
                Color.rgb(0, 238, 255), Color.rgb(83, 75, 255),
                Color.rgb(255, 48, 190), Color.rgb(255, 166, 45)
            )
            for (i in 0..3) {
                val path = Path().apply {
                    moveTo(-w * .08f, h * (.22f + i * .17f))
                    cubicTo(w * .22f, h * (.02f + i * .18f), w * .28f, h * (.72f + i * .04f), w * .56f, h * (.45f + i * .12f))
                    cubicTo(w * .78f, h * (.22f + i * .08f), w * .78f, h * (.9f - i * .12f), w * 1.08f, h * (.48f + i * .11f))
                }
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(3).toFloat()
                paint.strokeCap = Paint.Cap.ROUND
                paint.shader = LinearGradient(0f, 0f, w, h, colors[i], colors[(i + 1) % colors.size], Shader.TileMode.CLAMP)
                canvas.drawPath(path, paint)
                paint.shader = null
            }
        }

        private fun dp(value: Int) = (value * resources.displayMetrics.density)
    }
}
