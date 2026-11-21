package com.hibernet.flfmod.api.launch;

import com.hibernet.flfmod.api.game.FLFGameRepository;

import java.nio.file.Path;

/// 一次启动的稳定上下文。
///
/// <p>不含 HMCL 的 `GameInstance` / `Version` 类型；版本差异由 FLF API
/// 的 Mixin 适配层处理。</p>
public record LaunchContext(
        String instanceId,
        Path instanceRoot,
        String gameVersion,
        FLFGameRepository repository,
        FLFGameLauncher launcher,
        Object authInfo,
        Object launchOptions) {
}
