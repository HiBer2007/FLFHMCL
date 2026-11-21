package com.hibernet.flfmod.api.settings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/// FLFHMCL 启动配置（语言 / 早期加载窗口后端）。
///
/// <p>FLFHMCL Agent 在 JavaFX 启动前读取同一个文件，因此这些值不能依赖
/// HMCL 的 Settings 对象。UI 组件把修改写入 {@code .flfhmcl/config/flfhmcl.json}，
/// 下次启动生效。</p>
public final class FLFHMCLSettings {

    public static final String LANGUAGE_AUTO = "auto";
    public static final String LANGUAGE_ZH = "zh";
    public static final String LANGUAGE_EN = "en";

    public static final String DISPLAY_AUTO = "auto";
    public static final String DISPLAY_SWING = "swing";
    public static final String DISPLAY_LWJGL = "lwjgl";
    public static final String DISPLAY_OFF = "off";

    private static final Pattern LANGUAGE_PATTERN =
            Pattern.compile("\"language\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern DISPLAY_PATTERN =
            Pattern.compile("\"earlyDisplay\"\\s*:\\s*\"([^\"]*)\"");

    private FLFHMCLSettings() {
    }

    public static Path configPath() {
        String home = System.getProperty("flf.home");
        if (home == null || home.isBlank()) {
            home = System.getProperty("hmcl.home", System.getProperty("user.dir", "."));
        }
        return Path.of(home).resolve("config").resolve("flfhmcl.json");
    }

    public static String language() {
        return read(LANGUAGE_PATTERN, LANGUAGE_AUTO);
    }

    public static void language(String value) {
        write("language", normalizeLanguage(value));
    }

    public static String earlyDisplay() {
        return read(DISPLAY_PATTERN, DISPLAY_AUTO);
    }

    public static void earlyDisplay(String value) {
        write("earlyDisplay", normalizeDisplay(value));
    }

    public static boolean effectiveChinese() {
        String value = language();
        if (value.startsWith("zh")) {
            return true;
        }
        if (value.startsWith("en")) {
            return false;
        }
        return java.util.Locale.getDefault().getLanguage()
                .toLowerCase(java.util.Locale.ROOT).startsWith("zh");
    }

    private static String normalizeLanguage(String value) {
        if (value == null || value.isBlank() || value.startsWith("auto")) {
            return LANGUAGE_AUTO;
        }
        if (value.toLowerCase(java.util.Locale.ROOT).startsWith("zh")) {
            return LANGUAGE_ZH;
        }
        if (value.toLowerCase(java.util.Locale.ROOT).startsWith("en")) {
            return LANGUAGE_EN;
        }
        return LANGUAGE_AUTO;
    }

    private static String normalizeDisplay(String value) {
        if (value == null || value.isBlank()) {
            return DISPLAY_AUTO;
        }
        return switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "swing" -> DISPLAY_SWING;
            case "lwjgl", "glfw" -> DISPLAY_LWJGL;
            case "off", "none" -> DISPLAY_OFF;
            default -> DISPLAY_AUTO;
        };
    }

    private static synchronized String read(Pattern pattern, String fallback) {
        Path path = configPath();
        if (!Files.isRegularFile(path)) {
            return fallback;
        }
        try {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            Matcher matcher = pattern.matcher(text);
            return matcher.find() ? matcher.group(1) : fallback;
        } catch (IOException e) {
            return fallback;
        }
    }

    private static synchronized void write(String key, String value) {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            String language = key.equals("language") ? value : language();
            String display = key.equals("earlyDisplay") ? value : earlyDisplay();
            String json = "{\n"
                    + "  \"language\": \"" + escape(language) + "\",\n"
                    + "  \"earlyDisplay\": \"" + escape(display) + "\"\n"
                    + "}\n";
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // UI 保存失败不应导致游戏/启动器崩溃
        }
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
