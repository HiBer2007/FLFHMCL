package com.hibernet.flfmod.api.modpack;

import java.io.IOException;
import java.nio.file.Path;

/// 版本无关的整合包提供者。
///
/// <p>`createCompletionTask` / `createUpdateTask` 返回 HMCL Task；FLF API 会把
/// 它接入 HMCL 的安装阶段。业务模组不需要再实现 HMCL 的 `ModpackProvider`。</p>
public interface FLFModpackProvider {

    String name();

    /// 读取压缩包里的清单；不是本类型时返回 `null`。
    FLFModpack readManifest(FLFModpackArchive archive, Path file) throws IOException;

    /// 启动/登录前的完成阶段任务；无需处理时返回 `null`。
    Object createCompletionTask(String instanceId, com.hibernet.flfmod.api.game.FLFGameRepository repository);

    /// 更新整合包时的任务；无需处理时返回 `null`。
    Object createUpdateTask(String instanceId, com.hibernet.flfmod.api.game.FLFGameRepository repository,
                            Path archive, FLFModpack modpack, java.util.Set<String> excludedFiles);
}
