package com.hibernet.flfmod.api;

import javafx.application.Platform;

import java.awt.Desktop;
import java.lang.reflect.Method;
import java.nio.file.Path;

/// HMCL 对话框的稳定 FLF 封装。
///
/// <p>HMCL 的 `Controllers` / `MessageDialogPane` 是内部 UI 类，签名随版本变化。
/// FLF 模组不应直接依赖它们；本类是 FLF API 提供的唯一对话框端点。
/// 实现使用反射，兼容 3.14–3.17 的 `Controllers.dialog` /
/// `Controllers.confirm` / `MessageDialogPane.MessageType`。</p>
public final class FLFDialogs {

    public enum Type {
        INFO, SUCCESS, WARNING, ERROR, QUESTION
    }

    private FLFDialogs() {
    }

    public static void info(String title, String message) {
        show(Type.INFO, title, message);
    }

    public static void success(String title, String message) {
        show(Type.SUCCESS, title, message);
    }

    public static void warning(String title, String message) {
        show(Type.WARNING, title, message);
    }

    public static void error(String title, String message) {
        show(Type.ERROR, title, message);
    }

    /// 显示带“是/否”的确认框；两个回调都可以为 `null`。
    public static void confirm(String title, String message, Runnable onYes, Runnable onNo) {
        onFx(() -> {
            try {
                Class<?> controllers = Class.forName("org.jackhuang.hmcl.ui.Controllers");
                Class<?> typeClass = Class.forName(
                        "org.jackhuang.hmcl.ui.construct.MessageDialogPane$MessageType");
                Object type = Enum.valueOf((Class<? extends Enum>) typeClass.asSubclass(Enum.class),
                        Type.QUESTION.name());
                Method method = controllers.getMethod("confirm", String.class, String.class,
                        typeClass, Runnable.class, Runnable.class);
                method.invoke(null, message, title, type, onYes, onNo);
            } catch (Throwable ignored) {
                // 最后退化为纯消息，不因 UI 版本差异丢失用户可见反馈
                show(Type.QUESTION, title, message);
            }
        });
    }

    /// 用系统文件管理器打开目录。
    public static void openFolder(Path directory) {
        if (directory == null) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(directory.toFile());
                return;
            }
        } catch (Throwable ignored) {
            // fall through
        }
        try {
            Class<?> fxUtils = Class.forName("org.jackhuang.hmcl.ui.FXUtils");
            fxUtils.getMethod("openFolder", Path.class).invoke(null, directory);
        } catch (Throwable ignored) {
            // nothing else we can do
        }
    }

    public static void show(Type type, String title, String message) {
        onFx(() -> {
            try {
                Class<?> controllers = Class.forName("org.jackhuang.hmcl.ui.Controllers");
                Class<?> typeClass = Class.forName(
                        "org.jackhuang.hmcl.ui.construct.MessageDialogPane$MessageType");
                Object value = Enum.valueOf((Class<? extends Enum>) typeClass.asSubclass(Enum.class),
                        type.name());
                Method method = controllers.getMethod("dialog", String.class, String.class, typeClass);
                method.invoke(null, message, title, value);
            } catch (Throwable ignored) {
                // 如果连 HMCL 对话框都不可用，不应让业务逻辑崩溃
            }
        });
    }

    /// 把自定义 JavaFX 组件交给 HMCL 标准对话框容器。
    public static void showNode(javafx.scene.Node node) {
        if (node == null) {
            return;
        }
        onFx(() -> {
            try {
                Class<?> controllers = Class.forName("org.jackhuang.hmcl.ui.Controllers");
                Class<?> regionClass = Class.forName("javafx.scene.layout.Region");
                controllers.getMethod("dialog", regionClass).invoke(null, node);
            } catch (Throwable ignored) {
                // ignore
            }
        });
    }

    /// 显示 HMCL 的轻量 toast。
    public static void toast(String message) {
        onFx(() -> {
            try {
                Class<?> controllers = Class.forName("org.jackhuang.hmcl.ui.Controllers");
                controllers.getMethod("showToast", String.class).invoke(null, message);
            } catch (Throwable ignored) {
                // ignore
            }
        });
    }

    private static void onFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
