package com.hibernet.flfhmcl.ui;

import com.hibernet.flfhmcl.earlydisplay.EarlyDisplay;
import com.hibernet.flfhmcl.earlydisplay.EarlyDisplays;
import com.hibernet.flfhmcl.earlydisplay.ProgressMeter;
import com.hibernet.flfhmcl.util.FLFLogger;

import java.util.List;

/// Early Display 门面：FML 风格根条（indeterminate）+ 子进度条。
public final class EarlyLoader {

    private static final FLFLogger LOG = FLFLogger.forClass(EarlyLoader.class);

    private static EarlyDisplay display;
    private static volatile boolean started;
    private static volatile boolean completed;
    private static volatile long startedAt;

    private EarlyLoader() {
    }

    public static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        startedAt = System.currentTimeMillis();
        try {
            display = EarlyDisplays.create();
            display.start();
            LOG.info("Early Display: %s", display.getClass().getSimpleName());
        } catch (Throwable t) {
            LOG.warning("Early Display 启动失败: %s", t.getMessage());
            display = null;
        }
    }

    public static void rootLabel(String label) {
        if (display != null) {
            display.rootLabel(label);
        }
    }

    public static ProgressMeter push(String label, int steps) {
        if (display == null) {
            return null;
        }
        return (ProgressMeter) display.push(label, steps);
    }

    public static void message(String text) {
        if (display != null) {
            display.message(text);
        }
    }

    /// 等待 HMCL 主窗口出现，然后关闭 Early Display。
    public static void awaitMainWindow() {
        rootLabel("启动 HMCL 主界面");
        Thread watcher = new Thread(() -> {
            for (int i = 0; i < 600; i++) {
                try {
                    if (mainWindowShowing()) {
                        long seconds = Math.max(0, (System.currentTimeMillis() - startedAt) / 1000);
                        System.out.println("Loading Done! (" + (seconds / 60) + " min, "
                                + (seconds % 60) + " s)");
                        complete();
                        return;
                    }
                } catch (Throwable ignored) {
                    // JavaFX 尚未初始化
                }
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            complete();
        }, "FLF-MainWindow-Watcher");
        watcher.setDaemon(true);
        watcher.start();
    }

    public static synchronized void complete() {
        if (completed) {
            return;
        }
        completed = true;
        if (display != null) {
            display.close();
        }
    }

    public static void fail(String message) {
        message("启动失败: " + message);
        complete();
    }

    private static boolean mainWindowShowing() throws Exception {
        Class<?> windowClass = Class.forName("javafx.stage.Window");
        Object value = windowClass.getMethod("getWindows").invoke(null);
        if (!(value instanceof List<?> windows)) {
            return false;
        }
        for (Object window : windows) {
            if (!(boolean) windowClass.getMethod("isShowing").invoke(window)) {
                continue;
            }
            if (window.getClass().getName().equals("javafx.stage.Stage")) {
                Object title = window.getClass().getMethod("getTitle").invoke(window);
                if (title instanceof String text && !text.isBlank()) {
                    return true;
                }
            }
        }
        return false;
    }
}
