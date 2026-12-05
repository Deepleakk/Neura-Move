package com.neuraproduction.app.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.FrameLayout
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.neuraproduction.app.R
import java.util.Locale

/**
 * The interface language, in one file.
 *
 * Why one file instead of helpers copied into each screen: five copies drift, and a
 * drifting type scale is exactly how an app starts to look assembled rather than
 * designed.
 *
 * The language is editorial print, not a settings panel. What that means here:
 * a serif statement carries the top of each screen, a metadata line runs across the
 * top like a folio, sections are numbered and hang off a short signal rule, and every
 * value sits in a row with its label so the numbers read like a table in a magazine
 * rather than a list of switches.
 *
 * Why the second voice is a serif and not just bigger sans: contrast between a serif
 * headline and a sans table is the oldest editorial pairing there is, and it costs no
 * download because Android ships the family. A single family at a few sizes is
 * exactly what made the first attempt look stiff.
 *
 * Sizes are in sp so a user who raises the system font size gets a larger interface
 * instead of a clipped one.
 */
private const val SIZE_FOLIO = 10f
private const val SIZE_SECTION = 11f
private const val SIZE_HINT = 12f
private const val SIZE_BODY = 14f
private const val SIZE_ROW = 15f
private const val SIZE_CARD = 17f
private const val SIZE_STAT = 46f
private const val SIZE_STAT_UNIT = 17f
private const val SIZE_STATEMENT = 26f

private const val TRACKING_FOLIO = 0.16f
private const val TRACKING_SECTION = 0.16f

private const val TOUCH_DP = 44
private const val DOCK_ITEM_DP = 48

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

private fun Activity.caps(text: String): String = text.uppercase(Locale.US)

/** The build a person is running. Read from the package, never written by hand. */
fun Activity.appVersion(): String = runCatching {
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}.getOrDefault("")

/**
 * The line across the top of every screen: who this is on the left, which build it is
 * on the right, and a two pixel ink rule under it. A folio in print does exactly this
 * job, and it is the cheapest way to make a screen feel composed rather than stacked.
 */
fun Activity.folioLine(left: String, right: String): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(getColor(R.color.paper))
    }
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(24), dp(16), dp(24), dp(6))
    }
    row.addView(
        folioText(left),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    row.addView(folioText(right))
    column.addView(row)
    column.addView(
        View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2))
            setBackgroundColor(getColor(R.color.ink))
        }
    )
    return column
}

private fun Activity.folioText(text: String): TextView = TextView(this).apply {
    this.text = caps(text)
    textSize = SIZE_FOLIO
    letterSpacing = TRACKING_FOLIO
    typeface = NeuraFonts.sansBold
    setTextColor(getColor(R.color.ink_soft))
}

/**
 * The line that closes a page: which build this is, on which device. Real values only,
 * because a colophon that says nothing is decoration.
 */
fun Activity.colophon(text: String): TextView = TextView(this).apply {
    this.text = caps(text)
    textSize = SIZE_FOLIO
    letterSpacing = 0.10f
    typeface = NeuraFonts.sans
    setTextColor(getColor(R.color.ink_soft))
    setPadding(0, dp(22), 0, dp(4))
}

/**
 * The colour field that opens a screen: who this is, what the screen says, and one
 * line of context, all on a solid block.
 *
 * Why a solid block and not a tint or a gradient: one bold flat field gives the screen
 * a focal point and a colour identity at the same time, and flat is the whole
 * direction. It costs nothing and cannot be mistaken for decoration.
 */
fun Activity.masthead(kicker: String, statement: String, deck: String): View {
    val block = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(getColor(R.color.signal_deep))
        setPadding(dp(24), dp(14), dp(24), dp(16))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    block.addView(TextView(this).apply {
        text = caps(kicker)
        textSize = SIZE_FOLIO
        letterSpacing = TRACKING_FOLIO
        typeface = NeuraFonts.sans
        setTextColor(getColor(R.color.on_signal_dim))
    })
    block.addView(TextView(this).apply {
        text = statement
        textSize = SIZE_STATEMENT
        typeface = NeuraFonts.serif
        setTextColor(getColor(R.color.on_signal))
        includeFontPadding = false
        setLineSpacing(0f, 1f)
        setPadding(0, dp(8), 0, dp(6))
    })
    block.addView(TextView(this).apply {
        text = deck
        textSize = SIZE_BODY
        setTextColor(getColor(R.color.on_signal_dim))
        setLineSpacing(dp(2).toFloat(), 1.15f)
    })
    return block
}

/**
 * A box around a group of rows.
 *
 * Why the box is mandatory rather than a matter of taste: without it a section is just
 * more lines in a column, and the eye has nothing to hang a group on.
 */
fun Activity.panel(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = getDrawable(R.drawable.panel)
    setPadding(dp(16), dp(4), dp(16), dp(4))
    layoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )
}

fun LinearLayout.fill(view: View) {
    addView(view, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ))
}

fun Activity.body(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_BODY
    setTextColor(getColor(R.color.ink))
    setLineSpacing(dp(2).toFloat(), 1.15f)
    setPadding(0, dp(6), 0, dp(6))
}

fun Activity.hint(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_HINT
    setTextColor(getColor(R.color.ink_soft))
    setLineSpacing(dp(2).toFloat(), 1.15f)
    setPadding(0, dp(4), 0, dp(4))
}

/**
 * A hung section mark: a short signal rule, the index under it, the name beside it.
 * Numbering is real structure, not decoration: it tells the eye how much is left.
 */
fun Activity.sectionMark(index: String, title: String): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(20), 0, dp(6))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(
        View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(2))
            setBackgroundColor(getColor(R.color.signal))
        }
    )
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(8), 0, 0)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    row.addView(TextView(this).apply {
        text = index
        textSize = SIZE_SECTION
        letterSpacing = 0.10f
        typeface = NeuraFonts.sansBold
        fontFeatureSettings = "tnum"
        setTextColor(getColor(R.color.signal))
        setPadding(0, 0, dp(12), 0)
    })
    row.addView(TextView(this).apply {
        text = caps(title)
        textSize = SIZE_SECTION
        letterSpacing = TRACKING_SECTION
        typeface = NeuraFonts.sansBold
        setTextColor(getColor(R.color.ink_soft))
    })
    column.addView(row)
    return column
}

/** A hairline. Separates by structure instead of by colour or a box. */
fun Activity.rule(): View = View(this).apply {
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    setBackgroundColor(getColor(R.color.line))
}

private fun Activity.rowLabel(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_BODY
    setTextColor(getColor(R.color.ink_soft))
}

private fun Activity.rowValue(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_ROW
    typeface = NeuraFonts.sansBold
    setTextColor(getColor(R.color.ink))
    // Tabular figures: a value that changes while it is read (a frame rate, a timer)
    // must not make the row jump sideways.
    fontFeatureSettings = "tnum"
    gravity = Gravity.END
}

/** Label left, value right, hairline under. The mark this app repeats. */
fun Activity.measureRow(label: String, value: String): View = measureRow(label, value, R.color.ink)

fun Activity.measureRow(label: String, value: String, valueColour: Int): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(
                rowLabel(label),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(rowValue(value).apply { setTextColor(getColor(valueColour)) })
        }
    )
    column.addView(rule())
    return column
}

/** The big number and the text views that carry it, so a run can fill them in. */
class StatBlock(val view: View, val number: TextView, val unit: TextView)

/** A big number with its unit set in italic serif. The number is the content; the
 * unit is a caption, so it is not the same size and not the same voice. */
fun Activity.statBlock(number: String, unit: String): StatBlock {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.BOTTOM
        setPadding(0, dp(14), 0, 0)
    }
    val numberView = TextView(this).apply {
        text = number
        textSize = SIZE_STAT
        typeface = NeuraFonts.sans
        setTextColor(getColor(R.color.ink))
        fontFeatureSettings = "tnum"
        includeFontPadding = false
    }
    val unitView = TextView(this).apply {
        text = unit
        textSize = SIZE_STAT_UNIT
        typeface = NeuraFonts.serifItalic
        setTextColor(getColor(R.color.ink_soft))
        includeFontPadding = false
        setPadding(dp(10), 0, 0, dp(8))
    }
    row.addView(numberView)
    row.addView(unitView)
    return StatBlock(row, numberView, unitView)
}

/** An entry in a list: name in serif, metadata under it, hairline under that. */
fun Activity.editorialCard(title: String, meta: String): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(TextView(this).apply {
        text = title
        textSize = SIZE_CARD
        typeface = NeuraFonts.serif
        setTextColor(getColor(R.color.ink))
        setPadding(0, dp(10), 0, dp(2))
    })
    column.addView(hint(meta))
    column.addView(rule())
    return column
}

/**
 * A label with its control on the right and a hairline under. Used where the control
 * shows its own state (a switch), so there is no separate value to print.
 */
fun Activity.toggleRow(label: String, control: View): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(
                rowLabel(label),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(control)
        }
    )
    column.addView(rule())
    return column
}

/**
 * A label and a value with a rule, and no control: for a number that changes on its own,
 * such as where the playhead is.
 */
fun Activity.readoutRow(label: String, value: String): ControlRow {
    val valueView = rowValue(value)
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(
                rowLabel(label),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(valueView)
        }
    )
    column.addView(rule())
    return ControlRow(column, valueView)
}

/** The row and the text view that carries its value, so a slider can update it. */
class ControlRow(val view: View, val value: TextView)

/**
 * Label and current value on one line, the control under it, hairline under that.
 * Used for sliders, where the value cannot be read off the control itself.
 */
fun Activity.controlRow(label: String, value: String, control: View): ControlRow {
    val valueView = rowValue(value)
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(2))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(
                rowLabel(label),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(valueView)
        }
    )
    column.addView(control)
    column.addView(rule())
    return ControlRow(column, valueView)
}

private fun Activity.button(text: String, background: Int, textColor: Int, onClick: () -> Unit): Button =
    Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = SIZE_BODY - 1f
        typeface = NeuraFonts.sansBold
        setTextColor(textColor)
        setBackgroundResource(background)
        // Material buttons carry an elevation animator. Flat surfaces with floating
        // buttons would contradict the whole idea, so it is removed.
        stateListAnimator = null
        minHeight = dp(TOUCH_DP)
        minimumHeight = dp(TOUCH_DP)
        setPadding(dp(18), 0, dp(18), 0)
        setOnClickListener { onClick() }
    }

fun Activity.secondaryButton(text: String, onClick: () -> Unit): Button =
    button(text, R.drawable.button_secondary, getColor(R.color.ink), onClick)

/**
 * The floating dock: one raised box holding the two tabs and the single action that
 * creates a project.
 *
 * Why it floats and why it is one box: it belongs to the app rather than to the list
 * behind it, so it stays put while the content scrolls under it, and grouping the tabs
 * with the action says that they are the same kind of thing: where you are, and how you
 * start something new.
 *
 * Why only one action button, on the right: two identical buttons on both sides asked
 * the person to choose between two things that did the same thing.
 */
fun Activity.dockBox(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    background = getDrawable(R.drawable.dock)
    // Elevation is the one shadow in the app, and it is here because the dock really
    // does sit above the content. Nothing else overlaps anything.
    elevation = dp(8).toFloat()
    setPadding(dp(8), dp(6), dp(8), dp(6))
    layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply {
        gravity = Gravity.BOTTOM
        setMargins(dp(16), 0, dp(16), dp(16))
    }
}

/** A tab inside the floating dock: an icon, filled when it is the open one. */
fun Activity.dockTab(icon: Int, label: String, active: Boolean, onClick: () -> Unit): View {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        contentDescription = label
        setPadding(0, dp(10), 0, dp(10))
        background = if (active) getDrawable(R.drawable.tab_active) else null
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, dp(DOCK_ITEM_DP), 1f)
    }
    box.addView(ImageView(this).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        // The vector is white by design so one asset works filled and on paper: here it
        // is tinted instead of shipping two copies.
        setColorFilter(getColor(if (active) R.color.on_signal else R.color.ink_soft))
        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
    })
    return box
}

/** The one action in the dock: a filled square that starts a project. */
fun Activity.dockAction(description: String, onClick: () -> Unit): View {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        contentDescription = description
        background = getDrawable(R.drawable.box_cta)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(DOCK_ITEM_DP), dp(DOCK_ITEM_DP))
    }
    box.addView(TextView(this).apply {
        text = "+"
        textSize = 24f
        typeface = NeuraFonts.sans
        setTextColor(getColor(R.color.on_signal))
        includeFontPadding = false
    })
    return box
}

/**
 * An action drawn as a box: a title, a line saying what happens, and the whole block is
 * the control.
 *
 * Why a box and not a button: a stock button says "here is a verb". A box has room to
 * say what the verb does, and it gives the screen something to look at instead of a row
 * of identical pills.
 */
fun Activity.ctaBox(title: String, line: String, onClick: () -> Unit): View {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        isClickable = true
        isFocusable = true
        background = getDrawable(R.drawable.box_cta)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    box.addView(TextView(this).apply {
        text = title
        textSize = SIZE_CARD
        typeface = NeuraFonts.serif
        setTextColor(getColor(R.color.on_signal))
        includeFontPadding = false
    })
    box.addView(TextView(this).apply {
        text = line
        textSize = SIZE_HINT
        setTextColor(getColor(R.color.on_signal_dim))
        setPadding(0, dp(6), 0, 0)
    })
    return box
}

/**
 * A step in a short list: a box that is filled when the step is done, the step name, and
 * one line of state that comes from something real.
 *
 * Why a filled square instead of a tick glyph: a tick is a symbol that has to be read as
 * a tick, while a filled block reads as done at a glance, and the state line underneath
 * says what "done" actually means here.
 */
fun Activity.stepRow(
    index: String,
    title: String,
    state: String,
    done: Boolean,
    onClick: () -> Unit,
): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        isClickable = true
        isFocusable = true
        setPadding(0, dp(10), 0, dp(10))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    row.addView(
        View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { rightMargin = dp(10) }
            background = getDrawable(if (done) R.drawable.box_dot_on else R.drawable.box_dot_off)
        }
    )
    row.addView(
        TextView(this).apply {
            text = caps(title)
            textSize = SIZE_SECTION
            letterSpacing = TRACKING_SECTION
            typeface = NeuraFonts.sansBold
            setTextColor(if (done) getColor(R.color.signal) else getColor(R.color.ink_soft))
        },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    row.addView(
        TextView(this).apply {
            text = index
            textSize = SIZE_SECTION
            letterSpacing = 0.10f
            typeface = NeuraFonts.sans
            fontFeatureSettings = "tnum"
            setTextColor(getColor(R.color.ink_soft))
        }
    )
    column.addView(row)
    column.addView(
        TextView(this).apply {
            text = state
            textSize = SIZE_HINT
            setTextColor(getColor(R.color.ink))
            setPadding(dp(22), dp(4), 0, 0)
        }
    )
    column.addView(rule())
    return column
}

/** The same idea in paper: an outlined box that does something when pressed. */
fun Activity.actionBox(title: String, line: String, onClick: () -> Unit): View {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        isClickable = true
        isFocusable = true
        background = getDrawable(R.drawable.box_action)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    box.addView(TextView(this).apply {
        text = title
        textSize = SIZE_CARD
        typeface = NeuraFonts.serif
        setTextColor(getColor(R.color.ink))
        includeFontPadding = false
    })
    box.addView(TextView(this).apply {
        text = line
        textSize = SIZE_HINT
        setTextColor(getColor(R.color.ink_soft))
        setPadding(0, dp(6), 0, 0)
    })
    return box
}

enum class Tone { NEUTRAL, GOOD, BAD }

/** A state word. The colour supports the word; it never replaces it, because a state
 * that is only a colour cannot be read by everyone. */
fun Activity.stateWord(text: String, tone: Tone): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_BODY - 1f
    typeface = NeuraFonts.sans
    setTextColor(
        getColor(
            when (tone) {
                Tone.NEUTRAL -> R.color.ink_soft
                Tone.GOOD -> R.color.signal
                Tone.BAD -> R.color.danger
            }
        )
    )
    setPadding(0, dp(4), 0, dp(4))
}