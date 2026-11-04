package com.hibernet.flfmod.api.event;

/// 可取消事件的监听器返回值。
public enum EventResult {

    /// 不表态，交给后续监听器或默认逻辑。
    PASS,

    /// 明确允许（用于“默认拒绝”的事件）。
    ALLOW,

    /// 明确拒绝；触发方遇到 DENY 会停止后续监听器并取消操作。
    DENY
}
