package com.hibernet.flfmod.api.launch;

import com.hibernet.flfmod.api.ModIds;
import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.api.registry.Registries;
import com.hibernet.flfmod.api.registry.Registry;
import com.hibernet.flfmod.api.registry.RegistryKey;

import java.util.List;

/// 启动方式注册表。
public final class LaunchStrategies {

    private static final Registry<LaunchStrategy> REGISTRY = Registries.track(
            Registry.create(RegistryKey.of("flf:launch_strategies", LaunchStrategy.class)));

    private LaunchStrategies() {
    }

    public static LaunchStrategy register(LaunchStrategy strategy) {
        return register(Identifier.of(ModIds.current(), strategy.name()), strategy);
    }

    public static LaunchStrategy register(Identifier id, LaunchStrategy strategy) {
        REGISTRY.register(id, strategy);
        return strategy;
    }

    /// 尝试注册；冲突或已冻结时返回 `false`。
    public static boolean tryRegister(LaunchStrategy strategy) {
        return REGISTRY.tryRegister(Identifier.of(ModIds.current(), strategy.name()), strategy);
    }

    public static List<LaunchStrategy> all() {
        return REGISTRY.entries().stream().map(Registry.Entry::value).toList();
    }

    public static int count() {
        return REGISTRY.size();
    }

    /// 选择第一个声明接管本次启动的策略。
    public static LaunchStrategy select(LaunchContext context) {
        for (LaunchStrategy strategy : all()) {
            try {
                if (strategy.handles(context)) {
                    return strategy;
                }
            } catch (Throwable ignored) {
                // 单个策略的判断失败不影响其它策略
            }
        }
        return null;
    }

    public static Registry<LaunchStrategy> registry() {
        return REGISTRY;
    }
}
