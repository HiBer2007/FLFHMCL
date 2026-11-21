package com.hibernet.flfmod.api.game;

import com.hibernet.flfmod.api.task.FLFTasks;
import org.jackhuang.hmcl.download.DefaultCacheRepository;
import org.jackhuang.hmcl.download.DefaultDependencyManager;
import org.jackhuang.hmcl.download.GameBuilder;
import org.jackhuang.hmcl.game.DefaultGameRepository;
import org.jackhuang.hmcl.game.GameComponentType;
import org.jackhuang.hmcl.game.GameInstanceID;
import org.jackhuang.hmcl.setting.DownloadProviders;
import org.jackhuang.hmcl.task.Task;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/// FLFGameInstaller 的 HMCL 实现，业务模组只看到稳定接口。
final class FLFGameInstallerImpl implements FLFGameInstaller {

    @Override
    public boolean ensure(FLFGameRepository repository, String instanceId, FLFGameInstallSpec spec)
            throws Exception {
        if (repository == null || instanceId == null || spec == null) {
            throw new IllegalArgumentException("repository / instanceId / spec 不能为空");
        }
        var handle = FLFGames.handle(repository);
        if (!(handle instanceof DefaultGameRepository defaultRepository)) {
            throw new IOException("当前 HMCL 仓库不支持安装器");
        }
        Path versionRoot = repository.instanceRoot(instanceId);
        Path backupRoot = null;
        if (Files.isRegularFile(versionRoot.resolve(instanceId + ".json"))) {
            backupRoot = versionRoot.resolveSibling(instanceId + ".nsum-backup");
            deleteDirectory(backupRoot);
            Files.move(versionRoot, backupRoot);
        }

        String loader = normalizeLoader(spec.loader());
        GameComponentType loaderType = loader.isBlank()
                ? null : GameComponentType.fromPatchId(loader);
        if (loaderType == null && !loader.isBlank()) {
            throw new IOException("HMCL 不支持的加载器类型: " + loader);
        }
        DefaultDependencyManager dependencyManager = new DefaultDependencyManager(
                defaultRepository,
                DownloadProviders.getDownloadProvider(),
                new DefaultCacheRepository());
        GameBuilder builder = dependencyManager.newGameBuilder(new GameInstanceID(instanceId))
                .component(GameComponentType.GAME, spec.gameVersion());
        if (loaderType != null && spec.loaderVersion() != null && !spec.loaderVersion().isBlank()) {
            builder.component(loaderType, spec.loaderVersion());
        }
        Task<?> task = builder.buildAsync();
        try {
            FLFTasks.runBlocking(task, 30, TimeUnit.MINUTES);
        } catch (Exception e) {
            if (backupRoot != null) {
                try {
                    deleteDirectory(versionRoot);
                    Files.move(backupRoot, versionRoot);
                } catch (IOException ignored) {
                }
            }
            throw e;
        }
        if (backupRoot != null) {
            deleteDirectory(backupRoot);
        }
        return true;
    }

    @Override
    public String normalizeLoader(String loader) {
        if (loader == null) {
            return "";
        }
        String value = loader.toLowerCase(Locale.ROOT).trim();
        return switch (value) {
            case "fabric", "fabric-loader", "fabricloader" -> "fabric";
            case "quilt", "quilt-loader" -> "quilt";
            case "forge", "forge-loader" -> "forge";
            case "neoforge", "neo-forge" -> "neoforge";
            case "optifine" -> "optifine";
            case "liteloader" -> "liteloader";
            default -> value;
        };
    }

    private static void deleteDirectory(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
