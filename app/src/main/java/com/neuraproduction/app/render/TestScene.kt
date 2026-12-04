package com.neuraproduction.app.render

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sin

/**
 * The scene the timed speed test renders.
 *
 * Why not a flat colour: a still frame is the cheapest input an encoder can get,
 * so it reports a speed no real project can reach. This scene keeps motion and a
 * per-pixel gradient, which gives the encoder real work to do.
 *
 * Why it is still not the real editor: one gradient plus one moving shape does
 * not include vector layers or effect passes, so the measured number is the
 * ceiling of the export path at these settings. The result screen states that
 * limit instead of implying the number applies to a finished project.
 */
class TestScene {

    private var backgroundProgram = GlProgram.NONE
    private var shapeProgram = GlProgram.NONE

    private var backgroundPosition = -1
    private var backgroundAspect = -1
    private var shapePosition = -1
    private var shapeAngle = -1
    private var shapeOffset = -1
    private var shapeAspect = -1
    private var shapeColor = -1

    private val quad: FloatBuffer = floats(
        -1f, -1f,
        1f, -1f,
        -1f, 1f,
        1f, 1f,
    )

    private val triangle: FloatBuffer = floats(
        0f, 0.62f,
        -0.54f, -0.36f,
        0.54f, -0.36f,
    )

    private var width = 1
    private var height = 1

    val ready: Boolean
        get() = backgroundProgram != GlProgram.NONE && shapeProgram != GlProgram.NONE

    fun create() {
        backgroundProgram = GlProgram.build(TAG, BACKGROUND_VERTEX, BACKGROUND_FRAGMENT)
        shapeProgram = GlProgram.build(TAG, SHAPE_VERTEX, SHAPE_FRAGMENT)
        if (!ready) return

        backgroundPosition = GLES20.glGetAttribLocation(backgroundProgram, "aPosition")
        backgroundAspect = GLES20.glGetUniformLocation(backgroundProgram, "uAspect")
        shapePosition = GLES20.glGetAttribLocation(shapeProgram, "aPosition")
        shapeAngle = GLES20.glGetUniformLocation(shapeProgram, "uAngle")
        shapeOffset = GLES20.glGetUniformLocation(shapeProgram, "uOffset")
        shapeAspect = GLES20.glGetUniformLocation(shapeProgram, "uAspect")
        shapeColor = GLES20.glGetUniformLocation(shapeProgram, "uColor")
    }

    fun resize(width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, this.width, this.height)
    }

    fun draw(timeMs: Long) {
        if (!ready) return

        GLES20.glClearColor(CLEAR[0], CLEAR[1], CLEAR[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val aspect = width.toFloat() / height.toFloat()

        GLES20.glUseProgram(backgroundProgram)
        GLES20.glUniform1f(backgroundAspect, aspect)
        quad.position(0)
        GLES20.glVertexAttribPointer(backgroundPosition, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glEnableVertexAttribArray(backgroundPosition)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        val seconds = timeMs / 1000f
        GLES20.glUseProgram(shapeProgram)
        GLES20.glUniform1f(shapeAngle, seconds * TURN_PER_SECOND)
        GLES20.glUniform1f(shapeOffset, SWAY * sin(seconds * SWAY_RATE))
        GLES20.glUniform1f(shapeAspect, aspect)
        GLES20.glUniform3f(shapeColor, SHAPE[0], SHAPE[1], SHAPE[2])
        triangle.position(0)
        GLES20.glVertexAttribPointer(shapePosition, 2, GLES20.GL_FLOAT, false, 0, triangle)
        GLES20.glEnableVertexAttribArray(shapePosition)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    }

    fun release() {
        if (backgroundProgram != GlProgram.NONE) GLES20.glDeleteProgram(backgroundProgram)
        if (shapeProgram != GlProgram.NONE) GLES20.glDeleteProgram(shapeProgram)
        backgroundProgram = GlProgram.NONE
        shapeProgram = GlProgram.NONE
    }

    private fun floats(vararg values: Float): FloatBuffer = ByteBuffer
        .allocateDirect(values.size * BYTES_PER_FLOAT)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(values); position(0) }

    private companion object {
        const val TAG = "NeuraScene"
        const val BYTES_PER_FLOAT = 4

        // Motion matters more than the shape: a moving frame cannot be encoded as
        // a single repeated picture, so the number reflects real encoder work.
        const val TURN_PER_SECOND = 0.9f
        const val SWAY = 0.32f
        const val SWAY_RATE = 1.7f

        // Same white and burgundy as the interface, so the test file looks like
        // this app and not like a random colour bar.
        val CLEAR = floatArrayOf(1f, 1f, 1f)
        val SHAPE = floatArrayOf(0.396f, 0.098f, 0.169f)

        const val BACKGROUND_VERTEX = """
            attribute vec2 aPosition;
            varying vec2 vUv;
            void main() {
                vUv = aPosition * 0.5 + 0.5;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        const val BACKGROUND_FRAGMENT = """
            precision mediump float;
            uniform float uAspect;
            varying vec2 vUv;
            void main() {
                vec3 top = vec3(1.0, 1.0, 1.0);
                vec3 bottom = vec3(0.788, 0.541, 0.631);
                vec3 c = mix(bottom, top, vUv.y);
                float dx = (vUv.x - 0.5) * uAspect;
                float dy = vUv.y - 0.5;
                float vignette = 1.0 - smoothstep(0.35, 0.95, sqrt(dx * dx + dy * dy));
                c *= mix(0.78, 1.0, vignette);
                gl_FragColor = vec4(c, 1.0);
            }
        """

        const val SHAPE_VERTEX = """
            attribute vec2 aPosition;
            uniform float uAngle;
            uniform float uOffset;
            uniform float uAspect;
            varying vec2 vLocal;
            void main() {
                vLocal = aPosition;
                float c = cos(uAngle);
                float s = sin(uAngle);
                vec2 p = vec2(aPosition.x / uAspect, aPosition.y);
                vec2 r = vec2(p.x * c - p.y * s, p.x * s + p.y * c);
                gl_Position = vec4((r.x + uOffset) * uAspect, r.y, 0.0, 1.0);
            }
        """

        const val SHAPE_FRAGMENT = """
            precision mediump float;
            uniform vec3 uColor;
            varying vec2 vLocal;
            void main() {
                gl_FragColor = vec4(uColor * mix(0.82, 1.12, vLocal.y + 0.5), 1.0);
            }
        """
    }
}
