package com.hibernet.flfhmcl.agent;

import com.hibernet.flfhmcl.util.FLFLogger;
import com.hibernet.mclhr.MclhrException;
import com.hibernet.mclhr.ext.javafx.JavaFxSupport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/// 通过 mclhr（multiver class loader handle runtime）解析 JavaFX 等共享库。
///
/// <p>mclhr 作为编译期依赖直接使用（已打进 Agent jar）；共享库仓由
/// `-Dflf.libraries.dir` 指定，否则依次尝试 `.flfhmcl/libraries`、`libraries`。
/// 解析失败时返回空列表，由调用方回退到旧的 HMCL 缓存扫描。</p>
public final class MclhrBridge {

    private static final FLFLogger LOG = FLFLogger.forClass(MclhrBridge.class);

    private MclhrBridge() {
    }

    /// 解析 JavaFX jar；失败时返回空列表。
    public static List<Path> resolveJavaFx() {
        Path store = libraryStore();
        com.hibernet.flfhmcl.earlydisplay.ProgressMeter meter =
                com.hibernet.flfhmcl.ui.EarlyLoader.push("解析 JavaFX", 100);
        try {
            List<Path> jars = JavaFxSupport.resolve(store, hmclHome(),
                    (message, percent) -> {
                        if (meter != null) {
                            meter.setAbsolute(percent);
                        }
                    });
            // 只保留与当前 JVM 主版本一致的 JavaFX，避免共享库目录里多版本混载
            int feature = Runtime.version().feature();
            java.util.List<Path> matching = new java.util.ArrayList<>();
            for (Path jar : jars) {
                if (jar.getFileName().toString().contains("_" + feature + ".")) {
                    matching.add(jar);
                }
            }
            if (!matching.isEmpty()) {
                jars = matching;
            }
            LOG.info("mclhr resolved %d JavaFX jars (runtime %d, store=%s).",
                    jars.size(), feature, store);
            if (meter != null) {
                meter.complete();
            }
            return jars;
        } catch (MclhrException e) {
            if (meter != null) {
                meter.complete();
            }
            LOG.info("mclhr 未解析到 JavaFX（%s），回退 HMCL 缓存扫描。", e.getMessage());
            return List.of();
        }
    }

    private static Path libraryStore() {
        String explicit = System.getProperty("flf.libraries.dir");
        if (explicit != null && !explicit.isBlank()) {
            return Paths.get(explicit);
        }

        List<Path> candidates = List.of(
                gameDir().resolve(".flfhmcl").resolve("libraries"),
                gameDir().resolve("libraries"));
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return gameDir().resolve("libraries");
    }

    private static Path gameDir() {
        String dir = System.getProperty("flfhmcl.gameDir");
        return dir != null && !dir.isBlank()
                ? Paths.get(dir)
                : Paths.get(".").toAbsolutePath();
    }

    private static Path hmclHome() {
        String appData = System.getenv("APPDATA");
        if (appData == null || appData.isBlank()) {
            return null;
        }
        return Paths.get(appData, ".hmcl");
    }
}
