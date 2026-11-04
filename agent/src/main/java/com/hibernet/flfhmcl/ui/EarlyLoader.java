package com.hibernet.flfhmcl.ui;

import com.hibernet.flfhmcl.util.FLFLogger;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.TimeUnit;

/// FLFHMCL 的原生 Early Loader 控制器。
///
/// <p>窗口由 `FLFEarlyLoader.exe`（Win32 + OpenGL）绘制，不依赖 JavaFX；
/// Agent 在 premain 最早期启动它，并通过 stdin 发送进度。这样窗口出现在
/// mclhr / JavaFX / Fabric / HMCL 之前。</p>
///
/// <p>协议（UTF-8，一行一条）：`main`、`status`、`sub`、`subp`、`subdone`、
/// `msg`、`close`。</p>
public final class EarlyLoader {

    private static final FLFLogger LOG = FLFLogger.forClass(EarlyLoader.class);

    private static volatile Process process;
    private static BufferedWriter writer;
    private static volatile boolean started;
    private static volatile boolean completed;
    private static volatile boolean enabled =
            !"false".equalsIgnoreCase(System.getProperty("flf.earlyLoader", "true"));

    private EarlyLoader() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /// 在 premain 最早期调用：启动原生窗口（不加载 JavaFX）。
    public static synchronized void startNative() {
        if (!enabled || started) {
            return;
        }
        started = true;

        final Path exe = locateExecutable();
        if (exe == null) {
            enabled = false;
            LOG.warning("找不到 FLFEarlyLoader.exe，Early Loader 关闭");
            return;
        }

        try {
            ProcessBuilder builder = new ProcessBuilder(exe.toString());
            builder.redirectErrorStream(true);
            process = builder.start();
            writer = new BufferedWriter(new OutputStreamWriter(
                    process.getOutputStream(), StandardCharsets.UTF_8));

            Thread reader = new Thread(() -> {
                try (BufferedReader readerStream = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = readerStream.readLine()) != null) {
                        LOG.info("[FLF-EarlyLoader/native] %s", line);
                    }
                } catch (IOException ignored) {
                    // 进程退出
                }
            }, "FLF-EarlyLoader-Reader");
            reader.setDaemon(true);
            reader.start();

            Runtime.getRuntime().addShutdownHook(new Thread(EarlyLoader::destroy, "FLF-EarlyLoader-Close"));
            LOG.info("原生 Early Loader 已启动: %s", exe);
        } catch (IOException e) {
            enabled = false;
            LOG.warning("启动 FLFEarlyLoader.exe 失败: %s", e.getMessage());
        }
    }

    public static void planTasks(int total) {
        send("plan " + total);
    }

    /// 主进度条左上角说明（当前在做什么）。
    public static void mainLabel(String text) {
        send("mainlabel " + oneLine(text));
    }

    public static void status(String text) {
        mainLabel(text);
    }

    /// mclhr 等子任务进度：显示为子进度条，不占用主进度条。
    public static void mclhrProgress(String taskId, String title, String message, int percent) {
        if (!started || !enabled) {
            return;
        }
        int value = Math.max(0, Math.min(100, percent));
        if (value <= 0) {
            subTask(taskId, title);
            subProgress(taskId, 0);
            return;
        }
        subTask(taskId, title + " · " + message);
        subProgress(taskId, value / 100.0);
        if (value >= 100) {
            subDone(taskId);
        }
    }

    public static void subTask(String id, String title) {
        send("sub " + id + " " + oneLine(title));
    }

    public static void subProgress(String id, double progress) {
        send("subp " + id + " " + (int) Math.round(Math.max(0, Math.min(1, progress)) * 100));
    }

    public static void subDone(String id) {
        send("subdone " + id);
    }

    public static void message(String text) {
        send("msg " + oneLine(text));
    }

    public static void modsInitialized() {
        // 原生窗口由主窗口关闭信号控制，这里只保留兼容接口
    }

    /// GUI 已显示：通知原生窗口关闭。
    public static synchronized void complete() {
        if (completed) {
            return;
        }
        completed = true;
        send("close");
        try {
            if (process != null) {
                process.waitFor(500, TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } finally {
            destroy();
        }
    }

    public static void fail(String message) {
        message("启动失败: " + message);
        complete();
    }

    private static synchronized void send(String line) {
        if (!enabled || writer == null) {
            return;
        }
        try {
            writer.write(line);
            writer.newLine();
            writer.flush();
        } catch (IOException ignored) {
            // 窗口已退出时忽略
        }
    }

    private static void destroy() {
        Process current = process;
        process = null;
        writer = null;
        if (current != null && current.isAlive()) {
            current.destroy();
        }
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.replace('\r', ' ').replace('\n', ' ');
    }

    private static Path locateExecutable() {
        String explicit = System.getProperty("flf.earlyLoader.exe");
        if (explicit != null && !explicit.isBlank()) {
            Path path = Paths.get(explicit);
            if (Files.isRegularFile(path)) {
                return path;
            }
        }

        Path agentDir = agentDirectory();
        List<Path> candidates = List.of(
                agentDir.resolve("FLFEarlyLoader.exe"),
                agentDir.resolve("native").resolve("FLFEarlyLoader.exe"),
                gameDir().resolve(".flfhmcl").resolve("tools").resolve("FLFEarlyLoader.exe"),
                Paths.get("FLFEarlyLoader.exe").toAbsolutePath());
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static Path agentDirectory() {
        try {
            var source = EarlyLoader.class.getProtectionDomain().getCodeSource();
            if (source != null) {
                return Paths.get(source.getLocation().toURI()).getParent();
            }
        } catch (Exception ignored) {
            // 回退到当前目录
        }
        return Paths.get(".").toAbsolutePath();
    }

    private static Path gameDir() {
        String dir = System.getProperty("flfhmcl.gameDir");
        return dir != null && !dir.isBlank()
                ? Paths.get(dir)
                : Paths.get(".").toAbsolutePath();
    }
}
