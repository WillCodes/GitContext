package org.gitcontext

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.vcs.VcsDataKeys
import com.intellij.openapi.vcs.changes.ChangeListManager
import com.intellij.vcs.commit.ChangesViewCommitWorkflowHandler

/**
 * Commit message toolbar button that asks an agent to review the files selected for commit.
 * If none are selected, it selects all of them first.
 */
internal class ReviewIncludedChangesAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        val commitUi = e.getData(VcsDataKeys.COMMIT_WORKFLOW_UI)
        e.presentation.isVisible = e.project != null && commitUi != null

        val hasFiles = commitUi != null && listOf(
            commitUi.getIncludedChanges(),
            commitUi.getIncludedUnversionedFiles(),
            commitUi.getDisplayedChanges(),
            commitUi.getDisplayedUnversionedFiles(),
        ).any { it.isNotEmpty() }
        e.presentation.isEnabled = hasFiles
        e.presentation.description =
            if (hasFiles) templatePresentation.description
            else GitContextBundle.message("action.disabled.no.changes")
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val commitUi = e.getData(VcsDataKeys.COMMIT_WORKFLOW_UI) ?: return

        var changes = commitUi.getIncludedChanges()
        var unversionedFiles = commitUi.getIncludedUnversionedFiles()
        if (changes.isEmpty() && unversionedFiles.isEmpty()) {
            val changeListManager = ChangeListManager.getInstance(project)
            changes = changeListManager.changeLists.flatMap { it.changes }
            unversionedFiles = commitUi.getDisplayedUnversionedFiles()
            (e.getData(VcsDataKeys.COMMIT_WORKFLOW_HANDLER) as? ChangesViewCommitWorkflowHandler)
                ?.setCommitState(changeListManager.defaultChangeList, changes + unversionedFiles, true)
        }
        if (changes.isEmpty() && unversionedFiles.isEmpty()) return

        project.service<ReviewRequestService>().requestReview(changes, unversionedFiles)
    }
}
