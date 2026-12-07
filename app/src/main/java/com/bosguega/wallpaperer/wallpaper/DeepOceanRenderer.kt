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

internal class DeepOceanRenderer(private val holder: SurfaceHolder, private val appContext: Context) {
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
        thread = Thread(::renderLoop, "Wallpaperer-DeepOcean-GL").also { it.start() }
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
            var palette = DeepOceanSettings.PALETTES[DeepOceanSettings.paletteIndex(appContext)]
            var speedFactor = DeepOceanSettings.speedMultiplier(appContext)
            var intensityFactor = DeepOceanSettings.intensityMultiplier(appContext)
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
                    palette = DeepOceanSettings.PALETTES[DeepOceanSettings.paletteIndex(appContext)]
                    speedFactor = DeepOceanSettings.speedMultiplier(appContext)
                    intensityFactor = DeepOceanSettings.intensityMultiplier(appContext)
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
            Log.e("Wallpaperer", "Deep Ocean renderer failed", error)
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

            // One jellyfish in isotropic screen space (x unit == y unit == screen height).
            // The bell contracts on each pulse and the tentacles trail behind it.
            vec3 drawJelly(vec2 pp, vec2 center, float scale, float phase) {
                float pulse = 0.5 + 0.5 * sin(phase);
                float sx = 1.0 - 0.16 * pulse;
                float sy = 1.0 + 0.10 * pulse;
                vec2 q = (pp - center) / scale;
                vec2 d = vec2(q.x / (0.066 * sx), (q.y - 0.010) / (0.056 * sy));
                float dome = length(d);
                float body = (1.0 - smoothstep(0.74, 1.02, dome)) * smoothstep(-0.14, -0.004, q.y);
                float rim = (1.0 - smoothstep(0.018, 0.050, abs(dome - 0.84))) * smoothstep(-0.10, -0.010, q.y);
                float innerGlow = exp(-dome * dome * 2.2) * smoothstep(-0.06, 0.012, q.y);

                float tentacles = 0.0;
                if (q.y < -0.02 && q.y > -0.32) {
                    float fadeT = (1.0 - smoothstep(-0.055, -0.020, q.y)) * smoothstep(-0.32, -0.22, q.y);
                    float w = -q.y;
                    float sway = phase * 5.0;
                    float d1 = abs(q.x + 0.004 - sin(w * 24.0 - sway) * 0.017);
                    float d2 = abs(q.x - 0.018 - sin(w * 20.0 - sway + 1.9) * 0.013);
                    float d3 = abs(q.x + 0.020 - sin(w * 22.0 - sway + 3.6) * 0.011);
                    float d4 = abs(q.x + 0.001 - sin(w * 27.0 - sway + 5.2) * 0.012);
                    tentacles = (1.0 - smoothstep(0.0022, 0.0058, min(min(d1, d2), min(d3, d4)))) * fadeT;
                }

                vec3 c = uLow * body * 0.75;
                c += uMid * (body * 0.90 + tentacles * 0.55);
                c += uHigh * (rim * 0.60 + innerGlow * 0.70 + tentacles * 0.20);
                return c;
            }

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                float aspect = uResolution.x / uResolution.y;
                vec2 pp = vec2((uv.x - 0.5 - (uOffset - 0.5) * 0.12) * aspect, uv.y);
                float tt = uTime * 0.30 * uSpeed;

                // Brighter deep-water gradient so the scene reads on any panel.
                float depth = smoothstep(0.0, 1.0, uv.y);
                vec3 color = mix(vec3(0.004, 0.016, 0.046), vec3(0.012, 0.080, 0.150), depth);

                // Sweeping shafts of light from the surface.
                float shafts = 0.5 + 0.5 * sin(pp.x * 4.2 + sin(uv.y * 4.0 - tt * 1.6) * 1.6 + tt * 0.9);
                shafts *= 1.0 - smoothstep(0.10, 0.95, uv.y);
                color += uLow * shafts * 0.12 * uIntensity;

                // Soft caustic ripples.
                float caustic = sin(pp.x * 13.0 + sin(uv.y * 9.0 + tt * 1.5) * 2.2 + tt * 1.2)
                              * sin(uv.y * 18.0 - pp.x * 5.0 + tt * 0.8);
                color += uMid * pow(max(caustic, 0.0), 4.0) * 0.10 * uIntensity;

                // Three jellyfish rising from below the frame, fading in and out at both ends
                // of the cycle instead of teleporting, pulsing as they climb.
                float drift = tt * 0.38;
                float pulseBase = tt * 7.0;
                float c1 = mod(drift, 1.0);
                float c2 = mod(drift * 0.80 + 0.45, 1.0);
                float c3 = mod(drift * 0.62 + 0.72, 1.0);
                float fade1 = smoothstep(0.0, 0.10, c1) * (1.0 - smoothstep(0.90, 1.0, c1));
                float fade2 = smoothstep(0.0, 0.10, c2) * (1.0 - smoothstep(0.90, 1.0, c2));
                float fade3 = smoothstep(0.0, 0.10, c3) * (1.0 - smoothstep(0.90, 1.0, c3));
                vec2 j1 = vec2(-0.20 * aspect + sin(tt * 0.50) * 0.045, mix(-0.10, 1.12, c1));
                vec2 j2 = vec2(0.17 * aspect + sin(tt * 0.34 + 2.1) * 0.055, mix(-0.10, 1.12, c2));
                vec2 j3 = vec2(0.01 * aspect + sin(tt * 0.44 + 4.2) * 0.035, mix(-0.10, 1.12, c3));
                color += drawJelly(pp, j1, 1.00, pulseBase) * uIntensity * fade1;
                color += drawJelly(pp, j2, 0.74, pulseBase * 0.86 + 2.4) * uIntensity * 0.80 * fade2;
                color += drawJelly(pp, j3, 0.55, pulseBase * 1.15 + 4.8) * uIntensity * 0.62 * fade3;

                // Two layers of suspended particles drifting upward.
                vec2 cellA = vec2(pp.x * 30.0, uv.y * 30.0 + tt * 2.0);
                vec2 idA = floor(cellA);
                vec2 fA = fract(cellA) - 0.5;
                float rndA = hash(idA);
                vec2 offA = vec2(hash(idA + 4.2) - 0.5, hash(idA + 8.7) - 0.5) * 0.70;
                float pA = (1.0 - smoothstep(0.015, 0.050, length(fA - offA))) * step(0.80, rndA);
                color += uHigh * pA * 0.32 * uIntensity;

                vec2 cellB = vec2(pp.x * 62.0, uv.y * 62.0 + tt * 3.5);
                vec2 idB = floor(cellB);
                vec2 fB = fract(cellB) - 0.5;
                float rndB = hash(idB + 3.9);
                vec2 offB = vec2(hash(idB + 6.1) - 0.5, hash(idB + 9.4) - 0.5) * 0.70;
                float pB = (1.0 - smoothstep(0.010, 0.034, length(fB - offB))) * step(0.85, rndB);
                color += uHigh * pB * 0.20 * uIntensity;

                // Halo near the distant upper water.
                float haze = exp(-pow((uv.y - 0.90) / 0.22, 2.0));
                color += uLow * haze * 0.10;

                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
