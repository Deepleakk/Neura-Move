package com.neuraproduction.app.render

import android.util.Log
import com.neuraproduction.app.effect.ActiveEffect

/**
 * Draws one frame: the scene, then the effect passes, into whatever surface is
 * current.
 *
 * Why the preview and the export share this: they must show the same picture. Two
 * separate drawing paths is how an effect ends up looking right on screen and
 * wrong in the file, which is the most expensive kind of bug to chase.
 *
 * Why the effect can be skipped: with nothing switched on, the scene is drawn
 * straight to the surface. That path contains no framebuffer, so a problem in the
 * effect chain cannot take the canvas down with it.
 */
class SceneComposer {

    private val scene = SceneContent()
    private val ping = RenderTarget()
    private val pong = RenderTarget()

    private var steps: List<Step> = emptyList()
    private var width = 0
    private var height = 0

    /** False when the scene shaders did not compile, which means an empty picture. */
    val sceneReady: Boolean
        get() = scene.ready

    /**
     * Called on the graphics thread, and only while that thread's graphics context
     * is current, because building a pass compiles a shader. Values are swapped in
     * place; the shader programs are only rebuilt when the set of effects changes,
     * because that happens when a person taps a switch, while values change while a
     * slider is being dragged.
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
    }

    fun resize(width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        scene.resize(this.width, this.height)
        ping.resize(this.width, this.height)
        pong.resize(this.width, this.height)
    }

    fun drawFrame(timeMs: Long) {
        val active = steps.filter { it.pass.ready }
        if (active.isEmpty() || !ping.ready || !pong.ready || !ping.bind()) {
            RenderTarget.unbindToSurface(width, height)
            scene.draw(timeMs)
            return
        }
        scene.draw(timeMs)

        // Each pass reads the previous target and writes the other one, and the
        // last pass writes to the surface itself, so the finished picture never has
        // to be copied again.
        var sourceIsPing = true
        for (index in active.indices) {
            val isLast = index == active.lastIndex
            when {
                isLast -> RenderTarget.unbindToSurface(width, height)
                sourceIsPing -> pong.bind()
                else -> ping.bind()
            }
            val source = if (sourceIsPing) ping.texture else pong.texture
            active[index].pass.draw(source, active[index].values)
            if (!isLast) sourceIsPing = !sourceIsPing
        }
    }

    fun release() {
        releaseSteps()
        scene.release()
        ping.release()
        pong.release()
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
    }
}
