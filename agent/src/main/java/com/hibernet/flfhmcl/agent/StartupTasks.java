package com.hibernet.flfhmcl.agent;

import com.hibernet.flfhmcl.ui.EarlyLoader;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 启动任务注册表 + 队列。
 *
 * <p>各阶段（mclhr、mod、GUI）先 {@link #register} 再 {@link #begin}，
 * 由这里的统一入口驱动 Early Loader；主进度由已注册任务数自动计算，
 * 不再由各阶段手写 plan/subTask 调用。</p>
 */
public final class StartupTasks {

    private static final Map<String, Task> TASKS = new LinkedHashMap<>();

    private StartupTasks() {
    }

    private static final class Task {
        final String id;
        final String title;
        boolean started;
        boolean done;

        Task(String id, String title) {
            this.id = id;
            this.title = title;
        }
    }

    /** 注册一个启动任务（按注册顺序进入队列）。 */
    public static synchronized void register(String id, String title) {
        if (TASKS.containsKey(id)) {
            return;
        }
        TASKS.put(id, new Task(id, title));
        EarlyLoader.planTasks(TASKS.size());
    }

    /** 开始某个任务（显示子进度条）。 */
    public static synchronized void begin(String id) {
        Task task = TASKS.get(id);
        if (task == null) {
            register(id, id);
            task = TASKS.get(id);
        }
        if (task == null || task.started) {
            return;
        }
        task.started = true;
        EarlyLoader.mainLabel("正在" + task.title);
        EarlyLoader.subTask(id, task.title);
        EarlyLoader.subProgress(id, 0);
    }

    /** 更新任务进度（0–1）。 */
    public static void progress(String id, double value) {
        EarlyLoader.subProgress(id, Math.max(0, Math.min(1, value)));
    }

    /** 完成任务：子进度条移除，主进度前进。 */
    public static synchronized void complete(String id) {
        Task task = TASKS.get(id);
        if (task == null || task.done) {
            return;
        }
        task.done = true;
        EarlyLoader.subProgress(id, 1);
        EarlyLoader.subDone(id);

        for (Task next : TASKS.values()) {
            if (!next.done) {
                EarlyLoader.mainLabel("正在" + next.title);
                return;
            }
        }
        EarlyLoader.mainLabel("启动完成");
    }

    public static synchronized int size() {
        return TASKS.size();
    }

    /// 最后一个任务：等待 HMCL 主窗口出现，完成后关闭 Early Loader。
    public static void awaitMainWindow() {
        Thread watcher = new Thread(() -> {
            for (int i = 0; i < 600; i++) {
                try {
                    if (mainWindowShowing()) {
                        progress("gui", 1.0);
                        complete("gui");
                        Thread.sleep(250);
                        EarlyLoader.complete();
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
            complete("gui");
            EarlyLoader.complete();
        }, "FLF-MainWindow-Watcher");
        watcher.setDaemon(true);
        watcher.start();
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
