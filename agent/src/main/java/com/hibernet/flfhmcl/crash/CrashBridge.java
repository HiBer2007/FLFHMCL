package com.hibernet.flfhmcl.crash;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.CopyOnWriteArrayList;

/// FLFHMCL 崩溃桥：拦截 HMCL 的 UncaughtExceptionHandler，
/// 保存带 FLFHMCL 信息的崩溃报告，并调用注册的处理器。
public final class CrashBridge {

    private static final List<FLFCrashHandler> HANDLERS = new CopyOnWriteArrayList<>();
    private static volatile boolean handling;

    private CrashBridge() {
    }

    public static void register(FLFCrashHandler handler) {
        if (handler != null) {
            HANDLERS.add(handler);
        }
    }

    /// 返回 true 表示已接管，HMCL 原生处理应跳过。
    public static boolean handle(Thread thread, Throwable error) {
        if (handling) {
            return true;
        }
        handling = true;
        try {
            final Path file = writeReport(thread, error);
            final String report = Files.readString(file, StandardCharsets.UTF_8);
            final FLFCrashContext context = new FLFCrashContext(
                    thread,
                    error,
                    System.getProperty("flf.version", "unknown"),
                    System.getProperty("flf.instance", ""),
                    pathProperty("flf.profile"),
                    file,
                    report);
            for (FLFCrashHandler handler : loadHandlers()) {
                try {
                    handler.handle(context);
                } catch (Throwable ignored) {
                    // 单个扩展处理器失败不应阻断保存与退出
                }
            }
            for (FLFCrashHandler handler : HANDLERS) {
                try {
                    handler.handle(context);
                } catch (Throwable ignored) {
                    // 同上
                }
            }
            System.err.println("FLFHMCL crash report saved to " + file);
            System.err.flush();
            System.exit(1);
            return true;
        } catch (Throwable writeError) {
            System.err.println("FLFHMCL failed to save crash report: " + writeError);
            writeError.printStackTrace();
            System.exit(1);
            return true;
        }
    }

    private static List<FLFCrashHandler> loadHandlers() {
        final List<FLFCrashHandler> handlers = new ArrayList<>();
        try {
            ServiceLoader.load(FLFCrashHandler.class,
                    CrashBridge.class.getClassLoader()).forEach(handlers::add);
        } catch (Throwable ignored) {
            // 没有扩展处理器是正常情况
        }
        return handlers;
    }

    private static Path writeReport(Thread thread, Throwable error) throws IOException {
        final Path dir = crashDir();
        Files.createDirectories(dir);
        final String stamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        final Path file = dir.resolve("flfhmcl-crash-" + stamp + ".txt");
        final StringBuilder builder = new StringBuilder();
        builder.append("---- FLFHMCL Crash Report ----\n");
        builder.append("Time: ").append(LocalDateTime.now()).append('\n');
        builder.append("FLFHMCL: ").append(System.getProperty("flf.version", "unknown")).append('\n');
        builder.append("Instance: ").append(System.getProperty("flf.instance", "")).append('\n');
        builder.append("Profile: ").append(System.getProperty("flf.profile", "")).append('\n');
        builder.append("MinecraftDir: ").append(System.getProperty("flfhmcl.gameDir", "")).append('\n');
        builder.append("Thread: ").append(thread).append('\n');
        builder.append("Java: ").append(System.getProperty("java.version"))
                .append(" (").append(System.getProperty("java.vendor")).append(")\n");
        builder.append("OS: ").append(System.getProperty("os.name"))
                .append(' ').append(System.getProperty("os.version")).append('\n');
        builder.append("\n-- Stack trace --\n");
        builder.append(stackTrace(error));
        builder.append("\n-- System properties --\n");
        System.getProperties().forEach((key, value) ->
                builder.append(key).append('=').append(value).append('\n'));
        Files.writeString(file, builder.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        return file;
    }

    private static Path crashDir() {
        // 与 HMCL 自己的目录保持同级，不依赖 FLFHMCLauncher 的 .flfhmcl 布局。
        String hmclHome = System.getProperty("hmcl.home");
        if (hmclHome == null || hmclHome.isBlank()) {
            hmclHome = System.getProperty("hmcl.dir");
        }
        if (hmclHome != null && !hmclHome.isBlank()) {
            return Paths.get(hmclHome).resolve("crash-report");
        }
        return Paths.get(System.getProperty("user.home", "."), ".hmcl", "crash-report");
    }

    private static Path pathProperty(String key) {
        final String value = System.getProperty(key);
        return value == null || value.isBlank() ? null : Paths.get(value);
    }

    private static String stackTrace(Throwable error) {
        final java.io.StringWriter writer = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(writer));
        return writer.toString();
    }
}
