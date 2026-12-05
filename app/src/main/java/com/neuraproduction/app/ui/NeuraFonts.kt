package com.neuraproduction.app.ui

import android.content.Context
import android.graphics.Typeface

/**
 * The two voices come from files inside the app, not from system family names.
 *
 * Why: on the phone this is built for, every system family name resolved to the same
 * font, so the serif statement and the sans table rendered identically and the whole
 * contrast the interface is built on disappeared. A bundled font cannot be swapped out
 * by the device.
 *
 * Why it is installed once from the application object and read as a property: a
 * typeface is not tied to a screen, and passing a context into every label helper only
 * created chances to pass the wrong one.
 */
object NeuraFonts {

    private var serifFace: Typeface? = null
    private var serifItalicFace: Typeface? = null
    private var sansFace: Typeface? = null
    private var sansBoldFace: Typeface? = null

    fun install(context: Context) {
        if (serifFace != null) return
        val assets = context.assets
        serifFace = runCatching {
            Typeface.createFromAsset(assets, "fonts/NeuraSerif-Bold.ttf")
        }.getOrNull()
        sansFace = runCatching {
            Typeface.createFromAsset(assets, "fonts/NeuraSans-Regular.ttf")
        }.getOrNull()
        serifItalicFace = serifFace?.let { Typeface.create(it, Typeface.ITALIC) }
        sansBoldFace = sansFace?.let { Typeface.create(it, Typeface.BOLD) }
    }

    /** Fallbacks keep a missing asset from taking the interface down with it. */
    val serif: Typeface
        get() = serifFace ?: Typeface.DEFAULT_BOLD
    val serifItalic: Typeface
        get() = serifItalicFace ?: Typeface.DEFAULT_BOLD
    val sans: Typeface
        get() = sansFace ?: Typeface.DEFAULT
    val sansBold: Typeface
        get() = sansBoldFace ?: Typeface.DEFAULT_BOLD
}