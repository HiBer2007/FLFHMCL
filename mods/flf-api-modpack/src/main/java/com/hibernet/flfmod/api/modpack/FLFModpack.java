package com.hibernet.flfmod.api.modpack;

import com.hibernet.flfmod.api.game.FLFGameInstaller;
import com.hibernet.flfmod.api.game.FLFGameRepository;

import java.nio.file.Path;
import java.util.Set;

/// 版本无关的整合包描述。
public interface FLFModpack {

    String name();

    String author();

    String version();

    String gameVersion();

    String description();

    FLFModpackManifest manifest();

    /// 在目标实例目录执行安装。
    void install(FLFModpackInstallContext context) throws Exception;
}
