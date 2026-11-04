package com.hibernet.flfmod.api.launch;

import org.jackhuang.hmcl.auth.AuthInfo;
import org.jackhuang.hmcl.game.GameRepository;
import org.jackhuang.hmcl.game.LaunchOptions;
import org.jackhuang.hmcl.game.Version;
import org.jackhuang.hmcl.launch.Launcher;

/// 一次启动的上下文。
public record LaunchContext(
        GameRepository repository,
        Version version,
        AuthInfo authInfo,
        LaunchOptions launchOptions,
        Launcher launcher) {
}
