package com.hibernet.flfmod.test2;

import com.google.gson.JsonParseException;
import kala.compress.archivers.zip.ZipArchiveReader;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.game.DefaultGameInstance;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.task.Task;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

/// 第二个演示整合包类型（只用于注册/冲突测试，不匹配任何压缩包）。
public final class SecondModpackProvider implements ModpackProvider {

    public static final SecondModpackProvider INSTANCE = new SecondModpackProvider();

    private SecondModpackProvider() {
    }

    @Override
    public String getName() {
        return "flf-demo-two";
    }

    @Override
    public Task<?> createCompletionTask(DefaultDependencyManager dependencyManager,
                                        DefaultGameInstance instance) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Task<?> createUpdateTask(DefaultDependencyManager dependencyManager,
                                    DefaultGameInstance instance, Path zipFile,
                                    Modpack modpack,
                                    @Nullable Set<String> excludedFiles) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Modpack readManifest(ZipArchiveReader zipFile, Path file)
            throws IOException, JsonParseException {
        throw new JsonParseException("not a flf-demo-two modpack");
    }
}
