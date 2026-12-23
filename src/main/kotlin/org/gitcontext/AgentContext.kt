package org.gitcontext

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.vcs.FilePath
import com.intellij.openapi.vcs.VcsDataKeys
import com.intellij.openapi.vcs.changes.Change
import com.intellij.openapi.vcs.changes.ChangeList
import com.intellij.openapi.vcs.changes.CurrentContentRevision

private const val AIR_ADD_TO_CONTEXT_ACTION_ID = "AgentPrompt.AddToAgentContext.BackendVcs"

internal fun airAddToContextAction(): AnAction? = ActionManager.getInstance().getAction(AIR_ADD_TO_CONTEXT_ACTION_ID)

/**
 * Hands the files to Air, which picks the target session or offers a new one.
 *
 * Air describes change lists to the agent by name and comment, so each kind of file is passed as its own list.
 */
internal fun addToAgentContext(
    event: AnActionEvent,
    changes: Collection<Change>,
    unversionedFiles: Collection<FilePath>,
) {
    val airAction = airAddToContextAction() ?: return
    val project = event.project ?: return

    val groups = listOf(
        FileGroup(
            GitContextBundle.message("group.changes.name"),
            GitContextBundle.message("group.changes.comment"),
            changes,
        ),
        FileGroup(
            GitContextBundle.message("group.unversioned.name"),
            GitContextBundle.message("group.unversioned.comment"),
            unversionedFiles.map { Change(null, CurrentContentRevision(it)) },
        ),
    ).filter { it.getChanges().isNotEmpty() }
    if (groups.isEmpty()) return

    val dataContext = SimpleDataContext.builder()
        .add(CommonDataKeys.PROJECT, project)
        .add(VcsDataKeys.CHANGE_LISTS, groups.toTypedArray<ChangeList>())
        .build()
    val airEvent = AnActionEvent.createEvent(
        airAction, dataContext, null, event.place, ActionUiKind.NONE, event.inputEvent,
    )
    ActionUtil.performAction(airAction, airEvent)
}

private class FileGroup(
    private val name: String,
    private val comment: String,
    private val changes: Collection<Change>,
) : ChangeList {
    override fun getName(): String = name
    override fun getComment(): String = comment
    override fun getChanges(): Collection<Change> = changes
}
