package com.hibernet.flfmod.api.registry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/// 全局注册表清单：所有模块创建的注册表都会登记到这里，统一冻结。
public final class Registries {

    private static final List<Registry<?>> ALL = new CopyOnWriteArrayList<>();

    private Registries() {
    }

    /// 把注册表纳入统一冻结范围（模块静态初始化时调用）。
    public static <T> Registry<T> track(Registry<T> registry) {
        ALL.add(registry);
        return registry;
    }

    public static List<Registry<?>> all() {
        return List.copyOf(ALL);
    }

    public static void freezeAll() {
        for (Registry<?> registry : ALL) {
            registry.freeze();
        }
    }

    public static boolean isFrozen() {
        for (Registry<?> registry : ALL) {
            if (!registry.isFrozen()) {
                return false;
            }
        }
        return true;
    }
}
