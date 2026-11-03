package com.hibernet.flfmod.auth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 简单的 SSO 登录事件总线，用于通知侧边栏等 UI 组件刷新。
 */
public final class HiBerNETLoginEvent {

    private static final Logger LOG = LogManager.getLogger(HiBerNETLoginEvent.class);

    private HiBerNETLoginEvent() {}

    private static final List<Consumer<String>> listeners = new ArrayList<>();

    /// 注册登录事件监听
    public static void onLogin(Consumer<String> listener) {
        listeners.add(listener);
    }

    /// 触发登录事件
    public static void fireLoggedIn(String username) {
        LOG.info("[HIBERNET-DEBUG] HiBerNETLoginEvent: 触发登录事件, username=" + username);
        for (Consumer<String> listener : listeners) {
            try {
                listener.accept(username);
            } catch (Exception e) {
                LOG.warn("[HIBERNET-DEBUG] 事件监听器异常: " + e.getMessage());
            }
        }
    }
}
