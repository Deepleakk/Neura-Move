package com.neuraproduction.app.render

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * The picture of a real clip, drawn instead of the test pattern.
 *
 * Why a frame at a time and not a decoder pipeline: this reads the frame at the playhead
 * straight from the container, which needs no decoder surface, no extra thread, and no
 * frame queue. It is slower than feeding decoded frames, so playback steps forward as fast
 * as frames can be read, and the interface says so instead of pretending otherwise.
 *
 * Why the bitmap is replaced on the graphics thread: a texture belongs to the graphics
 * context, so uploading from anywhere else would either fail or corrupt the frame.
 */
class VideoLayer {

    private var program = GlProgram.NONE
    private var texture = 0
    private var positionHandle = -1
    private var textureHandle = -1

    private val quad: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD.size * BYTES_PER_FLOAT)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD); position(0) }

    val hasFrame: Boolean
        get() = texture != 0 && program != GlProgram.NONE

    fun create() {
        program = GlProgram.build(TAG, VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == GlProgram.NONE) return
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        textureHandle = GLES20.glGetUniformLocation(program, "uTexture")
    }

    /** Called from the graphics thread with the next frame, or null to go back to the
     * test pattern. */
    fun offer(bitmap: Bitmap?) {
        if (bitmap == null) {
            releaseTexture()
            return
        }
        if (program == GlProgram.NONE) return
        if (texture == 0) {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            texture = ids[0]
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        // The frame is on the graphics chip now, so the copy in memory is waste.
        bitmap.recycle()
    }

    fun draw() {
        if (!hasFrame) return
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(textureHandle, 0)

        quad.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun release() {
        releaseTexture()
        if (program != GlProgram.NONE) GLES20.glDeleteProgram(program)
        program = GlProgram.NONE
    }

    private fun releaseTexture() {
        if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        texture = 0
    }

    private companion object {
        const val TAG = "NeuraVideo"
        const val BYTES_PER_FLOAT = 4

        val QUAD = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )

        // A still frame fills the picture rectangle, which already has the clip's shape,
        // so the texture needs no cropping of its own.
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            varying vec2 vUv;
            void main() {
                vUv = vec2(aPosition.x * 0.5 + 0.5, 0.5 - aPosition.y * 0.5);
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vUv;
            void main() {
                gl_FragColor = vec4(texture2D(uTexture, vUv).rgb, 1.0);
            }
        """
    }
}
