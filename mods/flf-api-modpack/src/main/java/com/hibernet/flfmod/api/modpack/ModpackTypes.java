package com.hibernet.flfmod.api.modpack;

import com.hibernet.flfmod.api.ModIds;
import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.api.registry.Registries;
import com.hibernet.flfmod.api.registry.Registry;
import com.hibernet.flfmod.api.registry.RegistryKey;
import org.jackhuang.hmcl.modpack.ModpackProvider;

import java.util.AbstractMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// 整合包类型注册表。
public final class ModpackTypes {

    private static final Registry<ModpackProvider> REGISTRY = Registries.track(
            Registry.create(RegistryKey.of("flf:modpack_providers", ModpackProvider.class)));

    private ModpackTypes() {
    }

    /// 注册版本无关的 FLF 整合包提供者；内部自动适配 HMCL ModpackProvider。
    public static ModpackProvider register(FLFModpackProvider provider) {
        return register(new FLFModpackProviderAdapter(provider));
    }

    public static ModpackProvider register(Identifier id, FLFModpackProvider provider) {
        return register(id, new FLFModpackProviderAdapter(provider));
    }

    /// 以 `flf:<provider.getName()>` 为 id 注册。
    public static ModpackProvider register(ModpackProvider provider) {
        return register(Identifier.of(ModIds.current(), provider.getName()), provider);
    }

    public static ModpackProvider register(Identifier id, ModpackProvider provider) {
        REGISTRY.register(id, provider);
        return provider;
    }

    /// 尝试注册；冲突或已冻结时返回 `false`。
    public static boolean tryRegister(ModpackProvider provider) {
        return REGISTRY.tryRegister(Identifier.of(ModIds.current(), provider.getName()), provider);
    }

    public static boolean tryRegister(Identifier id, ModpackProvider provider) {
        return REGISTRY.tryRegister(id, provider);
    }

    public static List<ModpackProvider> all() {
        return REGISTRY.entries().stream().map(Registry.Entry::value).toList();
    }

    public static int count() {
        return REGISTRY.size();
    }

    /// 按 HMCL 的 type 字符串（即 `ModpackProvider#getName()`）查找。
    public static ModpackProvider getByType(String type) {
        for (ModpackProvider provider : all()) {
            if (provider.getName().equals(type)) {
                return provider;
            }
        }
        return null;
    }

    /// 生成 `ModpackHelper.providers` 的实时视图：内建 + 注册表。
    public static Map<String, ModpackProvider> view(Map<String, ModpackProvider> builtins) {
        return new AbstractMap<>() {
            @Override
            public ModpackProvider get(Object key) {
                ModpackProvider builtin = builtins.get(key);
                if (builtin != null) {
                    return builtin;
                }
                return key instanceof String type ? getByType(type) : null;
            }

            @Override
            public boolean containsKey(Object key) {
                return get(key) != null;
            }

            @Override
            public Set<Entry<String, ModpackProvider>> entrySet() {
                Map<String, ModpackProvider> all = new LinkedHashMap<>(builtins);
                for (ModpackProvider provider : ModpackTypes.all()) {
                    all.putIfAbsent(provider.getName(), provider);
                }
                return all.entrySet();
            }
        };
    }

    public static Registry<ModpackProvider> registry() {
        return REGISTRY;
    }
}
