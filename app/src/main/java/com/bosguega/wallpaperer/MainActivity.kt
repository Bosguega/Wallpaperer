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
import com.bosguega.wallpaperer.wallpaper.AuroraWallpaperService
import com.bosguega.wallpaperer.wallpaper.DeepOceanWallpaperService
import com.bosguega.wallpaperer.wallpaper.ThunderstormWallpaperService

class MainActivity : Activity() {
    private val pageColor = Color.rgb(8, 10, 24)
    private val mutedColor = Color.rgb(164, 172, 198)
    private var galleryContent: View? = null
    private var neonPreviewView: View? = null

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
            text = "WALLPAPERER"; textSize = 12f; letterSpacing = 0.22f
            setTextColor(Color.rgb(105, 211, 255)); setTypeface(typeface, Typeface.BOLD)
        })
        content.addView(TextView(this).apply {
            text = "Dê vida à sua tela."; textSize = 29f
            setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        }, margin(top = 8))
        content.addView(TextView(this).apply {
            text = "Papéis de parede animados, criados para transformar seu celular."
            textSize = 15f; setTextColor(mutedColor); setLineSpacing(dp(3).toFloat(), 1f)
        }, margin(top = 8, bottom = 25))

        val section = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        section.addView(TextView(this).apply {
            text = "Sua coleção"; textSize = 19f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        })
        section.addView(TextView(this).apply {
            text = "4 disponíveis"; textSize = 12f; setTextColor(mutedColor); gravity = Gravity.CENTER
            background = rounded(Color.rgb(29, 34, 58), 50); setPadding(dp(11), dp(6), dp(11), dp(6))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(12) })
        content.addView(section)

        val neonCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(19, 23, 43), 22); clipToOutline = true
        }
        val neonPreview = NeonPreviewView(this)
        neonPreviewView = neonPreview
        neonCard.addView(neonPreview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)))
        val neonDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        neonDetails.addView(TextView(this).apply {
            text = "Neon Fluid"; textSize = 21f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        })
        neonDetails.addView(TextView(this).apply {
            text = "Cores em movimento. Um visual abstrato que nunca se repete."
            textSize = 14f; setTextColor(mutedColor); setLineSpacing(dp(2).toFloat(), 1f)
        }, margin(top = 6))
        neonDetails.addView(Button(this).apply {
            text = "Personalizar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.rgb(105, 211, 255)); background = rounded(Color.rgb(29, 34, 58), 14)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener { startActivity(Intent(this@MainActivity, NeonFluidSettingsActivity::class.java)) }
        }, buttonLayout(48, 17))
        neonDetails.addView(Button(this).apply {
            text = "Pré-visualizar e aplicar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.WHITE); background = rounded(Color.rgb(91, 78, 232), 14)
            setPadding(dp(12), dp(5), dp(12), dp(5)); setOnClickListener { openWallpaperPreview(NeonFluidWallpaperService::class.java) }
        }, buttonLayout(52, 10))
        neonCard.addView(neonDetails)
        content.addView(neonCard, margin(top = 14))

        val auroraCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(19, 29, 43), 22); clipToOutline = true
        }
        auroraCard.addView(AuroraPreviewView(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)))
        val auroraDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        auroraDetails.addView(TextView(this).apply {
            text = "Aurora Boreal"; textSize = 21f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        })
        auroraDetails.addView(TextView(this).apply {
            text = "Cortinas de luz que dançam lentamente em um céu noturno."
            textSize = 14f; setTextColor(mutedColor); setLineSpacing(dp(2).toFloat(), 1f)
        }, margin(top = 6))
        auroraDetails.addView(Button(this).apply {
            text = "Personalizar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.rgb(130, 240, 200)); background = rounded(Color.rgb(25, 55, 57), 14)
            setOnClickListener { startActivity(Intent(this@MainActivity, AuroraSettingsActivity::class.java)) }
        }, buttonLayout(48, 17))
        auroraDetails.addView(Button(this).apply {
            text = "Pré-visualizar e aplicar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.WHITE); background = rounded(Color.rgb(24, 145, 125), 14)
            setOnClickListener { openWallpaperPreview(AuroraWallpaperService::class.java) }
        }, buttonLayout(52, 10))
        auroraCard.addView(auroraDetails)
        content.addView(auroraCard, margin(top = 16))

        val oceanCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(10, 25, 43), 22); clipToOutline = true
        }
        oceanCard.addView(DeepOceanPreviewView(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)))
        val oceanDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        oceanDetails.addView(TextView(this).apply {
            text = "Deep Ocean"; textSize = 21f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        })
        oceanDetails.addView(TextView(this).apply {
            text = "Um oceano profundo iluminado por águas-vivas bioluminescentes."
            textSize = 14f; setTextColor(mutedColor); setLineSpacing(dp(2).toFloat(), 1f)
        }, margin(top = 6))
        oceanDetails.addView(Button(this).apply {
            text = "Personalizar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.rgb(100, 220, 255)); background = rounded(Color.rgb(20, 52, 75), 14)
            setOnClickListener { startActivity(Intent(this@MainActivity, DeepOceanSettingsActivity::class.java)) }
        }, buttonLayout(48, 17))
        oceanDetails.addView(Button(this).apply {
            text = "Pré-visualizar e aplicar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.WHITE); background = rounded(Color.rgb(20, 112, 158), 14)
            setOnClickListener { openWallpaperPreview(DeepOceanWallpaperService::class.java) }
        }, buttonLayout(52, 10))
        oceanCard.addView(oceanDetails)
        content.addView(oceanCard, margin(top = 16))


        val thunderCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(8, 16, 32), 22); clipToOutline = true
        }
        thunderCard.addView(ThunderstormPreviewView(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)))
        val thunderDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        thunderDetails.addView(TextView(this).apply {
            text = "Thunderstorm"; textSize = 21f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        })
        thunderDetails.addView(TextView(this).apply {
            text = "Descargas elétricas que se ramificam e desaparecem na escuridão."
            textSize = 14f; setTextColor(mutedColor); setLineSpacing(dp(2).toFloat(), 1f)
        }, margin(top = 6))
        thunderDetails.addView(Button(this).apply {
            text = "Personalizar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.rgb(145, 205, 255)); background = rounded(Color.rgb(25, 48, 82), 14)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener { startActivity(Intent(this@MainActivity, ThunderstormSettingsActivity::class.java)) }
        }, buttonLayout(48, 17))
        thunderDetails.addView(Button(this).apply {
            text = "Pré-visualizar e aplicar"; isAllCaps = false; textSize = 15f
            setTextColor(Color.WHITE); background = rounded(Color.rgb(45, 105, 205), 14)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener { openWallpaperPreview(ThunderstormWallpaperService::class.java) }
        }, buttonLayout(52, 10))
        thunderCard.addView(thunderDetails)
        content.addView(thunderCard, margin(top = 16))

        content.addView(TextView(this).apply {
            text = "Mais wallpapers estão a caminho ✨"; textSize = 13f
            setTextColor(Color.rgb(125, 133, 161)); gravity = Gravity.CENTER
        }, margin(top = 24))

        val scroll = ScrollView(this).apply { isFillViewport = true; addView(content) }
        galleryContent = scroll
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        galleryContent?.invalidate()
        neonPreviewView?.apply { alpha = 1f; invalidate() }
    }

    private fun openWallpaperPreview(service: Class<*>) {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@MainActivity, service))
        }
        startActivity(intent)
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun margin(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top); bottomMargin = dp(bottom)
        }
    private fun buttonLayout(height: Int, top: Int) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(height)).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private class NeonPreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            canvas.drawColor(Color.rgb(8, 12, 34))
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(0f, 0f, w, h,
                intArrayOf(Color.rgb(0, 105, 210), Color.rgb(67, 25, 150), Color.rgb(190, 25, 135)), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null
            val colors = intArrayOf(Color.rgb(0, 238, 255), Color.rgb(83, 75, 255), Color.rgb(255, 48, 190), Color.rgb(255, 166, 45))
            for (i in 0..3) {
                val path = Path().apply {
                    moveTo(-w * .08f, h * (.22f + i * .17f))
                    cubicTo(w * .22f, h * (.02f + i * .18f), w * .28f, h * (.72f + i * .04f), w * .56f, h * (.45f + i * .12f))
                    cubicTo(w * .78f, h * (.22f + i * .08f), w * .78f, h * (.9f - i * .12f), w * 1.08f, h * (.48f + i * .11f))
                }
                paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(3).toFloat(); paint.strokeCap = Paint.Cap.ROUND
                paint.shader = LinearGradient(0f, 0f, w, h, colors[i], colors[(i + 1) % colors.size], Shader.TileMode.CLAMP)
                canvas.drawPath(path, paint); paint.shader = null
            }
        }
        private fun dp(value: Int) = value * resources.displayMetrics.density
    }



    private class ThunderstormPreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            canvas.drawColor(Color.rgb(3, 8, 19))
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(0f, 0f, 0f, h,
                intArrayOf(Color.rgb(5, 20, 42), Color.rgb(2, 8, 20)), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null
            val path = Path().apply {
                moveTo(-w * .04f, h * .48f)
                lineTo(w * .12f, h * .42f); lineTo(w * .23f, h * .54f)
                lineTo(w * .36f, h * .39f); lineTo(w * .48f, h * .46f)
                lineTo(w * .61f, h * .32f); lineTo(w * .73f, h * .43f)
                lineTo(w * .86f, h * .29f); lineTo(w * 1.04f, h * .37f)
            }
            paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
            paint.color = Color.argb(55, 65, 155, 255); paint.strokeWidth = dp(12).toFloat()
            canvas.drawPath(path, paint)
            paint.color = Color.argb(160, 85, 175, 255); paint.strokeWidth = dp(4).toFloat()
            canvas.drawPath(path, paint)
            paint.color = Color.rgb(225, 245, 255); paint.strokeWidth = dp(1.7f).toFloat()
            canvas.drawPath(path, paint)
            val branches = listOf(
                floatArrayOf(.23f,.54f,.17f,.26f,.10f,.16f),
                floatArrayOf(.36f,.39f,.40f,.18f,.48f,.09f),
                floatArrayOf(.48f,.46f,.53f,.68f,.60f,.79f),
                floatArrayOf(.61f,.32f,.66f,.15f,.73f,.08f),
                floatArrayOf(.73f,.43f,.78f,.62f,.86f,.73f),
                floatArrayOf(.86f,.29f,.91f,.14f,.98f,.10f)
            )
            branches.forEach { v ->
                val branch = Path().apply {
                    moveTo(w*v[0],h*v[1]); lineTo(w*v[2],h*v[3]); lineTo(w*v[4],h*v[5])
                }
                paint.color = Color.argb(100, 75, 160, 255); paint.strokeWidth = dp(2.2f).toFloat()
                canvas.drawPath(branch, paint)
                paint.color = Color.argb(220, 205, 235, 255); paint.strokeWidth = dp(1f).toFloat()
                canvas.drawPath(branch, paint)
            }
        }
        private fun dp(value: Float) = value * resources.displayMetrics.density
    }

    private class DeepOceanPreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            paint.shader = LinearGradient(0f, 0f, 0f, h,
                intArrayOf(Color.rgb(2, 10, 27), Color.rgb(3, 37, 62), Color.rgb(1, 13, 31)), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null
            for (i in 0..2) {
                val x = w * (0.24f + i * 0.27f)
                val y = h * (0.32f + (i % 2) * 0.22f)
                val scale = 0.72f + i * 0.13f
                paint.color = Color.argb(45, 45, 205, 245)
                canvas.drawOval(x - dp(24) * scale, y - dp(15) * scale, x + dp(24) * scale, y + dp(17) * scale, paint)
                paint.color = Color.rgb(80, 220, 255)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(2).toFloat()
                canvas.drawArc(x - dp(24) * scale, y - dp(15) * scale, x + dp(24) * scale, y + dp(20) * scale, 180f, 180f, false, paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1).toFloat(); paint.alpha = 180
                for (t in -1..2) {
                    val path = Path().apply {
                        moveTo(x + t * dp(9) * scale, y + dp(10) * scale)
                        cubicTo(x + (t - 1) * dp(12) * scale, y + dp(28) * scale,
                            x + (t + 2) * dp(8) * scale, y + dp(39) * scale,
                            x + (t + 1) * dp(10) * scale, y + dp(58) * scale)
                    }
                    canvas.drawPath(path, paint)
                }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            for (i in 0..22) {
                val x = (i * 67 % 101) / 101f * w
                val y = (i * 43 % 97) / 97f * h
                paint.color = Color.argb(100 + i % 5 * 25, 80, 205, 235)
                canvas.drawCircle(x, y, dp(1 + i % 2).toFloat(), paint)
            }
        }
        private fun dp(value: Int) = value * resources.displayMetrics.density
    }

    private class AuroraPreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            canvas.drawColor(Color.rgb(3, 12, 27))
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(0f, 0f, 0f, h,
                intArrayOf(Color.rgb(4, 18, 37), Color.rgb(8, 48, 58), Color.rgb(3, 12, 27)), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null
            val colors = intArrayOf(Color.rgb(20, 120, 100), Color.rgb(50, 220, 160), Color.rgb(130, 245, 195), Color.rgb(60, 145, 205))
            for (i in 0..3) {
                val path = Path().apply {
                    moveTo(-w * .1f, h * (.52f + i * .045f))
                    cubicTo(w * .22f, h * (.12f + i * .07f), w * .35f, h * (.82f - i * .04f), w * .58f, h * (.36f + i * .06f))
                    cubicTo(w * .78f, h * (.08f + i * .1f), w * .88f, h * (.7f - i * .06f), w * 1.1f, h * (.3f + i * .08f))
                }
                paint.strokeWidth = dp(12 - i * 2).toFloat(); paint.strokeCap = Paint.Cap.ROUND
                paint.shader = LinearGradient(0f, h * .2f, w, h * .8f, colors[i], colors[(i + 1) % colors.size], Shader.TileMode.CLAMP)
                paint.alpha = 190 - i * 28
                canvas.drawPath(path, paint); paint.shader = null
            }
            paint.alpha = 255
        }
        private fun dp(value: Int) = value * resources.displayMetrics.density
    }
}
