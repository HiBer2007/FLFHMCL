package com.hibernet.flfmod.api.launch;

import com.hibernet.flfmod.api.ModIds;
import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.api.registry.Registries;
import com.hibernet.flfmod.api.registry.Registry;
import com.hibernet.flfmod.api.registry.RegistryKey;

import java.util.List;

/// 启动提供者注册表。所有提供者都必须实现环境/参数注入。
public final class LaunchStrategies {

    private static final Registry<LauncherProvider> REGISTRY = Registries.track(
            Registry.create(RegistryKey.of("flf:launch_strategies", LauncherProvider.class)));

    private LaunchStrategies() {
    }

    public static LauncherProvider register(LauncherProvider provider) {
        return register(Identifier.of(ModIds.current(), provider.name()), provider);
    }

    public static LauncherProvider register(Identifier id, LauncherProvider provider) {
        REGISTRY.register(id, provider);
        return provider;
    }

    /// 兼容旧实现；LaunchStrategy 本身就是 LauncherProvider。
    public static LaunchStrategy register(LaunchStrategy strategy) {
        register((LauncherProvider) strategy);
        return strategy;
    }

    public static LaunchStrategy register(Identifier id, LaunchStrategy strategy) {
        register(id, (LauncherProvider) strategy);
        return strategy;
    }

    public static boolean tryRegister(LauncherProvider provider) {
        return REGISTRY.tryRegister(Identifier.of(ModIds.current(), provider.name()), provider);
    }

    public static boolean tryRegister(LaunchStrategy strategy) {
        return tryRegister((LauncherProvider) strategy);
    }

    public static List<LauncherProvider> all() {
        return REGISTRY.entries().stream().map(Registry.Entry::value).toList();
    }

    public static int count() {
        return REGISTRY.size();
    }

    /// 选择第一个声明接管本次启动的提供者。
    public static LauncherProvider select(LaunchContext context) {
        for (LauncherProvider provider : all()) {
            try {
                if (provider.handles(context)) {
                    return provider;
                }
            } catch (Throwable ignored) {
                // 单个提供者判断失败不影响其它提供者
            }
        }
        return null;
    }

    /// 对所有提供者执行启动注入；单个失败不影响其它注入。
    public static void injectAll(LaunchEnvironment environment) {
        for (LauncherProvider provider : all()) {
            try {
                provider.inject(environment);
            } catch (Throwable ignored) {
                // 注入失败不阻塞启动
            }
        }
    }

    public static Registry<LauncherProvider> registry() {
        return REGISTRY;
    }
}
