package com.hibernet.flfmod.api.game;

import org.jackhuang.hmcl.game.GameInstance;
import org.jackhuang.hmcl.game.GameInstanceID;
import org.jackhuang.hmcl.game.GameRepository;

/// HMCL 游戏对象到 FLF 稳定视图的适配入口。
public final class FLFGames {

    private static final FLFGameInstaller INSTALLER = new FLFGameInstallerImpl();

    private FLFGames() {
    }

    public static FLFGameRepository wrap(GameRepository repository) {
        return new WrappedRepository(repository);
    }

    public static FLFGameInstance wrap(GameInstance instance) {
        return new FLFGameInstance() {
            @Override
            public String id() {
                return instance.getId().id();
            }

            @Override
            public java.nio.file.Path root() {
                return instance.getInstanceRoot();
            }

            @Override
            public String gameVersion() {
                return instance.getVersion() == null ? "" : instance.getVersion().toString();
            }

            @Override
            public FLFGameRepository repository() {
                return wrap(instance.getRepository());
            }
        };
    }

    public static FLFGameInstaller installer() {
        return INSTALLER;
    }

    /// 供 FLF API 内部把稳定视图还原为 HMCL 对象；业务模组不应调用。
    static GameRepository handle(FLFGameRepository repository) {
        if (repository instanceof WrappedRepository wrapped) {
            return wrapped.handle();
        }
        throw new IllegalArgumentException("不是 FLF 包装的 HMCL 仓库");
    }

    private record WrappedRepository(GameRepository handle) implements FLFGameRepository {
        @Override
        public java.nio.file.Path instanceRoot(String instanceId) {
            return handle.getInstanceRoot(new GameInstanceID(instanceId));
        }

        @Override
        public boolean hasInstance(String instanceId) {
            return handle.hasInstance(new GameInstanceID(instanceId));
        }

        @Override
        public FLFGameInstance instance(String instanceId) {
            try {
                return wrap(handle.getInstance(new GameInstanceID(instanceId)));
            } catch (Exception e) {
                return null;
            }
        }
    }
}
