package com.hibernet.flfmod.test2;

import com.hibernet.flfmod.api.download.DownloadProviderFactory;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.setting.DownloadSource;

/// 第二个演示下载源：`-Dflf.test.downloadProvider2=true` 时参与。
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
        return new DownloadProvider();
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
