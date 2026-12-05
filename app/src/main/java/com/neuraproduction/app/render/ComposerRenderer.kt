package com.neuraproduction.app.render

import android.opengl.GLSurfaceView
import android.os.SystemClock
import com.neuraproduction.app.effect.ActiveEffect
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Drives the preview canvas.
 *
 * Why the clock is read here instead of counting frames: the scene has motion, and a
 * counter would freeze that motion whenever a frame is late. Wall clock time keeps
 * the preview honest about how the animation moves.
 *
 * Why the picture size is kept here: the surface can change size at any moment (a
 * rotation, a keyboard, a split screen) and the picture size can change too. Holding
 * both and rebuilding when either moves is what keeps the letterbox correct.
 */
class ComposerRenderer : GLSurfaceView.Renderer {

    private val composer = SceneComposer()
    private var effects: List<ActiveEffect> = emptyList()
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var pictureWidth = DEFAULT_PICTURE_WIDTH
    private var pictureHeight = DEFAULT_PICTURE_HEIGHT

    // The editor owns the time now: the picture has to show the moment the playhead is
    // on, and while playing it advances on its own between the editor's updates.
    private var timeMs = 0L
    private var playing = true
    private var lastFrameNs = 0L

    /** Called on the graphics thread. */
    fun setEffects(effects: List<ActiveEffect>) {
        this.effects = effects
        composer.apply(effects)
    }

    /** Called on the graphics thread. The renderer takes ownership of the bitmap. */
    fun offerVideoFrame(bitmap: android.graphics.Bitmap?) {
        composer.offerVideoFrame(bitmap)
    }

    /** Called on the graphics thread. */
    fun setTransport(timeMs: Long, playing: Boolean) {
        this.timeMs = timeMs
        this.playing = playing
    }

    /** Called on the graphics thread. */
    fun setPicture(width: Int, height: Int) {
        pictureWidth = width.coerceAtLeast(1)
        pictureHeight = height.coerceAtLeast(1)
        if (surfaceWidth > 0) {
            composer.resize(surfaceWidth, surfaceHeight, pictureWidth, pictureHeight)
        }
    }

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        lastFrameNs = SystemClock.elapsedRealtimeNanos()

        // A resumed surface gets a brand new graphics context and everything from the
        // old one went with it. Releasing first clears those stale handles, so the
        // targets and shaders are really built again instead of being reused because
        // the size happens to match.
        composer.release()
        composer.create()
        if (effects.isNotEmpty()) composer.apply(effects)
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        surfaceWidth = width
        surfaceHeight = height
        composer.resize(width, height, pictureWidth, pictureHeight)
    }

    override fun onDrawFrame(unused: GL10?) {
        val now = SystemClock.elapsedRealtimeNanos()
        if (lastFrameNs == 0L) lastFrameNs = now
        val deltaMs = (now - lastFrameNs) / 1_000_000L
        lastFrameNs = now
        if (playing) timeMs += deltaMs
        composer.drawFrame(timeMs)
    }

    private companion object {
        // Until projects carry their own size, the picture uses the size the device
        // reports it will export, so the preview shows the shape of the real output.
        const val DEFAULT_PICTURE_WIDTH = 1920
        const val DEFAULT_PICTURE_HEIGHT = 1080
    }
}
