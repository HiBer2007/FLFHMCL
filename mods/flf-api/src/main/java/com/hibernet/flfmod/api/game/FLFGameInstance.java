package com.hibernet.flfmod.api.game;

import java.nio.file.Path;

/// 版本无关的 HMCL 游戏实例视图。
public interface FLFGameInstance {

    String id();

    Path root();

    String gameVersion();

    FLFGameRepository repository();
}
