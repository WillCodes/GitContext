package org.gitcontext

import com.intellij.air.frontend.prompt.api.AgentPromptContextActions
import com.intellij.air.frontend.prompt.api.AgentPromptContextItem
import com.intellij.air.shared.prompt.AgentPromptSubmissionOutcome
import com.intellij.air.shared.prompt.AgentPromptSubmissionRequest
import com.intellij.air.shared.prompt.AgentPromptSubmissionService
import com.intellij.air.shared.prompt.AgentPromptSubmittedText
import com.intellij.air.shared.prompt.AgentPromptTextMode
import com.intellij.ide.DataManager
import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.UiDataProvider
import com.intellij.openapi.application.EDT
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vcs.FilePath
import com.intellij.openapi.vcs.changes.Change
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.Nls
import java.awt.Component
import javax.swing.JComponent
import kotlin.time.Duration.Companion.milliseconds

private const val ATTACH_ATTEMPTS = 10
private val ATTACH_RETRY_DELAY = 100.milliseconds

/** Replaces the draft in an Air session with a request to review specific files. Air picks the session. */
@Service(Service.Level.PROJECT)
internal class ReviewRequestService(private val project: Project, private val scope: CoroutineScope) {

    fun requestReview(changes: Collection<Change>, unversionedFiles: Collection<FilePath>) {
        val files = changes.map(::describe) + unversionedFiles.map { "- unversioned: ${relativePath(it)}" }
        val item = AgentPromptContextItem(
            rendererId = "snippet",
            title = GitContextBundle.message("review.files.title"),
            body = files.joinToString("\n"),
        )
        // Air can duplicate or lose an attachment that comes with replacement text, so the list is attached afterwards.
        val prompt = GitContextBundle.message("review.prompt")
        val request = AgentPromptSubmissionRequest(
            promptText = AgentPromptSubmittedText(prompt, AgentPromptTextMode.REPLACE),
            workingProjectPath = project.basePath,
        )
        scope.launch {
            when (project.service<AgentPromptSubmissionService>().submit(request)) {
                AgentPromptSubmissionOutcome.DELIVERED -> Unit
                AgentPromptSubmissionOutcome.PROJECT_NOT_TRUSTED -> {
                    showWarning(GitContextBundle.message("notification.project.not.trusted"))
                    return@launch
                }
                // The user closed the list of sessions without choosing one.
                AgentPromptSubmissionOutcome.NO_SURFACE_BOUND -> return@launch
            }
            repeat(ATTACH_ATTEMPTS) {
                if (withContext(Dispatchers.EDT) { replaceAttachments(prompt, item) }) return@launch
                delay(ATTACH_RETRY_DELAY)
            }
            showWarning(GitContextBundle.message("notification.files.not.attached"))
        }
    }

    private fun showWarning(text: @Nls String) {
        Notification("GitContext", text, NotificationType.WARNING).notify(project)
    }

    /** Leaves [item] as the only attachment in the message box that has just received [prompt], if there is one. */
    private fun replaceAttachments(prompt: String, item: AgentPromptContextItem): Boolean {
        // Other editors, such as the commit message, can lead to the same attachments, so find the box by its text.
        // Air may have put spaces around old attachments, even inside the prompt.
        val editor = EditorFactory.getInstance().allEditors
            .filter { withoutWhitespace(prompt) in withoutWhitespace(it.document.text) }
            .maxByOrNull { it.document.modificationStamp } ?: return false
        val actions = findContextActions(editor.contentComponent) ?: return false

        actions.items.forEach(actions.removeItem)
        WriteCommandAction.runWriteCommandAction(project) { editor.document.setText(prompt) }
        actions.addItems(listOf(item))
        return true
    }

    private fun withoutWhitespace(text: String) = text.filterNot(Char::isWhitespace)

    /** A chat provides its attachments around the editor, but a new session prompt only on a toolbar next to it. */
    private fun findContextActions(editorComponent: JComponent): AgentPromptContextActions? =
        contextActions(editorComponent)
            ?: generateSequence(editorComponent.parent) { it.parent }.firstNotNullOfOrNull { parent ->
                UIUtil.uiTraverser(parent).filter { it is UiDataProvider }.firstNotNullOfOrNull(::contextActions)
            }

    private fun contextActions(component: Component): AgentPromptContextActions? =
        DataManager.getInstance().getDataContext(component).getData(AgentPromptContextActions.DATA_KEY)

    private fun describe(change: Change): String {
        val before = change.beforeRevision?.file?.let(::relativePath)
        val after = change.afterRevision?.file?.let(::relativePath)
        return when (change.type) {
            Change.Type.NEW -> "- added: $after"
            Change.Type.DELETED -> "- deleted: $before"
            Change.Type.MOVED -> "- moved: $before -> $after"
            Change.Type.MODIFICATION -> "- modified: $after"
        }
    }

    private fun relativePath(file: FilePath): String =
        project.basePath?.let { FileUtil.getRelativePath(it, file.path, '/') } ?: file.path
}
