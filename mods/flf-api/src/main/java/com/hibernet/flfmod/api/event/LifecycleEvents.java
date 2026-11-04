package com.hibernet.flfmod.api.event;

/// 平台生命周期事件。
public interface LifecycleEvents {

    /// 所有 mod 初始化完成、注册表冻结之后触发（FX 线程）。
    FLFEvent<Runnable> REGISTRIES_FROZEN = FLFEvents.create(Runnable.class);

    /// HMCL 主界面构造完成（FX 线程）。
    FLFEvent<Runnable> UI_READY = FLFEvents.create(Runnable.class);

    /// 启动器退出前。
    FLFEvent<Runnable> SHUTDOWN = FLFEvents.create(Runnable.class);
}
