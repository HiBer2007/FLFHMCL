package com.hibernet.flfmod.api.download;

import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.setting.DownloadSource;

/// 下载源工厂。
///
/// <p>注册后，HMCL 的下载候选列表会包含这个源；`AutoDownloadProvider`
/// 会按候选顺序尝试，直到某个源可用。</p>
public interface DownloadProviderFactory {

    /// 唯一名字，用于注册表 id 与日志。
    String name();

    /// 创建下载源实例。
    DownloadProvider create();

    /// 数值越小越靠前；默认排在官方/镜像之后。
    default int priority() {
        return 1000;
    }

    /// 是否参与某个下载源策略（默认参与所有策略）。
    default boolean supports(DownloadSource source) {
        return true;
    }
}
