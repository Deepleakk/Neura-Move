package com.neuraproduction.app.render

import android.opengl.GLES20
import android.util.Log
import com.neuraproduction.app.effect.ActiveEffect

/**
 * Draws one frame: the surface, the picture inside it, then the effect passes.
 *
 * Why the preview and the export share this: they must show the same picture. Two
 * separate drawing paths is how an effect ends up looking right on screen and wrong
 * in the file, which is the most expensive kind of bug to chase.
 *
 * Why the picture is letterboxed on a neutral grey: the surface is usually a
 * different shape than the project, and the app has to be honest about that instead
 * of stretching the frame. The grey is neutral on purpose, because a picture judged
 * against a coloured surround is judged wrongly. In an export the surface and the
 * picture are the same size, so no grey is ever visible in the file.
 *
 * Why the effect can be skipped: with nothing switched on, the picture is drawn
 * straight to the surface. That path contains no framebuffer, so a problem in the
 * effect chain cannot take the canvas down with it.
 */
class SceneComposer {

    private val scene = SceneContent()
    private val video = VideoLayer()
    private val ping = RenderTarget()
    private val pong = RenderTarget()

    private var steps: List<Step> = emptyList()
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var pictureWidth = 1920
    private var pictureHeight = 1080

    /** False when the scene shaders did not compile, which means an empty picture. */
    val sceneReady: Boolean
        get() = scene.ready

    fun resize(surfaceWidth: Int, surfaceHeight: Int, pictureWidth: Int, pictureHeight: Int) {
        this.surfaceWidth = surfaceWidth.coerceAtLeast(1)
        this.surfaceHeight = surfaceHeight.coerceAtLeast(1)
        this.pictureWidth = pictureWidth.coerceAtLeast(1)
        this.pictureHeight = pictureHeight.coerceAtLeast(1)
        scene.setPicture(this.pictureWidth, this.pictureHeight)
        ping.resize(this.pictureWidth, this.pictureHeight)
        pong.resize(this.pictureWidth, this.pictureHeight)
    }

    /**
     * Called on the graphics thread, and only while that thread's graphics context is
     * current, because building a pass compiles a shader. Values are swapped in place;
     * the shader programs are only rebuilt when the set of effects changes, because
     * that happens when a person taps a switch, while values change while a slider is
     * being dragged.
     */
    fun apply(effects: List<ActiveEffect>) {
        val wanted = effects.filter { it.enabled }
        val sameShape = wanted.size == steps.size &&
            wanted.indices.all { wanted[it].spec.id == steps[it].effectId }

        if (sameShape) {
            for (index in wanted.indices) steps[index].values = wanted[index].uniformValues()
            return
        }

        releaseSteps()
        steps = wanted.map { effect ->
            Step(
                effectId = effect.spec.id,
                pass = EffectPass(effect.spec).also { it.create() },
                values = effect.uniformValues(),
            )
        }
        if (steps.any { !it.pass.ready }) {
            Log.e(TAG, "an effect shader did not compile, that effect will be skipped")
        }
    }

    fun create() {
        scene.create()
        video.create()
    }

    /** The frame at the playhead, or null to fall back to the test pattern. Called from
     * the graphics thread. */
    fun offerVideoFrame(bitmap: android.graphics.Bitmap?) {
        video.offer(bitmap)
    }

    fun drawFrame(timeMs: Long) {
        // Clear the whole surface first: the area outside the picture keeps the frame
        // colour, so it stays part of the frame when the passes run.
        GLES20.glClearColor(FRAME_RED, FRAME_GREEN, FRAME_BLUE, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val rect = pictureRect()
        val active = steps.filter { it.pass.ready }
        if (active.isEmpty() || !ping.ready || !pong.ready || !ping.bind()) {
            RenderTarget.unbindToSurface(surfaceWidth, surfaceHeight)
            GLES20.glViewport(rect[0], rect[1], rect[2], rect[3])
            drawContent(timeMs)
            return
        }

        drawContent(timeMs)

        // Each pass reads the previous target and writes the other one, and the last
        // pass writes to the surface itself, so the finished picture never has to be
        // copied again.
        var sourceIsPing = true
        for (index in active.indices) {
            val isLast = index == active.lastIndex
            when {
                isLast -> {
                    RenderTarget.unbindToSurface(surfaceWidth, surfaceHeight)
                    GLES20.glViewport(rect[0], rect[1], rect[2], rect[3])
                }
                sourceIsPing -> pong.bind()
                else -> ping.bind()
            }
            val source = if (sourceIsPing) ping.texture else pong.texture
            active[index].pass.draw(source, active[index].values)
            if (!isLast) sourceIsPing = !sourceIsPing
        }
    }

    /** A real clip replaces the test pattern: the pattern exists to have something to
     * measure and to look at, and it has no business sitting under someone's footage. */
    private fun drawContent(timeMs: Long) {
        if (video.hasFrame) video.draw() else scene.draw(timeMs)
    }

    fun release() {
        releaseSteps()
        video.release()
        scene.release()
        ping.release()
        pong.release()
    }

    /**
     * The picture inside the surface, as left, bottom, width, height, centred and
     * keeping the project's shape. When the two match, this is the whole surface.
     */
    private fun pictureRect(): IntArray {
        val surfaceAspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        val pictureAspect = pictureWidth.toFloat() / pictureHeight.toFloat()
        return when {
            pictureAspect > surfaceAspect -> {
                val height = (surfaceWidth / pictureAspect).toInt().coerceAtLeast(1)
                intArrayOf(0, (surfaceHeight - height) / 2, surfaceWidth, height)
            }
            pictureAspect < surfaceAspect -> {
                val width = (surfaceHeight * pictureAspect).toInt().coerceAtLeast(1)
                intArrayOf((surfaceWidth - width) / 2, 0, width, surfaceHeight)
            }
            else -> intArrayOf(0, 0, surfaceWidth, surfaceHeight)
        }
    }

    private fun releaseSteps() {
        steps.forEach { it.pass.release() }
        steps = emptyList()
    }

    private data class Step(
        val effectId: String,
        val pass: EffectPass,
        var values: Map<String, Float>,
    )

    private companion object {
        const val TAG = "NeuraComposer"

        // The frame around the picture, matching canvas_frame in the palette. A mid
        // neutral grey, because that is the surround an image is judged against:
        // white makes a picture look darker, black makes it look lighter, and grey
        // biases it least. It also has to differ from the picture itself, or the
        // letterbox edge disappears.
        const val FRAME_RED = 0.431f
        const val FRAME_GREEN = 0.431f
        const val FRAME_BLUE = 0.451f
    }
}
