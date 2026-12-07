package com.bosguega.wallpaperer.wallpaper

import android.content.Context
import android.graphics.Color
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES20
import android.util.Log
import android.view.SurfaceHolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max

/**
 * Small EGL renderer for the live wallpaper surface.
 * Rendering pauses whenever Android hides the wallpaper.
 */
internal class NeonFluidRenderer(private val holder: SurfaceHolder, private val appContext: Context) {
    @Volatile private var running = false
    @Volatile private var visible = true
    @Volatile private var width = 1
    @Volatile private var height = 1
    @Volatile private var xOffset = 0f
    private val visibilityLock = Object()
    private var thread: Thread? = null

    fun start() {
        if (thread?.isAlive == true) return
        running = true
        thread = Thread(::renderLoop, "Wallpaperer-GL").also { it.start() }
    }

    fun resize(w: Int, h: Int) {
        width = max(1, w)
        height = max(1, h)
    }

    fun setOffset(x: Float) {
        xOffset = x
    }

    fun pause() {
        visible = false
    }

    fun resume() {
        visible = true
        synchronized(visibilityLock) {
            visibilityLock.notifyAll()
        }
    }

    fun stop() {
        running = false
        synchronized(visibilityLock) {
            visibilityLock.notifyAll()
        }
        val renderThread = thread ?: return
        renderThread.interrupt()
        if (Thread.currentThread() !== renderThread) {
            renderThread.join(2000)
        }
        if (!renderThread.isAlive) {
            thread = null
        }
    }

    private fun renderLoop() {
        var display = EGL14.EGL_NO_DISPLAY
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        var program = 0
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "No EGL display" }
            check(EGL14.eglInitialize(display, null, 0, null, 0)) { "EGL init failed" }

            val configAttrs = intArrayOf(
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttrs, 0, configs, 0, 1, count, 0) && count[0] > 0) {
                "No compatible EGL config"
            }
            val contextAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, contextAttrs, 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "EGL context creation failed" }

            val surfaceAttrs = intArrayOf(EGL14.EGL_NONE)
            surface = EGL14.eglCreateWindowSurface(display, configs[0], holder.surface, surfaceAttrs, 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "EGL surface creation failed" }
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "EGL makeCurrent failed" }

            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            val position = GLES20.glGetAttribLocation(program, "aPosition")
            val resolution = GLES20.glGetUniformLocation(program, "uResolution")
            val time = GLES20.glGetUniformLocation(program, "uTime")
            val speed = GLES20.glGetUniformLocation(program, "uSpeed")
            val intensity = GLES20.glGetUniformLocation(program, "uIntensity")
            val primary = GLES20.glGetUniformLocation(program, "uPrimary")
            val secondary = GLES20.glGetUniformLocation(program, "uSecondary")
            val accent = GLES20.glGetUniformLocation(program, "uAccent")
            val offset = GLES20.glGetUniformLocation(program, "uOffset")
            var palette = NeonFluidSettings.PALETTES[NeonFluidSettings.paletteIndex(appContext)]
            var speedFactor = NeonFluidSettings.speedMultiplier(appContext)
            var intensityFactor = NeonFluidSettings.intensityMultiplier(appContext)
            var reloadSettings = false
            val vertices = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            val start = System.nanoTime()

            while (running) {
                if (!visible || !holder.surface.isValid) {
                    reloadSettings = true
                    try {
                        synchronized(visibilityLock) {
                            while (running && (!visible || !holder.surface.isValid)) {
                                visibilityLock.wait()
                            }
                        }
                    } catch (_: InterruptedException) {
                        if (!running) break
                    }
                    continue
                }
                if (reloadSettings) {
                    // Re-read preferences so changes made in the settings screen apply live.
                    palette = NeonFluidSettings.PALETTES[NeonFluidSettings.paletteIndex(appContext)]
                    speedFactor = NeonFluidSettings.speedMultiplier(appContext)
                    intensityFactor = NeonFluidSettings.intensityMultiplier(appContext)
                    reloadSettings = false
                }
                GLES20.glViewport(0, 0, width, height)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                GLES20.glUseProgram(program)
                GLES20.glEnableVertexAttribArray(position)
                GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, vertices)
                GLES20.glUniform2f(resolution, width.toFloat(), height.toFloat())
                val elapsed = (System.nanoTime() - start) / 1_000_000_000f
                GLES20.glUniform1f(time, elapsed)
                GLES20.glUniform1f(speed, speedFactor)
                GLES20.glUniform1f(intensity, intensityFactor)
                GLES20.glUniform1f(offset, xOffset)
                setColorUniform(primary, palette.primary)
                setColorUniform(secondary, palette.secondary)
                setColorUniform(accent, palette.accent)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                EGLExt.eglPresentationTimeANDROID(display, surface, System.nanoTime())
                if (!EGL14.eglSwapBuffers(display, surface)) break
                try { Thread.sleep(33) } catch (_: InterruptedException) { }
            }
        } catch (error: Exception) {
            Log.e("Wallpaperer", "Neon Fluid renderer failed", error);
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                // Delete GL resources while their context is still current.
                if (program != 0 && context != EGL14.EGL_NO_CONTEXT) {
                    GLES20.glDeleteProgram(program)
                }
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }

    private fun setColorUniform(location: Int, color: Int) {
        GLES20.glUniform3f(
            location,
            Color.red(color) / 255f,
            Color.green(color) / 255f,
            Color.blue(color) / 255f
        )
    }

    private fun floatBuffer(values: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(values); position(0) }

    private fun createProgram(vertex: String, fragment: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment)
        return GLES20.glCreateProgram().also { program ->
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            check(status[0] == GLES20.GL_TRUE) { GLES20.glGetProgramInfoLog(program) }
        }
    }

    private fun compileShader(type: Int, source: String): Int =
        GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            check(status[0] == GLES20.GL_TRUE) { GLES20.glGetShaderInfoLog(shader) }
        }

    private companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            void main() { gl_Position = vec4(aPosition, 0.0, 1.0); }
        """

        private const val FRAGMENT_SHADER = """
            precision highp float;
            uniform vec2 uResolution;
            uniform float uTime;
            uniform float uSpeed;
            uniform float uIntensity;
            uniform vec3 uPrimary;
            uniform vec3 uSecondary;
            uniform vec3 uAccent;
            uniform float uOffset;

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                vec2 p = (uv - 0.5 - vec2((uOffset - 0.5) * 0.08, 0.0)) * vec2(uResolution.x / uResolution.y, 1.0);
                float t = uTime * 0.22 * uSpeed;

                // Smooth trigonometric domain warping avoids the visible lattice
                // artifacts that can appear with hash-based noise on mobile GPUs.
                vec2 warp = vec2(
                    sin(p.y * 2.1 + t) + cos(p.x * 1.4 - t * 0.7),
                    cos(p.x * 1.8 - t * 0.8) - sin(p.y * 1.6 + t * 0.6)
                );
                vec2 flow = p * 2.0 + warp * 0.72;
                float waveA = sin(flow.x * 1.7 + sin(flow.y * 1.35 + t) * 1.8);
                float waveB = cos(flow.y * 1.9 - sin(flow.x * 1.25 - t * 0.8) * 1.6);
                float waveC = sin((flow.x + flow.y) * 1.15 + sin(flow.x * 0.8 + t * 0.55));
                float field = (waveA + waveB + waveC) / 3.0;

                float cyanBand = smoothstep(-0.12, 0.72, field);
                float pinkBand = pow(max(0.0, 1.0 - abs(field - 0.08) * 3.2), 3.0);
                vec3 deep = vec3(0.006, 0.010, 0.030);
                vec3 color = mix(deep, uPrimary, smoothstep(-0.75, 0.45, field));
                color = mix(color, uSecondary, cyanBand * 0.72);
                color += uAccent * pinkBand * 0.34;

                float glow = 1.0 - smoothstep(0.35, 1.25, length(p * vec2(0.72, 0.88)));
                color *= (0.58 + glow * 0.42) * uIntensity;
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
