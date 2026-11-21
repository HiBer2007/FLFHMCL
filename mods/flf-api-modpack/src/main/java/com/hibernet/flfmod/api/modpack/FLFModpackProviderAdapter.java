package com.hibernet.flfmod.api.modpack;

import com.hibernet.flfmod.api.game.FLFGames;
import kala.compress.archivers.zip.ZipArchiveReader;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.game.DefaultGameInstance;
import org.jackhuang.hmcl.game.GameInstanceID;
import org.jackhuang.hmcl.modpack.MismatchedModpackTypeException;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.modpack.ModpackManifest;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.task.Task;
import org.jackhuang.hmcl.util.io.CompressingUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

/// 把稳定的 {@link FLFModpackProvider} 适配成 HMCL 的 ModpackProvider。
///
/// <p>业务模组只实现 FLF 接口；HMCL 的 `Version` / `GameInstance` 差异由本类
/// 隔离在 FLF API 内部。</p>
public final class FLFModpackProviderAdapter implements ModpackProvider {

    private final FLFModpackProvider provider;

    public FLFModpackProviderAdapter(FLFModpackProvider provider) {
        this.provider = provider;
    }

    public FLFModpackProvider stableProvider() {
        return provider;
    }

    @Override
    public String getName() {
        return provider.name();
    }

    @Override
    public Task<?> createCompletionTask(DefaultDependencyManager dependencyManager,
                                        DefaultGameInstance instance) {
        Object task = provider.createCompletionTask(instance.getId().id(),
                FLFGames.wrap(instance.getRepository()));
        return task instanceof Task<?> hmclTask ? hmclTask : null;
    }

    @Override
    public Task<?> createUpdateTask(DefaultDependencyManager dependencyManager,
                                    DefaultGameInstance instance, Path zipFile, Modpack modpack,
                                    Set<String> excludedFiles) throws MismatchedModpackTypeException {
        if (!(modpack instanceof FLFModpackAdapter adapter)) {
            throw new MismatchedModpackTypeException(getName(), "unknown");
        }
        Object task = provider.createUpdateTask(instance.getId().id(),
                FLFGames.wrap(instance.getRepository()), zipFile,
                adapter.stableModpack(), excludedFiles);
        return task instanceof Task<?> hmclTask ? hmclTask : null;
    }

    @Override
    public Modpack readManifest(ZipArchiveReader zipFile, Path file) throws IOException {
        FLFModpack stable = provider.readManifest(new Archive(zipFile, file), file);
        return stable == null ? null : new FLFModpackAdapter(this, stable);
    }

    private record Archive(ZipArchiveReader reader, Path file) implements FLFModpackArchive {
        @Override
        public String readText(String entry) throws IOException {
            return CompressingUtils.readTextZipEntry(reader, entry);
        }
    }
}
