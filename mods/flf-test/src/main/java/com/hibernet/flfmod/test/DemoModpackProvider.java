package com.hibernet.flfmod.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import kala.compress.archivers.zip.ZipArchiveReader;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.game.DefaultGameInstance;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.modpack.MismatchedModpackTypeException;
import org.jackhuang.hmcl.task.Task;
import org.jackhuang.hmcl.util.io.CompressingUtils;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

/// 演示整合包类型：识别包含 `flf-demo.json` 的压缩包。
public final class DemoModpackProvider implements ModpackProvider {

    public static final String MANIFEST_ENTRY = "flf-demo.json";

    public static final DemoModpackProvider INSTANCE = new DemoModpackProvider();

    private DemoModpackProvider() {
    }

    @Override
    public String getName() {
        return "flf-demo";
    }

    @Override
    public Task<?> createCompletionTask(DefaultDependencyManager dependencyManager,
                                        DefaultGameInstance instance) {
        throw new UnsupportedOperationException("演示整合包不支持补全");
    }

    @Override
    public Task<?> createUpdateTask(DefaultDependencyManager dependencyManager,
                                    DefaultGameInstance instance, Path zipFile,
                                    Modpack modpack,
                                    @Nullable Set<String> excludedFiles) {
        throw new UnsupportedOperationException("演示整合包不支持更新");
    }

    @Override
    public Modpack readManifest(ZipArchiveReader zipFile, Path file)
            throws IOException, JsonParseException {
        String json;
        try {
            json = CompressingUtils.readTextZipEntry(zipFile, MANIFEST_ENTRY);
        } catch (IOException e) {
            throw new JsonParseException("missing " + MANIFEST_ENTRY, e);
        }
        if (json == null || json.isBlank()) {
            throw new JsonParseException("empty " + MANIFEST_ENTRY);
        }
        JsonObject object = JsonParser.parseString(json).getAsJsonObject();
        String name = object.has("name") ? object.get("name").getAsString() : "FLF Demo";
        return new DemoModpack(name);
    }
}
