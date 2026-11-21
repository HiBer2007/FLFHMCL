package com.hibernet.flfmod.api.download;

import com.hibernet.flfmod.api.ModIds;
import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.api.registry.Registries;
import com.hibernet.flfmod.api.registry.Registry;
import com.hibernet.flfmod.api.registry.RegistryKey;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.setting.DownloadSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/// 下载源注册表。
public final class DownloadSources {

    private static final Logger LOG = LogManager.getLogger(DownloadSources.class);

    private static final Registry<DownloadProviderFactory> REGISTRY = Registries.track(
            Registry.create(RegistryKey.of("flf:download_providers", DownloadProviderFactory.class)));

    private DownloadSources() {
    }

    public static DownloadProviderFactory register(DownloadProviderFactory factory) {
        return register(Identifier.of(ModIds.current(), factory.name()), factory);
    }

    public static DownloadProviderFactory register(Identifier id, DownloadProviderFactory factory) {
        REGISTRY.register(id, factory);
        return factory;
    }

    /// 尝试注册；冲突或已冻结时返回 `false`。
    public static boolean tryRegister(DownloadProviderFactory factory) {
        return REGISTRY.tryRegister(Identifier.of(ModIds.current(), factory.name()), factory);
    }

    public static List<DownloadProviderFactory> all() {
        return REGISTRY.entries().stream().map(Registry.Entry::value).toList();
    }

    public static int count() {
        return REGISTRY.size();
    }

    /// HMCL 3.17 只有一个 DownloadProvider；把注册的额外源组合到原生 Provider 之后。
    public static DownloadProvider compose(DownloadProvider primary) {
        List<DownloadProvider> extras = new ArrayList<>();
        for (DownloadProviderFactory factory : all()) {
            try {
                if (!factory.supports(DownloadSource.DEFAULT)) {
                    continue;
                }
                DownloadProvider provider = factory.create();
                if (provider != null) {
                    extras.add(provider);
                }
            } catch (Throwable t) {
                LOG.error("[FLF] 创建下载源失败: {}", factory.name(), t);
            }
        }
        if (extras.isEmpty()) {
            return primary;
        }
        return new CompositeDownloadProvider(primary, extras);
    }

    /// 在 HMCL 原有候选之后追加注册的下载源。
    public static List<DownloadProvider> candidates(DownloadSource source, List<DownloadProvider> baseline) {
        List<DownloadProviderFactory> extra = new ArrayList<>();
        for (DownloadProviderFactory factory : all()) {
            try {
                if (factory.supports(source)) {
                    extra.add(factory);
                }
            } catch (Throwable ignored) {
                // 单个判断失败不影响其它源
            }
        }
        extra.sort(Comparator.comparingInt(DownloadProviderFactory::priority));

        List<DownloadProvider> result = new ArrayList<>(baseline);
        for (DownloadProviderFactory factory : extra) {
            try {
                result.add(factory.create());
            } catch (Throwable t) {
                LOG.error("[FLF] 创建下载源失败: {}", factory.name(), t);
            }
        }
        return List.copyOf(result);
    }

    public static Registry<DownloadProviderFactory> registry() {
        return REGISTRY;
    }
}
