package com.neuraproduction.app.render

import android.content.Context
import android.opengl.GLSurfaceView
import com.neuraproduction.app.effect.ActiveEffect

/**
 * Surface tempat render berjalan.
 *
 * Kenapa versi GLES 2.0: cakupan perangkat paling luas dan cukup untuk seluruh
 * kebutuhan v0 (shader sederhana, satu pass per efek). Naik ke 3.0 hanya kalau ada
 * kebutuhan yang benar-benar menuntutnya.
 * Kenapa RENDERMODE_CONTINUOUSLY: mode on-demand menyembunyikan masalah timing, dan
 * yang diukur di sini justru timing.
 *
 * Semua perubahan (efek, ukuran gambar) dikirim lewat queueEvent: objek grafis cuma
 * boleh disentuh dari thread render, dan queueEvent menaruh pekerjaan itu di thread
 * yang benar.
 */
class NeuraSurfaceView(context: Context) : GLSurfaceView(context) {

    private val renderer = ComposerRenderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun applyEffects(effects: List<ActiveEffect>) {
        queueEvent { renderer.setEffects(effects) }
    }

    fun setPicture(width: Int, height: Int) {
        queueEvent { renderer.setPicture(width, height) }
    }

    /** Hands one decoded frame to the canvas. The surface takes ownership of it. */
    fun setVideoFrame(bitmap: android.graphics.Bitmap?) {
        queueEvent { renderer.offerVideoFrame(bitmap) }
    }

    /** Where the playhead is, and whether the picture should keep moving on its own. */
    fun setTransport(timeMs: Long, playing: Boolean) {
        queueEvent { renderer.setTransport(timeMs, playing) }
    }
}
