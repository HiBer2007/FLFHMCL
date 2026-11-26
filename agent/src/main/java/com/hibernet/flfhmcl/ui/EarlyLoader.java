package com.hibernet.flfhmcl.ui;

import com.hibernet.flfhmcl.earlydisplay.EarlyDisplay;
import com.hibernet.flfhmcl.earlydisplay.EarlyDisplays;
import com.hibernet.flfhmcl.earlydisplay.ProgressMeter;
import com.hibernet.flfhmcl.earlydisplay.SwingEarlyDisplay;
import com.hibernet.flfhmcl.util.FLFLogger;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/// Early Display 门面：FML 风格根条（indeterminate）+ 子进度条。
public final class EarlyLoader {

    private static final FLFLogger LOG = FLFLogger.forClass(EarlyLoader.class);
    private static final AtomicBoolean exiting = new AtomicBoolean();

    private static EarlyDisplay display;
    private static volatile boolean started;
    private static volatile boolean completed;
    private static volatile boolean diagnosticVisible;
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
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (exiting.get()) {
                    // 显式退出：不再用诊断滞留拖慢进程退出
                    return;
                }
                if (diagnosticVisible && !completed) {
                    try {
                        // Fabric 解析失败会立即 System.exit；给诊断窗口留出可读时间。
                        Thread.sleep(8000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }, "FLF-Diagnostic-Hold"));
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

    /// 显示诊断详情：优先在当前窗口内扩展；LWJGL/原生后端则切换到可扩展的 Swing 窗口。
    public static synchronized void showDetails(String title, List<String> lines, boolean error) {
        if (completed) {
            LOG.info("诊断窗口已关闭，忽略详情: %s", title);
            return;
        }
        diagnosticVisible = true;
        LOG.info("打开诊断详情: %s（%d 行）", title, lines == null ? 0 : lines.size());
        if (display instanceof SwingEarlyDisplay swing) {
            swing.showDetails(title, lines, error);
            return;
        }
        try {
            // 不在旧后端线程里 close/join；直接叠一个可扩展的 Swing 诊断窗口，
            // 避免 GLFW 清理阻塞或与 AWT 初始化互相等待。
            SwingEarlyDisplay detailed = new SwingEarlyDisplay();
            detailed.start();
            detailed.showDetails(title, lines, error);
            EarlyDisplay previous = display;
            display = detailed;
            if (previous != null) {
                Thread closer = new Thread(() -> {
                    try {
                        previous.close();
                    } catch (Throwable ignored) {
                        // ignore
                    }
                }, "FLF-EarlyDisplay-Close");
                closer.setDaemon(true);
                closer.start();
            }
        } catch (Throwable t) {
            LOG.warning("无法打开诊断窗口: %s", t.getMessage());
            if (display != null) {
                for (String line : lines) {
                    display.message(line);
                }
            }
        }
    }

    /// 启动前检查到的模组不兼容项；扩展窗口列出每条原因。
    public static void incompatible(List<String> issues) {
        rootLabel(com.hibernet.flfhmcl.earlydisplay.EarlyText.errorTitle());
        showDetails(com.hibernet.flfhmcl.earlydisplay.EarlyText.errorTitle(), issues, true);
    }

    /// 非致命 Mixin / 模组警告：深黄色页面，可继续进入 HMCL。
    public static synchronized void showWarning(String title, List<String> lines, Runnable onContinue) {
        if (completed) {
            return;
        }
        diagnosticVisible = true;
        if (display instanceof SwingEarlyDisplay swing) {
            swing.showWarning(title, lines, onContinue);
            return;
        }
        try {
            SwingEarlyDisplay warning = new SwingEarlyDisplay();
            warning.start();
            warning.showWarning(title, lines, onContinue);
            display = warning;
        } catch (Throwable t) {
            LOG.warning("无法打开警告窗口: %s", t.getMessage());
            if (onContinue != null) {
                onContinue.run();
            }
        }
    }

    /// 阻塞启动线程，让诊断窗口保持可见；用户通过窗口的退出/关闭按钮结束进程。
    /// 只应在确定无法继续启动时调用，正常启动不要调用。
    public static void holdForDiagnostics() {
        if (!diagnosticVisible) {
            return;
        }
        LOG.info("启动已停止，等待用户处理诊断窗口");
        while (true) {
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /// 加载失败的详细堆栈/摘要；保留窗口供用户查看。
    public static void fail(String message) {
        fail("启动失败", List.of(message == null ? "未知错误" : message));
    }

    public static void fail(String title, List<String> details) {
        showDetails(title, details, true);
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

    /// 彻底结束 FLFHMCL 的 JVM。
    ///
    /// <p>诊断页存在时普通 `System.exit` 会被 shutdown hook 的 8 秒滞留拖住；
    /// 这里先标记显式退出，失败时由非 daemon 看门狗强制 `halt`。</p>
    public static void exitProcess(int code) {
        if (!exiting.compareAndSet(false, true)) {
            return;
        }
        completed = true;
        diagnosticVisible = false;
        Thread halt = new Thread(() -> {
            try {
                Thread.sleep(400);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            Runtime.getRuntime().halt(code);
        }, "FLF-Exit-Halt");
        halt.setDaemon(false);
        halt.start();
        try {
            System.exit(code);
        } catch (Throwable ignored) {
            Runtime.getRuntime().halt(code);
        }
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
