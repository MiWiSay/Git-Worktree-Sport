package com.miwi.gitworktree.service;

import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.miwi.gitworktree.model.WorktreeEntry;
import com.miwi.gitworktree.ui.I18n;

import java.util.function.Consumer;

/** Adapts the synchronous Git service to the native Processes UI for Java callers. */
public final class BackgroundWorktreeDeletion {
    private BackgroundWorktreeDeletion() {}

    public static void queue(Project project, WorktreeEntry entry, boolean force, Consumer<Throwable> completed) {
        new Task.Backgroundable(project, I18n.text("action.delete"), false) {
            private Exception failure;

            @Override public void run(ProgressIndicator indicator) {
                indicator.setIndeterminate(true);
                String description = I18n.text(force ? "progress.forceDelete" : "progress.delete");
                indicator.setText(description);
                try (var waiting = new OperationWaitFeedback(AppExecutorUtil.getAppScheduledExecutorService(),
                        System::nanoTime, seconds -> {
                    indicator.setText2(I18n.format("progress.elapsed", OperationWaitFeedback.duration(seconds)));
                    if (seconds >= 30) indicator.setText(I18n.text("progress.deleteWaiting"));
                })) {
                    WorktreeService.removeInBackground(project, entry, force);
                } catch (Exception e) {
                    failure = e;
                }
            }

            @Override public void onSuccess() { completed.accept(failure); }
            @Override public void onThrowable(Throwable error) { completed.accept(error); }
            @Override public void onCancel() {
                completed.accept(new IllegalStateException(I18n.text("error.deletionInterrupted")));
            }
        }.queue();
    }
}
