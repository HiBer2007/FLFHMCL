package com.hibernet.flfmod.test;

import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.game.GameInstanceID;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.task.Task;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.Set;

/// 演示整合包：只保存名字，用于验证自动识别链路。
public final class DemoModpack extends Modpack {

    public DemoModpack(String name) {
        super(name, "FLF", "1.0", "1.20", "flf-demo modpack", null);
    }

    @Override
    public Task<?> getInstallTask(DefaultDependencyManager dependencyManager, Path zipFile,
                                  GameInstanceID instanceId, String iconUrl,
                                  @Nullable Set<String> excludedFiles) {
        throw new UnsupportedOperationException("演示整合包不支持安装");
    }
}
