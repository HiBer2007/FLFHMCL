package com.hibernet.flfmod.api.launch;

import com.hibernet.flfmod.api.game.FLFGames;
import org.jackhuang.hmcl.game.GameRepository;
import org.jackhuang.hmcl.launch.Launcher;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;

/// 从 HMCL 的 `Launcher` 实例读取启动上下文。
///
/// <p>这里刻意不使用 `GameInstance` 的编译期引用：HMCL 3.15/3.16 使用
/// `Version`，3.17 使用 `GameInstance`；通过反射读取两者共有的
/// `getId` / `getVersion` / `getRepository` 即可。</p>
public final class LaunchContexts {

    private LaunchContexts() {
    }

    public static LaunchContext from(Launcher launcher) {
        try {
            Object instance = field("instance").get(launcher);
            Object authInfo = field("authInfo").get(launcher);
            Object options = field("options").get(launcher);
            Object repository = invoke(instance, "getRepository");
            String id = String.valueOf(invoke(instance, "getId"));
            Object version = invoke(instance, "getVersion");

            Path root;
            try {
                root = (Path) invoke(instance, "getInstanceRoot");
            } catch (ReflectiveOperationException e) {
                root = (Path) repository.getClass().getMethod("getVersionRoot", String.class)
                        .invoke(repository, id);
            }

            return new LaunchContext(
                    id,
                    root,
                    version == null ? "" : version.toString(),
                    FLFGames.wrap((GameRepository) repository),
                    () -> launcher.launch(),
                    authInfo,
                    options);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("无法读取 Launcher 上下文", e);
        }
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = Launcher.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
