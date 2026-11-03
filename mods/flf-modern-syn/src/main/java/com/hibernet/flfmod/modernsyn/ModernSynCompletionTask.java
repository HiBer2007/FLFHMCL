package com.hibernet.flfmod.modernsyn;

import com.google.gson.Gson;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.download.GameBuilder;
import org.jackhuang.hmcl.download.LibraryAnalyzer;
import org.jackhuang.hmcl.task.Task;
import org.jackhuang.hmcl.util.gson.JsonUtils;
import org.jackhuang.hmcl.game.DefaultGameRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/// Completion task for ModernSyn type modpacks.
///
/// On every launch, this task reads `version.mds.json` from the version directory,
/// compares the desired addon versions against the currently installed ones,
/// and if any mismatch is found, rebuilds the version using HMCL's GameBuilder.
///
/// File format (version.mds.json):
/// <pre>{@code
/// {
///   "name": "MyInstance",
///   "version": "1.0.0",
///   "addons": [
///     {"id": "game", "version": "1.21.1"},
///     {"id": "neoforge", "version": "21.1.233"}
///   ]
/// }
/// }</pre>
public final class ModernSynCompletionTask extends Task<Void> {

    private static final Gson GSON = new Gson();

    private final DefaultDependencyManager dependencyManager;
    private final DefaultGameRepository repository;
    private final String version;
    private final List<Task<?>> dependencies = new ArrayList<>();

    public ModernSynCompletionTask(DefaultDependencyManager dependencyManager, String version) {
        this.dependencyManager = dependencyManager;
        this.repository = (DefaultGameRepository) dependencyManager.getGameRepository();
        this.version = version;

        setSignificance(TaskSignificance.MODERATE);
    }

    @Override
    public List<Task<?>> getDependencies() {
        return dependencies;
    }

    @Override
    public void execute() throws Exception {
        Path versionRoot = repository.getVersionRoot(version);
        Path mdsFile = versionRoot.resolve("version.mds.json");

        if (!Files.exists(mdsFile)) {
            // No manifest, nothing to do
            return;
        }

        // Read the target manifest
        ModernSynManifest targetManifest;
        try {
            targetManifest = JsonUtils.fromNonNullJson(
                    Files.readString(mdsFile), ModernSynManifest.class);
        } catch (Exception e) {
            LOG.warning("Failed to read version.mds.json for " + version + ": " + e.getMessage());
            return;
        }

        if (targetManifest.getAddons().isEmpty()) {
            return;
        }

        // Get current installed versions
        var currentVersions = getCurrentAddonVersions();

        // Check if any addon version differs
        boolean needsRebuild = false;
        for (ModernSynManifest.Addon addon : targetManifest.getAddons()) {
            String currentVersion = currentVersions.get(addon.getId());
            if (currentVersion == null || !currentVersion.equals(addon.getVersion())) {
                LOG.info("ModernSyn: addon " + addon.getId()
                        + " version mismatch: current=" + currentVersion
                        + ", desired=" + addon.getVersion());
                needsRebuild = true;
                break;
            }
        }

        if (needsRebuild) {
            LOG.info("ModernSyn: rebuilding version " + version + " with new addon versions...");

            GameBuilder builder = dependencyManager.gameBuilder().name(version);
            for (ModernSynManifest.Addon addon : targetManifest.getAddons()) {
                if (!"game".equals(addon.getId())) {
                    // Don't pass "game" to builder.version()
                    builder.version(addon.getId(), addon.getVersion());
                }
            }
            dependencies.add(builder.buildAsync());
        }
    }

    /// Extracts current addon versions from the installed version.json.
    private Map<String, String> getCurrentAddonVersions() {
        Map<String, String> result = new LinkedHashMap<>();

        try {
            var gameVersion = repository.getGameVersion(version);
            if (gameVersion.isPresent()) {
                result.put("game", gameVersion.get());
            }

            var resolved = repository.getVersion(version)
                    .resolvePreservingPatches(repository);
            var gameVersionStr = gameVersion.orElse(null);
            if (gameVersionStr != null) {
                LibraryAnalyzer analyzer = LibraryAnalyzer.analyze(resolved, gameVersionStr);
                for (LibraryAnalyzer.LibraryType type : LibraryAnalyzer.LibraryType.values()) {
                    if (!type.getPatchId().isEmpty() && analyzer.has(type)) {
                        analyzer.getVersion(type).ifPresent(v -> result.put(type.getPatchId(), v));
                    }
                }

                // Also collect patches that are not hidden
                for (var patch : resolved.getPatches()) {
                    if (!patch.isHidden() && !result.containsKey(patch.getId())) {
                        String ver = patch.getVersion();
                        if (ver != null) {
                            result.put(patch.getId(), ver);
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOG.warning("ModernSyn: failed to analyze current version: " + e.getMessage());
        }

        return result;
    }

    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(ModernSynCompletionTask.class.getName());
}
