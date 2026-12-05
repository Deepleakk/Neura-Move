package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.PlanSummary
import com.neuraproduction.app.core.Project
import com.neuraproduction.app.core.ProjectStore
import com.neuraproduction.app.core.ScoreSummary
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.dockAction
import com.neuraproduction.app.ui.dockBox
import com.neuraproduction.app.ui.dockTab
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.editorialCard
import com.neuraproduction.app.ui.fill
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.measureRow
import com.neuraproduction.app.ui.actionBox
import com.neuraproduction.app.ui.panel
import com.neuraproduction.app.ui.planRows
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.statBlock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home: what this phone will export, what it measured, and what has been started.
 *
 * Why the dock floats in its own box: it belongs to the app rather than to the list
 * behind it, so the content scrolls underneath while the dock stays where the thumb
 * expects it. Two tabs and one action, because two buttons that do the same thing made
 * the person choose for no reason.
 *
 * Why the measured speed is the biggest thing on the screen: it is the only number here
 * that came from this phone actually doing the work, so it is the one worth looking at
 * first.
 */
class HomeActivity : Activity() {

    private lateinit var content: LinearLayout
    private lateinit var mastheadBox: LinearLayout
    private lateinit var dock: LinearLayout
    private var tab = Tab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("Home")

        val root = FrameLayout(this).apply { setBackgroundColor(getColor(R.color.paper)) }

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mastheadBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(mastheadBox)

        // Bottom padding clears the floating dock, so the last row is never trapped
        // underneath it.
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(112))
        }
        page.addView(content)

        root.addView(
            ScrollView(this).apply { addView(page) },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        dock = dockBox()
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
            content.fill(
                panel().apply {
                    if (score == null) {
                        fill(body(getString(R.string.speed_none)))
                    } else {
                        fill(statBlock(String.format(Locale.US, "%.1f", score.achievedFps), "fps").view)
                        fill(
                            measureRow(
                                getString(R.string.label_realtime),
                                getString(
                                    R.string.value_times,
                                    String.format(Locale.US, "%.2f", score.realtimeFactor)
                                )
                            )
                        )
                        fill(
                            measureRow(
                                getString(R.string.label_frame),
                                getString(R.string.unit_frame, score.width, score.height)
                            )
                        )
                    }
                }
            )

            content.addView(sectionMark("03", getString(R.string.home_recent)))
            if (projects.isEmpty()) {
                content.addView(body(getString(R.string.home_empty)))
                content.addView(
                    actionBox(
                        getString(R.string.project_new_action),
                        getString(R.string.project_new_line),
                    ) { createProject() },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                )
            } else {
                projects.take(RECENT_LIMIT).forEach { content.fill(projectCard(it)) }
            }
        } else {
            content.addView(sectionMark("01", getString(R.string.section_projects)))
            content.addView(hint(getString(R.string.project_count, projects.size)))
            if (projects.isEmpty()) {
                content.addView(body(getString(R.string.project_empty)))
                content.addView(
                    actionBox(
                        getString(R.string.project_new_action),
                        getString(R.string.project_new_line),
                    ) { createProject() },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                )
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

    private fun rebuildDock() {
        dock.removeAllViews()
        dock.addView(dockTab(getString(R.string.dock_home), tab == Tab.HOME) {
            tab = Tab.HOME
            render()
        })
        dock.addView(dockTab(getString(R.string.dock_project), tab == Tab.PROJECT) {
            tab = Tab.PROJECT
            render()
        })
        dock.addView(dockAction(getString(R.string.dock_new_project)) { createProject() })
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
