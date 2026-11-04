package com.hibernet.flfhmcl.agent;

import com.hibernet.flfhmcl.util.FLFLogger;

import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/// 通过 mclhr（multiver class loader handle runtime）解析 JavaFX 等共享库。
///
/// <p>mclhr.jar 由启动器放在 `.flfhmcl/mclhr/mclhr.jar`；Agent 用独立
/// `URLClassLoader` 加载它，不污染系统 classpath。找不到 mclhr 时返回空列表，
/// 由调用方回退到旧的 HMCL 缓存扫描。</p>
public final class MclhrBridge {

    private static final FLFLogger LOG = FLFLogger.forClass(MclhrBridge.class);

    private MclhrBridge() {
    }

    /// 解析 JavaFX jar；失败/未安装 mclhr 时返回空列表。
    public static List<Path> resolveJavaFx() {
        Path jar = locateMclhrJar();
        if (jar == null) {
            LOG.info("mclhr.jar not found, falling back to HMCL cache scan.");
            return List.of();
        }

        Path store = libraryStore();
        Path hmclHome = hmclHome();
        try (URLClassLoader loader = new URLClassLoader(
                new URL[]{jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
            Class<?> runtime = Class.forName("com.hibernet.mclhr.MclhrRuntime", true, loader);
            Method resolve = runtime.getMethod("resolveJavaFx", Path.class, Path.class);
            Object result = resolve.invoke(null, hmclHome, store);

            List<Path> jars = new ArrayList<>();
            if (result instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Path path) {
                        jars.add(path);
                    }
                }
            }
            LOG.info("mclhr resolved %d JavaFX jars (store=%s).", jars.size(), store);
            return jars;
        } catch (Throwable t) {
            LOG.warning("mclhr JavaFX resolution failed, falling back: %s", t);
            return List.of();
        }
    }

    private static Path locateMclhrJar() {
        String explicit = System.getProperty("flf.mclhr.jar");
        if (explicit != null && !explicit.isBlank()) {
            Path path = Paths.get(explicit);
            if (Files.isRegularFile(path)) {
                return path;
            }
        }

        List<Path> candidates = List.of(
                gameDir().resolve("mclhr").resolve("mclhr.jar"),
                gameDir().resolve(".flfhmcl").resolve("mclhr").resolve("mclhr.jar"),
                gameDir().resolve("mclhr.jar"));
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }

        Path home = hmclHome();
        if (home != null) {
            Path candidate = home.resolve("mclhr").resolve("mclhr.jar");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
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
