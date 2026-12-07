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
    private val visibilityLock = Object()
    private var thread: Thread? = null

    fun start() {
        if (thread?.isAlive == true) return
        running = true
        thread = Thread(::renderLoop, "Wallpaperer-DeepOcean-GL").also { it.start() }
    }
    fun resize(w: Int, h: Int) { width = max(1, w); height = max(1, h) }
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
            val low = GLES20.glGetUniformLocation(program, "uLow")
            val mid = GLES20.glGetUniformLocation(program, "uMid")
            val high = GLES20.glGetUniformLocation(program, "uHigh")
            val palette = DeepOceanSettings.PALETTES[DeepOceanSettings.paletteIndex(appContext)]
            val speedFactor = DeepOceanSettings.speedMultiplier(appContext)
            val intensityFactor = DeepOceanSettings.intensityMultiplier(appContext)
            val vertices = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                .apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
            val start = System.nanoTime()

            while (running) {
                if (!visible || !holder.surface.isValid) {
                    try {
                        synchronized(visibilityLock) {
                            while (running && (!visible || !holder.surface.isValid)) visibilityLock.wait()
                        }
                    } catch (_: InterruptedException) { if (!running) break }
                    continue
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

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float jelly(vec2 p, vec2 center, float scale, float phase, out float tentacles) {
                vec2 q = (p - center) / scale;
                float dome = length(vec2(q.x / 0.095, (q.y - 0.012) / 0.060));
                float body = (1.0 - smoothstep(0.78, 1.04, dome)) * smoothstep(-0.045, -0.012, q.y);
                float glow = exp(-dome * dome * 1.7) * smoothstep(-0.055, -0.005, q.y);
                tentacles = 0.0;
                float y = -q.y;
                if (q.y < -0.035 && q.y > -0.23) {
                    float fade = smoothstep(-0.035, -0.075, q.y) * (1.0 - smoothstep(-0.18, -0.23, q.y));
                    float d1 = abs(q.x - sin(y * 17.0 + phase) * 0.014);
                    float d2 = abs(q.x - 0.025 - sin(y * 13.0 + phase + 1.7) * 0.012);
                    float d3 = abs(q.x + 0.026 - sin(y * 15.0 + phase + 3.1) * 0.010);
                    tentacles = (1.0 - smoothstep(0.0025, 0.006, min(d1, min(d2, d3)))) * fade;
                }
                return max(body, glow * 0.38);
            }

            vec3 drawJelly(vec2 p, vec2 center, float scale, float phase) {
                float strands;
                float body = jelly(p, center, scale, phase, strands);
                vec2 q = (p - center) / scale;
                float dome = length(vec2(q.x / 0.095, (q.y - 0.012) / 0.060));
                float rim = (1.0 - smoothstep(0.015, 0.045, abs(dome - 0.82))) * smoothstep(-0.05, -0.015, q.y);
                vec3 c = uLow * body * 0.9;
                c += uMid * (body * 0.85 + strands * 0.48);
                c += uHigh * (rim * 0.55 + strands * 0.18);
                c += uHigh * exp(-dome * dome * 3.0) * body * 0.65;
                return c;
            }

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                float aspect = uResolution.x / uResolution.y;
                vec2 p = vec2((uv.x - 0.5) * aspect, uv.y);
                float t = uTime * uSpeed * 0.10;

                // Deep-water gradient with slow, soft shafts of light.
                float depth = smoothstep(0.0, 1.0, uv.y);
                vec3 color = mix(vec3(0.0015, 0.006, 0.018), vec3(0.006, 0.045, 0.085), depth);
                float shafts = 0.5 + 0.5 * sin(p.x * 5.0 + sin(uv.y * 5.0 - t) * 1.4 + t * 0.3);
                shafts *= 1.0 - smoothstep(0.12, 0.95, uv.y);
                color += uLow * shafts * 0.045 * uIntensity;

                // Slow caustic ripples, kept subtle so the creatures remain the focus.
                float caustic = sin(p.x * 15.0 + sin(uv.y * 10.0 + t) * 2.0 + t * 0.4)
                              * sin(uv.y * 22.0 - p.x * 4.0 + t * 0.25);
                color += uMid * pow(max(caustic, 0.0), 7.0) * 0.075 * uIntensity;

                // Three drifting jellyfish at different depths and sizes.
                float drift = t * 0.11;
                vec2 j1 = vec2(-0.22 * aspect + sin(t * 0.55) * 0.035, 0.34 + mod(drift, 1.25));
                vec2 j2 = vec2(0.18 * aspect + sin(t * 0.38 + 2.0) * 0.045, 0.72 + mod(drift * 0.72, 1.3));
                vec2 j3 = vec2(0.02 * aspect + sin(t * 0.46 + 4.0) * 0.025, 0.12 + mod(drift * 0.52, 1.35));
                color += drawJelly(p, j1, 1.0, t * 1.4) * uIntensity;
                color += drawJelly(p, j2, 0.72, t * 1.1 + 2.0) * uIntensity * 0.78;
                color += drawJelly(p, j3, 0.55, t * 1.25 + 4.0) * uIntensity * 0.58;

                // Fine suspended particles, distributed in a stable grid and drifting upward.
                vec2 cell = vec2(uv.x * 42.0, uv.y * 26.0 + t * 0.22);
                vec2 id = floor(cell);
                vec2 f = fract(cell) - 0.5;
                float rnd = hash(id);
                vec2 offset = vec2(hash(id + 4.2) - 0.5, hash(id + 8.7) - 0.5) * 0.72;
                float particle = (1.0 - smoothstep(0.012, 0.035, length(f - offset))) * step(0.84, rnd);
                color += uHigh * particle * 0.42 * uIntensity;

                // A soft blue halo near the distant upper water.
                float haze = exp(-pow((uv.y - 0.88) / 0.24, 2.0));
                color += uLow * haze * 0.055;
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
