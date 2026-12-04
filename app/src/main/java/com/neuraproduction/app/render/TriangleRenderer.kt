package com.neuraproduction.app.render

import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Render pertama: satu segitiga dari vertex shader sederhana.
 *
 * Tujuannya bukan segitiganya, tapi membuktikan jalur lengkapnya hidup:
 * EGL context -> compile shader -> upload vertex -> draw -> tampil di layar.
 * Semua fitur 3D nanti lewat jalur ini, jadi kalau tahap ini salah, tahap
 * berikutnya mustahil dibangun.
 */
class TriangleRenderer(clearColor: Int, fillColor: Int) : GLSurfaceView.Renderer {

    private val clear = floatArrayOf(
        Color.red(clearColor) / 255f,
        Color.green(clearColor) / 255f,
        Color.blue(clearColor) / 255f,
    )

    private val fill = floatArrayOf(
        Color.red(fillColor) / 255f,
        Color.green(fillColor) / 255f,
        Color.blue(fillColor) / 255f,
    )

    private val vertices = floatArrayOf(
        0.00f, 0.62f,
        -0.54f, -0.36f,
        0.54f, -0.36f,
    )

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * BYTES_PER_FLOAT)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(vertices); position(0) }

    private var program = 0
    private var positionHandle = -1
    private var colorHandle = -1

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(clear[0], clear[1], clear[2], 1f)

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) {
            Log.e(TAG, "shader program gagal dibuat, frame akan kosong")
            return
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(unused: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (program == 0 || positionHandle < 0) return

        GLES20.glUseProgram(program)
        GLES20.glUniform4f(colorHandle, fill[0], fill[1], fill[2], 1f)

        vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    }

    private fun buildProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compile(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragment = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (vertex == 0 || fragment == 0) return 0

        val id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, vertex)
        GLES20.glAttachShader(id, fragment)
        GLES20.glLinkProgram(id)

        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            Log.e(TAG, "link gagal: " + GLES20.glGetProgramInfoLog(id))
            GLES20.glDeleteProgram(id)
            return 0
        }
        return id
    }

    private fun compile(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source)
        GLES20.glCompileShader(id)

        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            Log.e(TAG, "compile gagal: " + GLES20.glGetShaderInfoLog(id))
            GLES20.glDeleteShader(id)
            return 0
        }
        return id
    }

    private companion object {
        const val TAG = "NeuraRenderer"
        const val BYTES_PER_FLOAT = 4

        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            void main() {
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            void main() {
                gl_FragColor = uColor;
            }
        """
    }
}
