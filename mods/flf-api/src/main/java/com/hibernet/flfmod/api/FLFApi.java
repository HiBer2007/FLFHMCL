package com.hibernet.flfmod.api;

import com.hibernet.flfmod.api.event.LifecycleEvents;
import com.hibernet.flfmod.api.registry.Registries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// 平台 API 入口。
///
/// <p>agent 在 mod 初始化结束后通过反射调用 {@link #onModsInitialized()}；
/// UI 就绪由 {@code RootPage$Skin} 的 Mixin 触发。</p>
public final class FLFApi {

    public static final String VERSION = "2.2.2.17";

    private static final Logger LOG = LogManager.getLogger(FLFApi.class);

    private FLFApi() {
    }

    /// 所有 mod 的 `onInitialize` 执行完成：冻结注册表并广播生命周期事件。
    public static void onModsInitialized() {
        Registries.freezeAll();
        LOG.info("[FLF] 注册表已冻结（{} 个注册表）", Registries.all().size());
        LifecycleEvents.REGISTRIES_FROZEN.invoker().run();
    }

    /// HMCL 主界面构造完成。
    public static void onUiReady() {
        LOG.info("[FLF] UI 就绪");
        LifecycleEvents.UI_READY.invoker().run();
    }

    /// 启动器退出前。
    public static void onShutdown() {
        LifecycleEvents.SHUTDOWN.invoker().run();
    }
}
