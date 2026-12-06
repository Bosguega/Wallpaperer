package com.bosguega.wallpaperer.wallpaper

import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES20
import android.view.SurfaceHolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max

/**
 * Small EGL renderer for the live wallpaper surface.
 * Rendering pauses whenever Android hides the wallpaper.
 */
internal class NeonFluidRenderer(private val holder: SurfaceHolder) {
    @Volatile private var running = false
    @Volatile private var visible = true
    @Volatile private var width = 1
    @Volatile private var height = 1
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

    fun pause() { visible = false }
    fun resume() { visible = true }

    fun stop() {
        running = false
        thread?.interrupt()
        if (Thread.currentThread() !== thread) thread?.join(1000)
        thread = null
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
            val vertices = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            val start = System.nanoTime()

            while (running) {
                if (!visible || !holder.surface.isValid) {
                    try { Thread.sleep(150) } catch (_: InterruptedException) { }
                    continue
                }
                GLES20.glViewport(0, 0, width, height)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                GLES20.glUseProgram(program)
                GLES20.glEnableVertexAttribArray(position)
                GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, vertices)
                GLES20.glUniform2f(resolution, width.toFloat(), height.toFloat())
                val elapsed = (System.nanoTime() - start) / 1_000_000_000f
                GLES20.glUniform1f(time, elapsed)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                EGLExt.eglPresentationTimeANDROID(display, surface, System.nanoTime())
                if (!EGL14.eglSwapBuffers(display, surface)) break
                try { Thread.sleep(33) } catch (_: InterruptedException) { }
            }
        } catch (_: Exception) {
            // A failed GL surface is allowed to stop quietly; Android may recreate it.
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (program != 0) GLES20.glDeleteProgram(program)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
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

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }
            float noise(vec2 p) {
                vec2 i = floor(p), f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                           mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
            }
            float fbm(vec2 p) {
                float value = 0.0, amplitude = 0.5;
                for (int i = 0; i < 4; i++) {
                    value += amplitude * noise(p);
                    p = p * 2.03 + 17.1;
                    amplitude *= 0.5;
                }
                return value;
            }
            void main() {
                vec2 uv = gl_FragCoord.xy / uResolution.xy;
                vec2 p = (uv - 0.5) * vec2(uResolution.x / uResolution.y, 1.0);
                float t = uTime * 0.075;
                vec2 q = vec2(fbm(p * 2.2 + vec2(t, -t)),
                              fbm(p * 2.2 + vec2(5.2, t * 0.8)));
                vec2 r = vec2(fbm(p * 3.0 + 3.0 * q + vec2(1.7, 9.2) + t),
                              fbm(p * 3.0 + 3.0 * q + vec2(8.3, 2.8) - t));
                float field = fbm(p * 3.0 + 4.0 * r);
                float ribbon = smoothstep(0.34, 0.72, field);
                vec3 deep = vec3(0.008, 0.012, 0.035);
                vec3 cyan = vec3(0.02, 0.72, 0.95);
                vec3 violet = vec3(0.42, 0.12, 0.95);
                vec3 pink = vec3(0.95, 0.12, 0.55);
                vec3 color = mix(deep, violet, smoothstep(0.28, 0.78, field));
                color = mix(color, cyan, smoothstep(0.48, 0.78, r.x) * 0.72);
                color += pink * pow(max(0.0, 1.0 - abs(field - 0.52) * 9.0), 3.0) * 0.22;
                color += cyan * ribbon * 0.12;
                float vignette = 1.0 - smoothstep(0.15, 1.1, length(p * vec2(0.72, 0.85)));
                gl_FragColor = vec4(color * vignette, 1.0);
            }
        """
    }
}
