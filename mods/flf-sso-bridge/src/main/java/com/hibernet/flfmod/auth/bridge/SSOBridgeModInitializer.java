/*
 * HiBerNET SSO Bridge — HMCL → Minecraft SSO info pass-through mod
 * Copyright (C) 2026 HiBerNET
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.hibernet.flfmod.auth.bridge;

import net.fabricmc.api.ModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// HiBerNET SSO Bridge 模组入口点。
///
/// 本模组将 SSO mod 存储的账户信息传递到 Minecraft 游戏内，
/// 支持通过 JVM 系统参数（-D）或环境变量两种方式。
///
/// 需要在 HMCL 设置中开启对应的传递模式。
public final class SSOBridgeModInitializer implements ModInitializer {
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");

    @Override
    public void onInitialize() {
        LOG.info("[SSO-Bridge] HiBerNET SSO Bridge 模组初始化中...");
        SSOBridgeConfig.load();
        LOG.info("[SSO-Bridge] HiBerNET SSO Bridge 模组初始化完成, 当前模式={}", SSOBridgeConfig.getMode());
    }
}
