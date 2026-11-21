package com.hibernet.flfmod.api.game;

/// 版本无关的游戏本体/加载器安装端点。
public interface FLFGameInstaller {

    /// 确保实例的游戏版本和加载器符合 {@code spec}；返回是否发生了安装/切换。
    boolean ensure(FLFGameRepository repository, String instanceId, FLFGameInstallSpec spec)
            throws Exception;

    /// 把加载器别名归一化（fabric / quilt / forge / neoforge / ...）。
    String normalizeLoader(String loader);
}
