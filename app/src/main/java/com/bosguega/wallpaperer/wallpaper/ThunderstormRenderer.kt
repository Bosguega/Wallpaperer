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
    @Volatile private var xOffset = 0f
    private val visibilityLock = Object()
    private var thread: Thread? = null

    fun start() {
        if (thread?.isAlive == true) return
        running = true
        thread = Thread(::renderLoop, "Wallpaperer-Thunderstorm-GL").also { it.start() }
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
            var palette = ThunderstormSettings.PALETTES[ThunderstormSettings.paletteIndex(appContext)]
            var speedFactor = ThunderstormSettings.speedMultiplier(appContext)
            var intensityFactor = ThunderstormSettings.intensityMultiplier(appContext)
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
                    palette = ThunderstormSettings.PALETTES[ThunderstormSettings.paletteIndex(appContext)]
                    speedFactor = ThunderstormSettings.speedMultiplier(appContext)
                    intensityFactor = ThunderstormSettings.intensityMultiplier(appContext)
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
                try { Thread.sleep(40) } catch (_: InterruptedException) { }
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
            uniform float uOffset;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }
            float noise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
                           mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
            }
            float fbm(vec2 p) {
                float v = 0.0;
                float a = 0.5;
                for (int i = 0; i < 2; i++) {
                    v += a * noise(p);
                    p = p * 2.03 + vec2(11.3, 7.1);
                    a *= 0.5;
                }
                return v;
            }
            float segmentDistance(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.00001), 0.0, 1.0);
                return length(pa - ba * h);
            }

            // A strike starts inside the cloud deck and meanders down to the ground;
            // the horizontal origin and the landing point change on every strike.
            float bolt(vec2 p, float seed, float progress, float fade) {
                float glow = 0.0;
                float x0 = (hash(vec2(seed, 5.0)) - 0.5) * 0.44;
                float y0 = 0.88 - hash(vec2(seed, 6.0)) * 0.07;
                float y1 = 0.10 + hash(vec2(seed, 7.0)) * 0.14;
                vec2 previous = vec2(x0, y0);
                for (int i = 1; i <= 3; i++) {
                    float fi = float(i);
                    float f = fi / 6.0;
                    float y = mix(y0, y1, f);
                    float x = x0 + (hash(vec2(seed + fi * 7.13, 3.0)) - 0.5) * 0.30 * (0.30 + f);
                    vec2 next = vec2(x, y);
                    float d = segmentDistance(p, previous, next);
                    float visible = 1.0 - smoothstep(progress - 0.015, progress + 0.06, f);
                    glow += exp(-d * 1400.0) * visible;
                    glow += exp(-d * 130.0) * visible * 0.30;
                    previous = next;
                }

                // Forks split away from the main channel and dissolve at their tips.
                for (int i = 1; i <= 6; i++) {
                    float fi = float(i);
                    float f = fi / 4.0;
                    float ax = x0 + (hash(vec2(seed + fi * 5.7, 4.0)) - 0.5) * 0.30;
                    float ay = mix(y0, y1, 0.25 + f * 0.55);
                    float active = 1.0 - smoothstep(progress - 0.10, progress + 0.05, f);
                    for (int side = 0; side < 2; side++) {
                        float direction = side == 0 ? -1.0 : 1.0;
                        float reach = 0.09 + hash(vec2(seed + fi * 3.1, float(side) + 8.0)) * 0.16;
                        vec2 a = vec2(ax, ay);
                        vec2 b = a + vec2(direction * reach * 0.50, -reach * 0.45);
                        vec2 c = a + vec2(direction * reach, -reach * (0.90 + hash(vec2(fi, seed + 9.0)) * 0.25));
                        float d1 = segmentDistance(p, a, b);
                        float d2 = segmentDistance(p, b, c);
                        float branchGlow = exp(-d1 * 1600.0) + exp(-d2 * 1600.0);
                        branchGlow += (exp(-d1 * 140.0) + exp(-d2 * 140.0)) * 0.20;
                        float tipFade = 1.0 - smoothstep(0.0, 1.0, length(p - c) / max(reach * 1.5, 0.01));
                        glow += branchGlow * active * tipFade * 0.65;
                    }
                }
                return glow * fade;
            }

            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                float aspect = uResolution.x / uResolution.y;
                vec2 p = vec2((uv.x - 0.5 - (uOffset - 0.5) * 0.10) * aspect, uv.y);
                float tt = uTime * 0.30 * uSpeed;

                float cycle = tt * 0.80;
                float strikeId = floor(cycle);
                float phase = fract(cycle);
                float flash = (1.0 - smoothstep(0.10, 0.42, phase)) * exp(-phase * 9.0);
                float restrike = step(0.55, hash(vec2(strikeId + 17.0, 11.0)))
                               * smoothstep(0.46, 0.50, phase) * (1.0 - smoothstep(0.54, 0.62, phase));
                float fade = 1.0 - smoothstep(0.30, 0.80, phase);
                float progress = smoothstep(0.0, 0.16, phase) * 1.18;
                float seed = strikeId + 17.0;

                float energy = bolt(p, seed, progress, fade);
                energy += bolt(p, seed + 37.0, 1.18, restrike * 0.0);

                // Storm sky with a drifting cloud deck; the lightning flashes it from inside.
                vec3 color = vec3(0.008, 0.010, 0.022);
                float clouds = fbm(vec2(p.x * 1.7 + tt * 0.10, uv.y * 2.6 - tt * 0.05) + 19.0);
                float cloudMask = smoothstep(0.40, 0.92, uv.y) * smoothstep(0.28, 0.62, clouds);
                vec3 cloudBase = mix(vec3(0.014, 0.016, 0.030), vec3(0.052, 0.056, 0.082), clouds);
                color = mix(color, cloudBase * (1.0 + flash * 6.0 + energy * 2.2), cloudMask);

                // Steady rain in two layers, slanted by the wind.
                float rt = mod(uTime * (0.4 + uSpeed * 0.8), 60.0);
                float rain = 0.0;
                for (int l = 0; l < 2; l++) {
                    float fl = float(l);
                    float rows = 13.0 + fl * 9.0;
                    vec2 rp = vec2(p.x * (30.0 + fl * 24.0), uv.y * rows + rt * (14.0 + fl * 10.0));
                    rp.x += rp.y * 0.55;
                    vec2 rid = floor(rp);
                    vec2 rf = fract(rp) - 0.5;
                    float r2 = hash(rid + fl * 13.1);
                    float streak = 1.0 - smoothstep(0.10, 0.42, abs(rf.y));
                    float thin = 1.0 - smoothstep(0.06, 0.20, abs(rf.x + (r2 - 0.5) * 0.5));
                    rain += streak * thin * step(0.60, r2) * (1.0 - fl * 0.35);
                }
                rain *= smoothstep(0.10, 0.45, uv.y);
                color += vec3(0.35, 0.42, 0.55) * rain * 0.055 * uIntensity;

                // Faint pre-strike atmosphere, plus a sky flash that is actually visible now.
                color += uLow * (0.014 + flash * 0.030) * exp(-pow((uv.y - 0.55) / 0.45, 2.0)) * uIntensity;
                color += uHigh * flash * (0.05 + 0.05 * exp(-pow((uv.y - 0.60) / 0.55, 2.0))) * uIntensity;

                // The discharge itself.
                float core = pow(max(energy, 0.0), 1.25);
                color += uLow * energy * 0.18 * uIntensity;
                color += uMid * energy * 0.55 * uIntensity;
                color += uHigh * core * (0.85 + flash * 0.80) * uIntensity;

                // Ridge silhouette at the bottom catches the light of the strike.
                float ridge = 0.075 + 0.028 * sin(p.x * 6.5 + 2.7) + 0.012 * sin(p.x * 19.0 + 0.5);
                float ground = 1.0 - smoothstep(ridge - 0.003, ridge + 0.003, uv.y);
                vec3 groundCol = vec3(0.003, 0.004, 0.009) * (1.0 + flash * 2.5 + energy * 1.4);
                color = mix(color, groundCol, ground);

                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
