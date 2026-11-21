package com.hibernet.flfmod.api.game;

/// 游戏本体/加载器安装三元组。
public record FLFGameInstallSpec(String gameVersion, String loader, String loaderVersion) {
}
