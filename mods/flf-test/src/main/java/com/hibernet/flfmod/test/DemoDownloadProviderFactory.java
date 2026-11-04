package com.hibernet.flfmod.test;

import com.hibernet.flfmod.api.download.DownloadProviderFactory;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.download.VersionList;
import org.jackhuang.hmcl.setting.DownloadSource;

import java.net.URI;
import java.util.List;

/// 演示下载源：仅在 `-Dflf.test.downloadProvider=true` 时参与候选列表，
/// 用于验证“注册的下载源会被追加到 HMCL 候选顺序”这条链路。
public final class DemoDownloadProviderFactory implements DownloadProviderFactory {

    public static final DemoDownloadProviderFactory INSTANCE = new DemoDownloadProviderFactory();

    private DemoDownloadProviderFactory() {
    }

    @Override
    public String name() {
        return "flf-demo";
    }

    @Override
    public DownloadProvider create() {
        return new DemoDownloadProvider();
    }

    @Override
    public int priority() {
        return 5000;
    }

    @Override
    public boolean supports(DownloadSource source) {
        return Boolean.getBoolean("flf.test.downloadProvider");
    }

    private static final class DemoDownloadProvider implements DownloadProvider {

        @Override
        public List<URI> getVersionListURLs() {
            return List.of();
        }

        @Override
        public List<URI> getAssetObjectCandidates(String assetObjectLocation) {
            return List.of();
        }

        @Override
        public String injectURL(String baseURL) {
            return baseURL;
        }

        @Override
        public VersionList<?> getVersionListById(String id) {
            throw new IllegalArgumentException("演示下载源没有版本列表: " + id);
        }

        @Override
        public int getConcurrency() {
            return 1;
        }
    }
}
