package com.hibernet.flfmod.api;

import com.hibernet.flfmod.api.bridge.HmclEventBridge;
import net.fabricmc.api.ModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// flf-api 的 mod 入口：安装 HMCL 事件桥。
public final class FLFApiModInitializer implements ModInitializer {

    private static final Logger LOG = LogManager.getLogger(FLFApiModInitializer.class);

    @Override
    public void onInitialize() {
        HmclEventBridge.install();
        LOG.info("[FLF] flf-api {} 已就绪", FLFApi.VERSION);
    }
}
