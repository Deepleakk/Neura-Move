package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.ProjectStore

/**
 * Home with a bottom dock: plus, Home, Project, plus.
 *
 * Why the two plus buttons both create a project: that is the layout the owner asked
 * for. They are kept identical on purpose rather than inventing a second function
 * that does not exist yet, and both carry an accessibility name because their label
 * is a symbol.
 *
 * Why creating a project opens the canvas: a row that leads nowhere would be a dead
 * control, and the canvas is the only real editor surface that exists today.
 */
class HomeActivity : Activity() {

    private lateinit var content: LinearLayout
    private lateinit var homeTab: Button
    private lateinit var projectTab: Button
    private var tab = Tab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.white))
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(12))
        }
        root.addView(content, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        root.addView(buildDock())
        setContentView(root)

        render()
    }

    private fun buildDock(): LinearLayout {
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(12))
        }

        dock.addView(plusButton())
        homeTab = tabButton(getString(R.string.dock_home)) { tab = Tab.HOME; render() }
        dock.addView(homeTab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        projectTab = tabButton(getString(R.string.dock_project)) { tab = Tab.PROJECT; render() }
        dock.addView(projectTab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        dock.addView(plusButton())
        return dock
    }

    private fun plusButton(): Button = Button(this).apply {
        text = "+"
        textSize = 20f
        minWidth = dp(52)
        minHeight = dp(52)
        contentDescription = getString(R.string.dock_new_project)
        setOnClickListener { createProject() }
    }

    private fun tabButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun createProject() {
        val n = ProjectStore.count(this) + 1
        ProjectStore.add(this, getString(R.string.project_new_name, n))
        startActivity(Intent(this, EditorActivity::class.java))
        render()
    }

    private fun render() {
        homeTab.setBackgroundColor(if (tab == Tab.HOME) getColor(R.color.burgundy_100) else getColor(R.color.white))
        projectTab.setBackgroundColor(if (tab == Tab.PROJECT) getColor(R.color.burgundy_100) else getColor(R.color.white))

        content.removeAllViews()
        val projects = ProjectStore.load(this).sortedByDescending { it.createdAt }

        if (tab == Tab.HOME) {
            content.addView(title(getString(R.string.home_title)))
            val plan = DeviceProfile.cachedReport(this)
            content.addView(line(if (plan == null) getString(R.string.no_plan) else firstPlanLine(plan)))
            content.addView(section(getString(R.string.home_recent)))
            if (projects.isEmpty()) {
                content.addView(line(getString(R.string.home_empty)))
            } else {
                projects.take(3).forEach { content.addView(line(it.name)) }
            }
        } else {
            content.addView(title(getString(R.string.dock_project)))
            content.addView(section(getString(R.string.project_count, projects.size)))
            if (projects.isEmpty()) {
                content.addView(line(getString(R.string.project_empty)))
            } else {
                projects.forEach { content.addView(line(it.name)) }
            }
        }
    }

    /** Ambil baris encoder dari laporan yang sudah tersimpan, tanpa membuka ulang probe. */
    private fun firstPlanLine(report: String): String =
        report.lineSequence().firstOrNull { it.contains("encoder") }?.trim() ?: getString(R.string.no_plan)

    private fun title(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 24f
        setTextColor(getColor(R.color.burgundy_700))
        setPadding(0, 0, 0, dp(6))
    }

    private fun section(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(getColor(R.color.burgundy_600))
        setPadding(0, dp(18), 0, dp(6))
    }

    private fun line(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(getColor(R.color.ink))
        setPadding(0, dp(4), 0, dp(4))
    }

    private enum class Tab { HOME, PROJECT }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
