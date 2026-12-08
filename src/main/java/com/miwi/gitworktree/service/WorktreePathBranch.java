package com.miwi.gitworktree.service;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** Naming rules for plugin-generated paths and recognizable legacy checkout folders. */
public final class WorktreePathBranch {
    private WorktreePathBranch() {}

    public static String folderSuffix(String branch) {
        String safe = branch.replaceAll("[^A-Za-z0-9._-]+", "-").replaceAll("^-+|-+$", "");
        return safe.isEmpty() ? "branch" : safe;
    }

    static String legacySuffix(Path primary, Path target) {
        if (primary.getFileName() == null || target.getFileName() == null) return "";
        String project = primary.getFileName().toString();
        String folder = target.getFileName().toString();
        for (String prefix : new String[]{project + "-", project + "_"}) {
            if (folder.regionMatches(true, 0, prefix, 0, prefix.length())) return folder.substring(prefix.length());
        }
        Path parent = target.getParent();
        if (parent != null && parent.getFileName() != null) {
            String container = parent.getFileName().toString();
            if (container.equalsIgnoreCase(project + "-worktrees") || container.equalsIgnoreCase(project + "_worktrees")) {
                return folder;
            }
        }
        return "";
    }

    static String infer(String suffix, String checkedOutBranch, Collection<String> localBranches) {
        if (suffix.isEmpty()) return "";
        Set<String> matches = new LinkedHashSet<>();
        for (String branch : localBranches) {
            if (folderSuffix(branch).equals(suffix) || branch.equals(suffix)) matches.add(branch);
        }
        if (checkedOutBranch != null && !checkedOutBranch.isBlank() && !checkedOutBranch.equals("(no branch)")
                && !checkedOutBranch.equals("(detached HEAD)")
                && (folderSuffix(checkedOutBranch).equals(suffix) || checkedOutBranch.equals(suffix))) {
            matches.add(checkedOutBranch);
        }
        if (matches.size() == 1) return matches.iterator().next();
        // A simple legacy name can outlive its branch. A sanitized name with hyphens cannot be reversed reliably.
        return matches.isEmpty() && suffix.matches("[A-Za-z0-9_][A-Za-z0-9._]*")
                && !suffix.equals("branch") && !suffix.contains("..")
                && !suffix.endsWith(".") && !suffix.endsWith(".lock") ? suffix : "";
    }
}
