package com.hibernet.flfhmcl.earlydisplay;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/// 早期加载窗口的文案。默认跟随系统语言；可通过
/// `-Dflf.language=zh|en` 或 `.flfhmcl/config/flfhmcl.json` 固定。
public final class EarlyText {

    private EarlyText() {
    }

    public static boolean chinese() {
        String explicit = System.getProperty("flf.language");
        if (explicit == null || explicit.isBlank()) {
            explicit = readConfigLanguage();
        }
        if (explicit != null && !explicit.isBlank()) {
            String value = explicit.toLowerCase(Locale.ROOT);
            return value.startsWith("zh") || value.startsWith("cn");
        }
        return Locale.getDefault().getLanguage().toLowerCase(Locale.ROOT).startsWith("zh");
    }

    /// 早期窗口后端：命令行优先，其次 config/flfhmcl.json，最后 auto。
    public static String displayMode() {
        String explicit = System.getProperty("flf.earlyDisplay");
        if (explicit != null && !explicit.isBlank()) {
            return explicit;
        }
        return readConfigValue("earlyDisplay", "auto");
    }

    public static String errorTitle() {
        return chinese() ? "模组加载失败" : "Error loading mods";
    }

    public static String warningTitle() {
        return chinese() ? "模组加载警告" : "Mod loading warnings";
    }

    public static String warningCount(int count) {
        return chinese()
                ? "检测到 " + count + " 条加载警告，可继续进入 HMCL"
                : count + (count == 1 ? " warning was reported; you can continue"
                        : " warnings were reported; you can continue");
    }

    public static String continueToHmcl() {
        return chinese() ? "继续进入 HMCL" : "Continue to HMCL";
    }

    public static String errorCount(int count) {
        return chinese()
                ? "加载过程中发生了 " + count + " 个错误"
                : count + (count == 1 ? " error has occurred during loading"
                        : " errors have occurred during loading");
    }

    public static String startupFailure() {
        return chinese() ? "启动失败" : "Startup failed";
    }

    public static String incompatibleRequirement(String mod, String dependency,
                                                 String requirement, String current) {
        return chinese()
                ? mod + " 需要 " + dependency + " " + requirement + "，当前为 " + current
                : mod + " requires " + dependency + " " + requirement + ", currently " + current;
    }

    public static String incompatibleMissing(String mod, String dependency, String requirement) {
        return chinese()
                ? mod + " 需要 " + dependency + " " + requirement + "，但当前没有安装"
                : mod + " requires " + dependency + " " + requirement + ", but it is not installed";
    }

    public static String openMods() {
        return chinese() ? "打开模组文件夹" : "Open Mods Folder";
    }

    public static String openLog() {
        return chinese() ? "打开日志文件" : "Open log file";
    }

    public static String openCrash() {
        return chinese() ? "打开崩溃报告" : "Open crash report";
    }

    public static String exit() {
        return chinese() ? "退出 FLFHMCL" : "Exit FLFHMCL";
    }

    private static String readConfigLanguage() {
        return readConfigValue("language", null);
    }

    private static String readConfigValue(String key, String fallback) {
        for (Path candidate : candidates()) {
            if (!Files.isRegularFile(candidate)) {
                continue;
            }
            try (Reader reader = Files.newBufferedReader(candidate, StandardCharsets.UTF_8)) {
                JsonObject object = JsonParser.parseReader(reader).getAsJsonObject();
                if (object.has(key) && !object.get(key).isJsonNull()) {
                    return object.get(key).getAsString();
                }
            } catch (Throwable ignored) {
                // 配置损坏时继续使用系统语言
            }
        }
        return fallback;
    }

    private static Path[] candidates() {
        String home = System.getProperty("flf.home");
        if (home == null || home.isBlank()) {
            home = System.getProperty("hmcl.home", System.getProperty("user.dir", "."));
        }
        Path root = Path.of(home);
        return new Path[]{
                root.resolve("config").resolve("flfhmcl.json"),
                root.resolve("flfhmcl.json")
        };
    }
}
