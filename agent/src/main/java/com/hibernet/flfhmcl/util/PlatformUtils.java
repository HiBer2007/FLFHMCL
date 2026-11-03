package com.hibernet.flfhmcl.util;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

/// FLFHMCL 的平台检测工具。
/// 
/// <p>
/// 提供操作系统的判断和路径处理等常用功能。
/// </p>
public final class PlatformUtils {

    private PlatformUtils() {}

    /// 当前操作系统类型
    public enum OS {
        WINDOWS,
        MACOS,
        LINUX,
        UNKNOWN
    }

    private static final OS CURRENT_OS;

    static {
        String osName = System.getProperty("os.name", "").toLowerCase();
        if (osName.contains("win")) {
            CURRENT_OS = OS.WINDOWS;
        } else if (osName.contains("mac")) {
            CURRENT_OS = OS.MACOS;
        } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("aix")) {
            CURRENT_OS = OS.LINUX;
        } else {
            CURRENT_OS = OS.UNKNOWN;
        }
    }

    /// 获取当前操作系统类型。
    ///
    /// @return 当前操作系统枚举
    public static OS getCurrentOS() {
        return CURRENT_OS;
    }

    /// 判断当前是否为 Windows。
    public static boolean isWindows() {
        return CURRENT_OS == OS.WINDOWS;
    }

    /// 判断当前是否为 macOS。
    public static boolean isMacOS() {
        return CURRENT_OS == OS.MACOS;
    }

    /// 判断当前是否为 Linux。
    public static boolean isLinux() {
        return CURRENT_OS == OS.LINUX;
    }

    /// 获取 Java 主版本号。
    ///
    /// @return Java 主版本号，如 8, 11, 17, 21
    public static int getJavaVersion() {
        String version = System.getProperty("java.version");
        if (version == null) return 8;

        // Java 9+ 版本格式为 "9", "11", "17.0.1"
        if (!version.startsWith("1.")) {
            int dotIndex = version.indexOf('.');
            if (dotIndex > 0) {
                try {
                    return Integer.parseInt(version.substring(0, dotIndex));
                } catch (NumberFormatException ignored) {
                }
            }
            try {
                return Integer.parseInt(version);
            } catch (NumberFormatException ignored) {
            }
        }

        // Java 8 及之前的格式为 "1.8.0_xxx"
        if (version.startsWith("1.")) {
            try {
                return Integer.parseInt(version.substring(2, 3));
            } catch (NumberFormatException ignored) {
            }
        }

        return 8;
    }
}
