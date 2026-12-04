package com.neuraproduction.app.render

import android.opengl.GLES20
import android.util.Log

/**
 * A texture the graphics chip can draw into, with the framebuffer that makes it a
 * drawing target.
 *
 * Why this exists: an effect reads the finished picture and writes a new one, so
 * the picture has to live somewhere the shader can sample. Without it, effects
 * would have to read from the screen itself, which phones do not allow.
 */
class RenderTarget {

    var texture = 0
        private set
    private var framebuffer = 0
    private var width = 0
    private var height = 0

    val ready: Boolean
        get() = framebuffer != 0 && texture != 0

    fun resize(width: Int, height: Int): Boolean {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        if (framebuffer != 0 && w == this.width && h == this.height) return true
        release()
        this.width = w
        this.height = h

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        texture = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val buffers = IntArray(1)
        GLES20.glGenFramebuffers(1, buffers, 0)
        framebuffer = buffers[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0
        )

        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            Log.e(TAG, "framebuffer incomplete at " + w + "x" + h + ", status 0x" + Integer.toHexString(status))
            release()
            return false
        }
        return true
    }

    /** Makes this target current. False means it was never built, so the caller
     * must draw somewhere else instead of drawing into nothing. */
    fun bind(): Boolean {
        if (framebuffer == 0) return false
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glViewport(0, 0, width, height)
        return true
    }

    fun release() {
        if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
        if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        framebuffer = 0
        texture = 0
        width = 0
        height = 0
    }

    companion object {
        private const val TAG = "NeuraTarget"

        /** Back to the surface the caller owns: the screen, or the encoder. */
        fun unbindToSurface(width: Int, height: Int) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, width, height)
        }
    }
}
