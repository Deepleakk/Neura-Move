package com.neuraproduction.app.render

import android.opengl.GLSurfaceView
import android.os.SystemClock
import com.neuraproduction.app.effect.ActiveEffect
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Drives the preview canvas.
 *
 * Why the clock is read here instead of counting frames: the scene has motion, and
 * a counter would freeze that motion whenever a frame is late. Wall clock time
 * keeps the preview honest about how the animation moves.
 */
class ComposerRenderer : GLSurfaceView.Renderer {

    private val composer = SceneComposer()
    private var effects: List<ActiveEffect> = emptyList()
    private var startedNs = SystemClock.elapsedRealtimeNanos()

    /** Called on the graphics thread. */
    fun setEffects(effects: List<ActiveEffect>) {
        this.effects = effects
        composer.apply(effects)
    }

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        startedNs = SystemClock.elapsedRealtimeNanos()

        // A resumed surface gets a brand new graphics context and everything from
        // the old one went with it. Releasing first clears those stale handles, so
        // the targets and shaders are really built again instead of being reused
        // because the size happens to match.
        composer.release()
        composer.create()
        if (effects.isNotEmpty()) composer.apply(effects)
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        composer.resize(width, height)
    }

    override fun onDrawFrame(unused: GL10?) {
        val elapsedMs = (SystemClock.elapsedRealtimeNanos() - startedNs) / 1_000_000L
        composer.drawFrame(elapsedMs)
    }
}
