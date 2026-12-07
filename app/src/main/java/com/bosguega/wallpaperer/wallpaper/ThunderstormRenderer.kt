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

internal class ThunderstormRenderer(private val holder: SurfaceHolder, private val appContext: Context) {
    @Volatile private var running = false
    @Volatile private var visible = true
    @Volatile private var width = 1
    @Volatile private var height = 1
    private val visibilityLock = Object()
    private var thread: Thread? = null

    fun start() {
        if (thread?.isAlive == true) return
        running = true
        thread = Thread(::renderLoop, "Wallpaperer-Thunderstorm-GL").also { it.start() }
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
            val palette = ThunderstormSettings.PALETTES[ThunderstormSettings.paletteIndex(appContext)]
            val speedFactor = ThunderstormSettings.speedMultiplier(appContext)
            val intensityFactor = ThunderstormSettings.intensityMultiplier(appContext)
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
            Log.e("Wallpaperer", "Thunderstorm renderer failed", error)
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
            float segmentDistance(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.00001), 0.0, 1.0);
                return length(pa - ba * h);
            }
            float bolt(vec2 p, float seed, float progress, float fade) {
                float glow = 0.0;
                vec2 previous = vec2(-0.12, 0.5 + (hash(vec2(seed, 2.0)) - 0.5) * 0.34);
                for (int i = 1; i <= 9; i++) {
                    float fi = float(i);
                    float x = -0.12 + fi * 0.124;
                    float jitter = (hash(vec2(seed + fi * 7.13, 3.0)) - 0.5) * 0.24;
                    vec2 next = vec2(x, 0.5 + (hash(vec2(seed, 2.0)) - 0.5) * 0.34 + jitter);
                    float d = segmentDistance(p, previous, next);
                    float visible = 1.0 - smoothstep(progress + 0.015, progress + 0.07, x);
                    glow += exp(-d * 900.0) * visible;
                    glow += exp(-d * 90.0) * visible * 0.34;
                    previous = next;
                }

                // Branches split away from the main discharge and dissolve at their tips.
                for (int i = 1; i <= 6; i++) {
                    float fi = float(i);
                    float anchorX = -0.02 + fi * 0.145;
                    float anchorY = 0.5 + (hash(vec2(seed, 2.0)) - 0.5) * 0.34
                                  + (hash(vec2(seed + fi * 7.13, 3.0)) - 0.5) * 0.24;
                    float active = 1.0 - smoothstep(progress - 0.10, progress + 0.04, anchorX);
                    for (int side = 0; side < 2; side++) {
                        float direction = side == 0 ? -1.0 : 1.0;
                        float reach = (0.08 + hash(vec2(seed + fi * 3.1, float(side) + 8.0)) * 0.18);
                        vec2 a = vec2(anchorX, anchorY);
                        vec2 b = a + vec2(0.035, direction * reach * 0.52);
                        vec2 c = a + vec2(0.085 + hash(vec2(fi, seed + 9.0)) * 0.045, direction * reach);
                        float d1 = segmentDistance(p, a, b);
                        float d2 = segmentDistance(p, b, c);
                        float branchGlow = exp(-d1 * 1250.0) + exp(-d2 * 1250.0);
                        branchGlow += (exp(-d1 * 115.0) + exp(-d2 * 115.0)) * 0.22;
                        float tipFade = 1.0 - smoothstep(0.0, 1.0, length(p - c) / max(reach, 0.01));
                        glow += branchGlow * active * tipFade * 0.72;
                    }
                }
                return glow * fade;
            }

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                float aspect = uResolution.x / uResolution.y;
                vec2 p = vec2((uv.x - 0.5) * aspect, uv.y);
                float cycle = uTime * (0.13 + uSpeed * 0.055);
                float strikeId = floor(cycle);
                float phase = fract(cycle);
                float flash = 1.0 - smoothstep(0.16, 0.48, phase);
                float fade = 1.0 - smoothstep(0.22, 0.72, phase);
                float progress = smoothstep(0.0, 0.18, phase) * 1.18;
                float seed = strikeId + 17.0;
                vec3 color = vec3(0.0015, 0.003, 0.009);

                // A faint atmospheric glow appears just before each strike.
                float atmosphere = exp(-pow((uv.y - 0.5) / 0.42, 2.0)) * (0.012 + flash * 0.025);
                color += uLow * atmosphere * uIntensity;

                float energy = bolt(p, seed, progress, fade);
                float core = pow(max(energy, 0.0), 1.35);
                color += uLow * energy * 0.22 * uIntensity;
                color += uMid * energy * 0.48 * uIntensity;
                color += uHigh * core * (0.75 + flash * 0.7) * uIntensity;

                // Brief screen-wide reflection at the brightest instant.
                color += uHigh * flash * exp(-pow((uv.y - 0.5) / 0.34, 2.0)) * 0.012 * uIntensity;
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
