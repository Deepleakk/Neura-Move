package com.neuraproduction.app.render

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.util.Log
import android.view.Surface

/**
 * An EGL window surface on a Surface we do not own, used to draw straight into
 * a MediaCodec input surface.
 *
 * Why EGL by hand instead of GLSurfaceView: GLSurfaceView owns its own surface
 * and its own render thread. An export needs the drawing to happen on the thread
 * that encodes, because frames are pushed one by one and each one carries its own
 * presentation time. GLSurfaceView cannot be told "draw exactly this frame at
 * this timestamp".
 *
 * Why EGL_RECORDABLE_ANDROID: without it, some drivers hand back a buffer layout
 * the encoder cannot read, and the failure appears later as a corrupt video
 * instead of an error here.
 */
class EglWindowSurface(private val surface: Surface) {

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    fun connect() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) fail("eglGetDisplay")

        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) fail("eglInitialize")

        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        if (!EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) || count[0] == 0) {
            fail("eglChooseConfig")
        }
        val config = configs[0] ?: fail("eglChooseConfig, no config for this surface")

        context = EGL14.eglCreateContext(
            display, config, EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
        )
        if (context == EGL14.EGL_NO_CONTEXT) fail("eglCreateContext")

        eglSurface = EGL14.eglCreateWindowSurface(
            display, config, surface, intArrayOf(EGL14.EGL_NONE), 0
        )
        if (eglSurface == EGL14.EGL_NO_SURFACE) fail("eglCreateWindowSurface")

        Log.i(TAG, "encoder surface connected, EGL " + version[0] + "." + version[1])
    }

    fun makeCurrent() {
        if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) fail("eglMakeCurrent")
    }

    /**
     * The timestamp the encoder writes into the file. Frames are encoded as fast
     * as the phone allows, so wall clock time and video time are different things:
     * this is what keeps the output at the requested frame rate.
     */
    fun setPresentationTime(nanoseconds: Long) {
        EGLExt.eglPresentationTimeANDROID(display, eglSurface, nanoseconds)
    }

    fun swap(): Boolean = EGL14.eglSwapBuffers(display, eglSurface)

    fun release() {
        if (display != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(
                display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT
            )
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
        display = EGL14.EGL_NO_DISPLAY
        context = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }

    private fun fail(step: String): Nothing {
        val error = EGL14.eglGetError()
        val message = step + " failed, EGL error 0x" + Integer.toHexString(error)
        Log.e(TAG, message)
        throw IllegalStateException(message)
    }

    private companion object {
        const val TAG = "NeuraEgl"
        const val EGL_RECORDABLE_ANDROID = 0x3142
    }
}
