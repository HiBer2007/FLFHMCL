package com.hibernet.flfmod.api.launch;

import org.jackhuang.hmcl.auth.AuthInfo;
import org.jackhuang.hmcl.game.GameInstance;
import org.jackhuang.hmcl.game.GameInstanceManifest;
import org.jackhuang.hmcl.game.LaunchOptions;
import org.jackhuang.hmcl.launch.Launcher;

import java.lang.reflect.Field;

/// 从 HMCL 的 `Launcher` 实例读取启动上下文。
///
/// HMCL 3.17 的 `Launcher` 字段仍是 protected，没有 getter；
/// 启动是低频操作，这里继续用反射读取。
public final class LaunchContexts {

    private LaunchContexts() {
    }

    public static LaunchContext from(Launcher launcher) {
        try {
            GameInstance instance = (GameInstance) field("instance").get(launcher);
            GameInstanceManifest manifest =
                    (GameInstanceManifest) field("manifest").get(launcher);
            AuthInfo authInfo = (AuthInfo) field("authInfo").get(launcher);
            LaunchOptions options = (LaunchOptions) field("options").get(launcher);
            return new LaunchContext(instance, manifest, authInfo, options, launcher);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("无法读取 Launcher 上下文", e);
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = Launcher.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
