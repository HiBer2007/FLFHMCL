package com.hibernet.flfmod.api.registry;

import com.hibernet.flfmod.api.ModIds;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/// 一个扩展注册表。
///
/// <p>注册发生在 mod 初始化阶段；所有注册表在初始化结束时统一冻结，
/// 冻结后再注册会抛 {@link IllegalStateException}（fail-fast，避免半生效状态）。</p>
public final class Registry<T> {

    private static final Logger LOG = LogManager.getLogger(Registry.class);

    private final RegistryKey<T> key;
    private final Map<Identifier, T> entries = new LinkedHashMap<>();
    private boolean frozen;

    private Registry(RegistryKey<T> key) {
        this.key = key;
    }

    public static <T> Registry<T> create(RegistryKey<T> key) {
        return new Registry<>(key);
    }

    public RegistryKey<T> key() {
        return key;
    }

    public synchronized T register(Identifier id, T value) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(value, "value");
        if (frozen) {
            throw new IllegalStateException(
                    "注册表 " + key.id() + " 已冻结，不能再注册 " + id
                            + "（请在 mod 的 onInitialize 中注册）");
        }
        ModIds.requireNamespace(id);
        if (entries.containsKey(id)) {
            throw new IllegalArgumentException(
                    "注册表 " + key.id() + " 中已存在 id " + id);
        }
        entries.put(id, value);
        LOG.info("[FLF] 注册 {} -> {}", key.id(), id);
        return value;
    }

    /// 尝试注册；冲突或已冻结时返回 `false`，不抛异常（供“可失败”的注册场景使用）。
    public synchronized boolean tryRegister(Identifier id, T value) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(value, "value");
        if (frozen) {
            LOG.warn("[FLF] 注册表 {} 已冻结，忽略 {}", key.id(), id);
            return false;
        }
        try {
            ModIds.requireNamespace(id);
        } catch (IllegalArgumentException e) {
            LOG.warn("[FLF] {}", e.getMessage());
            return false;
        }
        if (entries.containsKey(id)) {
            LOG.warn("[FLF] 注册表 {} 中已存在 id {}，忽略后注册者", key.id(), id);
            return false;
        }
        entries.put(id, value);
        LOG.info("[FLF] 注册 {} -> {}", key.id(), id);
        return true;
    }

    public synchronized Optional<T> get(Identifier id) {
        return Optional.ofNullable(entries.get(id));
    }

    public synchronized T getOrThrow(Identifier id) {
        T value = entries.get(id);
        if (value == null) {
            throw new IllegalArgumentException("注册表 " + key.id() + " 中没有 id " + id);
        }
        return value;
    }

    public synchronized List<Entry<T>> entries() {
        List<Entry<T>> result = new ArrayList<>(entries.size());
        entries.forEach((id, value) -> result.add(new Entry<>(id, value)));
        return List.copyOf(result);
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    public synchronized void freeze() {
        if (!frozen) {
            frozen = true;
            LOG.info("[FLF] 注册表 {} 已冻结（{} 项）", key.id(), entries.size());
        }
    }

    public record Entry<T>(Identifier id, T value) {
    }
}
