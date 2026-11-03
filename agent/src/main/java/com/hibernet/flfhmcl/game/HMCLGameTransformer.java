package com.hibernet.flfhmcl.game;

import net.fabricmc.loader.impl.game.patch.GameTransformer;

/// HMCL 的 GameTransformer 实现。
/// 
/// <p>
/// Fabric Loader 要求 GameProvider 提供 GameTransformer 用于
/// 对入口点 jar 进行必要修改。由于 HMCL 不需要任何入口点转换，
/// 此实现为空操作。
/// </p>
///
/// <p>
/// 在 Minecraft 场景中，EntrypointPatch 负责修改 Minecraft 主类
/// 使其在 Fabric 环境中运行。对于 HMCL，主类可以直接在 Fabric 环境中
/// 运行，因此不需要转换。
/// </p>
///
/// @see GameTransformer
/// @see HMCLGameProvider
public final class HMCLGameTransformer extends GameTransformer {

    /// 构造一个空转换器。
    /// 不注册任何 EntrypointPatch。
    public HMCLGameTransformer() {
        // 不添加任何 EntrypointPatch
        // HMCL 的 main 方法可以直接在 Fabric ClassLoader 中运行
    }
}
