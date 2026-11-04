package com.hibernet.flfmod.api.registry;

import java.util.Objects;
import java.util.regex.Pattern;

/// 注册表条目的命名空间 ID（`namespace:path`）。
public record Identifier(String namespace, String path) implements Comparable<Identifier> {

    private static final Pattern PART = Pattern.compile("[a-z0-9_.-]+");

    public Identifier {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!PART.matcher(namespace).matches()) {
            throw new IllegalArgumentException("非法命名空间: " + namespace);
        }
        if (!PART.matcher(path).matches()) {
            throw new IllegalArgumentException("非法 id 路径: " + path);
        }
    }

    public static Identifier of(String namespace, String path) {
        return new Identifier(namespace, path);
    }

    /// 解析 `namespace:path`；没有冒号时命名空间默认为 `flf`。
    public static Identifier parse(String value) {
        Objects.requireNonNull(value, "value");
        int index = value.indexOf(':');
        if (index < 0) {
            return new Identifier("flf", value);
        }
        return new Identifier(value.substring(0, index), value.substring(index + 1));
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }

    @Override
    public int compareTo(Identifier other) {
        int result = namespace.compareTo(other.namespace);
        return result != 0 ? result : path.compareTo(other.path);
    }
}
