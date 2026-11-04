package com.hibernet.flfhmcl.earlydisplay;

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
import java.util.concurrent.atomic.AtomicInteger;

/// Windows 原生 OpenGL Early Display（FLFEarlyLoader.exe）。
public final class NativeEarlyDisplay implements EarlyDisplay {

    private static final FLFLogger LOG = FLFLogger.forClass(NativeEarlyDisplay.class);

    private final Path executable;
    private final AtomicInteger sequence = new AtomicInteger();
    private Process process;
    private BufferedWriter writer;

    NativeEarlyDisplay(Path executable) {
        this.executable = executable;
    }

    @Override
    public synchronized void start() {
        if (process != null) {
            return;
        }
        try {
            ProcessBuilder builder = new ProcessBuilder(executable.toString());
            builder.redirectErrorStream(true);
            process = builder.start();
            writer = new BufferedWriter(new OutputStreamWriter(
                    process.getOutputStream(), StandardCharsets.UTF_8));

            Thread reader = new Thread(() -> {
                try (BufferedReader input = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = input.readLine()) != null) {
                        LOG.info("[FLF-EarlyLoader/native] %s", line);
                    }
                } catch (IOException ignored) {
                    // 进程退出
                }
            }, "FLF-EarlyLoader-Reader");
            reader.setDaemon(true);
            reader.start();
        } catch (IOException e) {
            LOG.warning("启动 FLFEarlyLoader.exe 失败: %s", e.getMessage());
            process = null;
        }
    }

    @Override
    public synchronized void rootLabel(String label) {
        send("mainlabel " + oneLine(label));
    }

    @Override
    public synchronized Meter push(String label, int steps) {
        String id = "m" + sequence.incrementAndGet();
        send("sub " + id + " " + oneLine(label));
        return new ProgressMeter(this, id, label, steps);
    }

    @Override
    public synchronized void message(String text) {
        send("msg " + oneLine(text));
    }

    synchronized void setProgress(String id, int value) {
        send("subp " + id + " " + value);
    }

    synchronized void setLabel(String id, String label) {
        send("sub " + id + " " + oneLine(label));
    }

    synchronized void pop(String id) {
        send("subdone " + id);
    }

    @Override
    public synchronized void close() {
        send("close");
        Process current = process;
        process = null;
        writer = null;
        if (current != null) {
            try {
                current.waitFor(400, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            current.destroy();
        }
    }

    private void send(String line) {
        if (writer == null) {
            return;
        }
        try {
            writer.write(line);
            writer.newLine();
            writer.flush();
        } catch (IOException ignored) {
            // 窗口已关闭
        }
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.replace('\r', ' ').replace('\n', ' ');
    }

    static Path locateExecutable() {
        String explicit = System.getProperty("flf.earlyDisplay.exe");
        if (explicit != null && !explicit.isBlank()) {
            Path path = Paths.get(explicit);
            if (Files.isRegularFile(path)) {
                return path;
            }
        }

        Path agentDir = agentDirectory();
        Path[] candidates = {
                agentDir.resolve("FLFEarlyLoader.exe"),
                agentDir.resolve("native").resolve("FLFEarlyLoader.exe"),
                agentDir.resolve("..").resolve("FLFEarlyLoader.exe").normalize(),
                Paths.get("FLFEarlyLoader.exe").toAbsolutePath()
        };
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static Path agentDirectory() {
        try {
            var source = NativeEarlyDisplay.class.getProtectionDomain().getCodeSource();
            if (source != null) {
                return Paths.get(source.getLocation().toURI()).getParent();
            }
        } catch (Exception ignored) {
            // 回退当前目录
        }
        return Paths.get(".").toAbsolutePath();
    }
}
