package com.hibernet.flfmod.api.event;

/// 监听器执行阶段（数值越小越先执行）。
public enum EventPhase {

    /// 最先执行，适合修改参数、提前否决。
    EARLY(0),

    /// 默认阶段。
    DEFAULT(1000),

    /// 最后执行，适合观察结果。
    LATE(2000);

    private final int priority;

    EventPhase(int priority) {
        this.priority = priority;
    }

    public int priority() {
        return priority;
    }
}
