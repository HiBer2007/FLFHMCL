package com.hibernet.flfmod.api.event;

/// 一次注册的句柄，可用于注销监听器。
public interface EventHandle extends AutoCloseable {

    void unregister();

    @Override
    default void close() {
        unregister();
    }
}
