/*
 * HiBerNET SSO Bridge — HMCL → Minecraft SSO info pass-through mod
 * Copyright (C) 2026 HiBerNET
 */
package com.hibernet.flfmod.auth.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// SSO 桥接配置变更事件。
///
/// @param mode 变更后的模式
/// @param isGlobal 是否全局设置（false=实例设置）
/// @param isOverridden 实例模式下是否已覆写（true=使用实例值；false=继承全局）
public record SSOBridgeEvent(
        SSOBridgeConfig.Mode mode,
        boolean isGlobal,
        boolean isOverridden
) {
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");
    private static final List<Consumer<SSOBridgeEvent>> listeners = new ArrayList<>();

    /// 注册事件监听。
    public static void onModeChanged(Consumer<SSOBridgeEvent> listener) {
        listeners.add(listener);
        LOG.debug("[SSO-Bridge] 事件监听已注册，当前共 {} 个监听器", listeners.size());
    }

    /// 触发模式变更事件。
    public static void fireModeChanged(SSOBridgeConfig.Mode mode, boolean isGlobal, boolean isOverridden) {
        var event = new SSOBridgeEvent(mode, isGlobal, isOverridden);
        LOG.debug("[SSO-Bridge] 触发配置变更: mode={}, isGlobal={}, isOverridden={}",
                mode, isGlobal, isOverridden);
        for (Consumer<SSOBridgeEvent> listener : listeners) {
            try {
                listener.accept(event);
            } catch (Exception e) {
                LOG.warn("[SSO-Bridge] 事件监听器异常: {}", e.getMessage());
            }
        }
    }
}
