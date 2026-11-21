package com.hibernet.flfmod.api.modpack;

import com.hibernet.flfmod.api.game.FLFGames;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.game.GameInstanceID;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.modpack.ModpackManifest;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.task.Task;

import java.nio.file.Path;
import java.util.Set;

/// HMCL Modpack 到稳定 FLFModpack 的适配器。
final class FLFModpackAdapter extends Modpack {

    private final FLFModpackProviderAdapter provider;
    private final FLFModpack stable;

    FLFModpackAdapter(FLFModpackProviderAdapter provider, FLFModpack stable) {
        super(stable.name(), stable.author(), stable.version(), stable.gameVersion(),
                stable.description(), new Manifest(provider));
        this.provider = provider;
        this.stable = stable;
    }

    FLFModpack stableModpack() {
        return stable;
    }

    @Override
    public Task<?> getInstallTask(DefaultDependencyManager dependencyManager, Path zipFile,
                                  GameInstanceID instanceId, String iconUrl,
                                  Set<String> excludedFiles) {
        String id = instanceId.id();
        return Task.runAsync("安装整合包 " + id, () ->
                stable.install(new FLFModpackInstallContext(
                        FLFGames.wrap(dependencyManager.getGameRepository()),
                        id,
                        dependencyManager.getGameRepository()
                                .getInstanceRoot(new GameInstanceID(id)),
                        zipFile,
                        excludedFiles)));
    }

    private record Manifest(FLFModpackProviderAdapter provider) implements ModpackManifest {
        @Override
        public ModpackProvider getProvider() {
            return provider;
        }
    }
}
