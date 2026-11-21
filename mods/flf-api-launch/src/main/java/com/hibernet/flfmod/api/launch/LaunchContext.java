package com.hibernet.flfmod.api.launch;

import org.jackhuang.hmcl.auth.AuthInfo;
import org.jackhuang.hmcl.game.GameInstance;
import org.jackhuang.hmcl.game.GameInstanceManifest;
import org.jackhuang.hmcl.game.LaunchOptions;
import org.jackhuang.hmcl.launch.Launcher;

/// 一次启动的上下文。
///
/// HMCL 3.17 用 {@link GameInstance} / {@link GameInstanceManifest} 取代了
/// 旧的 `Version`；manifest 是本次启动实际使用的解析后清单。
public record LaunchContext(
        GameInstance instance,
        GameInstanceManifest manifest,
        AuthInfo authInfo,
        LaunchOptions launchOptions,
        Launcher launcher) {
}
