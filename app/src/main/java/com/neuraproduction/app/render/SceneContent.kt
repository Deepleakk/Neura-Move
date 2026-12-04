package com.neuraproduction.app.render

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sin

/**
 * What the canvas and the export both draw, until a real timeline exists.
 *
 * Why a test pattern of flat blocks: a still frame is the cheapest input an encoder
 * can get, so a speed test built on one would report a number no real project can
 * reach. Flat blocks give it hard edges, and the moving shape gives it motion.
 *
 * Why no gradient anywhere: the app is flat by decision, and a placeholder that
 * leans on a gradient would make the canvas look like a different product the day a
 * real video is loaded.
 *
 * Why this class never clears or sets a viewport: the composer owns the surface, the
 * letterbox and the clear colour. Two owners of the same state is how a frame ends
 * up drawn into the wrong rectangle.
 */
class SceneContent {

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

    private var aspect = 16f / 9f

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

    fun setPicture(width: Int, height: Int) {
        aspect = if (height <= 0) 16f / 9f else width.toFloat() / height.toFloat()
    }

    fun draw(timeMs: Long) {
        if (!ready) return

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

        // Motion matters more than the shape: a moving frame cannot be encoded as one
        // repeated picture, so the number reflects real encoder work.
        const val TURN_PER_SECOND = 0.9f
        const val SWAY = 0.32f
        const val SWAY_RATE = 1.7f

        val SHAPE = floatArrayOf(0.09f, 0.09f, 0.10f)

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
                // Flat concentric bands, no gradient: hard edges moving under the
                // shape give the encoder real work, and the light centre keeps the
                // dark shape readable over it.
                vec2 p = (vUv - 0.5) * vec2(uAspect, 1.0);
                float box = max(abs(p.x), abs(p.y));
                vec3 light = vec3(0.98, 0.98, 0.97);
                vec3 dim = vec3(0.88, 0.87, 0.85);
                vec3 signal = vec3(0.06, 0.46, 0.43);
                vec3 ink = vec3(0.09, 0.09, 0.10);
                vec3 c = light;
                c = mix(c, dim, step(0.20, box) * step(box, 0.30));
                c = mix(c, signal, step(0.34, box) * step(box, 0.46));
                c = mix(c, ink, step(0.50, box));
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
                gl_FragColor = vec4(uColor * mix(0.85, 1.10, vLocal.y + 0.5), 1.0);
            }
        """
    }
}
