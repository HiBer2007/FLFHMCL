package com.hibernet.flfmod.api.registry;

import java.util.Objects;

/// 注册表的标识（id + 条目类型）。
public final class RegistryKey<T> {

    private final String id;
    private final Class<T> type;

    private RegistryKey(String id, Class<T> type) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
    }

    public static <T> RegistryKey<T> of(String id, Class<T> type) {
        return new RegistryKey<>(id, type);
    }

    public String id() {
        return id;
    }

    public Class<T> type() {
        return type;
    }

    @Override
    public String toString() {
        return id;
    }
}
