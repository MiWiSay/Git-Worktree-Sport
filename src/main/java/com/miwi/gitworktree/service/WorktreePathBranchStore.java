package com.miwi.gitworktree.service;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.diagnostic.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** IDE-local metadata. An external checkout recreated at the same path must not inherit an old label. */
final class WorktreePathBranchStore {
    private static final Logger LOG = Logger.getInstance(WorktreePathBranchStore.class);

    private WorktreePathBranchStore() {}

    static String read(Path path) {
        String saved = PropertiesComponent.getInstance().getValue(key(path), "");
        if (saved.isEmpty()) return "";
        String fingerprint = fingerprint(path);
        if (fingerprint == null) return "";
        String marker = fingerprint + "\n";
        return saved.startsWith(marker) ? saved.substring(marker.length()) : "";
    }

    static void save(Path path, String branch) {
        try {
            String fingerprint = fingerprint(path);
            if (fingerprint != null) PropertiesComponent.getInstance().setValue(key(path), fingerprint + "\n" + branch);
        } catch (RuntimeException error) {
            // Failure to save optional local display metadata must not turn a successful Git add into a failed creation.
            LOG.warn("Could not save the worktree path branch", error);
        }
    }

    static void forget(Path path) {
        try {
            PropertiesComponent.getInstance().unsetValue(key(path));
        } catch (RuntimeException error) {
            LOG.warn("Could not clear the worktree path branch", error);
        }
    }

    private static String fingerprint(Path path) {
        Path gitFile = path.resolve(".git");
        try {
            BasicFileAttributes attributes = Files.readAttributes(gitFile, BasicFileAttributes.class);
            if (!attributes.isRegularFile() || attributes.size() > 32_768) return null;
            return hash(Files.readString(gitFile) + "\n" + attributes.creationTime());
        } catch (IOException | SecurityException ignored) {
            return null;
        }
    }

    private static String key(Path path) {
        return "git.worktree.sport.pathBranch." + hash(WorktreePaths.identity(path).toUri().normalize().toString()
                .replaceFirst("/$", ""));
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new AssertionError("SHA-256 is required by Java", error);
        }
    }
}
