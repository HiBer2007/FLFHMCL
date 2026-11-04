package com.hibernet.flfmod.api.launch;

import org.jackhuang.hmcl.auth.AuthInfo;
import org.jackhuang.hmcl.game.GameRepository;
import org.jackhuang.hmcl.game.LaunchOptions;
import org.jackhuang.hmcl.game.Version;
import org.jackhuang.hmcl.launch.Launcher;

import java.lang.reflect.Field;

/// 从 HMCL 的 `Launcher` 实例读取启动上下文。
///
/// <p>`Launcher` 的字段是 protected 且没有 getter，这里用反射读取；
/// 启动是低频操作，开销可以忽略。</p>
public final class LaunchContexts {

    private LaunchContexts() {
    }

    public static LaunchContext from(Launcher launcher) {
        try {
            GameRepository repository = (GameRepository) field("repository").get(launcher);
            Version version = (Version) field("version").get(launcher);
            AuthInfo authInfo = (AuthInfo) field("authInfo").get(launcher);
            LaunchOptions options = (LaunchOptions) field("options").get(launcher);
            return new LaunchContext(repository, version, authInfo, options, launcher);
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
