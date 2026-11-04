package com.hibernet.flfmod.api.launch;

import org.jackhuang.hmcl.util.platform.ManagedProcess;

/// 自定义启动方式。
///
/// <p>默认启动逻辑仍然走 HMCL；只有 `handles` 返回 `true` 的策略才会在
/// `DefaultLauncher#launch()` 之前接管，由策略自己构建命令、启动进程并返回
/// {@link ManagedProcess}。</p>
public interface LaunchStrategy {

    /// 唯一名字，用于注册表 id 与日志。
    String name();

    /// 是否接管这次启动。
    boolean handles(LaunchContext context);

    /// 执行启动；返回值会作为 HMCL 的启动结果。
    ManagedProcess launch(LaunchContext context) throws Exception;
}
