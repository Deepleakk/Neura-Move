package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.PlanSummary
import com.neuraproduction.app.core.Project
import com.neuraproduction.app.core.ProjectStore
import com.neuraproduction.app.core.ScoreSummary
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.editorialCard
import com.neuraproduction.app.ui.fill
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.measureRow
import com.neuraproduction.app.ui.planRows
import com.neuraproduction.app.ui.panel
import com.neuraproduction.app.ui.plusButton
import com.neuraproduction.app.ui.rule
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.tab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home, with the dock at the bottom.
 *
 * Why a dashboard and not a welcome page: the two things this app knows about the
 * phone are what it will export and how fast it measured. Both belong on the first
 * screen, and both are numbers, so they arrive as rows.
 *
 * Why the tabs use an underline and not a filled block: an underline says which tab
 * is open without turning the dock into two coloured buttons that compete with the
 * work above them.
 *
 * Why the plus buttons are identical and both create a project: that is the layout the
 * owner asked for. Two controls with different hidden behaviour would be worse than
 * two controls with the same honest one, and both carry a description because their
 * label is a symbol.
 */
class HomeActivity : Activity() {

    private lateinit var content: LinearLayout
    private lateinit var mastheadBox: LinearLayout
    private lateinit var dock: LinearLayout
    private var tab = Tab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("Home")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        // The cover of the app: one colour field, then the data, then the dock, in that
        // order top to bottom. The masthead is added once here and never rebuilt, so
        // switching tabs does not restart the colour block.
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(8))
        }
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }

        mastheadBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(mastheadBox)
        root.addView(
            ScrollView(this).apply { addView(content) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        root.addView(dock)

        setContentView(root)
        render()
    }

    private fun render() {
        rebuildMasthead()
        rebuildDock()
        content.removeAllViews()
        val projects = ProjectStore.load(this).sortedByDescending { it.createdAt }

        if (tab == Tab.HOME) {
            content.addView(sectionMark("01", getString(R.string.section_export)))
            val plan = PlanSummary.cached(this)
            content.fill(
                panel().apply {
                    if (plan == null) {
                        fill(body(getString(R.string.no_plan)))
                    } else {
                        fill(planRows(plan))
                    }
                }
            )

            content.addView(sectionMark("02", getString(R.string.section_speed)))
            val score = ScoreSummary.cached(this)
            val speedBox = panel()
            content.fill(speedBox)
            if (score == null) {
                speedBox.fill(body(getString(R.string.speed_none)))
            } else {
                speedBox.fill(
                    measureRow(
                        getString(R.string.label_measured),
                        getString(R.string.value_fps, String.format(Locale.US, "%.1f", score.achievedFps)),
                        R.color.signal
                    )
                )
                speedBox.fill(
                    measureRow(
                        getString(R.string.label_realtime),
                        getString(
                            R.string.value_times,
                            String.format(Locale.US, "%.2f", score.realtimeFactor)
                        )
                    )
                )
                speedBox.fill(
                    measureRow(
                        getString(R.string.label_frame),
                        getString(R.string.unit_frame, score.width, score.height)
                    )
                )
            }

            content.addView(sectionMark("03", getString(R.string.home_recent)))
            if (projects.isEmpty()) {
                content.addView(body(getString(R.string.home_empty)))
            } else {
                projects.take(RECENT_LIMIT).forEach { content.fill(projectCard(it)) }
            }
        } else {
            content.addView(sectionMark("01", getString(R.string.section_projects)))
            content.addView(hint(getString(R.string.project_count, projects.size)))
            if (projects.isEmpty()) {
                content.addView(body(getString(R.string.project_empty)))
            } else {
                projects.forEach { content.fill(projectCard(it)) }
            }
        }
    }

    /**
     * The cover changes with the tab, the way a section opener does in print. A static
     * header over a screen that has switched to another subject is a header that lies.
     */
    private fun rebuildMasthead() {
        val title = if (tab == Tab.HOME) R.string.home_title else R.string.dock_project
        val sub = if (tab == Tab.HOME) R.string.home_deck else R.string.project_deck
        mastheadBox.removeAllViews()
        mastheadBox.addView(
            masthead(
                kicker = getString(R.string.app_name) + " / v" + appVersion(),
                statement = getString(title),
                deck = getString(sub),
            )
        )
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

    private fun projectCard(project: Project): View = editorialCard(
        title = project.name,
        meta = getString(R.string.project_created, DATE_FORMAT.format(Date(project.createdAt))),
    )

    private enum class Tab { HOME, PROJECT }

    private companion object {
        const val RECENT_LIMIT = 4
        val DATE_FORMAT = SimpleDateFormat("d MMM yyyy", Locale.US)
    }
}