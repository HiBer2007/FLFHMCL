package com.hibernet.flfmod.api.event;

import java.util.function.Function;

/// 事件工厂。
public final class FLFEvents {

    private FLFEvents() {
    }

    /// 创建通用事件：内部用动态代理生成聚合监听器，适合低频事件。
    public static <T> FLFEvent<T> create(Class<T> type) {
        return new ArrayBackedEvent<>(type, null);
    }

    /// 创建高频事件：由调用方提供“数组 → 聚合监听器”的生成函数，触发期零反射。
    public static <T> FLFEvent<T> create(Class<T> type, Function<T[], T> invokerFactory) {
        return new ArrayBackedEvent<>(type, invokerFactory);
    }
}
