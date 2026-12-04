package com.neuraproduction.app.effect

import android.content.Context
import android.util.Log
import org.json.JSONObject

/**
 * One adjustable value of an effect, described by data so the interface can build
 * its own controls. Nothing about a specific effect is written in code.
 */
data class EffectParam(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
) {

    /**
     * The shader uniform this value is pushed into.
     *
     * Why a rule instead of a field in the manifest: one convention ("brightness"
     * becomes uBrightness) cannot disagree with itself. A second name in the file
     * is a second thing to get wrong when an effect is added.
     */
    val uniform: String
        get() = "u" + key.replaceFirstChar { it.uppercaseChar() }

    fun clamp(value: Float): Float = value.coerceIn(min, max)
}

/**
 * An effect as data: its identity, its shader, and the controls it needs.
 *
 * Why effects are data and not classes: adding one has to be adding a file. A new
 * Kotlin class per effect means a new build per effect, and the person making the
 * effect has to touch the application to do it.
 */
data class EffectSpec(
    val id: String,
    val name: String,
    val description: String,
    val fragment: String,
    val params: List<EffectParam>,
) {

    companion object {
        private const val TAG = "NeuraEffect"
        private const val DIR = "effects"
        private const val MANIFEST_SUFFIX = ".json"

        /**
         * Every effect found in the assets folder, in a stable order.
         *
         * Why the folder is listed instead of an index file: an index is one more
         * place that can list an effect that is not there, or forget one that is.
         * A file that fails to load is skipped and logged, so one bad manifest
         * never takes the editor down with it.
         */
        fun loadAll(context: Context): List<EffectSpec> {
            val assets = context.assets
            val names = runCatching { assets.list(DIR)?.toList().orEmpty() }
                .getOrElse {
                    Log.e(TAG, "could not list assets/$DIR: " + it.message)
                    emptyList()
                }

            return names
                .filter { it.endsWith(MANIFEST_SUFFIX) }
                .sorted()
                .mapNotNull { fileName ->
                    runCatching { parse(assets.readText("$DIR/$fileName"), context, fileName) }
                        .onFailure { Log.e(TAG, "skipped $fileName: " + it.message) }
                        .getOrNull()
                }
        }

        private fun parse(text: String, context: Context, fileName: String): EffectSpec {
            val json = JSONObject(text)
            val id = json.getString("id")
            val fragmentName = json.getString("fragment")
            val fragment = context.assets.readText("$DIR/$fragmentName")

            val paramsJson = json.optJSONArray("params")
            val params = ArrayList<EffectParam>()
            for (i in 0 until (paramsJson?.length() ?: 0)) {
                val p = paramsJson!!.getJSONObject(i)
                val param = EffectParam(
                    key = p.getString("key"),
                    label = p.optString("label", p.getString("key")),
                    min = p.getDouble("min").toFloat(),
                    max = p.getDouble("max").toFloat(),
                    default = p.getDouble("default").toFloat(),
                )
                require(param.max > param.min) { "$fileName: ${param.key} has an empty range" }
                require(param.default in param.min..param.max) {
                    "$fileName: ${param.key} default is outside its range"
                }
                params.add(param)
            }
            require(params.isNotEmpty()) { "$fileName has no parameters" }
            require(fragment.contains("uniform")) { "$fragmentName has no uniforms" }

            return EffectSpec(
                id = id,
                name = json.optString("name", id),
                description = json.optString("description", ""),
                fragment = fragment,
                params = params,
            )
        }

        private fun android.content.res.AssetManager.readText(path: String): String =
            open(path).bufferedReader().use { it.readText() }
    }
}
