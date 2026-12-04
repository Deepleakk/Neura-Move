package com.neuraproduction.app.render

import android.opengl.GLES20
import android.util.Log
import com.neuraproduction.app.effect.EffectSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * One effect, drawn as a full screen pass over the picture that came before it.
 *
 * Why the whole picture is redrawn instead of only the part that changed: an
 * effect can move pixels anywhere (a grade changes colour, a blur spreads
 * outward), so the safe assumption is that every pixel is an input.
 */
class EffectPass(private val spec: EffectSpec) {

    private var program = GlProgram.NONE
    private var positionHandle = -1
    private var textureHandle = -1
    private val uniformHandles = HashMap<String, Int>()

    private val quad: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD.size * BYTES_PER_FLOAT)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD); position(0) }

    val ready: Boolean
        get() = program != GlProgram.NONE

    fun create() {
        program = GlProgram.build(TAG + ":" + spec.id, VERTEX_SHADER, spec.fragment)
        if (program == GlProgram.NONE) return

        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        textureHandle = GLES20.glGetUniformLocation(program, "uTexture")
        for (param in spec.params) {
            val location = GLES20.glGetUniformLocation(program, param.uniform)
            if (location < 0) {
                Log.w(
                    TAG,
                    spec.id + ": the shader ignores " + param.uniform +
                        ", so " + param.key + " will do nothing"
                )
            }
            uniformHandles[param.uniform] = location
        }
    }

    fun draw(sourceTexture: Int, uniformValues: Map<String, Float>) {
        if (!ready) return

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sourceTexture)
        GLES20.glUniform1i(textureHandle, 0)

        for (param in spec.params) {
            val handle = uniformHandles[param.uniform] ?: -1
            if (handle >= 0) {
                GLES20.glUniform1f(handle, uniformValues[param.uniform] ?: param.default)
            }
        }

        quad.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun release() {
        if (program != GlProgram.NONE) GLES20.glDeleteProgram(program)
        program = GlProgram.NONE
    }

    private companion object {
        const val TAG = "NeuraEffect"
        const val BYTES_PER_FLOAT = 4

        val QUAD = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )

        // The vertex stage is the same for every effect: take the whole surface and
        // hand the fragment stage the texture coordinate for each pixel.
        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            varying vec2 vUv;
            void main() {
                vUv = aPosition * 0.5 + 0.5;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """
    }
}
