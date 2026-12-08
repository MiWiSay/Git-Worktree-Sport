package com.miwi.gitworktree.ui;

import com.miwi.gitworktree.model.WorktreeEntry;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 单仓库内按可见名称分组；不同仓库始终由上层独立管理。 */
final class WorktreeGroups {
    private WorktreeGroups() {}

    static List<Group> group(List<WorktreeEntry> entries) {
        Map<String, List<WorktreeEntry>> byName = new LinkedHashMap<>();
        for (WorktreeEntry entry : entries) {
            byName.computeIfAbsent(shortLocation(entry), ignored -> new ArrayList<>()).add(entry);
        }
        return byName.entrySet().stream().map(item -> new Group(item.getKey(), List.copyOf(item.getValue()))).toList();
    }

    static String label(WorktreeEntry entry, boolean grouped) {
        String name = shortLocation(entry);
        return grouped && !entry.head().isBlank() ? name + "  [" + entry.shortHead() + "]" : name;
    }

    static String countLabel(int count) {
        return Integer.toString(count);
    }

    static String shortLocation(WorktreeEntry entry) {
        Path path = Path.of(entry.path()).toAbsolutePath().normalize();
        String branch = entry.branch();
        if (!branch.isBlank() && !branch.equals("(no branch)") && !entry.detached() && !entry.bare()) return branch;
        return path.getFileName() == null ? entry.path() : path.getFileName().toString();
    }

    record Group(String name, List<WorktreeEntry> entries) {}
}
