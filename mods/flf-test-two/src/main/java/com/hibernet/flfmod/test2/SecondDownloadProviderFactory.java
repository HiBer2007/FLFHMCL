package com.hibernet.flfmod.test2;

import com.hibernet.flfmod.api.download.DownloadProviderFactory;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.download.VersionList;
import org.jackhuang.hmcl.setting.DownloadSource;

import java.net.URI;
import java.util.List;

/// 第二个演示下载源：`-Dflf.test.downloadProvider2=true` 时参与候选。
public final class SecondDownloadProviderFactory implements DownloadProviderFactory {

    public static final SecondDownloadProviderFactory INSTANCE = new SecondDownloadProviderFactory();

    private SecondDownloadProviderFactory() {
    }

    @Override
    public String name() {
        return "flf-demo-two";
    }

    @Override
    public DownloadProvider create() {
        return new DownloadProvider() {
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
                throw new IllegalArgumentException("第二个演示下载源没有版本列表: " + id);
            }

            @Override
            public int getConcurrency() {
                return 1;
            }
        };
    }

    @Override
    public int priority() {
        return 5001;
    }

    @Override
    public boolean supports(DownloadSource source) {
        return Boolean.getBoolean("flf.test.downloadProvider2");
    }
}
