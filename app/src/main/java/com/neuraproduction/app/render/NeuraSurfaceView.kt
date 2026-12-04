package com.neuraproduction.app.render

import android.content.Context
import android.opengl.GLSurfaceView

/**
 * Surface tempat render berjalan.
 *
 * Kenapa versi GLES 2.0: cakupan perangkat paling luas dan cukup untuk seluruh
 * kebutuhan v0 (shader sederhana, satu pass). Naik ke 3.0 hanya kalau ada
 * kebutuhan yang benar-benar menuntutnya.
 * Kenapa RENDERMODE_CONTINUOUSLY: tahap ini mengukur apakah frame benar-benar
 * tergambar; mode on-demand menyembunyikan masalah timing.
 */
class NeuraSurfaceView(
    context: Context,
    clearColor: Int,
    fillColor: Int,
) : GLSurfaceView(context) {

    init {
        setEGLContextClientVersion(2)
        setRenderer(TriangleRenderer(clearColor, fillColor))
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
