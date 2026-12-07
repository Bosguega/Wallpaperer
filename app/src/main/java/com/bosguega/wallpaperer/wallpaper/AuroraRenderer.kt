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
    private val visibilityLock = Object()
    private var thread: Thread? = null

    fun start() {
        if (thread?.isAlive == true) return
        running = true
        thread = Thread(::renderLoop, "Wallpaperer-Aurora-GL").also { it.start() }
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
            val palette = AuroraSettings.PALETTES[AuroraSettings.paletteIndex(appContext)]
            val speedFactor = AuroraSettings.speedMultiplier(appContext)
            val intensityFactor = AuroraSettings.intensityMultiplier(appContext)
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

            float ribbon(float y, float center, float width) {
                float d = (y - center) / width;
                return exp(-d * d);
            }

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                float t = uTime * 0.13 * uSpeed;
                float aspect = uResolution.x / uResolution.y;
                float x = (uv.x - 0.5) * aspect;

                // Three separate, narrow curtains with independently moving folds.
                float wave1 = sin(x * 2.8 + t * 0.65 + sin(x * 1.7 - t * 0.3) * 0.8);
                float wave2 = sin(x * 4.1 - t * 0.48 + sin(x * 2.1 + t * 0.25) * 0.65);
                float wave3 = sin(x * 2.0 + t * 0.32 + sin(x * 3.0 - t * 0.2) * 0.45);
                float c1 = 0.62 + wave1 * 0.055;
                float c2 = 0.54 + wave2 * 0.045;
                float c3 = 0.70 + wave3 * 0.035;

                float r1 = ribbon(uv.y, c1, 0.020);
                float r2 = ribbon(uv.y, c2, 0.016);
                float r3 = ribbon(uv.y, c3, 0.013);
                float soft1 = ribbon(uv.y, c1 - 0.025, 0.050);
                float soft2 = ribbon(uv.y, c2 - 0.018, 0.042);
                float soft3 = ribbon(uv.y, c3 - 0.012, 0.035);

                // Fine vertical rays create the pleated fabric look of real auroras.
                float rayField = 0.5 + 0.5 * sin(x * 92.0 + sin(x * 8.0 + t * 0.8) * 4.0 + t * 0.35);
                float rays = smoothstep(0.18, 0.94, rayField);
                float variation = 0.58 + 0.42 * sin(x * 5.5 + t * 0.4) * sin(x * 2.3 - t * 0.22);
                float filaments = rays * variation;

                float curtain1 = (r1 * (0.52 + filaments * 0.9) + soft1 * 0.13);
                float curtain2 = (r2 * (0.48 + filaments * 0.85) + soft2 * 0.12);
                float curtain3 = (r3 * (0.42 + filaments * 0.8) + soft3 * 0.10);
                float glow = (curtain1 + curtain2 + curtain3) * uIntensity;

                vec3 color = vec3(0.002, 0.006, 0.018);
                color += uLow * glow * 0.38;
                color += uMid * (curtain1 * 0.68 + curtain2 * 0.8 + curtain3 * 0.55) * uIntensity;
                color += uHigh * (pow(r1 * rays, 1.7) * 0.7 + pow(r2 * rays, 1.8) * 0.62 + pow(r3 * rays, 1.8) * 0.55) * uIntensity;

                // Sparse stars, with a subtle atmospheric gradient near the horizon.
                float horizon = smoothstep(0.0, 0.42, uv.y) * (1.0 - smoothstep(0.82, 1.0, uv.y));
                color *= 0.62 + horizon * 0.38;
                float stars = step(0.9975, sin(x * 173.0 + uv.y * 251.0) * sin(x * 91.0 - uv.y * 139.0));
                color += vec3(0.45, 0.62, 0.72) * stars * 0.22;
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
