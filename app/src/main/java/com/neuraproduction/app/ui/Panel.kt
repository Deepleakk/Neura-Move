package com.neuraproduction.app.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.neuraproduction.app.R
import java.util.Locale

/**
 * The interface language, in one file.
 *
 * Why one file instead of helpers copied into each screen: five copies drift, and
 * a drifting type scale is exactly how an app starts to look assembled rather
 * than designed. Every screen builds its controls from here.
 *
 * The repeated element is the measurement row: a label on the left, its value on
 * the right in tabular figures, a hairline underneath. It is the app's identity
 * mark, and it is the shape of the content: this app answers questions with
 * numbers (fps, bitrate, resolution, time), so the row that shows a number is the
 * thing worth repeating.
 *
 * Sizes are in sp so a user who raises the system font size gets a larger
 * interface instead of a clipped one.
 */
private const val SIZE_SECTION = 11f
private const val SIZE_HINT = 12f
private const val SIZE_BODY = 13f
private const val SIZE_ROW = 15f
private const val SIZE_TITLE = 22f
private const val SIZE_READOUT = 34f

/** Wide tracking on small capitals, the way a faceplate is labelled. */
private const val TRACKING_SECTION = 0.12f

private const val TOUCH_DP = 44

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

private fun medium(): Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

private fun Activity.caps(text: String): String = text.uppercase(Locale.US)

fun Activity.sectionLabel(text: String): TextView = TextView(this).apply {
    this.text = caps(text)
    textSize = SIZE_SECTION
    letterSpacing = TRACKING_SECTION
    typeface = medium()
    setTextColor(getColor(R.color.ink_soft))
    setPadding(0, dp(18), 0, dp(6))
}

fun Activity.screenTitle(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_TITLE
    typeface = medium()
    setTextColor(getColor(R.color.ink))
}

fun Activity.body(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_BODY
    setTextColor(getColor(R.color.ink))
    setPadding(0, dp(6), 0, dp(6))
}

fun Activity.hint(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_HINT
    setTextColor(getColor(R.color.ink_soft))
    setPadding(0, dp(4), 0, dp(4))
}

/** The one big number on a screen, set in tabular figures so it does not shift. */
fun Activity.readout(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_READOUT
    typeface = medium()
    setTextColor(getColor(R.color.signal))
    fontFeatureSettings = "tnum"
}

/** A hairline. Separates by structure instead of by colour or a box. */
fun Activity.rule(): View = View(this).apply {
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    setBackgroundColor(getColor(R.color.line))
}

fun Activity.ruleStrong(): View = View(this).apply {
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    setBackgroundColor(getColor(R.color.line_strong))
}

private fun Activity.rowLabel(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_ROW
    setTextColor(getColor(R.color.ink))
}

private fun Activity.rowValue(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_ROW
    typeface = medium()
    setTextColor(getColor(R.color.ink))
    // Tabular figures: a value that changes while it is read (a frame rate, a
    // timer) must not make the row jump sideways.
    fontFeatureSettings = "tnum"
    gravity = Gravity.END
}

/** Label left, value right, hairline under. The mark this app repeats. */
fun Activity.measureRow(label: String, value: String): View {
    val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(9), 0, dp(9))
            addView(rowLabel(label), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(rowValue(value))
        }
    )
    column.addView(rule())
    return column
}

fun Activity.panel(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = getDrawable(R.drawable.panel)
    setPadding(dp(14), dp(12), dp(14), dp(12))
}

private fun Activity.button(text: String, background: Int, textColor: Int, onClick: () -> Unit): Button =
    Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = SIZE_BODY
        typeface = medium()
        setTextColor(textColor)
        setBackgroundResource(background)
        // Material buttons carry an elevation animator. Flat panels with floating
        // buttons would contradict the whole idea, so it is removed.
        stateListAnimator = null
        minHeight = dp(TOUCH_DP)
        minimumHeight = dp(TOUCH_DP)
        setPadding(dp(18), 0, dp(18), 0)
        setOnClickListener { onClick() }
    }

fun Activity.primaryButton(text: String, onClick: () -> Unit): Button =
    button(text, R.drawable.button_primary, getColor(R.color.on_signal), onClick)

fun Activity.secondaryButton(text: String, onClick: () -> Unit): Button =
    button(text, R.drawable.button_secondary, getColor(R.color.ink), onClick)

/** A square outlined control holding a plus, used on both sides of the dock. */
fun Activity.plusButton(description: String, onClick: () -> Unit): Button =
    button("+", R.drawable.button_secondary, getColor(R.color.signal), onClick).apply {
        contentDescription = description
        textSize = 22f
        val size = dp(TOUCH_DP + 4)
        minWidth = size
        minimumWidth = size
        setPadding(0, 0, 0, dp(2))
    }

/**
 * A label with its control on the right and a hairline under. Used where the
 * control shows its own state (a switch), so there is no separate value to print.
 */
fun Activity.toggleRow(label: String, control: View): View {
    val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
            addView(rowLabel(label), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(control)
        }
    )
    column.addView(rule())
    return column
}

/** The row and the text view that carries its value, so a slider can update it. */
class ControlRow(val view: View, val value: TextView)

/**
 * Label and current value on one line, the control under it, hairline under that.
 * Used for sliders, where the value cannot be read off the control itself.
 */
fun Activity.controlRow(label: String, value: String, control: View): ControlRow {
    val valueView = rowValue(value)
    val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    column.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(9), 0, dp(2))
            addView(rowLabel(label), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(valueView)
        }
    )
    column.addView(control)
    column.addView(rule())
    return ControlRow(column, valueView)
}

/**
 * A dock tab: a small capital label over a two pixel bar that is filled when the
 * tab is the current one. An underline is the oldest and clearest way to say
 * "you are here", and it costs no colour block or pill.
 */
fun Activity.tab(label: String, active: Boolean, onClick: () -> Unit): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        setPadding(dp(14), dp(11), dp(14), 0)
        setOnClickListener { onClick() }
    }
    column.addView(TextView(this).apply {
        text = caps(label)
        textSize = SIZE_SECTION
        letterSpacing = TRACKING_SECTION
        typeface = medium()
        setTextColor(getColor(if (active) R.color.signal else R.color.ink_soft))
    })
    column.addView(View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(2)
        ).apply { topMargin = dp(9) }
        setBackgroundColor(getColor(if (active) R.color.signal else Color.TRANSPARENT))
    })
    return column
}

enum class Tone { NEUTRAL, GOOD, BAD }

/** A state word. The colour supports the word; it never replaces it, because a
 * state that is only a colour cannot be read by everyone. */
fun Activity.stateWord(text: String, tone: Tone): TextView = TextView(this).apply {
    this.text = text
    textSize = SIZE_BODY
    typeface = medium()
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
