package org.gitcontext

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.vcs.FilePath
import com.intellij.openapi.vcs.VcsDataKeys
import com.intellij.openapi.vcs.changes.ui.ChangesListView

/** Context menu entry for selections with unversioned files, which Air's own entry leaves out. */
internal class AddUnversionedSelectionAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible =
            e.project != null && airAddToContextAction() != null && unversionedFiles(e).isNotEmpty()
        e.presentation.text =
            if (e.getData(VcsDataKeys.CHANGES).isNullOrEmpty()) templatePresentation.text
            else GitContextBundle.message("action.including.unversioned.text")
    }

    override fun actionPerformed(e: AnActionEvent) {
        addToAgentContext(e, e.getData(VcsDataKeys.CHANGES).orEmpty().toList(), unversionedFiles(e))
    }

    private fun unversionedFiles(e: AnActionEvent): List<FilePath> =
        e.getData(ChangesListView.UNVERSIONED_FILE_PATHS_DATA_KEY)?.toList().orEmpty()
}
