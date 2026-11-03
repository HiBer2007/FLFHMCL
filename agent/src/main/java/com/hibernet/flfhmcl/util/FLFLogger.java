package com.hibernet.flfhmcl.util;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;

/// FLFHMCL 的轻量级日志记录器。
/// 
/// <p>
/// 提供统一的日志格式和级别控制，同时在 Fabric Loader 日志系统和
/// 标准 java.util.logging 之间提供兼容。
/// </p>
/// 
/// <p>
/// 日志格式：{@code [HH:mm:ss] [LEVEL] [SourceClass] message}
/// </p>
public class FLFLogger {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Logger jdkLogger;
    private final String className;

    private FLFLogger(String className) {
        this.jdkLogger = Logger.getLogger(className);
        this.className = className;
    }

    /// 为指定类创建日志记录器。
    ///
    /// @param clazz 要记录日志的类
    /// @return 新的 FLFLogger 实例
    public static FLFLogger forClass(Class<?> clazz) {
        return new FLFLogger(clazz.getSimpleName());
    }

    /// 使用给定名称创建日志记录器。
    ///
    /// @param name 日志记录器名称
    /// @return 新的 FLFLogger 实例
    public static FLFLogger forName(String name) {
        return new FLFLogger(name);
    }

    /// 记录 INFO 级别的消息。
    ///
    /// @param format 格式字符串
    /// @param args   格式参数
    public void info(String format, Object... args) {
        log(Level.INFO, format, args);
    }

    /// 记录 WARNING 级别的消息。
    ///
    /// @param format 格式字符串
    /// @param args   格式参数
    public void warning(String format, Object... args) {
        log(Level.WARNING, format, args);
    }

    /// 记录 SEVERE（ERROR）级别的消息。
    ///
    /// @param format 格式字符串
    /// @param args   格式参数
    public void error(String format, Object... args) {
        log(Level.SEVERE, format, args);
    }

    /// 记录 DEBUG 级别的消息。
    /// 
    /// <p>
    /// 仅在设置了 {@code flfhmcl.debug=true} 系统属性时输出。
    /// </p>
    ///
    /// @param format 格式字符串
    /// @param args   格式参数
    public void debug(String format, Object... args) {
        if (isDebugEnabled()) {
            log(Level.FINE, format, args);
        }
    }

    private void log(Level level, String format, Object... args) {
        String message = formatMessage(format, args);

        // 输出到控制台
        String timeStr = LocalTime.now().format(TIME_FMT);
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(timeStr).append(']');
        sb.append(" [").append(level.getName()).append(']');
        sb.append(" [FLF:").append(className).append(']');
        sb.append(' ').append(message);

        if (level.intValue() >= Level.SEVERE.intValue()) {
            System.err.println(sb);
        } else {
            System.out.println(sb);
        }

        // 同时输出到 JDK Logger
        jdkLogger.log(level, message);
    }

    /// 记录异常信息。
    ///
    /// @param message 描述消息
    /// @param throwable 异常
    public void error(String message, Throwable throwable) {
        error("%s: %s\n%s", message, throwable.getMessage(), stackTraceToString(throwable));
    }

    private static String stackTraceToString(Throwable t) {
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw)) {
            t.printStackTrace(pw);
        }
        return sw.toString();
    }

    private static String formatMessage(String format, Object... args) {
        if (args == null || args.length == 0) {
            return format;
        }
        try {
            return String.format(format, args);
        } catch (Exception e) {
            return format + " " + java.util.Arrays.toString(args);
        }
    }

    /// 是否启用调试日志。
    private static boolean isDebugEnabled() {
        return Boolean.parseBoolean(System.getProperty("flfhmcl.debug", "false"));
    }
}
