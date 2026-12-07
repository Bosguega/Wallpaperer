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
import kotlin.math.max

internal class AuroraRenderer(private val holder: SurfaceHolder, private val appContext: Context) {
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
        thread = Thread(::renderLoop, "Wallpaperer-Aurora-GL").also { it.start() }
    }
    fun resize(w: Int, h: Int) { width = max(1, w); height = max(1, h) }
    fun setOffset(x: Float) { xOffset = x }
    fun pause() { visible = false }
    fun resume() {
        visible = true
        synchronized(visibilityLock) { visibilityLock.notifyAll() }
    }
    fun stop() {
        running = false
        synchronized(visibilityLock) { visibilityLock.notifyAll() }
        val renderThread = thread ?: return
        renderThread.interrupt()
        if (Thread.currentThread() !== renderThread) renderThread.join(2000)
        if (!renderThread.isAlive) thread = null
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
                EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttrs, 0, configs, 0, 1, count, 0) && count[0] > 0) { "No EGL config" }
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "EGL context creation failed" }
            surface = EGL14.eglCreateWindowSurface(display, configs[0], holder.surface, intArrayOf(EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "EGL surface creation failed" }
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "EGL makeCurrent failed" }

            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            val position = GLES20.glGetAttribLocation(program, "aPosition")
            val resolution = GLES20.glGetUniformLocation(program, "uResolution")
            val time = GLES20.glGetUniformLocation(program, "uTime")
            val speed = GLES20.glGetUniformLocation(program, "uSpeed")
            val intensity = GLES20.glGetUniformLocation(program, "uIntensity")
            val offset = GLES20.glGetUniformLocation(program, "uOffset")
            val low = GLES20.glGetUniformLocation(program, "uLow")
            val mid = GLES20.glGetUniformLocation(program, "uMid")
            val high = GLES20.glGetUniformLocation(program, "uHigh")
            var palette = AuroraSettings.PALETTES[AuroraSettings.paletteIndex(appContext)]
            var speedFactor = AuroraSettings.speedMultiplier(appContext)
            var intensityFactor = AuroraSettings.intensityMultiplier(appContext)
            var reloadSettings = false
            val vertices = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                .apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
            val start = System.nanoTime()

            while (running) {
                if (!visible || !holder.surface.isValid) {
                    reloadSettings = true
                    try {
                        synchronized(visibilityLock) {
                            while (running && (!visible || !holder.surface.isValid)) visibilityLock.wait()
                        }
                    } catch (_: InterruptedException) { if (!running) break }
                    continue
                }
                if (reloadSettings) {
                    // Re-read preferences so changes made in the settings screen apply live.
                    palette = AuroraSettings.PALETTES[AuroraSettings.paletteIndex(appContext)]
                    speedFactor = AuroraSettings.speedMultiplier(appContext)
                    intensityFactor = AuroraSettings.intensityMultiplier(appContext)
                    reloadSettings = false
                }
                GLES20.glViewport(0, 0, width, height)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                GLES20.glUseProgram(program)
                GLES20.glEnableVertexAttribArray(position)
                GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, vertices)
                GLES20.glUniform2f(resolution, width.toFloat(), height.toFloat())
                GLES20.glUniform1f(time, (System.nanoTime() - start) / 1_000_000_000f)
                GLES20.glUniform1f(speed, speedFactor)
                GLES20.glUniform1f(intensity, intensityFactor)
                GLES20.glUniform1f(offset, xOffset)
                setColor(low, palette.low); setColor(mid, palette.mid); setColor(high, palette.high)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                EGLExt.eglPresentationTimeANDROID(display, surface, System.nanoTime())
                if (!EGL14.eglSwapBuffers(display, surface)) break
                try { Thread.sleep(33) } catch (_: InterruptedException) { }
            }
        } catch (error: Exception) {
            Log.e("Wallpaperer", "Aurora renderer failed", error)
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                if (program != 0 && context != EGL14.EGL_NO_CONTEXT) GLES20.glDeleteProgram(program)
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }

    private fun setColor(location: Int, color: Int) {
        GLES20.glUniform3f(location, Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f)
    }
    private fun createProgram(vertex: String, fragment: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment)
        return GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vs); GLES20.glAttachShader(p, fs); GLES20.glLinkProgram(p)
            val status = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
            GLES20.glDeleteShader(vs); GLES20.glDeleteShader(fs)
            check(status[0] == GLES20.GL_TRUE) { GLES20.glGetProgramInfoLog(p) }
        }
    }
    private fun compileShader(type: Int, source: String): Int = GLES20.glCreateShader(type).also { shader ->
        GLES20.glShaderSource(shader, source); GLES20.glCompileShader(shader)
        val status = IntArray(1); GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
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
            uniform vec3 uLow;
            uniform vec3 uMid;
            uniform vec3 uHigh;
            uniform float uOffset;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float ribbon(float y, float center, float width) {
                float d = (y - center) / width;
                return exp(-d * d);
            }

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                float aspect = uResolution.x / uResolution.y;
                float t = uTime * 0.30 * uSpeed;
                float x = (uv.x - 0.5) * aspect - (uOffset - 0.5) * 0.10;

                // The whole curtain field sways organically before shaping.
                float sway = sin(uv.y * 2.6 - t * 0.55) * 0.14 + sin(uv.y * 5.3 + t * 0.85) * 0.06;
                float wx = x + sway;

                // Four curtains, wider and with stronger folds than before.
                float w1 = sin(wx * 2.4 + t * 0.70 + sin(wx * 1.9 - t * 0.42) * 1.10);
                float w2 = sin(wx * 3.6 - t * 0.52 + sin(wx * 2.4 + t * 0.38) * 0.90);
                float w3 = sin(wx * 1.8 + t * 0.40 + sin(wx * 3.1 - t * 0.30) * 0.70);
                float w4 = sin(wx * 5.0 - t * 0.62 + sin(wx * 2.2 + t * 0.50) * 0.55);
                float c1 = 0.64 + w1 * 0.13;
                float c2 = 0.52 + w2 * 0.11;
                float c3 = 0.74 + w3 * 0.09;
                float c4 = 0.42 + w4 * 0.07;

                float r1 = ribbon(uv.y, c1, 0.048);
                float r2 = ribbon(uv.y, c2, 0.040);
                float r3 = ribbon(uv.y, c3, 0.032);
                float r4 = ribbon(uv.y, c4, 0.026);
                float s1 = ribbon(uv.y, c1 - 0.045, 0.115);
                float s2 = ribbon(uv.y, c2 - 0.035, 0.095);
                float s3 = ribbon(uv.y, c3 - 0.028, 0.075);
                float s4 = ribbon(uv.y, c4 - 0.022, 0.060);

                // Pleated rays, coarser than before so they do not shimmer on high-DPI panels.
                float rayField = 0.5 + 0.5 * sin(wx * 46.0 + sin(wx * 5.0 + t * 0.9) * 3.4 + t * 0.8);
                float rays = smoothstep(0.10, 0.96, rayField);
                float variation = 0.55 + 0.45 * sin(wx * 3.4 + t * 0.5) * sin(wx * 1.7 - t * 0.35);
                float filaments = rays * variation;

                float curtain1 = r1 * (0.40 + filaments * 0.85) + s1 * 0.16;
                float curtain2 = r2 * (0.38 + filaments * 0.80) + s2 * 0.15;
                float curtain3 = r3 * (0.34 + filaments * 0.75) + s3 * 0.13;
                float curtain4 = r4 * (0.30 + filaments * 0.65) + s4 * 0.12;
                float glow = (curtain1 + curtain2 + curtain3 + curtain4) * uIntensity;

                // Night sky with a faint horizon airglow so no band of the screen is dead.
                vec3 color = vec3(0.004, 0.010, 0.028);
                color += uLow * 0.05 * (1.0 - smoothstep(0.05, 0.60, uv.y)) * uIntensity;

                color += uMid * glow * 0.46;
                color += uLow * glow * 0.26;
                color += uHigh * (pow(r1 * rays, 1.6) * 0.60 + pow(r2 * rays, 1.7) * 0.48
                                + pow(r3 * rays, 1.8) * 0.40 + pow(r4 * rays, 1.9) * 0.28) * uIntensity;

                // Subtle crimson crown where the curtain meets the upper sky.
                float crown = pow(max(0.0, 1.0 - abs(uv.y - c1 - 0.055) * 22.0), 2.4);
                color += vec3(0.34, 0.07, 0.12) * crown * filaments * uIntensity * 0.40;

                // Stable grid-scattered stars with per-star twinkle; hidden behind bright curtains.
                vec2 g = vec2((x / aspect + 0.5) * 180.0 * aspect, uv.y * 180.0);
                vec2 id = floor(g);
                vec2 f = fract(g) - 0.5;
                float rnd = hash(id);
                vec2 pos = vec2(hash(id + 1.3), hash(id + 2.7)) * 0.72 - 0.36;
                float twinkle = 0.55 + 0.45 * sin(uTime * (0.8 + rnd * 2.2) + rnd * 6.2831);
                float star = (1.0 - smoothstep(0.02, 0.14, length(f - pos))) * step(0.90, rnd) * twinkle;
                color += vec3(0.55, 0.68, 0.80) * star * 0.42 * (1.0 - min(1.0, glow * 0.85));

                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
