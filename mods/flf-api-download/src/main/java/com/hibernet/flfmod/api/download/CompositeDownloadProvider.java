package com.hibernet.flfmod.api.download;

import org.jackhuang.hmcl.download.ComponentRemoteVersion;
import org.jackhuang.hmcl.download.ComponentRemoteVersionList;
import org.jackhuang.hmcl.download.DownloadCandidate;
import org.jackhuang.hmcl.download.DownloadCandidates;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.game.AssetObject;
import org.jackhuang.hmcl.game.GameComponentType;
import org.jackhuang.hmcl.task.Task;
import org.jackhuang.hmcl.util.CacheRepository;
import org.jackhuang.hmcl.util.versioning.GameVersionNumber;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/// HMCL 3.17 只有一个具体的 DownloadProvider，不再有候选 Provider 列表。
///
/// 这里用组合方式把 FLF 注册的额外候选拼到 HMCL 原生候选之后；
/// 原生 Provider 负责版本列表、缓存和镜像设置，FLF 只增加 URL 候选。
final class CompositeDownloadProvider extends DownloadProvider {

    private final DownloadProvider primary;
    private final List<DownloadProvider> extras;

    CompositeDownloadProvider(DownloadProvider primary, List<DownloadProvider> extras) {
        this.primary = primary;
        this.extras = List.copyOf(extras);
    }

    private DownloadCandidates merge(DownloadCandidates base,
                                     DownloadCandidates extra) {
        if (extra == null || extra.getCandidates().isEmpty()) {
            return base;
        }
        List<DownloadCandidate> candidates = new ArrayList<>(base.getCandidates());
        candidates.addAll(extra.getCandidates());
        return DownloadCandidates.of(candidates);
    }

    private DownloadCandidates extra(java.util.function.Function<DownloadProvider, DownloadCandidates> fn) {
        for (DownloadProvider provider : extras) {
            try {
                DownloadCandidates candidates = fn.apply(provider);
                if (candidates != null && !candidates.getCandidates().isEmpty()) {
                    return candidates;
                }
            } catch (Throwable ignored) {
                // 额外源失败时继续使用原生源
            }
        }
        return null;
    }

    private DownloadCandidates candidates(DownloadCandidates base,
                                           java.util.function.Function<DownloadProvider, DownloadCandidates> fn) {
        return merge(base, extra(fn));
    }

    @Override
    public boolean hasType(GameComponentType type) {
        return primary.hasType(type);
    }

    @Override
    public Task<ComponentRemoteVersionList<?>> getVersionsAsync(
            GameComponentType type, @Nullable GameVersionNumber gameVersion, boolean refresh) {
        return primary.getVersionsAsync(type, gameVersion, refresh);
    }

    @Override
    public CacheRepository getCacheRepository() {
        return primary.getCacheRepository();
    }

    @Override
    public DownloadCandidates getGameVersionListCandidates() {
        return candidates(primary.getGameVersionListCandidates(),
                DownloadProvider::getGameVersionListCandidates);
    }

    @Override
    public FabricLikeVersionListCandidates getFabricVersionListCandidates() {
        FabricLikeVersionListCandidates base = primary.getFabricVersionListCandidates();
        FabricLikeVersionListCandidates extra = extraProvider(DownloadProvider::getFabricVersionListCandidates);
        return extra == null ? base : new FabricLikeVersionListCandidates(
                merge(base.loaderMetaCandidates(), extra.loaderMetaCandidates()),
                merge(base.gameMetaCandidates(), extra.gameMetaCandidates()));
    }

    @Override
    public FabricLikeVersionListCandidates getLegacyFabricVersionListCandidates() {
        FabricLikeVersionListCandidates base = primary.getLegacyFabricVersionListCandidates();
        FabricLikeVersionListCandidates extra = extraProvider(p -> p.getLegacyFabricVersionListCandidates());
        return extra == null ? base : new FabricLikeVersionListCandidates(
                merge(base.loaderMetaCandidates(), extra.loaderMetaCandidates()),
                merge(base.gameMetaCandidates(), extra.gameMetaCandidates()));
    }

    @Override
    public FabricLikeVersionListCandidates getQuiltVersionListCandidates() {
        FabricLikeVersionListCandidates base = primary.getQuiltVersionListCandidates();
        FabricLikeVersionListCandidates extra = extraProvider(p -> p.getQuiltVersionListCandidates());
        return extra == null ? base : new FabricLikeVersionListCandidates(
                merge(base.loaderMetaCandidates(), extra.loaderMetaCandidates()),
                merge(base.gameMetaCandidates(), extra.gameMetaCandidates()));
    }

    private FabricLikeVersionListCandidates extraProvider(
            java.util.function.Function<DownloadProvider, FabricLikeVersionListCandidates> fn) {
        for (DownloadProvider provider : extras) {
            try {
                FabricLikeVersionListCandidates candidates = fn.apply(provider);
                if (candidates != null) return candidates;
            } catch (Throwable ignored) {
                // ignore
            }
        }
        return null;
    }

    @Override
    public DownloadCandidates getForgeVersionListCandidates() {
        return candidates(primary.getForgeVersionListCandidates(),
                DownloadProvider::getForgeVersionListCandidates);
    }

    @Override
    public DownloadCandidates getNeoForgeVersionListCandidates() {
        return candidates(primary.getNeoForgeVersionListCandidates(),
                DownloadProvider::getNeoForgeVersionListCandidates);
    }

    @Override
    public DownloadCandidates getNeoForgeOldVersionListCandidates() {
        return candidates(primary.getNeoForgeOldVersionListCandidates(),
                DownloadProvider::getNeoForgeOldVersionListCandidates);
    }

    @Override
    public DownloadCandidates getCleanroomVersionListCandidates() {
        return candidates(primary.getCleanroomVersionListCandidates(),
                DownloadProvider::getCleanroomVersionListCandidates);
    }

    @Override
    public DownloadCandidates getDownloadCandidates(String baseURL) {
        return candidates(primary.getDownloadCandidates(baseURL),
                p -> p.getDownloadCandidates(baseURL));
    }

    @Override
    public DownloadCandidates getDownloadCandidates(ComponentRemoteVersion remoteVersion) {
        return candidates(primary.getDownloadCandidates(remoteVersion),
                p -> p.getDownloadCandidates(remoteVersion));
    }

    @Override
    public DownloadCandidates getDownloadCandidates(List<String> urls) {
        return candidates(primary.getDownloadCandidates(urls),
                p -> p.getDownloadCandidates(urls));
    }

    @Override
    public DownloadCandidates getVersionListCandidates(String url) {
        return candidates(primary.getVersionListCandidates(url),
                p -> p.getVersionListCandidates(url));
    }

    @Override
    public DownloadCandidates getVersionListCandidates(List<String> urls) {
        return candidates(primary.getVersionListCandidates(urls),
                p -> p.getVersionListCandidates(urls));
    }

    @Override
    public DownloadCandidates getAssetObjectCandidates(AssetObject assetObject) {
        return candidates(primary.getAssetObjectCandidates(assetObject),
                p -> p.getAssetObjectCandidates(assetObject));
    }
}
