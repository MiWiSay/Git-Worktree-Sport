package com.miwi.gitworktree.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;

import com.miwi.gitworktree.ui.I18n;

/** Shared across IDE windows, including the interval between normal and force removal. */
public final class WorktreeDeletionGuard implements AutoCloseable {
    private static final ConcurrentHashMap<Path, WorktreeDeletionGuard> ACTIVE = new ConcurrentHashMap<>();
    private final Path target;

    private WorktreeDeletionGuard(Path target) { this.target = target; }

    public static WorktreeDeletionGuard acquire(Path path) {
        Path target = WorktreePaths.identity(path);
        WorktreeDeletionGuard deletion = new WorktreeDeletionGuard(target);
        return ACTIVE.putIfAbsent(target, deletion) == null ? deletion : null;
    }

    public static boolean conflicts(String operation, Path path) {
        if (ACTIVE.isEmpty()) return false;
        return switch (operation) {
            // Git prune can touch registrations beyond the selected row, even from a linked root.
            case "prune" -> true;
            case "create" -> {
                Path target = WorktreePaths.identity(path);
                yield ACTIVE.keySet().stream().anyMatch(deleting -> target.startsWith(deleting) || deleting.startsWith(target));
            }
            case "delete", "move", "repair", "lock", "unlock", "openWorktree", "open", "createFrom" ->
                    ACTIVE.containsKey(WorktreePaths.identity(path));
            default -> false;
        };
    }

    public static void ensureAvailable(String operation, Path path) throws IOException {
        if (conflicts(operation, path)) throw new IOException(I18n.text("error.deletionInProgress"));
    }

    @Override public void close() { ACTIVE.remove(target, this); }
}
