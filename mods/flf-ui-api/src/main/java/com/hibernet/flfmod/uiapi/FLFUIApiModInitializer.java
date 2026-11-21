package com.hibernet.flfmod.uiapi;

import com.hibernet.flfmod.api.event.LifecycleEvents;
import com.hibernet.flfmod.api.registry.Identifier;
import net.fabricmc.api.ModInitializer;
import org.jackhuang.hmcl.ui.SVG;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// FLFHMCL UI API 的 mod 入口。
///
/// <p>API 本体是 {@link FLFHMCLUIApi} 单例；这里只做初始化日志，
/// 侧栏/页面的实际注入由 mixin 在 HMCL 界面构造时完成。</p>
public final class FLFUIApiModInitializer implements ModInitializer {

    private static final Logger LOG = LogManager.getLogger(FLFUIApiModInitializer.class);

    @Override
    public void onInitialize() {
        LOG.info("[FLF-UIApi] FLFHMCL UI API 已就绪: {}", FLFHMCLUIApi.instance());
        // 供使用方参考的图标示例，避免文档里写出不存在的 SVG 常量
        LOG.debug("[FLF-UIApi] 可用图标示例: {}", SVG.INFO);

        if (Boolean.getBoolean("flf.ui.probe")) {
            installProbe();
        }

        // FLFHMCL 自身的启动配置（早期加载语言 / 窗口）也通过 UI API 注册。
        LifecycleEvents.UI_READY.register(FLFHMCLSettingsSection::register);
    }

    /// 跨版本自检探针：不依赖 flf-test / 扩展模组，适合 3.14/3.15/3.16 单独验证。
    private void installProbe() {
        FLFHMCLUIApi api = FLFHMCLUIApi.instance();
        Identifier page = UiLocations.SETTINGS_DOWNLOAD;
        api.registerInitializer(page, ctx -> {
            ctx.initial("probe", "initial");
            LOG.info("[FLF-UIApi] probe initializer: {} initial={}", ctx.pageId(), ctx.initial("probe"));
        });
        api.registerDataProvider(page, ctx -> {
            ctx.provide("probe", "runtime");
            ctx.add(FLFComponents.card(FLFComponents.label("UI API probe: " + ctx.value("probe"))));
            LOG.info("[FLF-UIApi] probe provider: {} value={}", ctx.pageId(), ctx.value("probe"));
        });
        api.registerExecutor(Identifier.of("flf-ui-api", "probe"), ctx ->
                LOG.info("[FLF-UIApi] probe executor: {} value={}", ctx.pageId(), ctx.value("probe")));
        api.onPage(page, node -> LOG.info("[FLF-UIApi] probe page hook: {}", api.pageId(node)));
    }
}
