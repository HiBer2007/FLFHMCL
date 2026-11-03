package com.hibernet.flfmod.modernsyn;

import kala.compress.archivers.zip.ZipArchiveReader;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.game.LaunchOptions;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.task.Task;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Path;

/// ModpackProvider for "ModernSyn" type modpacks.
///
/// This provider is injected into HMCL via Mixin and provides
/// version checking and auto-update functionality based on
/// a local `version.mds.json` file.
public final class ModernSynModpackProvider implements ModpackProvider {

    public static final String TYPE = "ModernSyn";
    public static final ModernSynModpackProvider INSTANCE = new ModernSynModpackProvider();

    private ModernSynModpackProvider() {
    }

    @Override
    public String getName() {
        return TYPE;
    }

    @Override
    public Task<?> createCompletionTask(DefaultDependencyManager dependencyManager, String version) {
        return new ModernSynCompletionTask(dependencyManager, version);
    }

    @Override
    public Task<?> createUpdateTask(DefaultDependencyManager dependencyManager, String name, Path zipFile, Modpack modpack) {
        // ModernSyn does not support update from zip file
        return null;
    }

    @Override
    public Modpack readManifest(ZipArchiveReader zipFile, Path file, Charset encoding) throws IOException {
        // ModernSyn does not support reading from zip
        return null;
    }

    @Override
    public void injectLaunchOptions(String modpackConfigurationJson, LaunchOptions.Builder builder) {
        // No special launch options needed
    }
}
