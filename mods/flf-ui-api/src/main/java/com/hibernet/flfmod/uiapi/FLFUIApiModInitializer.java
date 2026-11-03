package com.hibernet.flfmod.uiapi;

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
    }
}
