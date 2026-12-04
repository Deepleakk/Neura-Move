package com.neuraproduction.app.effect

import android.content.Context

/**
 * The user's settings for one effect: on or off, and where each control sits.
 *
 * Why this is separate from the manifest: the manifest says what an effect can
 * do, this says what the user chose. Mixing them means an effect update silently
 * resets the user's work.
 */
data class EffectChoice(
    val id: String,
    val enabled: Boolean,
    val values: Map<String, Float>,
) {

    fun valueOf(param: EffectParam): Float = param.clamp(values[param.key] ?: param.default)

    fun save(context: Context) {
        val editor = prefs(context).edit().putBoolean(enabledKey(id), enabled)
        for ((key, value) in values) editor.putFloat(valueKey(id, key), value)
        editor.apply()
    }

    companion object {
        private const val PREFS = "effects"

        private fun enabledKey(id: String) = "enabled.$id"
        private fun valueKey(id: String, key: String) = "value.$id.$key"

        fun load(context: Context, spec: EffectSpec): EffectChoice {
            val p = prefs(context)
            val values = LinkedHashMap<String, Float>()
            for (param in spec.params) {
                values[param.key] = param.clamp(p.getFloat(valueKey(spec.id, param.key), param.default))
            }
            return EffectChoice(
                id = spec.id,
                enabled = p.getBoolean(enabledKey(spec.id), false),
                values = values,
            )
        }

        private fun prefs(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}

/**
 * An effect plus the settings to run it with, holding everything the renderer
 * needs and nothing that needs a screen. The preview and the exporter both take
 * a list of these, which is what keeps them drawing the same picture.
 */
data class ActiveEffect(
    val spec: EffectSpec,
    val enabled: Boolean,
    val values: Map<String, Float>,
) {

    fun uniformValues(): Map<String, Float> {
        val out = LinkedHashMap<String, Float>(spec.params.size)
        for (param in spec.params) {
            out[param.uniform] = param.clamp(values[param.key] ?: param.default)
        }
        return out
    }

    companion object {
        fun of(spec: EffectSpec, choice: EffectChoice, enabled: Boolean = choice.enabled) =
            ActiveEffect(spec, enabled, choice.values)

        /** What the renderer should run: only the effects the user switched on. */
        fun enabledOf(context: Context, specs: List<EffectSpec>): List<ActiveEffect> =
            specs.map { of(it, EffectChoice.load(context, it)) }.filter { it.enabled }
    }
}
