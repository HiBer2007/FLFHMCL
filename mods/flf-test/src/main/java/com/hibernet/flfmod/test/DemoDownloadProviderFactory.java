package com.hibernet.flfmod.test;

import com.hibernet.flfmod.api.download.DownloadProviderFactory;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.setting.DownloadSource;

/// 演示下载源。HMCL 3.17 的 DownloadProvider 已是具体类，
/// 且 DownloadProviders 不再暴露候选列表，演示源只保留注册链路。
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
        return new DownloadProvider();
    }

    @Override
    public int priority() {
        return 5000;
    }

    @Override
    public boolean supports(DownloadSource source) {
        return Boolean.getBoolean("flf.test.downloadProvider");
    }
}
