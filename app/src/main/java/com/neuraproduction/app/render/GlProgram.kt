package com.neuraproduction.app.render

import android.opengl.GLES20
import android.util.Log

/**
 * Shader plumbing shared by every render path.
 *
 * Why one place: the encoder draws through a different EGL context than the
 * preview, but both must compile the same sources. A shader error that only
 * shows up during an export would otherwise look like a black video with no
 * explanation. Every failure logs the stage and the driver's own info log.
 */
object GlProgram {

    const val NONE = 0

    fun build(tag: String, vertexSource: String, fragmentSource: String): Int {
        val vertex = compile(tag, GLES20.GL_VERTEX_SHADER, "vertex", vertexSource)
        val fragment = compile(tag, GLES20.GL_FRAGMENT_SHADER, "fragment", fragmentSource)
        if (vertex == NONE || fragment == NONE) {
            if (vertex != NONE) GLES20.glDeleteShader(vertex)
            if (fragment != NONE) GLES20.glDeleteShader(fragment)
            return NONE
        }

        val id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, vertex)
        GLES20.glAttachShader(id, fragment)
        GLES20.glLinkProgram(id)

        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        if (status[0] != GLES20.GL_TRUE) {
            Log.e(tag, "program link failed: " + GLES20.glGetProgramInfoLog(id))
            GLES20.glDeleteProgram(id)
            return NONE
        }
        return id
    }

    private fun compile(tag: String, type: Int, stage: String, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source)
        GLES20.glCompileShader(id)

        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            Log.e(tag, "$stage shader compile failed: " + GLES20.glGetShaderInfoLog(id))
            GLES20.glDeleteShader(id)
            return NONE
        }
        return id
    }
}
