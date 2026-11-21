package com.hibernet.flfmod.api.game;

import java.nio.file.Path;

/// 版本无关的 HMCL 实例仓库视图。
public interface FLFGameRepository {

    Path instanceRoot(String instanceId);

    boolean hasInstance(String instanceId);

    FLFGameInstance instance(String instanceId);
}
