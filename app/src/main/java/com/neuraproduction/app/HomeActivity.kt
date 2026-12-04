package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.neuraproduction.app.core.PlanSummary
import com.neuraproduction.app.core.Project
import com.neuraproduction.app.core.ProjectStore
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.panel
import com.neuraproduction.app.ui.planRows
import com.neuraproduction.app.ui.plusButton
import com.neuraproduction.app.ui.rule
import com.neuraproduction.app.ui.sectionLabel
import com.neuraproduction.app.ui.tab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home, with the dock at the bottom.
 *
 * Why the tabs use an underline and not a filled block: an underline says which tab
 * is open without turning the dock into two coloured buttons that compete with the
 * work above them.
 *
 * Why the plus buttons are identical and both create a project: that is the layout
 * the owner asked for. Two controls with different hidden behaviour would be worse
 * than two controls with the same honest one, and both carry a description because
 * their label is a symbol.
 */
class HomeActivity : Activity() {

    private lateinit var content: LinearLayout
    private lateinit var dock: LinearLayout
    private var tab = Tab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(8))
        }
        root.addView(
            ScrollView(this).apply { addView(content) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(dock)

        setContentView(root)
        render()
    }

    private fun render() {
        rebuildDock()
        content.removeAllViews()
        val projects = ProjectStore.load(this).sortedByDescending { it.createdAt }

        if (tab == Tab.HOME) {
            content.addView(sectionLabel(getString(R.string.home_title)))
            val plan = PlanSummary.cached(this)
            content.addView(if (plan == null) body(getString(R.string.no_plan)) else planRows(plan))

            content.addView(sectionLabel(getString(R.string.home_recent)))
            if (projects.isEmpty()) {
                content.addView(body(getString(R.string.home_empty)))
            } else {
                projects.take(RECENT_LIMIT).forEach { content.addView(projectCard(it)) }
            }
        } else {
            content.addView(sectionLabel(getString(R.string.project_count, projects.size)))
            if (projects.isEmpty()) {
                content.addView(body(getString(R.string.project_empty)))
            } else {
                projects.forEach { content.addView(projectCard(it)) }
            }
        }
    }

    /** Rebuilt on every switch so the underline follows the open tab. A handful of
     * views, so caching them would cost more than it saves. */
    private fun rebuildDock() {
        dock.removeAllViews()
        dock.addView(rule())

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(10))
        }
        row.addView(plusButton(getString(R.string.dock_new_project)) { createProject() })
        row.addView(
            tab(getString(R.string.dock_home), tab == Tab.HOME) { tab = Tab.HOME; render() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(
            tab(getString(R.string.dock_project), tab == Tab.PROJECT) { tab = Tab.PROJECT; render() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(plusButton(getString(R.string.dock_new_project)) { createProject() })
        dock.addView(row)
    }

    private fun createProject() {
        val n = ProjectStore.count(this) + 1
        ProjectStore.add(this, getString(R.string.project_new_name, n))
        startActivity(Intent(this, EditorActivity::class.java))
        render()
    }

    private fun projectCard(project: Project): View {
        val card = panel()
        card.addView(body(project.name))
        card.addView(hint(getString(R.string.project_created, DATE_FORMAT.format(Date(project.createdAt)))))
        return card
    }

    private enum class Tab { HOME, PROJECT }

    private companion object {
        const val RECENT_LIMIT = 4
        val DATE_FORMAT = SimpleDateFormat("d MMM yyyy", Locale.US)
    }
}
