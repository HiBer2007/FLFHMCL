package com.hibernet.flfmod.api.modpack;

import com.hibernet.flfmod.api.game.FLFGameRepository;

import java.nio.file.Path;
import java.util.Set;

/// 整合包安装上下文。
public record FLFModpackInstallContext(
        FLFGameRepository repository,
        String instanceId,
        Path instanceRoot,
        Path archive,
        Set<String> excludedFiles) {
}
