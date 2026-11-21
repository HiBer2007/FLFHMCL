package com.hibernet.flfhmcl.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/// 在 HMCL 主窗口出现前读取 Fabric 模组元数据，检查 `depends.hmcl` / `depends.flf-api`。
/// 结果只用于早期加载窗口展示，不替代 Fabric Loader 的最终依赖解析。
public final class ModCompatibility {

    private ModCompatibility() {
    }

    public static List<String> scan(String hmclVersion) {
        List<String> issues = new ArrayList<>();
        try {
            Map<Path, JsonObject> mods = loadMods();
            String flfApiVersion = findVersion(mods, "flf-api");
            for (Map.Entry<Path, JsonObject> entry : mods.entrySet()) {
                JsonObject meta = entry.getValue();
                String id = string(meta, "id", entry.getKey().getFileName().toString());
                String name = string(meta, "name", id);
                String version = string(meta, "version", "?");
                String label = name + " " + version;

                String hmclRequirement = requirement(meta, "hmcl");
                if (hmclRequirement != null && !hmclVersion.isBlank()
                        && !matches(hmclRequirement, hmclVersion)) {
                    issues.add(com.hibernet.flfhmcl.earlydisplay.EarlyText
                            .incompatibleRequirement(label, "HMCL", hmclRequirement, hmclVersion));
                }

                String apiRequirement = requirement(meta, "flf-api");
                if (apiRequirement != null) {
                    if (flfApiVersion == null) {
                        issues.add(com.hibernet.flfhmcl.earlydisplay.EarlyText
                                .incompatibleMissing(label, "FLF API", apiRequirement));
                    } else if (!matches(apiRequirement, flfApiVersion)) {
                        issues.add(com.hibernet.flfhmcl.earlydisplay.EarlyText
                                .incompatibleRequirement(label, "FLF API", apiRequirement, flfApiVersion));
                    }
                }

                String uiRequirement = requirement(meta, "flf-ui-api");
                String uiVersion = findVersion(mods, "flf-ui-api");
                if (uiRequirement != null && uiVersion != null && !matches(uiRequirement, uiVersion)) {
                    issues.add(com.hibernet.flfhmcl.earlydisplay.EarlyText
                            .incompatibleRequirement(label, "FLF UI API", uiRequirement, uiVersion));
                }
            }
        } catch (Throwable ignored) {
            // 预检查失败不能影响启动；Fabric Loader 仍会做正式依赖检查
        }
        return issues;
    }

    private static Map<Path, JsonObject> loadMods() {
        Map<Path, JsonObject> result = new LinkedHashMap<>();
        String addMods = System.getProperty("fabric.addMods", "");
        for (String raw : addMods.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            Path path;
            try {
                path = Path.of(raw);
            } catch (Exception e) {
                continue;
            }
            if (Files.isDirectory(path)) {
                try (var stream = Files.list(path)) {
                    stream.filter(p -> p.getFileName().toString().endsWith(".jar"))
                            .forEach(jar -> read(jar, result));
                } catch (Exception ignored) {
                }
            } else if (raw.endsWith(".jar")) {
                read(path, result);
            }
        }
        return result;
    }

    private static void read(Path jar, Map<Path, JsonObject> result) {
        if (!Files.isRegularFile(jar)) {
            return;
        }
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null) {
                return;
            }
            try (var reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                JsonElement parsed = JsonParser.parseReader(reader);
                if (parsed.isJsonObject()) {
                    result.put(jar, parsed.getAsJsonObject());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static String findVersion(Map<Path, JsonObject> mods, String id) {
        for (JsonObject meta : mods.values()) {
            if (id.equals(string(meta, "id", ""))) {
                return string(meta, "version", "0");
            }
        }
        return null;
    }

    private static String string(JsonObject object, String key, String fallback) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsString() : fallback;
    }

    /// 取 depends.<key> 的第一个约束；数组按 OR 处理。
    private static String requirement(JsonObject meta, String key) {
        if (!meta.has("depends") || !meta.get("depends").isJsonObject()) {
            return null;
        }
        JsonObject depends = meta.getAsJsonObject("depends");
        if (!depends.has(key)) {
            return null;
        }
        JsonElement value = depends.get(key);
        if (value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            for (JsonElement element : array) {
                if (element.isJsonPrimitive()) {
                    return element.getAsString();
                }
            }
            return null;
        }
        return value.isJsonPrimitive() ? value.getAsString() : null;
    }

    /// 支持 `>=3.17.2`、`~3.17`、`3.16.x`、`*` 和空格分隔的 AND。
    static boolean matches(String requirement, String actual) {
        if (requirement == null || requirement.isBlank() || "*".equals(requirement.trim())) {
            return true;
        }
        for (String alternative : requirement.split("\\|\\|")) {
            boolean all = true;
            for (String token : alternative.trim().split("\\s+")) {
                if (!token.isBlank() && !matchToken(token, actual)) {
                    all = false;
                    break;
                }
            }
            if (all) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchToken(String token, String actual) {
        String operator = "";
        String expected = token;
        for (String candidate : new String[]{">=", "<=", ">", "<", "=", "~"}) {
            if (token.startsWith(candidate)) {
                operator = candidate;
                expected = token.substring(candidate.length());
                break;
            }
        }
        if (expected.isBlank() || "*".equals(expected)) {
            return true;
        }
        int cmp = compare(actual, expected);
        return switch (operator) {
            case ">=" -> cmp >= 0;
            case "<=" -> cmp <= 0;
            case ">" -> cmp > 0;
            case "<" -> cmp < 0;
            case "~" -> cmp >= 0 && compare(actual, upperBound(expected)) < 0;
            default -> cmp == 0 || wildcard(expected, actual);
        };
    }

    private static boolean wildcard(String expected, String actual) {
        return expected.endsWith(".x") && actual.startsWith(expected.substring(0, expected.length() - 1));
    }

    private static String upperBound(String expected) {
        String[] parts = expected.split("\\.");
        int bump = parts.length >= 2 ? parts.length - 1 : 0;
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            int value;
            try {
                value = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                value = 0;
            }
            if (i == bump) {
                value++;
            }
            if (i > 0) {
                result.append('.');
            }
            result.append(value);
        }
        return result.toString();
    }

    static int compare(String left, String right) {
        int[] a = numeric(left);
        int[] b = numeric(right);
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }

    private static int[] numeric(String value) {
        String cleaned = value == null ? "" : value.replaceFirst("^[vV]", "")
                .replaceAll("[^0-9.].*$", "");
        if (cleaned.isBlank()) {
            return new int[0];
        }
        String[] parts = cleaned.split("\\.");
        int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                result[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                result[i] = 0;
            }
        }
        return result;
    }
}
