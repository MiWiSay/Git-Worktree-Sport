package com.miwi.gitworktree.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.miwi.gitworktree.ui.I18n;
import com.miwi.gitworktree.ui.WorktreeActionVisibility;
import com.miwi.gitworktree.ui.WorktreesPanel;
import com.miwi.gitworktree.model.WorktreeEntry;
import com.miwi.gitworktree.service.WorktreeService;
import com.miwi.gitworktree.service.WorktreeDeletionGuard;

import java.nio.file.Path;

public abstract class WorktreeContextAction extends AnAction {
    private final String operation;
    private final String labelKey;

    protected WorktreeContextAction(String operation, String label) {
        super(I18n.text(label));
        this.operation = operation;
        this.labelKey = label;
    }

    @Override public void update(AnActionEvent event) {
        var presentation = event.getPresentation();
        presentation.setText(I18n.text(labelKey));
        presentation.setDescription((String) null);
        WorktreesPanel panel = panel(event.getProject());
        WorktreeEntry entry = panel == null ? null : panel.selectedWorktree();
        boolean visible = entry != null;
        if (entry != null) {
            boolean allowed = switch (operation) {
                case "openWorktree" -> WorktreeService.canOpenWorktree(entry);
                case "open" -> WorktreeService.canOpenFolder(entry);
                case "lock" -> WorktreeService.canChangeGitLock(entry) && !entry.locked();
                case "unlock" -> WorktreeService.canChangeGitLock(entry) && entry.locked();
                case "move", "delete" -> WorktreeService.cleanupDeleteAction(entry) == WorktreeEntry.CleanupDeleteAction.DELETE;
                case "prune" -> WorktreeService.cleanupDeleteAction(entry) == WorktreeEntry.CleanupDeleteAction.PRUNE;
                default -> true;
            };
            WorktreeActionVisibility.State state = WorktreeActionVisibility.state(entry, operation, allowed);
            visible = state != WorktreeActionVisibility.State.HIDDEN;
            boolean busy = state == WorktreeActionVisibility.State.ENABLED
                    && WorktreeDeletionGuard.conflicts(operation, Path.of(entry.path()));
            presentation.setEnabled(state == WorktreeActionVisibility.State.ENABLED && !busy);
            if (busy) {
                presentation.setDescription(I18n.text("error.deletionInProgress"));
            } else if (state == WorktreeActionVisibility.State.DISABLED) {
                presentation.setDescription(WorktreeService.protectedActionReason(entry, operation));
            }
        }
        presentation.setVisible(visible);
        if (entry == null) presentation.setEnabled(false);
    }

    @Override public void actionPerformed(AnActionEvent event) {
        Project project = event.getProject();
        if (project == null) return;
        WorktreesPanel panel = panel(project);
        if (panel != null) panel.performContextAction(operation);
    }

    private static WorktreesPanel panel(Project project) {
        if (project == null) return null;
        ToolWindow window = ToolWindowManager.getInstance(project).getToolWindow(OpenWorktreeManagerAction.TOOL_WINDOW_ID);
        if (window == null || window.getContentManager().getContents().length == 0) return null;
        return window.getContentManager().getContents()[0].getComponent() instanceof WorktreesPanel panel ? panel : null;
    }

    public static final class OpenWorktree extends WorktreeContextAction { public OpenWorktree() { super("openWorktree", "action.openWorktree"); } }
    public static final class OpenFolder extends WorktreeContextAction { public OpenFolder() { super("open", "action.open"); } }
    public static final class Lock extends WorktreeContextAction { public Lock() { super("lock", "action.lock"); } }
    public static final class Unlock extends WorktreeContextAction { public Unlock() { super("unlock", "action.unlock"); } }
    public static final class Repair extends WorktreeContextAction { public Repair() { super("repair", "action.repair"); } }
    public static final class Prune extends WorktreeContextAction { public Prune() { super("prune", "action.prune"); } }
    public static final class Move extends WorktreeContextAction { public Move() { super("move", "action.move"); } }
    public static final class Delete extends WorktreeContextAction { public Delete() { super("delete", "action.delete"); } }
}
