package com.hibernet.flfmod.test;

import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.task.Task;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/// 演示整合包：只保存名字，用于验证自动识别链路。
public final class DemoModpack extends Modpack {

    public DemoModpack(String name) {
        super(name, "FLF", "1.0", "1.20", "flf-demo modpack", StandardCharsets.UTF_8, null);
    }

    @Override
    public Task<?> getInstallTask(DefaultDependencyManager dependencyManager, Path zipFile,
                                  String name, String iconUrl) {
        throw new UnsupportedOperationException("演示整合包不支持安装");
    }
}
